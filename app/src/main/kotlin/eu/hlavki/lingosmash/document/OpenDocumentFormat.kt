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
    private const val CONFIG = "urn:oasis:names:tc:opendocument:xmlns:config:1.0"
    private const val NARROW_LINES = "DoNotJustifyLinesWithManualBreak"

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
        put(paragraph, inlines)
    }

    override fun append(paragraph: Element, translation: List<Inline>) {
        val line = lineAfterOriginal(translation, ::again)
        if (line.isNotEmpty()) put(paragraph, listOf(Words("\n", formatOf(emptyList()))) + line)
    }

    /** LibreOffice's own setting; a file without its settings opens with lines as another program draws them. */
    override fun leaveBrokenLinesNarrow(part: Document) {
        fun named(tag: String, name: String): Element? {
            val found = part.getElementsByTagNameNS(CONFIG, tag)
            return (0 until found.length).map { found.item(it) as Element }.firstOrNull { it.getAttributeNS(CONFIG, "name") == name }
        }
        val settings = named("config-item-set", "ooo:configuration-settings") ?: return
        val narrow = named("config-item", NARROW_LINES) ?: part.createElementNS(CONFIG, "${settings.prefix}:config-item").also {
            it.setAttributeNS(CONFIG, "${settings.prefix}:name", NARROW_LINES)
            it.setAttributeNS(CONFIG, "${settings.prefix}:type", "boolean")
            settings.appendChild(it)
        }
        narrow.textContent = "true"
    }

    /** What stands for [inline] in the line after the original, or null for what the original alone has. */
    private fun again(inline: Inline): Inline? {
        // a text with metadata has a name of its own in the file
        fun repeated(around: List<Element>) = around.filterNot { it.isText("meta") || it.isText("meta-field") }
        fun copies(nodes: List<Placed>) = nodes.map { Placed(it.node.cloneNode(true), repeated(it.around)) }
        return when (inline) {
            is Words -> Words(inline.text, formatOf(repeated(inline.format.around)))
            is Tab -> Tab(copies(inline.nodes))
            is Kept -> {
                val name = inline.nodes.first().node.localName
                when {
                    inline.shown.isBlank() || name in ONLY_ONCE -> null
                    name in COUNTING -> Words(inline.shown, formatOf(repeated(inline.nodes.first().around)))
                    else -> Kept(copies(inline.nodes), inline.place, inline.shown)
                }
            }
        }
    }

    /** The number of a heading, which belongs to the paragraph, and a script. */
    private val ONLY_ONCE = setOf("number", "script")

    /** Fields that do something each time they are there: count on, set a variable, go to the next record. */
    private val COUNTING = setOf(
        "sequence", "variable-set", "variable-input", "user-field-input", "page-variable-set", "database-next", "database-row-select",
        "execute-macro",
    )

    /** Writes [inlines] at the end of [paragraph], which are its start or follow a line end. */
    private fun put(paragraph: Element, inlines: List<Inline>) {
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
