package eu.hlavki.lingosmash

/**
 * A text cut at its blank lines: `texts[0] + separators[0] + texts[1] + ... + texts[n]` is the text again,
 * without the whitespace around it.
 */
class Paragraphs(val texts: List<String>, val separators: List<String>)

/**
 * A separator: a run of whitespace with at least two line ends in it, that is at least one blank line,
 * together with the spaces before and after. A single line end stays inside its paragraph.
 * `(?U)` makes `\s` match what Kotlin's trim() removes, the no-break space for one. `(?<!\s)` changes
 * nothing in what is found; it makes the search try a run of spaces once instead of from each of its
 * characters (without it, 100,000 spaces in a row take half a minute).
 */
private val BLANK_LINES = Regex("""(?U)(?<!\s)\s*\n\s*\n\s*""")

/**
 * [input] as paragraphs. A fenced code block ([CodeBlocks]) is a paragraph of its own, whole: no blank line inside
 * it ends it, and it is set off from text that touches it, where the separator is the single line end between
 * them.
 */
fun splitParagraphs(input: String): Paragraphs {
    val text = input.replace("\r\n", "\n").trim()
    if (text.isEmpty()) return Paragraphs(emptyList(), emptyList())
    val blocks = CodeBlocks.ranges(text)
    if (blocks.isEmpty()) return Paragraphs(text.split(BLANK_LINES), BLANK_LINES.findAll(text).map { it.value }.toList())

    // where paragraphs end: the blank lines outside the blocks, and the whitespace around each block
    val gaps = BLANK_LINES.findAll(text).map { it.range }.filter { gap -> blocks.none { gap.first in it } }.toMutableList()
    for (block in blocks) {
        val before = text.substring(0, block.first).trimEnd().length
        if (before in 1 until block.first) gaps += before until block.first
        val after = block.last + 1 + text.substring(block.last + 1).let { it.length - it.trimStart().length }
        if (after in (block.last + 2) until text.length) gaps += (block.last + 1) until after
    }
    val texts = mutableListOf<String>()
    val separators = mutableListOf<String>()
    var from = 0
    for (gap in gaps.sortedBy { it.first }) {
        if (gap.first < from) continue // the blank line before a block, found both ways
        texts += text.substring(from, gap.first)
        separators += text.substring(gap.first, gap.last + 1)
        from = gap.last + 1
    }
    texts += text.substring(from)
    return Paragraphs(texts, separators)
}
