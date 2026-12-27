package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Word's .docx: WordprocessingML. A paragraph (`w:p`) has runs (`w:r`), each with its properties (`w:rPr`) and
 * text (`w:t`); links and fields are around or between the runs.
 */
object WordFormat : DocumentFormat {
    override val extension = "docx"

    override fun paragraphs(part: Document): List<Element> {
        val found = part.getElementsByTagNameNS("*", "p")
        return (0 until found.length).map { found.item(it) as Element }.filter { it.isWord }
    }

    override fun read(paragraph: Element): List<Inline> = inlines(leaves(paragraph, emptyList()))

    override fun write(paragraph: Element, inlines: List<Inline>) {
        for (child in paragraph.childList) if (!(child is Element && child.localName == "pPr")) paragraph.removeChild(child)
        put(InlineWriter(paragraph, ::copyOf), paragraph, inlines)
    }

    override fun append(paragraph: Element, translation: List<Inline>) {
        acceptChangesIn(paragraph)
        val line = lineAfterOriginal(translation) { again(paragraph, it) }
        val first = line.firstNotNullOfOrNull { it as? Words } ?: return
        // a page break that ends the paragraph stays its end: the translation is not on another page than its original
        val breaks = read(paragraph).takeLastWhile { it is Tab && it.isBreak || it is Words && it.text.isBlank() || it is Kept && it.place != Place.BETWEEN_WORDS }
            .filterIsInstance<Tab>().flatMap { it.nodes }
        val writer = InlineWriter(paragraph, ::copyOf)
        // the line break is as high as the words after it, and in no link
        writer.add(paragraph.word("br"), first.format.around.filter { it.localName == "r" })
        put(writer, paragraph, line)
        breaks.forEach(writer::add)
    }

    override fun leaveBrokenLinesNarrow(part: Document) {
        val settings = part.documentElement.takeIf { it.localName == "settings" && it.isWord } ?: return
        val compat = settings.child("compat") ?: settings.word("compat").also { new ->
            settings.insertBefore(new, settings.elements.firstOrNull { it.localName in AFTER_COMPAT || !it.isWord })
        }
        if (compat.child("doNotExpandShiftReturn") != null) return
        compat.insertBefore(compat.word("doNotExpandShiftReturn"), compat.elements.firstOrNull { it.localName !in BEFORE_SHIFT_RETURN })
    }

    /** Word wants its settings in the order of the standard (ECMA-376, CT_Settings): those after `compat`. */
    private val AFTER_COMPAT = setOf(
        "docVars", "rsids", "attachedSchema", "themeFontLang", "clrSchemeMapping", "doNotIncludeSubdocsInStats", "doNotAutoCompressPictures",
        "forceUpgrade", "captions", "readModeInkLockDown", "smartTagType", "schemaLibrary", "shapeDefaults", "doNotEmbedSmartTags",
        "decimalSymbol", "listSeparator",
    )

    /** Those in `compat` before `doNotExpandShiftReturn` (CT_Compat). */
    private val BEFORE_SHIFT_RETURN = setOf(
        "useSingleBorderforContiguousCells", "wpJustification", "noTabHangInd", "noLeading", "spaceForUL", "noColumnBalance",
        "balanceSingleByteDoubleByteWidth", "noExtraLineSpacing", "doNotLeaveBackslashAlone", "ulTrailSpace",
    )

    /** What stands for [inline] in the line after the original, or null for what the original alone has. */
    private fun again(paragraph: Element, inline: Inline): Inline? {
        fun copies(nodes: List<Placed>) = nodes.map { Placed(it.node.cloneNode(true), it.around) }
        return when (inline) {
            is Words -> inline
            is Tab -> if (inline.isBreak) Words("\n", formatOf(inline.nodes.first().around)) else Tab(copies(inline.nodes))
            is Kept -> when {
                inline.place != Place.BETWEEN_WORDS -> null // also an entry for the index, which would be there twice
                isRepeatable(inline.nodes) -> Kept(copies(inline.nodes), inline.place, inline.shown)
                inline.shown.isBlank() -> null
                else -> Words(inline.shown, formatOf(runAround(inline.nodes) ?: listOf(paragraph.word("r"))))
            }
        }
    }

