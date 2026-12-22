package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.ParagraphTooLong
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** The file around the text: what is refused, what is copied, and what is told about the translation. */
class TextDocumentTest {
    @TempDir
    lateinit var dir: Path

    private fun refusal(file: Path) = assertFailsWith<Failure> { TextDocument.open(file) }.message!!

    @Test
    fun `everything that is no text is copied, and an odt still begins with its type`() {
        val picture = ByteArray(5000) { (it * 7).toByte() }
        val document = TextDocument.open(DocumentFiles.odt(dir, "<text:p>Hello</text:p>", others = mapOf("Pictures/1.png" to picture)))
        assertEquals("report.sk.odt", document.nameFor("sk").fileName.toString())
        val target = document.nameFor("sk").also(document::write)
        ZipFile(target.toFile()).use { zip ->
            assertContentEquals(picture, zip.getInputStream(zip.getEntry("Pictures/1.png")).readBytes())
            val first = zip.entries().nextElement()
            assertEquals("mimetype" to ZipEntry.STORED, first.name to first.method)
        }
        assertContains(Files.readString(target, Charsets.ISO_8859_1).take(100), "mimetype" + DocumentFiles.ODT)
        assertEquals(listOf("report.odt", "report.sk.odt"), Files.list(dir).use { files -> files.map { it.fileName.toString() }.sorted().toList() })
    }

    @Test
    fun `what became of the texts is counted, and one too long for the model stays as it was`() {
        val body = "<w:p><w:r><w:t>One</w:t></w:r></w:p><w:p><w:r><w:t>Two</w:t></w:r></w:p><w:p><w:r><w:t>Three</w:t></w:r></w:p>"
        val document = TextDocument.open(DocumentFiles.docx(dir, body))
        assertEquals(3, document.passageCount)
        val progress = mutableListOf<Int>()
        val outcome = document.translate({ text, _, i ->
            if (i == 1) throw ParagraphTooLong("too long", 5000, 4096)
            FormattedTranslation(text.unformatted("slovo $i"), formatKept = i != 0, complete = i != 2)
        }, progress::add)
        assertEquals(listOf(1, 2, 3), progress)
        assertEquals(listOf(1, 1, 1), listOf(outcome.unformatted, outcome.tooLong, outcome.cutShort))
        assertEquals(3, outcome.warnings().size)
        val xml = DocumentFiles.read(dir.resolve("out.docx").also(document::write), "word/document.xml")
        assertEquals("slovo 0|Two|slovo 2", xml.replace("</w:p>", "|").replace(Regex("<[^>]+>"), "").trim('|', ' ', '\n'))
    }

    @Test
    fun `whatever the model answers, the file stays one that opens`() {
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p><w:r><w:t>One</w:t></w:r></w:p>"))
        document.translate({ text, _, _ -> FormattedTranslation(text.unformatted("a\u0001<b>&\tc\uFFFF\nd 😀"), formatKept = true, complete = true) })
        val out = dir.resolve("out.docx").also(document::write)
        val again = mutableListOf<String>()
        TextDocument.open(out).translate({ text, _, _ -> FormattedTranslation(text.unformatted(text.plain.also(again::add)), formatKept = true, complete = true) })
        assertEquals(listOf("a<b>& c d 😀"), again)
    }

    @Test
    fun `a file that is no such document is refused, with what to do`() {
        assertContains(refusal(dir.resolve("none.docx")), "no such file")
        assertContains(refusal(Files.writeString(dir.resolve("a.docx"), "just text")), "it takes .docx, .odt and .pdf")
        assertContains(refusal(DocumentFiles.zip(dir.resolve("b.docx"), mapOf("a.txt" to ByteArray(3)))), "it takes .docx, .odt and .pdf")
        val old = Files.write(dir.resolve("c.docx"), byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()) + ByteArray(600))
        assertContains(refusal(old), "old Word format or protected with a password")
        val manifest = "<manifest:encryption-data/>".toByteArray()
        assertContains(refusal(DocumentFiles.odt(dir, "", others = mapOf("META-INF/manifest.xml" to manifest))), "protected with a password")
    }

    @Test
    fun `a file with the name of the unfinished translation stays as it was`() {
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p><w:r><w:t>Hello</w:t></w:r></w:p>"))
        val target = document.nameFor("sk")
        val own = Files.writeString(target.resolveSibling("report.sk.docx.part"), "my own")
        document.write(target)
        assertEquals("my own", Files.readString(own))
        assertEquals(listOf("report.docx", "report.sk.docx", "report.sk.docx.part"), Files.list(dir).use { files -> files.map { it.fileName.toString() }.sorted().toList() })
    }

    @Test
    fun `parts that together are too big are refused`() {
        // 90 MB each, and a small file for all that
        val part = ByteArray(90 shl 20) { ' '.code.toByte() }
        "<x>".toByteArray().copyInto(part)
        "</x>".toByteArray().copyInto(part, part.size - 4)
        val file = DocumentFiles.zip(dir.resolve("big.odt"), mapOf("mimetype" to DocumentFiles.ODT.toByteArray(), "content.xml" to part, "styles.xml" to part))
        assertContains(refusal(file), "styles.xml in it is too big")
    }

    @Test
    fun `a document cannot make the program read another file`() {
        val secret = Files.writeString(dir.resolve("secret.txt"), "secret")
        val xml = """<!DOCTYPE x [<!ENTITY s SYSTEM "${secret.toUri()}">]><x>&s;</x>"""
        val file = DocumentFiles.zip(dir.resolve("x.odt"), mapOf("mimetype" to DocumentFiles.ODT.toByteArray(), "content.xml" to xml.toByteArray()))
        val standardError = System.err
        val printed = ByteArrayOutputStream()
        System.setErr(PrintStream(printed))
        val message = try {
            refusal(file)
        } finally {
            System.setErr(standardError)
        }
        assertEquals("", printed.toString(), "the message is the program's to print")
        assertContains(message, "is damaged")
        assertFalse("secret" in message.replace(dir.toString(), "").removePrefix("/x.odt"))
    }
}
