package eu.hlavki.lingosmash

import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory
import java.util.stream.Stream
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Runs the real models against `oracle.json`: for each entry the prompt must tokenize to the recorded ids
 * and greedy decoding must give the recorded text, as llama.cpp's own tools did.
 *
 * A model that was not fetched is skipped. The texts are exact only with the settings they were recorded
 * with (CPU, 8 threads, the prompt in one batch) and on a CPU that selects the same libggml-cpu variant;
 * elsewhere `-Doracle.lenient=true` only requires that a translation comes out and ends by itself.
 */
class GoldenTest {
    private val lenient = System.getProperty("oracle.lenient").toBoolean()

    @TestFactory
    // the file the oracle was recorded with: the prompt and its tokens do not depend on the quantization
    fun `Hy-MT3-7B`() = golden("Hy-MT3-7B-IQ2.gguf")

    @TestFactory
    fun `Hy-MT3-1_8B`() = golden("Hy-MT3-1.8B-Q4_K_M.gguf")

    @TestFactory
    fun TranslateGemma() = golden("translategemma-4b-it.Q4_K_M.gguf")

    /** Two tests per oracle entry of the model and one for the paragraph mode, all in one context. */
    private fun golden(modelFile: String): Stream<DynamicTest> {
        TestEnv.requireNativeLibs()
        val entries = Oracle.entries.filter { it.modelFile == modelFile }
        val settings = entries.first()
        val model = Model.load(TestEnv.requireModel(modelFile), cpuOnly = true)
        val context = model.newContext(settings.contextSize, settings.threads)

        // The oracle's prompts are the plain ones: every entry names its source, but only a model that needs it
        // was told it when they were recorded. Hy-MT3 detected it, as it does when no source is given.
        fun translator(entry: OracleEntry, context: Context) = Translator(
            LocalGenerator(model, context), entry.profile, entry.source.takeIf { entry.profile.needsSource }, entry.target,
        )

        val tests = entries.flatMap { entry ->
            listOf(
                dynamicTest("${entry.id}: prompt tokens") {
                    assertEquals(entry.promptTokenIds, translator(entry, context).prompt(entry.text).tokens.toList(), entry.id)
                },
                // the text goes into one prompt as it is, also when it has a blank line
                dynamicTest("${entry.id}: translation") {
                    val (output, complete) = capture { translator(entry, context).translate(entry.text, it) }
                    assertTrue(complete, "${entry.id} was stopped by the token limit: $output")
                    if (lenient) assertTrue(output.isNotBlank(), entry.id) else assertEquals(
                        entry.expectedOutput,
                        output,
                        "${entry.id}. $HINT"
                    )
                },
            )
        } + dynamicTest("$modelFile: paragraphs in a used context come out as from a fresh context each") {
            val texts = listOf("/en-sk-idiom", "/en-de-meeting").map { id -> entries.first { it.id.endsWith(id) }.text }
            val alone = texts.map { text ->
                model.newContext(settings.contextSize, settings.threads).use { fresh ->
                    capture { translator(settings, fresh).translate(text, it) }.first
                }
            }
            val (together, _) = capture { translator(settings, context).translateParagraphs("${texts[0]}\n \n\n${texts[1]}\n", it) }
            assertEquals("${alone[0]}\n \n\n${alone[1]}\n", together)
        }
        // JUnit closes the stream after the last test.
        return tests.stream().onClose {
            context.close()
            model.close()
        }
    }

    private companion object {
        const val HINT = "The golden texts are exact only on a CPU for which ggml selects the libggml-cpu variant " +
                "they were recorded with (alderlake; haswell gives the same); on another CPU run with -Doracle.lenient=true"
    }
}
