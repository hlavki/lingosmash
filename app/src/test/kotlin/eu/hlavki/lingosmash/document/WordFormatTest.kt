package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.document.DocumentFiles.Answers
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** A .docx paragraph by paragraph: what the model is asked, and the XML its answer becomes. */
class WordFormatTest {
    @TempDir
    lateinit var dir: Path

    private val preserve = """xml:space="preserve""""

    private fun run(text: String, properties: String = "") =
        "<w:r>" + (if (properties.isEmpty()) "" else "<w:rPr>$properties</w:rPr>") + "<w:t $preserve>$text</w:t></w:r>"

    private fun field(kind: String) = """<w:r><w:fldChar w:fldCharType="$kind"/></w:r>"""

    private fun code(text: String) = "<w:r><w:instrText>$text</w:instrText></w:r>"

    /** The body of a document with [body] after its translation, and what the model was asked. */
    private fun translate(body: String, vararg answers: Pair<String, String>, parts: Map<String, String> = emptyMap()): Pair<String, List<String>> {
        val document = TextDocument.open(DocumentFiles.docx(dir, body, parts))
        val model = Answers(answers.toMap())
        model.translate(document)
        translated = dir.resolve("translated.docx").also(Files::deleteIfExists).also(document::write)
        return DocumentFiles.inside(DocumentFiles.read(translated, "word/document.xml"), "w:body") to model.asked
    }

    private lateinit var translated: Path

    @Test
    fun `runs that look the same are one text without tags`() {
        // as Word saves a sentence that was typed in two sittings and checked for spelling
        val (body, asked) = translate(
            """<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r w:rsidR="00A1"><w:rPr><w:lang w:val="en-US"/></w:rPr><w:t $preserve>Annual </w:t></w:r>""" +
                    """<w:proofErr w:type="spellStart"/><w:r w:rsidR="00B2"><w:t>rep</w:t></w:r><w:r><w:lastRenderedPageBreak/><w:t>ort</w:t></w:r><w:proofErr w:type="spellEnd"/></w:p>""",
            "Annual report" to "Ročná správa",
        )
        assertEquals(listOf("Annual report"), asked)
        assertEquals(
            """<w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r w:rsidR="00A1"><w:rPr><w:lang w:val="en-US"/></w:rPr><w:t $preserve>Ročná správa</w:t></w:r></w:p>""", body,
        )
    }

    @Test
    fun `bold words are bold where the translation has them`() {
        val (body, asked) = translate(
            "<w:p>${run("Pay the ")}${run("full ", "<w:b/>")}${run("amount", "<w:b/>")}${run(" within 14 days.")}</w:p>",
            "Pay the <1>full amount</1> within 14 days." to "Do 14 dní zaplaťte <1>celú sumu</1>.",
        )
        assertEquals(listOf("Pay the <1>full amount</1> within 14 days."), asked)
        assertEquals("<w:p>${run("Do 14 dní zaplaťte ")}${run("celú sumu", "<w:b/>")}${run(".")}</w:p>", body)
    }

    @Test
    fun `the format most of the text has needs no tag`() {
        val (_, asked) = translate("<w:p>${run("Note:", "<w:i/>")}${run(" everything here is bold", "<w:b/>")}</w:p>")
        assertEquals(listOf("<1>Note:</1> everything here is bold"), asked)
    }

    @Test
    fun `a link stays around its words, whichever way it is written`() {
        val link = """<w:hyperlink r:id="rId4" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">${run("price ")}${run("list")}</w:hyperlink>"""
        val (body, asked) = translate("<w:p>${run("See our ")}$link${run(".")}</w:p>", "See our <1>price list</1>." to "Pozrite <1>cenník</1>.")
        assertEquals(listOf("See our <1>price list</1>."), asked)
        assertContains(body, """>${run("cenník")}</w:hyperlink>${run(".")}</w:p>""")

        // the same as a field, as documents of older versions of Word have it
        val address = """ HYPERLINK "https://example.com" """
        val (field, _) = translate(
            "<w:p>${run("See our ")}${field("begin")}${code(address)}${field("separate")}${run("price list")}${field("end")}${run(".")}</w:p>",
            "See our <1>price list</1>." to "Pozrite <1>cenník</1>.",
        )
        assertEquals("""<w:p>${run("Pozrite ")}<w:fldSimple w:instr="${address.replace("\"", "&quot;")}">${run("cenník")}</w:fldSimple>${run(".")}</w:p>""", field)
    }

