package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.ParagraphTooLong
import eu.hlavki.lingosmash.document.DocumentFiles.Answers
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The original with its translation, in both formats: what a paragraph had is still there as it was, and what comes after it. */
class BilingualDocumentTest {
    @TempDir
    lateinit var dir: Path

    private val preserve = """xml:space="preserve""""

    private fun run(text: String, properties: String = "") =
        "<w:r>" + (if (properties.isEmpty()) "" else "<w:rPr>$properties</w:rPr>") + "<w:t $preserve>$text</w:t></w:r>"

    /** A run that begins with the line break before the translation. */
    private fun next(text: String, properties: String = "") = run(text, properties).replace("<w:t ", "<w:br/><w:t ")

    private fun field(code: String, shown: String, begin: String = """<w:fldChar w:fldCharType="begin"/>""") =
        """<w:r>$begin</w:r><w:r><w:instrText>$code</w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate"/></w:r>${run(shown)}<w:r><w:fldChar w:fldCharType="end"/></w:r>"""

    /** The body of a .docx with [body] and its translation, texts next to each other in a run as one; the answers are for the texts with tags. */
    private fun docx(body: String, vararg answers: Pair<String, String>, parts: Map<String, String> = emptyMap()): String {
        val document = TextDocument.open(DocumentFiles.docx(dir, body, parts), bilingual = true)
        Answers(answers.toMap()).translate(document)
        translated = dir.resolve("translated.docx").also(Files::deleteIfExists).also(document::write)
        return DocumentFiles.inside(DocumentFiles.read(translated, "word/document.xml"), "w:body").replace("</w:t><w:t $preserve>", "")
    }

    private fun odt(body: String, vararg answers: Pair<String, String>, others: Map<String, ByteArray> = emptyMap()): String {
        val document = TextDocument.open(DocumentFiles.odt(dir, body, others = others), bilingual = true)
        Answers(answers.toMap()).translate(document)
        translated = dir.resolve("translated.odt").also(Files::deleteIfExists).also(document::write)
        return DocumentFiles.inside(DocumentFiles.read(translated, "content.xml"), "office:text")
    }

    private lateinit var translated: Path

    @Test
    fun `the translation has a name of its own, beside the one without the original`() {
        val file = DocumentFiles.docx(dir, "<w:p>${run("Hello")}</w:p>")
        val document = TextDocument.open(file, bilingual = true)
        assertEquals("report.sk.bilingual.docx", document.nameFor("sk").fileName.toString())
        assertEquals("report.sk.bilingual-2.docx", document.nameFor("sk", 2).fileName.toString())
        assertEquals("report.sk.docx", TextDocument.open(file).nameFor("sk").fileName.toString())
    }

