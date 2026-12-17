package eu.hlavki.lingosmash

import org.junit.jupiter.api.Timeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParagraphsTest {
    /** texts[0] + separators[0] + texts[1] + ... */
    private fun Paragraphs.joined(): String =
        texts.indices.joinToString("") { i -> texts[i] + separators.getOrElse(i) { "" } }

    @Test
    fun `a text without a blank line is one paragraph`() {
        val paragraphs = splitParagraphs("First line\nsecond line\n")
        assertEquals(listOf("First line\nsecond line"), paragraphs.texts)
        assertEquals(emptyList(), paragraphs.separators)
    }

    @Test
    fun `blank lines separate paragraphs and are kept exactly`() {
        val paragraphs = splitParagraphs("One.\n\nTwo,\nstill two. \n \t\n\n\n   Three.")
        assertEquals(listOf("One.", "Two,\nstill two.", "Three."), paragraphs.texts)
        assertEquals(listOf("\n\n", " \n \t\n\n\n   "), paragraphs.separators)
    }

    @Test
    fun `Windows line ends become plain ones`() {
        val paragraphs = splitParagraphs("One.\r\n\r\nTwo\r\nlines.\r\n")
        assertEquals(listOf("One.", "Two\nlines."), paragraphs.texts)
        assertEquals(listOf("\n\n"), paragraphs.separators)
    }

    @Test
    fun `whitespace around the whole text is dropped`() {
        val paragraphs = splitParagraphs("\n\n  One.\n\nTwo.  \n\n\n")
        assertEquals(listOf("One.", "Two."), paragraphs.texts)
        assertEquals(listOf("\n\n"), paragraphs.separators)
    }

    @Test
    fun `a code block is one paragraph whatever is in it, and set off from the text it touches`() {
        val input = "Run this:\n```bash\nls\n\ncd /tmp\n```\nThen go on.\n\nLast.\n\n   ~~~\n\n\nx\n   ~~~"
        val paragraphs = splitParagraphs(input)
        assertEquals(listOf("Run this:", "```bash\nls\n\ncd /tmp\n```", "Then go on.", "Last.", "~~~\n\n\nx\n   ~~~"), paragraphs.texts)
        assertEquals(listOf("\n", "\n", "\n\n", "\n\n   "), paragraphs.separators)
        assertEquals(input, paragraphs.joined())
        // one that is never closed takes the rest of the text
        assertEquals(listOf("Text.", "```\ncode\n\nmore code"), splitParagraphs("Text.\n\n```\ncode\n\nmore code\n").texts)
        // and a text that is one block is one paragraph
        assertEquals(listOf("```\na\n\nb\n```"), splitParagraphs("\n```\na\n\nb\n```\n").texts)
    }

    @Test
    fun `nothing but whitespace has no paragraph`() {
        for (blank in listOf("", " ", "\n\n\n", " \t\r\n ")) {
            assertEquals(emptyList(), splitParagraphs(blank).texts, "<$blank>")
        }
    }

    @Test
    @Timeout(10)
    fun `a long run of spaces does not slow the search down`() {
        val spaces = " ".repeat(200_000)
        assertEquals(listOf("a${spaces}b"), splitParagraphs("a${spaces}b").texts)
        assertEquals(listOf("a${spaces}\nb"), splitParagraphs("a${spaces}\nb").texts)
        assertEquals(listOf("$spaces\n$spaces\n$spaces"), splitParagraphs("a$spaces\n$spaces\n${spaces}b").separators)
    }

    @Test
    fun `texts and separators together are the trimmed input`() {
        val inputs = listOf(
            "a",
            "a\nb",
            "a\n\nb",
            "a \n\n b\n\n\nc",
            "  a\n \nb\u00A0\n\u00A0\n\u00A0c\n\n",
            "- item\n\n- item\n  continued\n\n\n\n1.\n2.\n\n\t\nend",
            "x\n\ny\n\nz\n\n\n\n\nw \n",
        )
        for (input in inputs) {
            val paragraphs = splitParagraphs(input)
            assertEquals(input.trim(), paragraphs.joined(), "<$input>")
            assertEquals(paragraphs.texts.size - 1, paragraphs.separators.size, "<$input>")
            for (text in paragraphs.texts) assertTrue(text.isNotEmpty() && text == text.trim(), "<$text>")
            for (separator in paragraphs.separators) assertTrue(separator.isBlank() && separator.count { it == '\n' } >= 2)
        }
    }
}
