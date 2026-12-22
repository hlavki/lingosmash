package eu.hlavki.lingosmash.document

import org.w3c.dom.Attr
import org.w3c.dom.CharacterData
import org.w3c.dom.Comment
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.ProcessingInstruction
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

/** The XML inside a document: read by the JDK, written here. */
internal object Xml {
    /** [xml] as a tree. Neither format has a DOCTYPE; one could name other files, so it is refused. */
    fun parse(xml: ByteArray): Document {
        val factory = DocumentBuilderFactory.newDefaultNSInstance()
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        // tables in tables: 100, the JDK's limit, was too few for a real document
        factory.setAttribute("jdk.xml.maxElementDepth", "2000")
        val builder = factory.newDocumentBuilder()
        builder.setErrorHandler(DefaultHandler()) // throws; the parser's own prints on standard error as well
        return builder.parse(ByteArrayInputStream(xml))
    }

    /**
     * [document] as XML in UTF-8. The JDK writes XML with its XSLT engine, which in the native executable misses
     * its tables of characters and fails, at the end of a long translation.
     */
    fun write(document: Document): ByteArray = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""").append('\n')
        document.childList.forEach { write(it, mapOf("xml" to XMLConstants.XML_NS_URI)) }
    }.toByteArray()

    /** [text] for between two tags or an attribute's quotes, without what XML cannot hold: control characters. */
    fun escaped(text: String): String = buildString {
        escape(text.filter { it >= ' ' && it != '\uFFFE' && it != '\uFFFF' || it == '\n' || it == '\t' }, inAttribute = true)
    }

    /** [names]: the namespaces declared around the node, by prefix. */
    private fun StringBuilder.write(node: Node, names: Map<String, String>) {
        when (node) {
            is Element -> writeElement(node, names)
            is Comment -> append("<!--").append(node.data).append("-->")
            is CharacterData -> escape(node.data, inAttribute = false)
            is ProcessingInstruction -> append("<?").append(node.target).append(' ').append(node.data).append("?>")
        }
    }

    private fun StringBuilder.writeElement(element: Element, around: Map<String, String>) {
        val attributes = (0 until element.attributes.length).map { element.attributes.item(it) as Attr }
        val (declarations, others) = attributes.partition { it.namespaceURI == XMLConstants.XMLNS_ATTRIBUTE_NS_URI }
        val names = around + declarations.associate { (if (it.prefix == null) "" else it.localName) to it.value }
        // moved out of an element that is gone, a node can have lost the declaration of its prefix
        val missing = (listOf<Node>(element) + others.filter { it.prefix != null })
            .associate { it.prefix.orEmpty() to it.namespaceURI.orEmpty() }.filter { (prefix, name) -> names[prefix].orEmpty() != name }

        append('<').append(element.nodeName)
        for (attribute in attributes) writeAttribute(attribute.name, attribute.value)
        for ((prefix, name) in missing) writeAttribute(if (prefix.isEmpty()) "xmlns" else "xmlns:$prefix", name)
        if (element.firstChild == null) {
            append("/>")
            return
        }
        append('>')
        element.childList.forEach { write(it, names + missing) }
        append("</").append(element.nodeName).append('>')
    }

    private fun StringBuilder.writeAttribute(name: String, value: String) {
        append(' ').append(name).append("=\"")
        escape(value, inAttribute = true)
        append('"')
    }

    private fun StringBuilder.escape(text: String, inAttribute: Boolean) {
        for (char in text) when {
            char == '&' -> append("&amp;")
            char == '<' -> append("&lt;")
            char == '>' -> append("&gt;")
            char == '"' && inAttribute -> append("&quot;")
            // read back as they are, a reader makes spaces or line ends of them
            char == '\r' || (inAttribute && (char == '\n' || char == '\t')) -> append("&#").append(char.code).append(';')
            else -> append(char)
        }
    }
}
