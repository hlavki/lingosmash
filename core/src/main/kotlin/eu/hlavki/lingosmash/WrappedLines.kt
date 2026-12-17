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

    private val BLANK_LINES = Regex("""\n[ \t]*\n\s*""")

    fun join(text: String): String {
        if ('\n' !in text) return text
        val normalized = text.replace("\r\n", "\n")
        val blocks = CodeBlocks.ranges(normalized)
        // paragraphs and the blank lines between them, kept as they are
        return buildString {
            var from = 0
            for (gap in BLANK_LINES.findAll(normalized).map { it.range } + sequenceOf(normalized.length until normalized.length)) {
                val paragraph = normalized.substring(from, gap.first)
                // code is no prose, however long its lines are; what touches a code block is left alone with it
                val code = blocks.any { it.first < gap.first && it.last >= from }
                append(if (code) paragraph else joinParagraph(paragraph))
                append(normalized, gap.first, gap.last + 1)
                from = gap.last + 1
            }
        }
    }

    private fun joinParagraph(paragraph: String): String {
        val lines = paragraph.split('\n')
        if (lines.size < 2) return paragraph
        // a quote wrapped by an e-mail: its lines are joined behind one marker
        Quote.of(paragraph)?.let { quote ->
            val joined = joinParagraph(quote.text)
            return if (joined == quote.text) paragraph else joined.lines().joinToString("\n") { quote.marker + it }
        }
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
