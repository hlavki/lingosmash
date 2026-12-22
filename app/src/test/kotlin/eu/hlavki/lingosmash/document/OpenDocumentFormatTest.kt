package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.document.DocumentFiles.Answers
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** An .odt paragraph by paragraph: what the model is asked, and the XML its answer becomes. */
class OpenDocumentFormatTest {
    @TempDir
    lateinit var dir: Path

    private lateinit var translated: Path

    private fun translate(body: String, vararg answers: Pair<String, String>, styles: String = ""): Pair<String, List<String>> {
        val document = TextDocument.open(DocumentFiles.odt(dir, body, styles))
        val model = Answers(answers.toMap())
        model.translate(document)
        translated = dir.resolve("translated.odt").also(document::write)
        return DocumentFiles.inside(DocumentFiles.read(translated, "content.xml"), "office:text") to model.asked
    }

    @Test
    fun `spans and links stay around their words`() {
        val (body, asked) = translate(
            """<text:p text:style-name="P1">Read the <text:a xlink:href="https://example.com">terms</text:a> <text:span text:style-name="T1">before</text:span> you sign.</text:p>""",
            "Read the <1>terms</1> <2>before</2> you sign." to "<2>Pred</2> podpisom si prečítajte <1>podmienky</1>.",
        )
        assertEquals(listOf("Read the <1>terms</1> <2>before</2> you sign."), asked)
        assertEquals(
            """<text:p text:style-name="P1"><text:span text:style-name="T1">Pred</text:span> podpisom si prečítajte <text:a xlink:href="https://example.com">podmienky</text:a>.</text:p>""",
            body,
        )
    }

    @Test
    fun `white space is read as it is shown, and written so that it is shown`() {
        val (body, asked) = translate(
            "<text:p>\n  One <text:span text:style-name=\"T1\"> two</text:span><text:s text:c=\"2\"/>three<text:line-break/>four\n</text:p><text:h>A<text:tab/>B</text:h>",
            "One <1>two</1>  three\nfour" to "Jeden <1>dva</1>  tri\nštyri", "A" to "Á", "B" to "Bé",
        )
        assertEquals(listOf("One <1>two</1>  three\nfour", "A", "B"), asked)
        assertEquals(
            """<text:p>Jeden <text:span text:style-name="T1">dva</text:span> <text:s text:c="1"/>tri<text:line-break/>štyri </text:p><text:h>Á<text:tab/>Bé</text:h>""", body,
        )
    }

    @Test
    fun `a footnote stays at its word and has a text of its own, a comment stays as it is`() {
        val (body, asked) = translate(
            "<text:p>Water<text:note><text:note-citation>1</text:note-citation><text:note-body><text:p>Clean water.</text:p></text:note-body></text:note> boils." +
                    "<office:annotation><text:p>Check this!</text:p></office:annotation></text:p>",
            "Water<1/> boils." to "Voda<1/> vrie.", "Clean water." to "Čistá voda.",
        )
        assertEquals(listOf("Water<1/> boils.", "Clean water."), asked)
        assertEquals(
            "<text:p>Voda<text:note><text:note-citation>1</text:note-citation><text:note-body><text:p>Čistá voda.</text:p></text:note-body></text:note> vrie." +
                    "<office:annotation><text:p>Check this!</text:p></office:annotation></text:p>",
            body,
        )
    }

    @Test
    fun `tracked changes are accepted, the deleted text is not in the translation`() {
        val (body, asked) = translate(
            """<text:tracked-changes><text:changed-region text:id="c1"><text:deletion><text:p>only</text:p></text:deletion></text:changed-region></text:tracked-changes>""" +
                    """<text:p>One <text:change text:change-id="c1"/>word.</text:p>""",
            "One word." to "Jedno slovo.",
        )
        assertEquals(listOf("One word."), asked)
        assertEquals("<text:p>Jedno slovo.</text:p>", body)
    }

    @Test
    fun `headers and footers, which are in the page styles, are translated`() {
        translate("<text:p>Text</text:p>", styles = "<office:master-styles><style:master-page><style:header><text:p>Annual report</text:p></style:header></style:master-page></office:master-styles>")
        assertContains(DocumentFiles.read(translated, "styles.xml"), "<style:header><text:p>«Annual report»</text:p></style:header>")
    }
}
