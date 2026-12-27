package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * How a word looks, as the file says it: the elements around it, the outermost first (a link, a run of Word with
 * its properties, a span of OpenDocument). Two formats with the same [key] look the same: Word cuts a sentence
 * into runs that differ in nothing a reader sees.
 */
class Format(val around: List<Element>, val key: String, val isLink: Boolean)

/** What a paragraph is made of, in order, whatever the file's own names for it are. */
sealed interface Inline

/** Words in one [format]; a line end in [text] is a line break inside the paragraph. */
class Words(val text: String, val format: Format) : Inline

/** A tab: what is before and after it are texts of their own (the columns of a list, a heading and its page). */
class Tab(val nodes: List<Placed>) : Inline

/**
 * What stays as it is: a picture, a formula, the number of a footnote. A field (a page number, a reference, a name
 * in a form letter) is one as well; the words it has [shown] are part of the sentence the model reads.
 */
class Kept(val nodes: List<Placed>, val place: Place = Place.BETWEEN_WORDS, val shown: String = "") : Inline

/** A [node] of the file with the elements [around] it. */
class Placed(val node: Node, val around: List<Element>)

/** Where a [Kept] goes in a translated text: it has its place between the words, or only has to be before or after them. */
enum class Place { BETWEEN_WORDS, BEFORE, AFTER }

/** A kind of file: where its texts are, and how a paragraph of it is read and written. */
interface DocumentFormat {
    /** The file name's extension, without the dot. */
    val extension: String

    /** Makes the tracked changes of a part of the file its text, where they could not outlive a translation. */
    fun acceptChanges(part: Document) {}

    /** The paragraphs of a part of the file, in reading order. One can be inside another: a text box, a footnote. */
    fun paragraphs(part: Document): List<Element>

    fun read(paragraph: Element): List<Inline>

    /** Puts [inlines] into [paragraph] in place of what it has; its own properties stay. */
    fun write(paragraph: Element, inlines: List<Inline>)

    /**
     * Puts [translation] into [paragraph] on a new line after what it has, the original, which is not written again.
     * A thing that can be in a file only once (a picture, a footnote, a bookmark) is with the original alone. Nothing
     * follows an original whose [translation] is empty, but its tracked changes are accepted as well.
     */
    fun append(paragraph: Element, translation: List<Inline>)

    /**
     * Has the file's settings, when [part] holds them, leave a line that ends in a line break as wide as its words: in
     * a justified paragraph, the last line of an original with its translation after it would be spread over the page.
     */
    fun leaveBrokenLinesNarrow(part: Document)
}

/**
 * [translation] as the line after its original: each inline as [again] says it can be there a second time (null: it
 * cannot), without white space at either end. Empty when no words are left.
 */
internal fun lineAfterOriginal(translation: List<Inline>, again: (Inline) -> Inline?): List<Inline> {
    val line = translation.mapNotNull(again)
    fun Inline.isBlank() = this is Words && text.isBlank()
    val trimmed = line.dropWhile(Inline::isBlank).dropLastWhile(Inline::isBlank)
    if (trimmed.none { it is Words }) return emptyList()
    return trimmed.mapIndexed { i, inline ->
        if (inline !is Words) return@mapIndexed inline
        val start = if (i == 0) inline.text.trimStart() else inline.text
        Words(if (i == trimmed.lastIndex) start.trimEnd() else start, inline.format)
    }
}

/**
 * Writes inlines into a paragraph: [Placed] nodes one after the other, each inside copies of the elements around
 * it. Nodes next to each other that share those elements share the copies.
 */
internal class InlineWriter(private val paragraph: Element, private val copy: (Element) -> Element) {
    private val open = mutableListOf<Pair<Element, Element>>()

    fun add(node: Node, around: List<Element>) {
        val shared = open.zip(around).takeWhile { (opened, wanted) -> opened.first === wanted }.size
        while (open.size > shared) open.removeLast()
        for (element in around.drop(shared)) {
            val copied = copy(element)
            (open.lastOrNull()?.second ?: paragraph).appendChild(copied)
            open += element to copied
        }
        (open.lastOrNull()?.second ?: paragraph).appendChild(node)
    }

    fun add(placed: Placed) = add(placed.node, placed.around)
}

internal val Node.childList: List<Node> get() = generateSequence(firstChild) { it.nextSibling }.toList()

internal val Node.elements: List<Element> get() = childList.filterIsInstance<Element>()

internal fun Element.child(localName: String): Element? = elements.firstOrNull { it.localName == localName }

/** The attributes as `name=value`, sorted, without the declarations of namespaces: for a [Format.key]. */
internal fun Element.shownAttributes(without: (String) -> Boolean = { false }): String =
    (0 until attributes.length).map { attributes.item(it) }
        .filterNot { it.nodeName.startsWith("xmlns") || without(it.nodeName) }
        .map { "${it.nodeName}=${it.nodeValue}" }.sorted().joinToString(" ")
