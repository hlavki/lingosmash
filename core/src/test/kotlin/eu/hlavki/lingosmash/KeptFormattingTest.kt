package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the translator keeps of a text itself, whatever the model does: code blocks and the markers of quotes. */
class KeptFormattingTest {
    /** Tokens are the characters; it answers every prompt with [answer], in pieces, and remembers the prompts. */
    private class Answering(private val answer: List<String>) : Generator {
        override val contextSize = 4096
        val prompts = mutableListOf<String>()

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = text.codePoints().toArray()

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            val asked = String(prompt, 0, prompt.size)
            // asked to go on after its answer, it has nothing to add, as a model that joined the lines
            if (asked.endsWith(answer.joinToString("") + "\n")) return Generated(0, complete = true)
            prompts += asked
            answer.forEach(onText)
            return Generated(answer.size, complete = true)
        }
    }

    private fun translator(generator: Generator) =
        Translator(generator, Profile.HYMT3_7B, null, Languages.HYMT3.resolve("sk"), context = false)

    private val text = "Run this:\n\n```bash\nbackup --all\n\nrestore --target /mnt/disk\n```\n\n> Peter: do not ship yet.\n> Anna: agreed.\n\nThanks."

    @Test
    fun `a code block is copied as it is and never shown to the model`() {
        val generator = Answering(listOf("preložené"))
        val out = ByteArrayOutputStream()
        assertTrue(translator(generator).translateParagraphs(text, out))
        assertEquals(
            "preložené\n\n```bash\nbackup --all\n\nrestore --target /mnt/disk\n```\n\n> preložené\n\npreložené\n",
            out.toString(Charsets.UTF_8),
        )
        assertEquals(3, generator.prompts.size, "the block is no prompt")
        assertTrue(generator.prompts.none { "backup" in it || "restore" in it })
    }

    @Test
    fun `a quote goes to the model without its markers and gets them back, line by line`() {
        val generator = Answering(listOf("Peter: ešte nevydávajme.\n", "Anna: súhlasím."))
        val out = ByteArrayOutputStream()
        translator(generator).translateParagraphs("> Peter: do not ship yet.\n> Anna: agreed.", out)
        assertEquals("> Peter: ešte nevydávajme.\n> Anna: súhlasím.\n", out.toString(Charsets.UTF_8))
        assertTrue(generator.prompts.single().endsWith("Peter: do not ship yet.\nAnna: agreed.<|extra_0|>"), generator.prompts.single())
    }

    @Test
    fun `a paragraph translated on its own, as the server does, is treated the same`() {
        val texts = splitParagraphs(text).texts
        assertEquals(4, texts.size)
        val generator = Answering(listOf("preložené"))
        fun paragraph(i: Int) = ByteArrayOutputStream().also { translator(generator).translateParagraph(texts, i, it) }.toString(Charsets.UTF_8)
        assertEquals("```bash\nbackup --all\n\nrestore --target /mnt/disk\n```", paragraph(1))
        assertEquals("> preložené", paragraph(2))
        assertEquals(1, generator.prompts.size)
    }
}
