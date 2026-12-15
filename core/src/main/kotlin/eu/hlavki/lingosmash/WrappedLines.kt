package eu.hlavki.lingosmash

/**
 * Joins the lines of paragraphs that were wrapped by the layout they were copied from (a PDF, a terminal, an
 * email): a model translates such line ends as if they ended sentences. Only prose is joined: paragraphs of
 * several long lines without list markers. Short lines (an address, a poem, a table), lists and indented code
 * stay as they are, and so do the blank lines between paragraphs. A word hyphenated at a line end
 * ("transla-\ntion") is put together.
 */
object WrappedLines {
    /** The length a wrapped line has at least: the layouts wrap at 60 to 100 characters. */
    private const val LONG = 40

    private val listMarker = Regex("""^\s*([-*•‣◦▪–]|\d{1,3}[.)]|[a-zA-Z][.)])\s""")

    fun join(text: String): String {
        if ('\n' !in text) return text
        val normalized = text.replace("\r\n", "\n")
        // paragraphs and the blank lines between them, kept as they are
        val parts = Regex("""\n[ \t]*\n\s*""").split(normalized)
        val separators = Regex("""\n[ \t]*\n\s*""").findAll(normalized).map { it.value }.toList()
        return buildString {
            parts.forEachIndexed { i, paragraph ->
                append(joinParagraph(paragraph))
                if (i < separators.size) append(separators[i])
            }
        }
    }

    private fun joinParagraph(paragraph: String): String {
        val lines = paragraph.split('\n')
        if (lines.size < 2) return paragraph
        if (lines.any { listMarker.containsMatchIn(it) || it.startsWith("    ") || it.startsWith("\t") }) return paragraph
        // wrapped prose: every line but the last is long
        if (lines.dropLast(1).any { it.trim().length < LONG }) return paragraph
        return buildString {
            lines.forEachIndexed { i, raw ->
                val line = raw.trim()
                if (i == 0) {
                    append(line)
                    return@forEachIndexed
                }
                val next = line.firstOrNull()
                val hyphenated = length >= 2 && this[length - 1] == '-' && this[length - 2].isLetter() && next != null && next.isLowerCase()
                if (hyphenated) {
                    setLength(length - 1)
                } else {
                    append(' ')
                }
                append(line)
            }
        }
    }
}
