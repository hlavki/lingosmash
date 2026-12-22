package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.Text

/**
 * OpenDocument text, .odt: a paragraph (`text:p`, `text:h`) has its text directly, with spans (`text:span`) and
 * links (`text:a`) around parts of it.
 */
object OpenDocumentFormat : DocumentFormat {
    private const val TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0"
    private const val OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0"

    override val extension = "odt"

    override fun paragraphs(part: Document): List<Element> {
        val found = part.getElementsByTagNameNS(TEXT, "*")
        return (0 until found.length).map { found.item(it) as Element }.filter { it.localName == "p" || it.localName == "h" }
            // not a comment, nor what a tracked change has deleted
            .filterNot { p -> generateSequence(p.parentNode) { it.parentNode }.any { it.isText("tracked-changes") || it.isOffice("annotation") } }
    }

    /** The marks of the changes stand between the words and refer to a list at the start; both go. */
    override fun acceptChanges(part: Document) {
        val changes = part.getElementsByTagNameNS(TEXT, "tracked-changes")
        if (changes.length == 0) return
        val all = part.getElementsByTagNameNS(TEXT, "*")
        val names = setOf("tracked-changes", "change", "change-start", "change-end")
        (0 until all.length).map { all.item(it) }.filter { it.localName in names }.forEach { it.parentNode?.removeChild(it) }
    }

    override fun read(paragraph: Element): List<Inline> = Reader().inlines(paragraph, emptyList())

    /** Reads one paragraph. White space in it is one space, also from one element to the next, and none at its start. */
    private class Reader {
        private var afterSpace = true

        fun inlines(parent: Element, around: List<Element>): List<Inline> = parent.childList.flatMap { node ->
            when {
                node is Text -> listOf(Words(shown(node.data), formatOf(around)))
                node is Element -> inlinesOf(node, around)
                else -> emptyList()
            }
        }

        private fun shown(text: String): String = buildString {
            for (char in text) {
                val isSpace = char in " \t\r\n"
                if (!isSpace) append(char) else if (!afterSpace) append(' ')
                afterSpace = isSpace
            }
        }

        private fun inlinesOf(element: Element, around: List<Element>): List<Inline> {
            fun kept(place: Place, shown: String = "") = listOf(Kept(listOf(Placed(element, around)), place, shown))
            fun words(text: String) = listOf(Words(text, formatOf(around)))
            if (element.isOffice("annotation") || element.isOffice("annotation-end")) return kept(Place.AFTER)
            when (element.localName.takeIf { element.namespaceURI == TEXT }) {
                "span", "a", "meta", "meta-field" -> return inlines(element, around + element)
                "soft-page-break" -> return emptyList()
                "bookmark", "bookmark-start", "reference-mark-start" -> return kept(Place.BEFORE)
                "bookmark-end", "reference-mark-end" -> return kept(Place.AFTER)
            }
            afterSpace = false
            return when (element.localName.takeIf { element.namespaceURI == TEXT }) {
                "s" -> words(" ".repeat(element.getAttributeNS(TEXT, "c").toIntOrNull()?.coerceIn(1, 1000) ?: 1))
                "tab" -> listOf(Tab(listOf(Placed(element, around))))
                "line-break" -> words("\n")
                null -> kept(Place.BETWEEN_WORDS)
                // a field shows its text (a page number, a date); a footnote has paragraphs of its own
                else -> kept(Place.BETWEEN_WORDS, shown = if (element.elements.isEmpty()) element.textContent else "")
            }
        }
    }

    override fun write(paragraph: Element, inlines: List<Inline>) {
        paragraph.childList.forEach(paragraph::removeChild)
        val writer = InlineWriter(paragraph) { it.cloneNode(false) as Element }
        val document = paragraph.ownerDocument
        fun element(name: String) = document.createElementNS(TEXT, paragraph.nodeName.substringBefore(':', "text") + ":" + name)
        // a space at the start of a paragraph, or after another, is not shown unless it is written as text:s
        var afterSpace = true
        for (inline in inlines) when (inline) {
            is Tab -> inline.nodes.forEach(writer::add).also { afterSpace = false }
            is Kept -> inline.nodes.forEach(writer::add)
            is Words -> for (part in SPACES_OR_LINE_END.findAll(inline.text)) {
                val around = inline.format.around
                when {
                    part.value == "\n" -> writer.add(element("line-break"), around)
                    part.value[0] == ' ' -> {
                        val hidden = if (afterSpace) part.value.length else part.value.length - 1
                        if (!afterSpace) writer.add(document.createTextNode(" "), around)
                        if (hidden > 0) writer.add(element("s").apply { setAttributeNS(TEXT, "$prefix:c", "$hidden") }, around)
                    }

                    else -> writer.add(document.createTextNode(part.value), around)
                }
                afterSpace = part.value[0] <= ' '
            }
        }
    }

    private val SPACES_OR_LINE_END = Regex("\n| +|[^ \n]+")

    private fun formatOf(around: List<Element>) = Format(
        around,
        key = around.joinToString("/") { it.localName + it.shownAttributes() },
        isLink = around.any { it.isText("a") },
    )

    private fun Node.isText(name: String) = localName == name && namespaceURI == TEXT

    private fun Node.isOffice(name: String) = localName == name && namespaceURI == OFFICE
}