    /** The elements around the first words in [nodes], the innermost their run; those between a field and its run are left out. */
    private fun runAround(nodes: List<Placed>): List<Element>? = nodes.firstNotNullOfOrNull { placed ->
        val element = placed.node as Element
        if (element.localName == "t") placed.around
        else element.descendants.firstOrNull { it.localName == "t" && it.isWord }?.let { placed.around + it.parentNode as Element }
    }

    /**
     * Whether [nodes] can be in the file twice: a character, a tab, a formula in the line, or a whole field that only
     * shows something. A field that counts would count twice, and names and numbers of other things are unique.
     */
    private fun isRepeatable(nodes: List<Placed>): Boolean {
        val elements = nodes.map { it.node as Element }
        val isWhole = when (elements.first().localName) {
            "sym", "ptab", "fldSimple", "oMath" -> true
            "fldChar" -> nodes.first().fieldMark == "begin" && nodes.count { it.fieldMark == "begin" } == nodes.count { it.fieldMark == "end" }
            else -> false
        }
        return isWhole && elements.all(::isPlain) && !COUNTING_FIELD.containsMatchIn(elements.joinToString("", transform = ::instructionsOf))
    }

    private fun isPlain(element: Element): Boolean = when {
        element.localName == "rPr" -> true
        element.isWord && element.localName !in PLAIN -> false
        !element.isWord && element.namespaceURI?.endsWith("/math") != true -> false
        else -> element.elements.all(::isPlain)
    }

    private val PLAIN = setOf(
        "r", "t", "tab", "br", "cr", "sym", "ptab", "noBreakHyphen", "softHyphen", "lastRenderedPageBreak", "proofErr", "fldChar", "instrText", "fldSimple",
    )

    /** The codes of the fields in [element], each at the start of a line. */
    private fun instructionsOf(element: Element): String = when (element.localName) {
        "fldChar" -> "\n"
        "instrText" -> element.textContent
        "fldSimple" -> "\n${element.wordAttribute("instr")}\n" + element.elements.joinToString("", transform = ::instructionsOf)
        else -> element.elements.joinToString("", transform = ::instructionsOf)
    }

