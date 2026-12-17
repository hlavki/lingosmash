package eu.hlavki.lingosmash

/**
 * Fenced code blocks as Markdown writes them: from a line that starts with three or more backticks or tildes to
 * the next line of at least as many, or to the end of the text.
 *
 * Code is not for translating. Left to the models, its words are translated ("backup --all" became
 * "záloha --all", "--target" "--cieľ"), its fence is dropped now and then, or an explanation follows it. So a
 * block is kept as it is: no paragraph ends inside it, its lines are not joined, it is not sent to the model,
 * and it does not count when a translation is compared with its text.
 */
object CodeBlocks {
    /** A fence at the start of a line, after at most three spaces (more would be indented code, in Markdown). */
    private val FENCE = Regex("""^ {0,3}(`{3,}|~{3,})""")

    /**
     * Where the code blocks of [text] are: each from its opening fence (without the spaces before it) to the
     * end of its closing fence, or to the end of the text when it is not closed.
     */
    fun ranges(text: String): List<IntRange> {
        val blocks = mutableListOf<IntRange>()
        var opened: Pair<Int, String>? = null // where the open block starts, and its fence
        var lineStart = 0
        while (lineStart <= text.length) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd)
            val fence = FENCE.find(line)?.groupValues?.get(1)
            val open = opened
            if (open == null) {
                if (fence != null) opened = lineStart + line.indexOf(fence) to fence
            } else if (fence != null && fence[0] == open.second[0] && fence.length >= open.second.length &&
                line.trim().length == fence.length
            ) {
                // a closing fence stands alone on its line
                blocks += open.first..(lineStart + line.trimEnd().length - 1)
                opened = null
            }
            lineStart = lineEnd + 1
        }
        opened?.let { open ->
            val end = text.trimEnd().length - 1
            if (end >= open.first) blocks += open.first..end
        }
        return blocks
    }

    /** Whether [paragraph] is one code block and nothing else. */
    fun isBlock(paragraph: String): Boolean = ranges(paragraph).singleOrNull() == paragraph.indices && paragraph.isNotEmpty()

    /** [text] without its code blocks. */
    fun without(text: String): String {
        val blocks = ranges(text)
        if (blocks.isEmpty()) return text
        return buildString {
            var from = 0
            for (block in blocks) {
                append(text, from, block.first)
                from = block.last + 1
            }
            append(text, from, text.length)
        }
    }
}
