package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.Text
import javax.xml.XMLConstants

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

    /** No tracked change is in [paragraph] any more: [acceptChanges] took them all out when the file was opened. */
    override fun append(paragraph: Element, translation: List<Inline>) {
        val line = lineAfterOriginal(translation, ::again)
        if (line.isNotEmpty()) put(paragraph, listOf(Words("\n", formatOf(emptyList()))) + line)
    }

    /** LibreOffice's own setting. It is made where another program, such as Word, has left it or the set it is in out. */
    override fun leaveBrokenLinesNarrow(part: Document) {
        val root = part.documentElement.takeIf { it.isOffice("document-settings") } ?: return
        val settings = root.child("settings")
            ?: part.createElementNS(OFFICE, if (root.prefix == null) "settings" else "${root.prefix}:settings").also(root::appendChild)
        fun Element.named(tag: String, name: String) =
            elements.firstOrNull { it.namespaceURI == CONFIG && it.localName == tag && it.getAttributeNS(CONFIG, "name") == name }

        fun Element.add(tag: String, name: String) = part.createElementNS(CONFIG, "config:$tag").also {
            it.setAttributeNS(CONFIG, "config:name", name)
            appendChild(it)
        }

        fun Element.set(name: String, value: String) = (named("config-item", name) ?: add("config-item", name)).run {
            setAttributeNS(CONFIG, "config:type", if (value == "true" || value == "false") "boolean" else "string")
            textContent = value
        }

        val set = settings.named("config-item-set", "ooo:configuration-settings") ?: settings.add("config-item-set", "ooo:configuration-settings").also { new ->
            // the name has a prefix as an element has: LibreOffice passes over the set where nothing says what it stands for
            new.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:ooo", "http://openoffice.org/2004/office")
            WITHOUT_SETTINGS.forEach { (name, value) -> new.set(name, value) }
        }
        set.set(NARROW_LINES, "true")
    }

    /**
     * What LibreOffice draws a file with that has no settings. In one that has some, those that are missing are what they
     * were in old versions: with [NARROW_LINES] alone, 59 of 60 files were drawn another way, one with a page less. These are
     * the ones that differ, as LibreOffice 26.8 saves them.
     */
    private val WITHOUT_SETTINGS = mapOf(
        "PrinterIndependentLayout" to "high-resolution",
    ) + listOf(
        "AddExternalLeading", "AddParaLineSpacingToTableCells", "AddParaSpacingToTableCells", "AutoFirstLineIndentDisregardLineSpace",
        "CollapseEmptyCellPara", "DropCapPunctuation", "EmptyDbFieldHidesPara", "IgnoreHiddenCharsForLineCalculation",
        "PropLineSpacingShrinksFirstLine", "TabOverflow",
    ).associateWith { "true" } + listOf(
        "ClipAsCharacterAnchoredWriterFlyFrames", "DoNotResetParaAttrsForNumFont", "HyphenateURLs", "IgnoreFirstLineIndentInNumbering",
        "ListLabelAlignmentIgnoresDirection", "SmallCapsPercentage66", "SubtractFlysAnchoredAtFlys", "UnxForceZeroExtLeading",
        "UseFormerLineSpacing", "UseFormerObjectPositioning", "UseFormerTextWrapping", "UseOldNumbering",
    ).associateWith { "false" }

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
