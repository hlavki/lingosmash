package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.document.DocumentFiles.inside
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.pdmodel.font.PDType1Font
import org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.util.Matrix
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A .pdf given to translate: what is read of it, what is refused, and the .docx it becomes. */
class PdfDocumentTest {
    @TempDir
    lateinit var dir: Path

    private val plain = PDType1Font(FontName.HELVETICA)
    private val bold = PDType1Font(FontName.HELVETICA_BOLD)

    /** Writes texts on a page, each from a place counted from its top left corner. */
    private class Pen(private val document: PDDocument, private val page: PDPage, private val stream: PDPageContentStream) {
        fun write(x: Float, y: Float, text: String, font: PDFont, size: Float = 12f): Float {
            stream.beginText()
            stream.setFont(font, size)
            stream.newLineAtOffset(x, page.mediaBox.height - y)
            stream.showText(text)
            stream.endText()
            return x + font.getStringWidth(text) / 1000 * size
        }

        fun link(left: Float, right: Float, y: Float, address: String) {
            val place = PDRectangle(left, page.mediaBox.height - y - 3, right - left, 14f)
            page.annotations = page.annotations + PDAnnotationLink().apply {
                rectangle = place
                action = PDActionURI().apply { uri = address }
            }
        }

        fun font(resource: String): PDFont = PDType0Font.load(document, javaClass.getResourceAsStream(resource))
    }

    private fun pdf(protect: StandardProtectionPolicy? = null, name: String = "report.pdf", content: Pen.() -> Unit): Path {
        val file = dir.resolve(name)
        PDDocument().use { document ->
            val page = PDPage(PDRectangle.A4).also(document::addPage)
            PDPageContentStream(document, page).use { Pen(document, page, it).content() }
            protect?.let(document::protect)
            document.save(file.toFile())
        }
        return file
    }

    private fun refusal(file: Path) = assertFailsWith<Failure> { TextDocument.open(file) }.message!!

    private fun textOf(file: Path) = inside(DocumentFiles.read(TextDocument.open(file).let { it.nameFor("sk").also(it::write) }, WordFile.TEXT), "w:body")

