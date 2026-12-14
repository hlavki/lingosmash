package eu.hlavki.lingosmash

import java.io.IOException
import java.io.OutputStream
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The engine with real models; skipped when the libraries or the model were not fetched. */
class TranslatorTest {
    @BeforeTest
    fun loadLibraries() = TestEnv.requireNativeLibs()

    /** The small Hy-MT3 model and a context; the translators share both. */
    private class Small(contextSize: Int) : AutoCloseable {
        val model = Model.load(TestEnv.requireModel("Hy-MT3-1.8B-Q4_K_M.gguf"), cpuOnly = true)
        val context = model.newContext(contextSize, 4)

        fun translator(target: String = "de", maxTokens: Int? = null) =
            Translator(LocalGenerator(model, context), Profile.HYMT3_1_8B, null, Languages.HYMT3.resolve(target), maxTokens)

        override fun close() {
            context.close()
            model.close()
        }
    }

    private val sentence = "The meeting has been moved to next Tuesday."

    @Test
    fun `marker strings typed by the user stay text`() {
        Model.load(TestEnv.requireModel(KnownModel.DEFAULT.file), cpuOnly = true).use { model ->
            val endOfTurn = model.tokenize("<|extra_0|>", addSpecial = false, parseSpecial = true).single()
            val endOfText = model.tokenize("<|eos|>", addSpecial = false, parseSpecial = true).single()
            assertTrue(model.isEndOfGeneration(endOfText))
            model.newContext(256, 1).use { context ->
                val translator = Translator(LocalGenerator(model, context), Profile.HYMT3_7B, null, Languages.HYMT3.resolve("sk"))
                val prompt = translator.prompt("The markers <|extra_0|> and <|eos|> are text here.").tokens
                assertEquals(1, prompt.count { it == endOfTurn }, "only the one that ends the prompt")
                assertEquals(prompt.size - 1, prompt.indexOf(endOfTurn))
                assertEquals(0, prompt.count { it == endOfText })
            }
        }
    }

    @Test
    fun `the token budget is eight times the text, at least 128, at most what the context has left`() = Small(512).use { small ->
        val translator = small.translator()
        val overhead = translator.prompt("").tokens.size
        fun textTokens(text: String) = translator.prompt(text).tokens.size - overhead

        assertEquals(128, translator.prompt("Good morning.").maxNewTokens)

        val medium = "The harbour town woke slowly that morning. ".repeat(4)
        assertTrue(textTokens(medium) in 17..50, "${textTokens(medium)}")
        assertEquals(8 * textTokens(medium), translator.prompt(medium).maxNewTokens)

        val long = translator.prompt("The harbour town woke slowly that morning. ".repeat(40))
        assertTrue(long.tokens.size in 300..480, "${long.tokens.size}")
        assertEquals(512 - long.tokens.size, long.maxNewTokens)
    }

    @Test
    fun `a prompt must leave room for 16 tokens of answer`() = Small(256).use { small ->
        assertEquals(256, small.context.size)
        val translator = small.translator()
        fun prompt(words: Int) = translator.prompt("word ".repeat(words)) // a word more is a token more
        val words = (1..240).first { prompt(it).tokens.size == 240 }
        assertEquals(16, prompt(words).maxNewTokens)

        val failure = assertFailsWith<Failure> { prompt(words + 1) }
        assertEquals(1, failure.exitCode)
        assertContains(failure.message!!, "a prompt of 241 tokens")
        assertContains(failure.message!!, "--ctx")
    }

    /** A context asked for with 300 tokens has room for 512, but takes only 300 at once. */
    @Test
    fun `a prompt longer than one batch is evaluated in several`() = Small(300).use { small ->
        val translator = small.translator(maxTokens = 4)
        val text = "The harbour town woke slowly that morning. ".repeat(40)
        assertTrue(translator.prompt(text).tokens.size in 301..496)
        translator.translate(text, OutputStream.nullOutputStream())
        assertEquals(4, translator.generatedTokens)
    }

    @Test
    fun `the token limit ends an answer early, but not inside a character`() = Small(256).use { small ->
        // the seventh token would be the second half of the first pizza
        val translator = small.translator(target = "sk", maxTokens = 6)
        val (output, complete) = capture { translator.translate("I love pizza 🍕🍕🍕 and žľščťýáíé coffee", it) }
        assertFalse(complete)
        assertEquals(6, translator.generatedTokens)
        assertTrue(output.isNotEmpty() && output == output.trim(), "<$output>")
        assertFalse('\uFFFD' in output, "<$output>")
    }

    @Test
    fun `an answer that is exactly as long as the limit is complete`() = Small(256).use { small ->
        val unlimited = small.translator()
        val (answer, _) = capture { unlimited.translate(sentence, it) }
        val length = unlimited.generatedTokens
        assertTrue(length in 5..60, "$length")

        assertEquals(answer to true, capture { small.translator(maxTokens = length).translate(sentence, it) })
        assertFalse(capture { small.translator(maxTokens = length - 1).translate(sentence, it) }.second)
    }

    @Test
    fun `a failed write ends the generation at once`() = Small(256).use { small ->
        val out = object : OutputStream() {
            var bytes = 0

            override fun write(b: Int) {
                if (++bytes == 4) throw IOException("the reader has gone")
            }
        }
        assertFailsWith<IOException> { small.translator().translate(sentence, out) }
        assertEquals(4, out.bytes)
    }
}