    /** Fields that do something each time they are there: count on, set or ask for a value, are a form's, make a table, belong to another program. */
    private val COUNTING_FIELD = Regex(
        """^\s*(?:SEQ|LISTNUM|AUTONUM\w*|SET|ASK|FILLIN|NEXT|NEXTIF|SKIPIF|FORMTEXT|FORMCHECKBOX|FORMDROPDOWN|TOC|TOA|INDEX|ADDIN)\b""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
    )

    /** Makes the tracked changes in [parent] its text, as [read] reads them: the original says what was translated. */
    private fun acceptChangesIn(parent: Element) {
        for (element in parent.elements.filter { it.isWord }) when (element.localName) {
            "del", "moveFrom", "moveFromRangeStart", "moveFromRangeEnd", "moveToRangeStart", "moveToRangeEnd" -> parent.removeChild(element)
            "ins", "moveTo" -> {
                acceptChangesIn(element)
                element.childList.forEach { parent.insertBefore(it, element) }
                parent.removeChild(element)
            }

            "hyperlink", "fldSimple", "smartTag", "customXml", "dir", "bdo", "sdt", "sdtContent" -> acceptChangesIn(element)
        }
    }

    private fun put(writer: InlineWriter, paragraph: Element, inlines: List<Inline>) {
        for (inline in inlines) when (inline) {
            is Tab -> inline.nodes.forEach(writer::add)
            is Kept -> inline.nodes.forEach(writer::add)
            is Words -> inline.text.split('\n').forEachIndexed { i, line ->
                if (i > 0) writer.add(paragraph.word("br"), inline.format.around)
                if (line.isNotEmpty()) writer.add(paragraph.word("t").apply {
                    setAttributeNS("http://www.w3.org/XML/1998/namespace", "xml:space", "preserve")
                    textContent = line
                }, inline.format.around)
            }
        }
    }

    /** Whether it begins a page or a column. The line break of Shift+Enter is no [Tab]: it is read as a line end in [Words]. */
    private val Tab.isBreak: Boolean get() = nodes.first().node.localName == "br"

    private val Element.descendants: Sequence<Element> get() = elements.asSequence().flatMap { sequenceOf(it) + it.descendants }

    /** What runs have, one by one, with the run and what is around it. */
    private fun leaves(parent: Element, around: List<Element>): List<Placed> = parent.childList.flatMap { node ->
        if (node !is Element) return@flatMap emptyList()
        if (!node.isWord) return@flatMap listOf(Placed(node, around)) // a formula
        when (node.localName) {
            "pPr", "rPr" -> emptyList()
            "r" -> node.elements.filter { it.localName != "rPr" }.map { Placed(it, around + node) }
            "hyperlink" -> leaves(node, around + node)
            "fldSimple" -> if (isLink(node.wordAttribute("instr"))) leaves(node, around + node) else listOf(Placed(node, around))
            // the translation is of the text as it is with the changes accepted
            "ins", "moveTo" -> leaves(node, around)
            "del", "moveFrom" -> emptyList()
            "smartTag", "customXml", "dir", "bdo" -> leaves(node, around)
            // a control for a text becomes that text: a control bound to a property would put the old text back
            "sdt" -> node.child("sdtContent")?.takeIf { content -> content.textContent.any(Char::isLetter) }
                ?.let { leaves(it, around) } ?: listOf(Placed(node, around))

            "smartTagPr", "customXmlPr", "proofErr" -> emptyList()
            "moveFromRangeStart", "moveFromRangeEnd", "moveToRangeStart", "moveToRangeEnd" -> emptyList()
            else -> listOf(Placed(node, around))
        }
    }

    private fun inlines(leaves: List<Placed>): List<Inline> {
        val inlines = mutableListOf<Inline>()
        var i = 0
        while (i < leaves.size) {
            if (leaves[i].fieldMark == "begin") {
                val field = fieldAt(leaves, i)
                inlines += field.inlines
                i = field.next
            } else {
                inline(leaves[i])?.let { inlines += it }
                i++
            }
        }
        return inlines
    }

    private class Field(val inlines: List<Inline>, val next: Int)

    /**
     * The field that begins at [begin]: its code, `separate`, the text it shows, `end`. The text of a link is
     * text; any other field (a page number, a reference, a date) stays whole, because Word makes its text
     * again. One that ends in a later paragraph is a table of contents: only its code stays whole.
     */
    private fun fieldAt(leaves: List<Placed>, begin: Int): Field {
        var depth = 0
        var separate = -1
        var end = -1
        for (i in begin until leaves.size) {
            when (leaves[i].fieldMark) {
                "begin" -> depth++
                "separate" -> if (depth == 1) separate = i
                "end" -> if (--depth == 0) end = i
            }
            if (end >= 0) break
        }
        if (end < 0) {
            val code = if (separate >= 0) separate else leaves.lastIndex
            return Field(listOf(Kept(leaves.subList(begin, code + 1))), code + 1)
        }
        val instruction = leaves.subList(begin, if (separate >= 0) separate else end)
            .filter { it.node.localName == "instrText" }.joinToString("") { it.node.textContent }
        if (separate < 0 || !isLink(instruction)) {
            val field = leaves.subList(begin, end + 1)
            val shown = if (separate < 0) "" else textOf(leaves.subList(separate + 1, end).map { it.node })
            // an entry for the index shows nothing
            val place = if (UNSEEN_FIELD.containsMatchIn(instruction)) Place.BEFORE else Place.BETWEEN_WORDS
            return Field(listOf(Kept(field, place, shown)), end + 1)
        }
        // the same field written as one element around its text, which a translation can move
        val link = (leaves[begin].node as Element).word("fldSimple").apply { setAttributeNS(namespaceURI, "$prefix:instr", instruction) }
        return Field(inlines(leaves.subList(separate + 1, end).map { Placed(it.node, listOf(link) + it.around) }), end + 1)
    }

    private val UNSEEN_FIELD = Regex("""^\s*(?:XE|TC|TA|RD)\s""", RegexOption.IGNORE_CASE)

    /** The words in [nodes], which a field shows. */
    private fun textOf(nodes: List<Node>): String = nodes.filterIsInstance<Element>().joinToString("") { element ->
        if (element.localName == "t" && element.isWord) element.textContent else textOf(element.childList)
    }

    private fun isLink(instruction: String) = instruction.trim().startsWith("HYPERLINK", ignoreCase = true)

    private val Placed.fieldMark: String?
        get() = (node as? Element)?.takeIf { it.localName == "fldChar" && it.isWord }?.wordAttribute("fldCharType")

    private fun inline(leaf: Placed): Inline? {
        val element = leaf.node as Element
        fun words(text: String) = Words(text, formatOf(leaf.around))
        if (!element.isWord || leaf.around.lastOrNull()?.localName != "r") {
            val shown = if (element.localName == "fldSimple" || element.localName == "sdt") textOf(listOf(element)) else ""
            return Kept(listOf(leaf), placeOf(element.localName), shown)
        }
        return when (element.localName) {
            "t" -> {
                val text = element.textContent.replace('\n', ' ')
                words(if (element.getAttribute("xml:space") == "preserve") text else text.trim(' ', '\t', '\r'))
            }

            "tab" -> Tab(listOf(leaf))
            "br" -> if (element.wordAttribute("type") in setOf("", "textWrapping")) words("\n") else Tab(listOf(leaf))
            "cr" -> words("\n")
            "noBreakHyphen" -> words("\u2011")
            "softHyphen", "lastRenderedPageBreak", "delText", "delInstrText" -> null
            else -> Kept(listOf(leaf), placeOf(element.localName))
        }
    }

    /** Bookmarks and comments are about a stretch of text: in a translated one they are around the whole of it. */
    private fun placeOf(name: String): Place = when {
        name.endsWith("RangeStart") || name == "bookmarkStart" || name == "permStart" -> Place.BEFORE
        name.endsWith("RangeEnd") || name == "bookmarkEnd" || name == "permEnd" || name == "commentReference" -> Place.AFTER
        else -> Place.BETWEEN_WORDS
    }

    /** Properties of a run that say nothing about how a Latin text looks: its language, sizes for other scripts. */
    private val UNSEEN = setOf("lang", "noProof", "bCs", "iCs", "szCs", "webHidden", "rPrChange", "ins")

    private fun formatOf(around: List<Element>): Format = Format(
        around,
        key = around.joinToString("/") { element ->
            val properties = element.child("rPr")?.elements.orEmpty().filterNot { it.localName in UNSEEN }
                .map { "${it.localName}(${it.shownAttributes(without = { name -> name.endsWith(":hint") })})" }
                .filterNot { it == "rFonts()" }.sorted()
            if (element.localName == "r") properties.joinToString(" ") else element.localName + element.shownAttributes()
        },
        isLink = around.any { it.localName != "r" },
    )

    /** A run or a link without what is in it, but with a run's properties. */
    private fun copyOf(element: Element): Element {
        val copy = element.cloneNode(false) as Element
        element.child("rPr")?.let { copy.appendChild(it.cloneNode(true)) }
        return copy
    }

    /** Word's namespace, in either of the two standards' spelling. */
    private val Node.isWord: Boolean
        get() = namespaceURI == "http://schemas.openxmlformats.org/wordprocessingml/2006/main" ||
                namespaceURI == "http://purl.oclc.org/ooxml/wordprocessingml/main"

    private fun Element.wordAttribute(name: String): String = getAttributeNS(namespaceURI, name)

    /** A new element of Word's, named as this one is: with its namespace and prefix. */
    private fun Element.word(name: String): Element =
        ownerDocument.createElementNS(namespaceURI, if (prefix == null) name else "$prefix:$name")
}
