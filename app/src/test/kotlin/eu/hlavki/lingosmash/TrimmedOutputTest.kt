package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class TrimmedOutputTest {
    /** What has been written after each of the [pieces]. */
    private fun writtenAfterEach(vararg pieces: String): List<String> {
        val out = ByteArrayOutputStream()
        val trimmed = TrimmedOutput(out)
        return pieces.map { piece ->
            trimmed.write(piece)
            out.toString(Charsets.UTF_8)
        }
    }

    private fun written(vararg pieces: String): String = writtenAfterEach(*pieces).last()

    @Test
    fun `text is written as it comes`() {
        assertEquals(listOf("Dobré", "Dobré ráno", "Dobré ráno 😀"), writtenAfterEach("Dobré", " ráno", " 😀"))
    }

    @Test
    fun `whitespace at the end is never written`() {
        assertEquals("Guten Morgen", written("Guten Morgen", "\n"))
        assertEquals("Guten Morgen", written("Guten", " Morgen \n", "\n", " "))
        assertEquals("```\ncode`", written("```\ncode`\n"))
    }

    @Test
    fun `whitespace at the start is dropped`() {
        assertEquals("Guten Morgen", written("\n", "  Guten", " Morgen"))
        assertEquals("x", written(" ", "", "\n ", "x"))
    }

    @Test
    fun `whitespace inside is kept and waits for the text after it`() {
        assertEquals(listOf("a", "a", "a", "a\n\nb", "a\n\nb", "a\n\nb c"), writtenAfterEach("a", "\n", "\n", "b", " ", "c"))
    }

    @Test
    fun `nothing but whitespace writes nothing`() {
        assertEquals("", written(" ", "\n", ""))
    }
}
