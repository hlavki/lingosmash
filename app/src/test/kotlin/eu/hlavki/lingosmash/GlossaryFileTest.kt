package eu.hlavki.lingosmash

import org.junit.jupiter.api.io.TempDir
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** The file of `--glossary`: what is read, and what is refused, by its line and without a word of it. */
class GlossaryFileTest {
    @TempDir
    lateinit var dir: Path

    private fun file(content: ByteArray): Path = Files.write(dir.resolve("lease.tsv"), content)

    /** The message that refuses [content], which must not tell the term in it. */
    private fun refusal(content: String): String {
        val message = assertFailsWith<Failure> { GlossaryFile.read(file(content.toByteArray())) }.message!!
        assertFalse("secret" in message.lowercase(), message)
        return message
    }

    @Test
    fun `a term, a tab and its translation on every line, with empty lines and comments between them`() {
        val glossary = GlossaryFile.read(
            file("\uFEFF# a lease\r\nnotice period\tvýpovedná lehota\r\n\r\n\t\r\n landlord \t prenajímateľ \t\t\r\n".toByteArray()),
        )
        assertEquals(2, glossary.size)
        val terms = glossary.termsIn("The landlord knows the notice period.")
        assertEquals(listOf("notice period" to "výpovedná lehota", "landlord" to "prenajímateľ"), terms.map { it.text to it.translation })
    }

    @Test
    fun `a line that is no term is refused with its number`() {
        assertContains(refusal("# secrets\n\nSecret, tajomstvo\n"), Regex("line 3 of .*lease.tsv has no tab"))
        assertContains(refusal("a\tb\nSecret\t\n"), "line 2 of ")
        assertContains(refusal("Secret\t \n"), "has no translation after the tab")
        assertContains(refusal("\tsecret\n"), "has no word before the tab")
        assertContains(refusal("--\tsecret\n"), "has no word before the tab")
        assertContains(refusal("Secret\ttajomstvo\ta note\n"), "has more than two columns")
        assertContains(refusal("Secret\ta\nother\tb\nsecret\tc\n"), Regex("line 3 of .* has the term of line 1 again"))
    }

    @Test
    fun `a file far too big for a glossary is not read to its end`() {
        val film = dir.resolve("film.mkv")
        RandomAccessFile(film.toFile(), "rw").use { it.setLength(5_000_000_000) }
        // the second says that it has no bytes, and never ends; it is not on Windows
        for (file in listOf(film, Path.of("/dev/zero")).filter(Files::exists)) {
            assertContains(assertFailsWith<Failure> { GlossaryFile.read(file) }.message!!, "is no glossary: it has more than 10 MB")
        }
    }

    @Test
    fun `a file that is none, has no terms or is not UTF-8 is refused`() {
        assertContains(refusal("# secret\n\n"), "has no terms")
        assertContains(refusal(""), "has no terms")
        assertContains(assertFailsWith<Failure> { GlossaryFile.read(dir.resolve("none.tsv")) }.message!!, "no such file: ")
        assertContains(assertFailsWith<Failure> { GlossaryFile.read(dir) }.message!!, "cannot read ")
        // what a spreadsheet calls "Unicode text"
        val utf16 = file("secret\ttajomstvo\n".toByteArray(Charsets.UTF_16))
        assertContains(assertFailsWith<Failure> { GlossaryFile.read(utf16) }.message!!, "is not UTF-8 text")
    }
}