    @Test
    fun `a field is read in its sentence and stays the field it was`() {
        val name = field("begin") + code(" MERGEFIELD Name ") + field("separate") + run("«Name»") + field("end")
        val (body, asked) = translate("<w:p>${run("Dear ")}$name${run(", welcome.")}</w:p>", "Dear <1>«Name»</1>, welcome." to "Vitajte, <1>«Meno»</1>.")
        assertEquals(listOf("Dear <1>«Name»</1>, welcome."), asked)
        assertEquals("<w:p>${run("Vitajte, ")}$name${run(".")}</w:p>", body)
    }

    @Test
    fun `a field stays one when the model loses the tags, unless its words were translated`() {
        fun field(code: String, shown: String) = field("begin") + code(" $code ") + field("separate") + run(shown) + field("end")
        val (page, pages, chapter) = listOf(field("PAGE", "1"), field("NUMPAGES", "10"), field("REF a", "Chapter two"))
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("Page ")}$page${run(" of ")}$pages${run(" in ")}$chapter${run(" here")}</w:p>"))
        val outcome = document.translate({ text, _, _ -> FormattedTranslation(text.unformatted("Strana 1 z 10 v kapitole dva"), formatKept = false, complete = true) })
        assertEquals(1, outcome.unformatted)
        val body = DocumentFiles.inside(DocumentFiles.read(dir.resolve("out.docx").also(document::write), "word/document.xml"), "w:body")
        assertEquals("<w:p>${run("Strana ")}$page${run(" z ")}$pages${run(" v kapitole dva")}</w:p>", body)
    }

    @Test
    fun `a link is one however its field is spelled`() {
        val (_, asked) = translate("<w:p>${run("See our ")}${field("begin")}${code(""" Hyperlink "https://example.com" """)}${field("separate")}${run("price list")}${field("end")}</w:p>",
            "See our <1>price list</1>" to "Pozrite <1>cenník</1>")
        assertEquals(listOf("See our <1>price list</1>"), asked)
        assertContains(DocumentFiles.read(translated, "word/document.xml"), "cenník")
    }

    @Test
    fun `a footnote's number, a picture and a page number stay in their places`() {
        val note = """<w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:footnoteReference w:id="2"/></w:r>"""
        val picture = "<w:r><w:drawing/></w:r>"
        val (body, asked) = translate(
            "<w:p>$picture${run("Water boils at 100 °C")}$note${run(" at sea level.")}</w:p><w:p>${run("Page ")}${field("begin")}${code("PAGE")}${field("separate")}${run("7")}${field("end")}</w:p>",
            "Water boils at 100 °C<1/> at sea level." to "Pri hladine mora voda vrie pri 100 °C<1/>.",
            "Page" to "Strana",
            parts = mapOf("footnotes" to "<w:footnote><w:p><w:r><w:footnoteRef/></w:r>${run(" At normal pressure.")}</w:p></w:footnote>"),
        )
        assertEquals(listOf("Water boils at 100 °C<1/> at sea level.", "Page", "At normal pressure."), asked)
        assertEquals(
            "<w:p>$picture${run("Pri hladine mora voda vrie pri 100 °C")}$note${run(".")}</w:p>" +
                    "<w:p><w:r><w:t $preserve>Strana</w:t><w:t $preserve> </w:t></w:r>${field("begin")}${code("PAGE")}${field("separate")}${run("7")}${field("end")}</w:p>",
            body,
        )
        assertContains(DocumentFiles.read(translated, "word/footnotes.xml"), "<w:footnoteRef/></w:r>")
        assertContains(DocumentFiles.read(translated, "word/footnotes.xml"), "«At normal pressure.»")
    }

    @Test
    fun `a tab separates texts, and a line break stays in one`() {
        val (body, asked) = translate(
            "<w:p><w:r><w:t>Name</w:t><w:tab/><w:t>Price</w:t></w:r></w:p><w:p><w:r><w:t>Kind regards,</w:t><w:br/><w:t>Anna</w:t></w:r></w:p>",
            "Name" to "Názov", "Price" to "Cena", "Kind regards,\nAnna" to "S pozdravom\nAnna",
        )
        assertEquals(listOf("Name", "Price", "Kind regards,\nAnna"), asked)
        assertEquals(
            "<w:p><w:r><w:t $preserve>Názov</w:t><w:tab/><w:t $preserve>Cena</w:t></w:r></w:p>" +
                    "<w:p><w:r><w:t $preserve>S pozdravom</w:t><w:br/><w:t $preserve>Anna</w:t></w:r></w:p>",
            body,
        )
    }

    @Test
    fun `the text of a tracked change is the one with the change`() {
        val (body, asked) = translate(
            """<w:p>${run("The price is ")}<w:del w:id="1"><w:r><w:delText>20</w:delText></w:r></w:del><w:ins w:id="2">${run("25")}</w:ins>${run(" euros.")}</w:p>""",
        )
        assertEquals(listOf("The price is 25 euros."), asked)
        assertFalse("w:del" in body || "w:ins" in body, body)
    }

    @Test
    fun `a table of contents, a field over many paragraphs, begins and ends where it did`() {
        val entry = """<w:hyperlink w:anchor="_Toc1"><w:r><w:t>Payment</w:t></w:r><w:r><w:tab/></w:r>${field("begin")}${code("PAGEREF _Toc1")}${field("separate")}${run("3")}${field("end")}</w:hyperlink>"""
        val (body, asked) = translate(
            "<w:p>${field("begin")}${code("TOC \\o")}${field("separate")}$entry</w:p><w:p>${run("Delivery")}${field("end")}</w:p>",
            "Payment" to "Platba", "Delivery" to "Dodanie",
        )
        assertEquals(listOf("Payment", "Delivery"), asked)
        assertEquals(
            "<w:p>${field("begin")}${code("TOC \\o")}${field("separate")}${entry.replace("<w:t>Payment", "<w:t $preserve>Platba")}</w:p><w:p>${run("Dodanie")}${field("end")}</w:p>",
            body,
        )
    }

    @Test
    fun `bookmarks and comments are around the translated text`() {
        val start = """<w:bookmarkStart w:id="0" w:name="total"/>"""
        val end = """<w:bookmarkEnd w:id="0"/>"""
        val (body, asked) = translate("<w:p>${run("The ")}$start${run("total")}$end${run(" is due.")}</w:p>", "The total is due." to "Suma je splatná.")
        assertEquals(listOf("The total is due."), asked)
        assertEquals("<w:p>$start${run("Suma je splatná.")}$end</w:p>", body)
    }

    @Test
    fun `a text box inside a paragraph is translated as well, and numbers and addresses are not`() {
        val box = "<w:r><w:pict><w:txbxContent><w:p>${run("Inside")}</w:p></w:txbxContent></w:pict></w:r>"
        val untouched = "<w:p><w:r><w:t>1,234.50</w:t></w:r></w:p><w:p><w:r><w:t>https://example.com/a</w:t></w:r></w:p><w:p><w:r><w:t>office@example.com</w:t></w:r></w:p><w:p/>"
        val (body, asked) = translate("<w:p>$box${run("Outside")}</w:p>$untouched")
        assertEquals(listOf("Outside", "Inside"), asked)
        assertEquals("<w:p>${box.replace("Inside", "«Inside»")}${run("«Outside»")}</w:p>$untouched", body)
    }
}
