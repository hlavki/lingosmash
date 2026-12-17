package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuoteTest {
    @Test
    fun `a paragraph whose every line is quoted is a quote, with its text free of the markers`() {
        val quote = Quote.of("> Peter: we should not ship.\n> Anna: agreed.")!!
        assertEquals("> ", quote.marker)
        assertEquals("Peter: we should not ship.\nAnna: agreed.", quote.text)
        assertEquals(">> ", Quote.of(">> twice quoted")!!.marker)
        assertEquals("> > ", Quote.of("> > twice, with a space\n> > and more")!!.marker)
        // no space after the marker, and one inside the quote left empty
        assertEquals("first\n\nsecond", Quote.of(">first\n>\n>second")!!.text)
    }

    @Test
    fun `a line that is not quoted, another depth, or nothing said makes it no quote`() {
        assertNull(Quote.of("> quoted\nand a line that is not"))
        assertNull(Quote.of("> once\n>> twice"))
        assertNull(Quote.of(">\n> "))
        assertNull(Quote.of("2 > 1 is true"))
    }

    @Test
    fun `a translation gets the marker back before every line, however its pieces arrive`() {
        val quote = Quote.of("> a\n> b")!!
        val out = ByteArrayOutputStream()
        val marked = quote.marked(out)
        for (piece in listOf("Prvý", " riadok\n", "druhý", "\n", "\ntretí po prázdnom")) marked.write(piece.toByteArray())
        assertEquals("> Prvý riadok\n> druhý\n>\n> tretí po prázdnom", out.toString(Charsets.UTF_8))
    }
}
