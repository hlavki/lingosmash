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

fun splitParagraphs(input: String): Paragraphs {
    val text = input.replace("\r\n", "\n").trim()
    if (text.isEmpty()) return Paragraphs(emptyList(), emptyList())
    return Paragraphs(text.split(BLANK_LINES), BLANK_LINES.findAll(text).map { it.value }.toList())
}
