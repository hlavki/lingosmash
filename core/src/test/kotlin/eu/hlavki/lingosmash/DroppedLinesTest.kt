package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A model that ends its answer before the last lines of a paragraph is asked to go on from where it stopped. */
class DroppedLinesTest {
    /** Tokens are the characters; it gives the [answers] in turn, and remembers the prompts and their limits. */
    private class Answering(vararg answers: String, override val contextSize: Int = 4096) : Generator {
        private val answers = ArrayDeque(answers.toList())
        val prompts = mutableListOf<String>()
        val limits = mutableListOf<Int>()

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = text.codePoints().toArray()

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            prompts += String(prompt, 0, prompt.size)
            limits += maxNewTokens
            val answer = answers.removeFirst()
            onText(answer.take(maxNewTokens))
            return Generated(minOf(answer.length, maxNewTokens), complete = answer.length <= maxNewTokens)
        }
    }

    private class Run(val text: String, val complete: Boolean, val translator: Translator)

    private fun translate(generator: Generator, text: String, maxTokens: Int? = null): Run {
        val translator = Translator(generator, Profile.HYMT3_7B, null, Languages.HYMT3.resolve("sk"), maxTokens)
        val out = ByteArrayOutputStream()
        val complete = translator.translateParagraphs(text, out)
        return Run(out.toString(Charsets.UTF_8), complete, translator)
    }

    @Test
    fun `a line the model left out at the end is asked for, after the answer so far`() {
        val generator = Answering("Jeden.\nDva.\n", "Tri.")
        val run = translate(generator, "One.\nTwo.\nThree.")
        assertEquals("Jeden.\nDva.\nTri.\n", run.text)
        assertTrue(run.complete)
        assertEquals(generator.prompts[0] + "Jeden.\nDva.\n", generator.prompts[1])
        assertEquals("Jeden.\nDva.\n".length + "Tri.".length, run.translator.generatedTokens, "--stats counts both")
    }

    @Test
    fun `it is asked again until no line is missing`() {
        val generator = Answering("Jeden.", "Dva.", "Tri.")
        assertEquals("Jeden.\nDva.\nTri.\n", translate(generator, "One.\nTwo.\nThree.").text)
        assertEquals(3, generator.prompts.size)
    }

    @Test
    fun `what it left out begins a line, also after an answer that ends with a space`() {
        assertEquals("Jeden. \nDva.\n", translate(Answering("Jeden. ", "Dva."), "One.\nTwo.").text)
    }

    @Test
    fun `lines the model joined stay joined, when it has nothing to add`() {
        val generator = Answering("Jedna veta na dvoch riadkoch.", "")
        val run = translate(generator, "One sentence\non two lines.")
        assertEquals("Jedna veta na dvoch riadkoch.\n", run.text)
        assertTrue(run.complete)
        assertEquals(2, generator.prompts.size)
    }

    @Test
    fun `an answer with all its lines is not asked about`() {
        val generator = Answering("Jeden.\nDva.")
        assertEquals("Jeden.\nDva.\n", translate(generator, "One.\nTwo.").text)
        assertEquals(1, generator.prompts.size)
    }

    @Test
    fun `what a quote left out gets the marker too`() {
        assertEquals("> Jeden.\n> Dva.\n", translate(Answering("Jeden.", "Dva."), "> One.\n> Two.").text)
    }

    @Test
    fun `the token limit is one for the whole paragraph`() {
        val generator = Answering("Jeden.", "Dva, a ešte niečo.")
        val run = translate(generator, "One.\nTwo.", maxTokens = 10)
        assertEquals(listOf(10, 4), generator.limits)
        assertEquals("Jeden.\nDva,\n", run.text)
        assertFalse(run.complete)
    }

    @Test
    fun `an answer the limit cut is not asked about`() {
        val generator = Answering("Jeden.")
        assertFalse(translate(generator, "One.\nTwo.", maxTokens = 3).complete)
        assertEquals(1, generator.prompts.size)
    }
}
