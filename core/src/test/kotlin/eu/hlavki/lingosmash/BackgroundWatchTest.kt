package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A model that translates the background in place of the text is asked once more, without the background. */
class BackgroundWatchTest {
    /** Tokens are the characters; the first paragraph's answer is "Prvý.", then it gives [answers] in turn, a few characters at a time. */
    private class Answering(vararg answers: String) : Generator {
        private val answers = ArrayDeque(listOf("Prvý.") + answers)
        val prompts = mutableListOf<String>()
        override val contextSize = 4096

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = text.codePoints().toArray()

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            prompts += String(prompt, 0, prompt.size)
            val answer = answers.removeFirst()
            answer.take(maxNewTokens).chunked(5).forEach(onText)
            return Generated(minOf(answer.length, maxNewTokens), complete = answer.length <= maxNewTokens)
        }
    }

    /** What is written, piece by piece. */
    private class Pieces : OutputStream() {
        val pieces = mutableListOf<String>()
        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)
        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            pieces += String(buffer, offset, length, Charsets.UTF_8)
        }
    }

    private val slovak = Languages.HYMT3.resolve("sk")

    private fun translator(
        generator: Generator, source: Language? = null, maxTokens: Int? = null, profile: Profile = Profile.HYMT3_1_8B,
    ) = Translator(generator, profile, source, slovak, maxTokens, context = true)

    private fun translate(generator: Generator, text: String): String =
        ByteArrayOutputStream().also { translator(generator).translateParagraphs("First.\n\n$text", it) }.toString(Charsets.UTF_8)
            .removePrefix("Prvý.\n\n").removeSuffix("\n")

    @Test
    fun `an answer that begins with the background's heading is not written, and the text is asked for alone`() {
        val generator = Answering("[Úvodné informácie]\nPrvý.\n\nAnna", "Anna Novak")
        assertEquals("Anna Novak", translate(generator, "Anna Novak"))
        assertTrue("[Background Information]\nFirst." in generator.prompts[1])
        assertEquals(Profile.HYMT3_1_8B.prefix(null, slovak) + "Anna Novak" + Profile.HYMT3_1_8B.suffix, generator.prompts[2])
    }

    @Test
    fun `a long text's answer goes out as it comes, once its first words are no heading`() {
        val text = "The windows on the north side let the wind in and must be replaced before the winter comes."
        val good = "Okná na severnej strane prepúšťajú vietor a musia sa vymeniť skôr, než príde zima."
        val out = Pieces()
        assertTrue(translator(Answering(good)).translateParagraphs("First.\n\n$text", out))
        assertTrue(out.pieces.size > 10, "in pieces: ${out.pieces}")
        val generator = Answering("[Úvodné informácie] Prvý.", good)
        assertEquals(good, translate(generator, text))
        assertEquals(3, generator.prompts.size)
    }

    @Test
    fun `an answer far too long for a short text is not written either`() {
        val generator = Answering("Anna Novak: " + "Toto je správa za rok 2026. ".repeat(4), "Anna Novak")
        assertEquals("Anna Novak", translate(generator, "Anna Novak"))
        assertEquals(3, generator.prompts.size)
    }

    @Test
    fun `an answer with a line that a short text does not have is not written`() {
        val generator = Answering("Preložte nasledujúci text.\nAngličtina", "Angličtina")
        assertEquals("Angličtina", translate(generator, "English"))
        // two lines that the text has are its own
        assertEquals("Angličtina\nNemčina", translate(Answering("Angličtina\nNemčina"), "English\nGerman"))
    }

    @Test
    fun `a text that has a bracket of its own keeps it, and is asked for once`() {
        val generator = Answering("[1] Výročná správa")
        assertEquals("[1] Výročná správa", translate(generator, "[1] Annual report"))
        assertEquals(2, generator.prompts.size)
    }

    @Test
    fun `the 7B model, which does not confuse them, is not asked twice`() {
        val generator = Answering("[Anna Novak]")
        val out = ByteArrayOutputStream()
        translator(generator, profile = Profile.HYMT3_7B).translateParagraphs("First.\n\nAnna Novak", out)
        assertEquals("Prvý.\n\n[Anna Novak]\n", out.toString(Charsets.UTF_8))
        assertEquals(2, generator.prompts.size)
    }

    @Test
    fun `without a background nothing is asked for again`() {
        val generator = Answering()
        val out = ByteArrayOutputStream()
        val first = object : Generator by generator {
            override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
                generator.prompts += String(prompt, 0, prompt.size)
                onText("[Poznámka]")
                return Generated(1, complete = true)
            }
        }
        assertTrue(translator(first).translateParagraphs("Note", out))
        assertEquals("[Poznámka]\n", out.toString(Charsets.UTF_8))
        assertEquals(1, generator.prompts.size)
    }

    @Test
    fun `asked for alone, a text keeps its quote's marker and the note on its language`() {
        val generator = Answering("[Úvodné informácie]", "Anna Novak")
        val out = ByteArrayOutputStream()
        translator(generator, source = Languages.HYMT3.resolve("de")).translateParagraphs("First.\n\n> Anna Novak", out)
        assertEquals("Prvý.\n\n> Anna Novak\n", out.toString(Charsets.UTF_8))
        assertTrue("[Background Information]\nThe source text is in German.\n\n" in generator.prompts[2], generator.prompts[2])
    }

    @Test
    fun `a short answer that the token limit cut is written`() {
        val out = ByteArrayOutputStream()
        assertFalse(translator(Answering("Čo nasleduje"), maxTokens = 5).translateParagraphs("First.\n\nWhat comes next", out))
        assertEquals("Prvý.\n\nČo na\n", out.toString(Charsets.UTF_8))
    }
}