    @Test
    fun `the translation is a docx with the paragraphs, the headings, bold words and links`() {
        val file = pdf {
            write(70f, 80f, "The report", bold, 20f)
            var x = write(70f, 120f, "The roof is ", plain)
            x = write(x, 120f, "repaired", bold)
            x = write(x, 120f, ", see ", plain)
            val end = write(x, 120f, "the accounts", plain)
            link(x, end, 120f, "https://example.com/accounts?year=2026&all")
            write(end, 120f, ".", plain)
        }
        val document = TextDocument.open(file)
        assertEquals("report.sk.docx", document.nameFor("sk").fileName.toString())
        val outcome = DocumentFiles.Answers().translate(document)
        assertTrue(outcome.textOnly)
        assertContains(outcome.warnings().first(), "pictures")
        val translated = document.nameFor("sk").also(document::write)

        val body = inside(DocumentFiles.read(translated, WordFile.TEXT), "w:body")
        assertContains(body, """<w:pStyle w:val="Heading1"/>""")
        assertContains(body, "<w:b/>")
        assertContains(body, Regex("""<w:hyperlink r:id="link0">.*accounts.*</w:hyperlink>"""))
        assertContains(DocumentFiles.read(translated, "word/_rels/document.xml.rels"), """Target="https://example.com/accounts?year=2026&amp;all" TargetMode="External"""")
        // what is written is a document that can be translated again
        assertEquals(document.passageCount, TextDocument.open(translated).passageCount)
    }

    @Test
    fun `the docx of a PDF can keep the original too, each paragraph with its translation`() {
        val document = TextDocument.open(pdf { write(70f, 80f, "The report", plain) }, bilingual = true)
        assertTrue(DocumentFiles.Answers(mapOf("The report" to "Správa")).translate(document).textOnly)
        val translated = document.nameFor("sk").also(document::write)
        assertEquals("report.sk.bilingual.docx", translated.fileName.toString())
        assertContains(DocumentFiles.read(translated, WordFile.TEXT), """<w:t xml:space="preserve">The report</w:t></w:r><w:r><w:br/><w:t xml:space="preserve">Správa</w:t></w:r></w:p>""")
        assertContains(DocumentFiles.read(translated, "word/settings.xml"), "<w:doNotExpandShiftReturn/>")
    }

    @Test
    fun `a line written in one piece is told apart from one that was ended`() {
        val body = textOf(pdf {
            write(70f, 100f, "The windows on the north side let the wind in and have to be replaced before the", plain)
            write(70f, 114f, "winter comes.", plain)
            write(70f, 128f, "Kind regards from all of us", plain)
            write(70f, 142f, "Anna Novak and Jan Malik", plain)
        })
        assertEquals(3, Regex("<w:p>").findAll(body).count(), body)
        assertContains(body, "replaced before the winter comes.")
    }

    @Test
    fun `rows with the same columns become a table, a gap in one line and the dots of a table of contents a tab`() {
        val body = textOf(pdf {
            for ((i, row) in listOf(listOf("Item", "Planned", "Paid"), listOf("Repair of the roof", "48,000 EUR", "43,500 EUR")).withIndex())
                row.forEachIndexed { j, cell -> write(70f + 115f * j, 100f + 20 * i, cell, plain) }
            write(70f, 160f, "Introduction . . . . . . . . . . . . . . 5", plain)
        })
        assertEquals(2, Regex("<w:tr>").findAll(body).count(), body)
        assertEquals(6, Regex("<w:tc>").findAll(body).count(), body)
        val texts = body.replace("<w:tab/>", "|").replace("</w:tc><w:tc>", "|").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s*\\|\\s*"), "|").replace(Regex(" +"), " ")
        assertContains(texts, "Item|Planned|Paid")
        assertContains(texts, "Repair of the roof|48,000 EUR|43,500 EUR")
        assertContains(texts, "Introduction|5")
    }

    @Test
    fun `a footnote's number stays above the line`() {
        val body = textOf(pdf {
            val x = write(70f, 100f, "The roof", plain)
            write(write(x, 96f, "1", plain, 7f), 100f, " is repaired.", plain)
        })
        assertContains(body, Regex("""<w:vertAlign w:val="superscript"/></w:rPr><w:t [^>]*>1</w:t>"""))
    }

    @Test
    fun `a line written from the right is read from the right, with its numbers`() {
        val body = textOf(pdf {
            // as a page has it: the letters from the left to the right
            write(70f, 100f, "2027 סרמב 12 םויב שגפנ תיבה דעו", font("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf"))
        })
        assertContains(body, "ועד הבית נפגש ביום 12 במרס 2027")
    }

    @Test
    fun `a link that opens no page and no letter is left out`() {
        val body = textOf(pdf {
            val end = write(70f, 100f, "Press here", plain)
            link(70f, end, 100f, "file:///usr/bin/program")
        })
        assertFalse("hyperlink" in body, body)
    }

    @Test
    fun `a link is one on a page that is turned, whichever way`() {
        val plain = PDType1Font(FontName.HELVETICA)
        for (turned in listOf(0, 90, 180, 270)) {
            val file = dir.resolve("turned-$turned.pdf")
            PDDocument().use { document ->
                val page = PDPage(PDRectangle.A4).also(document::addPage)
                page.rotation = turned
                // a page cut out of a bigger one
                page.cropBox = PDRectangle(20f, 30f, 500f, 700f)
                // written the other way round, so that the reader has it upright
                val upright = Matrix.getRotateInstance(Math.toRadians(turned.toDouble()), 300f, 400f)
                val (before, linked) = "Write to " to "our office"
                PDPageContentStream(document, page).use { stream ->
                    stream.beginText()
                    stream.setFont(plain, 12f)
                    stream.setTextMatrix(upright)
                    stream.showText("$before$linked today")
                    stream.endText()
                }
                val from = plain.getStringWidth(before) / 1000 * 12
                val corners = listOf(from to -3f, from + plain.getStringWidth(linked) / 1000 * 12 to 11f)
                    .map { (x, y) -> upright.transformPoint(x, y) }
                page.annotations = listOf(PDAnnotationLink().apply {
                    rectangle = PDRectangle(
                        corners.minOf { it.x }, corners.minOf { it.y },
                        corners.maxOf { it.x } - corners.minOf { it.x }, corners.maxOf { it.y } - corners.minOf { it.y },
                    )
                    action = PDActionURI().apply { uri = "https://example.com/office" }
                })
                document.save(file.toFile())
            }
            val runs = PdfLines.read(file).single().runs
            assertEquals("our office", runs.filter { it.look.link == "https://example.com/office" }.joinToString("") { it.text }.trim(), "turned by $turned")
            assertEquals("Write to our office today", runs.joinToString("") { it.text }, "turned by $turned")
        }
    }

    @Test
    fun `what cannot be read is refused at once, with the reason`() {
        assertContains(refusal(pdf(name = "scan.pdf") {}), "text recognition")
        val locked = StandardProtectionPolicy("owner", "secret", AccessPermission())
        assertContains(refusal(pdf(locked, "locked.pdf") { write(70f, 100f, "Hello", plain) }), "password")
        val noCopies = StandardProtectionPolicy("owner", "", AccessPermission().apply { setCanExtractContent(false) })
        assertContains(refusal(pdf(noCopies, "no-copies.pdf") { write(70f, 100f, "Hello", plain) }), "does not allow")
        assertContains(refusal(dir.resolve("broken.pdf").also { Files.writeString(it, "%PDF-1.7\nnothing more") }), "damaged")
    }

    @Test
    fun `nothing is written about a file, on the screen or into the home folder`() {
        val cache = Path.of(System.getProperty("user.home"), ".pdfbox.cache")
        val before = Files.exists(cache)
        val written = ByteArrayOutputStream()
        val (out, err) = System.out to System.err
        System.setOut(PrintStream(written, true))
        System.setErr(PrintStream(written, true))
        try {
            // a font that is not in the file, as in many, and a file with an end that is missing
            val file = pdf { write(70f, 100f, "A secret sentence", plain) }
            TextDocument.open(file)
            val cut = dir.resolve("cut.pdf").also { Files.write(it, Files.readAllBytes(file).let { bytes -> bytes.copyOf(bytes.size - 120) }) }
            runCatching { TextDocument.open(cut) }
        } finally {
            System.setOut(out)
            System.setErr(err)
        }
        assertEquals("", written.toString())
        assertEquals(before, Files.exists(cache), "PDFBox keeps a list of the system's fonts there")
    }
}
