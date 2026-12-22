package eu.hlavki.lingosmash.document

import org.w3c.dom.Element
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The XML writer: a tree written and read again is the same tree. */
class XmlTest {
    private fun written(xml: String) = Xml.write(Xml.parse(xml.toByteArray())).toString(Charsets.UTF_8).substringAfter("?>\n")

    @Test
    fun `what is written is what was read`() {
        // the attributes by name: the order the tree has them in
        for (xml in listOf(
            """<a b:x="1" xmlns="urn:a" xmlns:b="urn:b"><b:c/>text<!-- note --><?do this?><d xml:space="preserve" xmlns="urn:d"> </d></a>""",
            """<a t="&quot;&lt;&amp;&#9;&#10;&#13;'">&lt;b&gt; &amp; "c" ľščť 😀 &#13;
</a>""",
        )) {
            assertEquals(xml, written(xml))
            assertTrue(Xml.parse(written(xml).toByteArray()).isEqualNode(Xml.parse(xml.toByteArray())))
        }
        assertEquals("<a>1 &lt; 2</a>", written("<a><![CDATA[1 < 2]]></a>"))
    }

    @Test
    fun `an element moved out of the one that declared its prefix declares it itself`() {
        val document = Xml.parse("""<a><gone xmlns:p="urn:p"><p:b p:c="1"><p:d/></p:b></gone></a>""".toByteArray())
        val root = document.documentElement
        val gone = root.firstChild as Element
        root.replaceChild(gone.firstChild, gone)
        assertEquals("""<a><p:b p:c="1" xmlns:p="urn:p"><p:d/></p:b></a>""", Xml.write(document).toString(Charsets.UTF_8).substringAfter("?>\n"))
    }
}