    @Test
    fun `the original stays as Word wrote it, and the translation follows in its paragraph on a new line`() {
        // cut in runs, with marks the program knows nothing of
        val original = """<w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r w:rsidR="00A1"><w:t>Pay the</w:t></w:r><w:proofErr w:type="spellStart"/>""" +
                """<w:r><w:t $preserve> </w:t></w:r>${run("full ", "<w:b/>")}${run("amount", "<w:b/>")}<w:r><w:lastRenderedPageBreak/><w:t $preserve> within 14 days.</w:t></w:r>"""
        val body = docx("<w:p>$original</w:p>", "Pay the <1>full amount</1> within 14 days." to "Do 14 dní zaplaťte <1>celú sumu</1>.")
        assertEquals("<w:p>$original${next("Do 14 dní zaplaťte ").replace("<w:r>", """<w:r w:rsidR="00A1">""")}${run("celú sumu", "<w:b/>")}${run(".").replace("<w:r>", """<w:r w:rsidR="00A1">""")}</w:p>", body)
    }

    @Test
    fun `a paragraph that is not translated stays single`() {
        val single = listOf("42", "https://example.com", "LingoSmash").map { "<w:p>${run(it)}</w:p>" } + "<w:p/>"
        val body = docx(single.joinToString("") + "<w:p>${run("One")}</w:p>", "LingoSmash" to "LingoSmash", "One" to "Jeden")
        assertEquals(single.joinToString("") + "<w:p>${run("One")}${next("Jeden")}</w:p>", body)

        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("Too long")}</w:p>"), bilingual = true)
        assertEquals(1, document.translate({ _, _, _ -> throw ParagraphTooLong("too long", 5000, 4096) }).tooLong)
        val out = dir.resolve("long.docx").also(document::write)
        assertEquals("<w:p>${run("Too long")}</w:p>", DocumentFiles.inside(DocumentFiles.read(out, "word/document.xml"), "w:body"))
    }

    @Test
    fun `a link at the end is around its words in both lines, and the line break is in neither`() {
        val link = { text: String -> """<w:hyperlink w:anchor="a">${run(text, "<w:u/>")}</w:hyperlink>""" }
        assertEquals(
            "<w:p>${run("See the ")}${link("terms")}${next("Pozrite ")}${link("podmienky")}</w:p>",
            docx("<w:p>${run("See the ")}${link("terms")}</w:p>", "See the <1>terms</1>" to "Pozrite <1>podmienky</1>"),
        )
        assertEquals(
            "<w:p>${link("Terms")}<w:r><w:rPr><w:u/></w:rPr><w:br/></w:r>${link("Podmienky")}</w:p>",
            docx("<w:p>${link("Terms")}</w:p>", "Terms" to "Podmienky"),
        )
        assertEquals(
            """<text:p>See the <text:a xlink:href="#a">terms</text:a><text:line-break/><text:a xlink:href="#a">Podmienky</text:a> si pozrite</text:p>""",
            odt("""<text:p>See the <text:a xlink:href="#a">terms</text:a></text:p>""", "See the <1>terms</1>" to "<1>Podmienky</1> si pozrite"),
        )
    }

    @Test
    fun `a field that shows something is a field in both lines, one that counts is counted once`() {
        val page = field(" PAGE ", "7")
        assertEquals("<w:p>${run("Page ")}$page${next("Strana ")}$page</w:p>", docx("<w:p>${run("Page ")}$page</w:p>", "Page" to "Strana"))
        val simple = """<w:fldSimple w:instr=" SEQ Figure ">${run("3")}</w:fldSimple>"""
        for (counting in listOf(field(" SEQ Figure ", "3"), simple)) {
            val body = docx("<w:p>${run("Figure ")}$counting${run(": a cat")}</w:p>", "Figure 3: a cat" to "Obrázok 3: mačka", "Figure <1/>: a cat" to "Obrázok <1/>: mačka", "Figure <1>3</1>: a cat" to "Obrázok <1>3</1>: mačka")
            assertEquals("<w:p>${run("Figure ")}$counting${run(": a cat")}${next("Obrázok ")}${run("3")}${run(": mačka")}</w:p>", body)
        }

        val number = "<text:page-number>7</text:page-number>"
        val figure = """<text:sequence text:formula="ooow:Figure+1" text:name="Figure">3</text:sequence>"""
        assertEquals(
            "<text:p>Page $number<text:line-break/>Strana $number</text:p><text:p>Figure $figure<text:line-break/>Obrázok 3</text:p>",
            odt("<text:p>Page $number</text:p><text:p>Figure $figure</text:p>", "Page" to "Strana", "Figure" to "Obrázok"),
        )
    }

    @Test
    fun `a form's field is one in the original alone, however it is written, and its words are in both lines`() {
        val named = """<w:fldChar w:fldCharType="begin"><w:ffData><w:name w:val="Text1"/></w:ffData></w:fldChar>"""
        val forms = listOf(" FORMTEXT ", " FORMDROPDOWN ", " formcheckbox ").flatMap { code ->
            listOf(field(code, "Anna", named), field(code, "Anna"), """<w:fldSimple w:instr="$code">${run("Anna")}</w:fldSimple>""")
        }
        // and one that only shows something, but has a name in it that can be there once
        val bookmark = field(" REF a ", "Anna").replace(run("Anna"), """<w:bookmarkStart w:id="1" w:name="b"/>${run("Anna")}<w:bookmarkEnd w:id="1"/>""")
        for (field in forms + bookmark) {
            assertEquals("<w:p>${run("Dear ")}$field${next("Milá ")}${run("Anna")}</w:p>", docx("<w:p>${run("Dear ")}$field</w:p>", "Dear <1>Anna</1>" to "Milá <1>Anna</1>"))
        }
    }

    @Test
    fun `a picture, a footnote and a bookmark are in the original alone`() {
        val entry = """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText> XE "Water" </w:instrText></w:r><w:r><w:fldChar w:fldCharType="end"/></w:r>"""
        val things = """<w:bookmarkStart w:id="1" w:name="a"/>$entry<w:r><w:drawing/></w:r>"""
        val note = """<w:r><w:footnoteReference w:id="2"/></w:r><w:bookmarkEnd w:id="1"/>"""
        val body = docx(
            "<w:p>$things${run("Water boils.")}$note</w:p>", "Water boils." to "Voda vrie.",
            parts = mapOf("footnotes" to "<w:footnote><w:p><w:r><w:footnoteRef/></w:r>${run(" At sea level.")}</w:p></w:footnote>"),
        )
        assertEquals("<w:p>$things${run("Water boils.")}$note${next("Voda vrie.")}</w:p>", body)
        assertContains(DocumentFiles.read(translated, "word/footnotes.xml"), "<w:p><w:r><w:footnoteRef/></w:r>${run(" At sea level.")}${next("«At sea level.»")}</w:p>")

        val odtNote = { text: String -> "<text:note><text:note-citation>1</text:note-citation><text:note-body><text:p>$text</text:p></text:note-body></text:note>" }
        assertEquals(
            """<text:p><text:bookmark text:name="a"/><draw:frame draw:name="P"/>Water${odtNote("Clean.<text:line-break/>Čistá.")} boils.<text:line-break/>Voda vrie.</text:p>""",
            odt("""<text:p><text:bookmark text:name="a"/><draw:frame draw:name="P"/>Water${odtNote("Clean.")} boils.</text:p>""", "Water<1/> boils." to "Voda<1/> vrie.", "Clean." to "Čistá."),
        )
    }

    @Test
    fun `a formula and a character of a symbol font are in both lines`() {
        val formula = """<m:oMath xmlns:m="http://schemas.openxmlformats.org/officeDocument/2006/math"><m:r><m:t>x</m:t></m:r></m:oMath>"""
        assertEquals(
            "<w:p>${run("Let ")}$formula${run(" be odd")}${next("Nech ")}$formula${run(" je nepárne")}</w:p>",
            docx("<w:p>${run("Let ")}$formula${run(" be odd")}</w:p>", "Let <1/> be odd" to "Nech <1/> je nepárne"),
        )
        val symbol = """<w:r><w:sym w:char="F061" w:font="Symbol"/></w:r>"""
        assertEquals(
            "<w:p>${run("Angle ")}$symbol${run(" here")}${next("Uhol ")}$symbol${run(" tu")}</w:p>",
            docx("<w:p>${run("Angle ")}$symbol${run(" here")}</w:p>", "Angle <1/> here" to "Uhol <1/> tu"),
        )
    }

    @Test
    fun `an entry of a table of contents is whole in both lines, and the contents begin once`() {
        val begin = """<w:r><w:fldChar w:fldCharType="begin"/></w:r><w:r><w:instrText> TOC </w:instrText></w:r><w:r><w:fldChar w:fldCharType="separate"/></w:r>"""
        val page = field(" PAGEREF _Toc1 ", "7")
        val end = """<w:p><w:r><w:fldChar w:fldCharType="end"/></w:r></w:p>"""
        assertEquals(
            "<w:p>$begin${run("Costs")}<w:r><w:tab/></w:r>$page${next("Náklady")}<w:r><w:tab/></w:r>$page</w:p>$end",
            docx("<w:p>$begin${run("Costs")}<w:r><w:tab/></w:r>$page</w:p>$end", "Costs" to "Náklady"),
        )
        // any field over more than one paragraph: a second beginning would have no end
        val reference = begin.replace(" TOC ", " REF a ")
        assertEquals("<w:p>$reference${run("Costs")}${next("Náklady")}</w:p>$end", docx("<w:p>$reference${run("Costs")}</w:p>$end", "Costs" to "Náklady"))
        assertEquals(
            "<text:p>Costs<text:tab/>7<text:line-break/>Náklady<text:tab/>7</text:p>", odt("<text:p>Costs<text:tab/>7</text:p>", "Costs" to "Náklady"),
        )
    }

    @Test
    fun `a page break is there once, and one that ends the paragraph ends it after the translation`() {
        val pageBreak = """<w:br w:type="page"/>"""
        assertEquals(
            "<w:p><w:r><w:t>End</w:t></w:r><w:r><w:br/><w:t $preserve>Koniec</w:t>$pageBreak</w:r></w:p>",
            docx("<w:p><w:r><w:t>End</w:t>$pageBreak</w:r></w:p>", "End" to "Koniec"),
        )
        assertEquals(
            "<w:p><w:r>$pageBreak<w:t>Start</w:t></w:r><w:r><w:br/><w:t $preserve>Začiatok</w:t></w:r></w:p>",
            docx("<w:p><w:r>$pageBreak<w:t>Start</w:t></w:r></w:p>", "Start" to "Začiatok"),
        )
        assertEquals(
            "<w:p><w:r>$pageBreak<w:t $preserve>  </w:t><w:t $preserve> Start</w:t></w:r><w:r><w:br/><w:t $preserve>Začiatok</w:t></w:r></w:p>".replace("</w:t><w:t $preserve>", ""),
            docx("<w:p><w:r>$pageBreak<w:t $preserve>  </w:t><w:t $preserve> Start</w:t></w:r></w:p>", "Start" to "Začiatok"),
        )
        assertEquals(
            "<w:p><w:r><w:t>One</w:t>$pageBreak<w:t>Two</w:t></w:r><w:r><w:br/><w:t $preserve>Jeden</w:t><w:br/><w:t $preserve>Dva</w:t></w:r></w:p>",
            docx("<w:p><w:r><w:t>One</w:t>$pageBreak<w:t>Two</w:t></w:r></w:p>", "One" to "Jeden", "Two" to "Dva"),
        )
    }

    @Test
    fun `a line break that ends the original stays its end, also before a page break`() {
        val pageBreak = """<w:br w:type="page"/>"""
        for (kind in listOf("<w:br/>", """<w:br w:type="textWrapping"/>""", "<w:cr/>")) for (after in listOf("", pageBreak)) {
            assertEquals(
                "<w:p><w:r><w:t>End</w:t>$kind</w:r><w:r><w:br/><w:t $preserve>Koniec</w:t>$after</w:r></w:p>",
                docx("<w:p><w:r><w:t>End</w:t>$kind$after</w:r></w:p>", "End" to "Koniec"),
            )
        }
    }

    @Test
    fun `the original has the text with its tracked changes accepted, which is the one translated`() {
        val body = docx(
            """<w:p>${run("The price is ")}<w:del w:id="1"><w:r><w:delText>20</w:delText></w:r></w:del><w:ins w:id="2">${run("25")}</w:ins>""" +
                    """<w:hyperlink w:anchor="a"><w:ins w:id="3">${run(" euros")}</w:ins></w:hyperlink></w:p>""",
            "The price is 25<1> euros</1>" to "x", "The price is 25 <1>euros</1>" to "Cena je 25 <1>eur</1>",
        )
        val link = { text: String -> """<w:hyperlink w:anchor="a">${run(text)}</w:hyperlink>""" }
        assertEquals("<w:p>${run("The price is ")}${run("25")}${link(" euros")}${next("Cena je 25 ")}${link("eur")}</w:p>", body)
    }

    @Test
    fun `a text from the right stays as it was, and the paragraph keeps its direction`() {
        val original = """<w:pPr><w:bidi/></w:pPr>${run("مرحبا بالعالم.", "<w:rtl/>")}"""
        assertContains(docx("<w:p>$original</w:p>", "مرحبا بالعالم." to "Ahoj, svet."), "<w:p>$original<w:r>")
    }

    @Test
    fun `the last line of a justified original is not spread over the page, by the setting each format has for it`() {
        fun wordSettings(content: String): String {
            docx("<w:p>${run("One")}</w:p>", parts = mapOf("settings" to content))
            assertEquals(1, names(translated).count { "settings" in it }, "a file has its settings once")
            return DocumentFiles.read(translated, "word/settings.xml").replace(Regex("""<w:settings [^>]*>"""), "<w:settings>")
        }
        // where the standard has it: Word refuses a file with its settings in another order
        val untouched = "<w:zoom/><w:compat><w:compatSetting/></w:compat>"
        val both = wordSettings(untouched)
        assertContains(both, "doNotExpandShiftReturn")
        val word = dir.resolve("alone.docx")
        TextDocument.open(dir.resolve("report.docx")).also { Answers().translate(it) }.write(word)
        assertEquals(DocumentFiles.read(dir.resolve("report.docx"), "word/settings.xml"), DocumentFiles.read(word, "word/settings.xml"), "a translation alone leaves the settings as they are")
        assertContains(wordSettings("<w:zoom/><w:rsids/>"), "<w:settings><w:zoom/><w:compat><w:doNotExpandShiftReturn/></w:compat><w:rsids/></w:settings>")
        assertContains(wordSettings("<w:compat><w:ulTrailSpace/><w:compatSetting/></w:compat>"), "<w:compat><w:ulTrailSpace/><w:doNotExpandShiftReturn/><w:compatSetting/></w:compat>")

        val names = """xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:config="urn:oasis:names:tc:opendocument:xmlns:config:1.0" xmlns:ooo="http://openoffice.org/2004/office""""
        val item = { value: String -> """<config:config-item config:name="DoNotJustifyLinesWithManualBreak" config:type="boolean">$value</config:config-item>""" }
        for (before in listOf(item("false"), "")) {
            val settings = """<office:document-settings $names><office:settings><config:config-item-set config:name="ooo:configuration-settings">$before</config:config-item-set></office:settings></office:document-settings>"""
            odt("<text:p>One</text:p>", others = mapOf("settings.xml" to settings.toByteArray()))
            assertContains(DocumentFiles.read(translated, "settings.xml"), """configuration-settings">${item("true")}</""")
            val alone = dir.resolve("alone.odt").also(Files::deleteIfExists)
            TextDocument.open(dir.resolve("report.odt")).also { Answers().translate(it) }.write(alone)
            assertEquals(settings, DocumentFiles.read(alone, "settings.xml"))
        }
    }

    @Test
    fun `a docx without settings gets them, listed where Word looks, and only with its original kept`() {
        val type = """<Override ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml" PartName="/word/settings%s.xml"/>"""
        val relation = """<Relationship Id="settings%s" Target="settings%s.xml" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings"/>"""
        val narrow = "<w:compat><w:doNotExpandShiftReturn/></w:compat></w:settings>"

        // no relationships at all
        docx("<w:p>${run("One")}</w:p>")
        assertContains(DocumentFiles.read(translated, "word/settings.xml"), narrow)
        assertContains(DocumentFiles.read(translated, "[Content_Types].xml"), type.format(""))
        assertContains(DocumentFiles.read(translated, "word/_rels/document.xml.rels"), relation.format("", ""))

        // a file and a relationship that have the names already
        fun relationships(content: String) = """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$content</Relationships>""".toByteArray()
        fun translate(vararg others: Pair<String, ByteArray>, bilingual: Boolean = true): Path {
            val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("One")}</w:p>", others = others.toMap()), bilingual)
            Answers().translate(document)
            return dir.resolve("translated.docx").also(Files::deleteIfExists).also(document::write)
        }
        val link = """<Relationship Id="settings" Target="https://example.com" TargetMode="External" Type="x/hyperlink"/>"""
        val taken = translate("word/_rels/document.xml.rels" to relationships(link), "word/settings.xml" to "not XML".toByteArray())
        assertContains(DocumentFiles.read(taken, "word/settings1.xml"), narrow)
        assertContains(DocumentFiles.read(taken, "[Content_Types].xml"), type.format("1"))
        assertContains(DocumentFiles.read(taken, "word/_rels/document.xml.rels"), link + relation.format("1", "1"))
        assertEquals("not XML", DocumentFiles.read(taken, "word/settings.xml"))

        // the text names some that are not there, or that the types do not list: these get it, and two would be one too many
        val settings = """<w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:zoom/></w:settings>""".toByteArray()
        for (target in listOf("own/settings.xml", "/word/own/settings.xml", "../word/./own/settings.xml")) {
            val named = """<Relationship Id="a" Target="$target" Type="x/settings"/>"""
            for (there in listOf(arrayOf("word/own/settings.xml" to settings), emptyArray())) {
                val out = translate("word/_rels/document.xml.rels" to relationships(named), *there)
                assertEquals(listOf("word/own/settings.xml"), names(out).filter { "settings" in it })
                assertContains(DocumentFiles.read(out, "word/own/settings.xml"), narrow)
                assertContains(DocumentFiles.read(out, "[Content_Types].xml"), type.format("").replace("/word/", "/word/own/"))
                assertEquals(named, DocumentFiles.inside(DocumentFiles.read(out, "word/_rels/document.xml.rels"), "Relationships"))
            }
        }
        assertEquals(names(dir.resolve("report.docx")), names(translate("word/_rels/document.xml.rels" to relationships(link), bilingual = false)))
    }

    @Test
    fun `settings that the text has no relationship to get one, as Word would pass over them`() {
        val relation = """Target="settings.xml" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings""""
        // without a list of relationships, and with one that lacks them or has some of another place
        val other = """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="settings" Target="styles.xml" Type="x/styles"/></Relationships>"""
        val outside = other.replace("styles.xml", "https://example.com/settings.xml").replace("\"x/styles\"", "\"x/settings\" TargetMode=\"External\"")
        for (others in listOf(emptyMap<String, ByteArray>()) + listOf(other, outside).map { mapOf("word/_rels/document.xml.rels" to it.toByteArray()) }) {
            val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("One")}</w:p>", mapOf("settings" to "<w:zoom/>"), others), bilingual = true)
            val out = dir.resolve("out.docx").also(Files::deleteIfExists).also { translate(document, it) }
            assertContains(DocumentFiles.read(out, "word/settings.xml"), "<w:zoom/><w:compat><w:doNotExpandShiftReturn/></w:compat>")
            assertContains(DocumentFiles.read(out, "word/_rels/document.xml.rels"), relation)
            assertEquals(1, names(out).count { "settings" in it })
            assertFalse("example.com" in DocumentFiles.read(out, "word/_rels/document.xml.rels"), "one would be too many")
            assertEquals(2, DocumentFiles.read(out, "[Content_Types].xml").split("/word/settings.xml").size, "listed once")
        }
        // those of its building blocks are not the document's
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("One")}</w:p>", mapOf("glossary/settings" to "<w:zoom/>")), bilingual = true)
        val out = dir.resolve("out.docx").also(Files::deleteIfExists).also { translate(document, it) }
        assertContains(DocumentFiles.read(out, "word/settings.xml"), "<w:doNotExpandShiftReturn/>")
        assertFalse("<w:doNotExpandShiftReturn/>" in DocumentFiles.read(out, "word/glossary/settings.xml"))
    }

    @Test
    fun `a docx whose types name only a footer has the setting where its main text says`() {
        val types = """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""" +
                """<Override PartName="/word/footer.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/></Types>"""
        val main = """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="a" Target="word/document.xml" Type="x/officeDocument"/></Relationships>"""
        val others = mapOf("[Content_Types].xml" to types.toByteArray(), "_rels/.rels" to main.toByteArray())
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("One")}</w:p>", mapOf("footer" to "<w:p>${run("Two")}</w:p>"), others), bilingual = true)
        val out = dir.resolve("out.docx").also { translate(document, it) }
        assertContains(DocumentFiles.read(out, "word/footer.xml"), "«Two»")
        assertContains(DocumentFiles.read(out, "word/settings.xml"), "<w:doNotExpandShiftReturn/>")
        assertContains(DocumentFiles.read(out, "word/_rels/document.xml.rels"), """Target="settings.xml"""")
    }

    private fun translate(document: TextDocument, target: Path) {
        Answers().translate(document)
        document.write(target)
    }

    @Test
    fun `tracked changes are accepted too in a paragraph that has nothing to translate`() {
        val number = """<w:p><w:del w:id="1"><w:r><w:delText>20</w:delText></w:r></w:del><w:ins w:id="2">${run("25")}</w:ins></w:p>"""
        val body = docx("<w:p>${run("One")}</w:p>$number", "One" to "Jeden")
        assertContains(body, "<w:p>${run("25")}</w:p>")
        assertFalse("w:del" in body || "w:ins" in body)
    }

    @Test
    fun `tracked changes are accepted too where the original stays single`() {
        val name = """<w:p><w:del w:id="1"><w:r><w:delText>Lingo</w:delText></w:r></w:del><w:ins w:id="2">${run("LingoSmash")}</w:ins></w:p>"""
        assertEquals("<w:p>${run("LingoSmash")}</w:p>", docx(name, "LingoSmash" to "LingoSmash"))

        val document = TextDocument.open(DocumentFiles.docx(dir, name), bilingual = true)
        document.translate({ _, _, _ -> throw ParagraphTooLong("too long", 5000, 4096) })
        val out = dir.resolve("long.docx").also(document::write)
        assertEquals("<w:p>${run("LingoSmash")}</w:p>", DocumentFiles.inside(DocumentFiles.read(out, "word/document.xml"), "w:body"))
    }

    @Test
    fun `an odt has no marks of tracked changes left, and the original is the text with them accepted`() {
        val body = odt(
            """<text:tracked-changes><text:changed-region text:id="c1"><text:deletion><text:p>not </text:p></text:deletion></text:changed-region>""" +
                    """<text:changed-region text:id="c2"><text:insertion/></text:changed-region></text:tracked-changes>""" +
                    """<text:p>Smoking is <text:change text:change-id="c1"/>allowed<text:change-start text:change-id="c2"/> outside<text:change-end text:change-id="c2"/>.</text:p>""",
            "Smoking is allowed outside." to "Fajčiť sa smie vonku.",
        )
        assertEquals("<text:p>Smoking is allowed outside.<text:line-break/>Fajčiť sa smie vonku.</text:p>", body)
        assertFalse("change" in DocumentFiles.read(translated, "content.xml"))
    }

    @Test
    fun `a docx of the strict standard gets strict settings`() {
        val strict = "http://purl.oclc.org/ooxml/wordprocessingml/main"
        val plain = DocumentFiles.docx(dir, "<w:p>${run("One")}</w:p>")
        val entries = names(plain).associateWith { DocumentFiles.read(plain, it).replace("http://schemas.openxmlformats.org/wordprocessingml/2006/main", strict).toByteArray() }
        val document = TextDocument.open(DocumentFiles.zip(dir.resolve("strict.docx"), entries), bilingual = true)
        val out = dir.resolve("out.docx").also(document::write)
        assertContains(DocumentFiles.read(out, "word/settings.xml"), strict)
        assertContains(DocumentFiles.read(out, "word/_rels/document.xml.rels"), "http://purl.oclc.org/ooxml/officeDocument/relationships/settings")
    }

    @Test
    fun `an odt gets the settings it lacks, some or all, and only with its original kept`() {
        val office = """xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0""""
        val narrow = Regex("""<office:settings><config:config-item-set config:name="ooo:configuration-settings" [^>]*xmlns:ooo="http://openoffice.org/2004/office"[^>]*>(<config:config-item [^>]*>[^<]*</config:config-item>)+<config:config-item config:name="DoNotJustifyLinesWithManualBreak" config:type="boolean">true</config:config-item></config:config-item-set></office:settings>""")
        // the first as Word saves it
        for (settings in listOf("<office:document-settings $office/>", "<office:document-settings $office><office:settings/></office:document-settings>")) {
            odt("<text:p>One</text:p>", others = mapOf("settings.xml" to settings.toByteArray()))
            assertContains(DocumentFiles.read(translated, "settings.xml"), narrow)
            // with one setting alone, LibreOffice takes the others for an old version's and draws the document another way
            assertContains(DocumentFiles.read(translated, "settings.xml"), """config:name="UseFormerLineSpacing" config:type="boolean">false<""")
            assertContains(DocumentFiles.read(translated, "settings.xml"), """config:name="PrinterIndependentLayout" config:type="string">high-resolution<""")
        }
        val manifest = { entry: String -> """<manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0">$entry</manifest:manifest>""" }
        val entry = """<manifest:file-entry manifest:full-path="settings.xml" manifest:media-type="text/xml"/>"""
        // settings that the manifest does not list are passed over, as those that are not there
        val own = """<office:document-settings $office office:version="1.1"/>"""
        for (before in listOf("", entry)) for (settings in listOf(emptyMap(), mapOf("settings.xml" to own.toByteArray()))) {
            odt("<text:p>One</text:p>", others = settings + ("META-INF/manifest.xml" to manifest(before).toByteArray()))
            assertContains(DocumentFiles.read(translated, "settings.xml"), narrow)
            assertEquals(settings.isNotEmpty(), "office:version=\"1.1\"" in DocumentFiles.read(translated, "settings.xml"), "its own stay")
            assertContains(DocumentFiles.read(translated, "META-INF/manifest.xml"), manifest(entry))
        }
        val alone = dir.resolve("alone.odt")
        TextDocument.open(dir.resolve("report.odt")).also { Answers().translate(it) }.write(alone)
        assertEquals(names(dir.resolve("report.odt")), names(alone))

        // as the first OpenOffice.org wrote it
        odt("<text:p>One</text:p>", others = mapOf("META-INF/manifest.xml" to ("<!DOCTYPE manifest:manifest>" + manifest("")).toByteArray()))
        assertFalse("settings.xml" in names(translated))

        // a file that lists none of its parts gets none that nobody would list
        odt("<text:p>One</text:p>")
        assertFalse("settings.xml" in names(translated))
    }

    private fun names(file: Path): List<String> = ZipFile(file.toFile()).use { zip -> zip.entries().asSequence().map { it.name }.toList() }

    @Test
    fun `the number of a heading is the paragraph's, not the translation's`() {
        assertEquals(
            "<text:h><text:number>1.</text:number>Costs<text:line-break/>Náklady</text:h>",
            odt("<text:h><text:number>1.</text:number>Costs</text:h>", "Costs" to "Náklady"),
        )
    }

    @Test
    fun `metadata with a name of its own is in the original alone, its words in both`() {
        assertEquals(
            """<text:p>By <text:meta xml:id="m1">the author</text:meta><text:line-break/>Od autora</text:p>""",
            odt("""<text:p>By <text:meta xml:id="m1">the author</text:meta></text:p>""", "<1>By</1> the author" to "<1>Od</1> autora"),
        )
    }

    @Test
    fun `a field stays one in the translation when the model loses the tags`() {
        val name = field(" MERGEFIELD Name ", "Anna")
        val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p>${run("Dear ")}$name</w:p>"), bilingual = true)
        document.translate({ text, _, _ -> FormattedTranslation(text.unformatted("Milá Anna"), formatKept = false, complete = true) })
        val body = DocumentFiles.inside(DocumentFiles.read(dir.resolve("out.docx").also(document::write), "word/document.xml"), "w:body")
        assertEquals("<w:p>${run("Dear ")}$name${next("Milá ")}$name</w:p>", body)
    }
}
