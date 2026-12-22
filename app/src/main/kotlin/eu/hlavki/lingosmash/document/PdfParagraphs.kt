package eu.hlavki.lingosmash.document

import kotlin.math.abs

/**
 * A paragraph found in a PDF; [heading] is 1 to 3, or 0 for text. A list's
 * marker is in front of a tab, and tabs are between the cells of a row ([isRow]).
 */
internal class FoundParagraph(val runs: List<Run>, val heading: Int, val isRow: Boolean = false) {
    val text: String get() = runs.joinToString("") { it.text }

    /** What is between the tabs. */
    val cells: List<List<Run>>
        get() = runs.fold(mutableListOf(mutableListOf<Run>())) { cells, run ->
            run.text.split('\t').forEachIndexed { i, text ->
                if (i > 0) cells += mutableListOf<Run>()
                if (text.isNotEmpty()) cells.last() += Run(text, run.look)
            }
            cells
        }
}

/**
 * Makes paragraphs of a PDF's [Line]s. The file does not say what belongs together; how the lines are set does:
 *
 * - a line goes on in the next one when the next one's first word had no room in it. A line that ends earlier was ended on purpose;
 * - a bigger step down, another size of the letters, a list's marker or a tab begins a paragraph;
 * - a sentence goes on over the end of a page or a column.
 *
 * What stands on the pages at the same place would be in the middle of sentences: their numbers are left out, a running title
 * is kept once, before the paragraph it interrupts.
 */
internal object PdfParagraphs {
    fun of(all: List<Line>): List<FoundParagraph> {
        val body = all.groupBy { it.size.rounded() }.maxByOrNull { (_, same) -> same.sumOf { it.text.length } }?.key ?: return emptyList()
        val running = runningLines(all, body)
        val lines = all.filter { it !in running }
        val inText = lines.map { it.text.filter(Char::isLetter) }.toSet()
        val titles = running.filter { line -> line.text.any(Char::isLetter) && line.text.filter(Char::isLetter) !in inText }
            .distinctBy { it.text.filter(Char::isLetter) }.toSet()
        val page = Page(lines)
        val paragraphs = mutableListOf<MutableList<Line>>()
        val held = mutableListOf<Line>()
        for (line in all) {
            if (line in titles) held += line
            if (line in running) continue
            val before = paragraphs.lastOrNull()
            if (before != null && page.goesOn(before, line)) {
                paragraphs.addAll(paragraphs.lastIndex, held.map { mutableListOf(it) })
                before += line
            } else {
                paragraphs += held.map { mutableListOf(it) }
                paragraphs += mutableListOf(line)
            }
            held.clear()
        }
        paragraphs += held.map { mutableListOf(it) }
        // the sizes of the headings, the biggest first
        fun isHeading(lines: List<Line>) = lines.first().size.rounded() > body * BIGGER && lines.sumOf { it.text.length } <= LONGEST_HEADING &&
                lines.any { it.text.any(Char::isLetter) }
        val sizes = paragraphs.filter(::isHeading).map { it.first().size.rounded() }.distinct().sortedDescending()
        return paragraphs.map { lines ->
            val heading = if (isHeading(lines)) (sizes.indexOf(lines.first().size.rounded()) + 1).coerceAtMost(3) else 0
            FoundParagraph(textOf(lines), heading, isRow = heading == 0 && !lines.first().text.hasMarker() && '\t' in lines.first().text)
        }
    }

    /** How the lines are set: how far each goes to the right, and how far it is from one to the next. */
    private class Page(lines: List<Line>) {
        /** The right edge of the lines that begin at a place. */
        private val edges = lines.groupBy { it.column }.mapValues { (_, same) -> edgeOf(same.map { it.right }) }

        /** Where most lines end, when the text is justified; else where the longest do, but for the few that are over the edge. */
        private fun edgeOf(rights: List<Float>): Float {
            val (edge, count) = rights.groupingBy { Math.round(it) }.eachCount().maxBy { it.value }
            return if (count >= 3 && count >= rights.size / 5) edge.toFloat() else rights.sortedDescending()[rights.size / 20]
        }

        /** The usual step from a line to the next, by the size of the letters. */
        private val steps = lines.zipWithNext().filter { (a, b) -> a.page == b.page && a.size.isAbout(b.size) }
            .groupBy({ it.first.size.rounded() }, { (a, b) -> b.baseline - a.baseline })
            .mapValues { (size, steps) -> steps.filter { it > size * 0.8f && it < size * 2.2f }.sorted().let { it.getOrNull(it.size / 4) } }

        fun goesOn(paragraph: List<Line>, next: Line): Boolean {
            val last = paragraph.last()
            if (!last.size.isAbout(next.size) || '\t' in next.text || '\t' in last.text.withoutMarker()) return false
            val step = next.baseline - last.baseline
            val isBelow = next.page == last.page && step > 0 && step <= (steps[last.size.rounded()] ?: (last.size * 1.3f)) * 1.25f
            val isCut = last.text.isCutBefore(next.text)
            // over the end of a column or a page, the room is what there was in the one before
            val edge = edges[(if (isBelow) next else last).column] ?: last.right
            val hadRoom = last.right + last.size * 0.25f + next.firstWord < maxOf(last.right, edge)
            if (BULLET.containsMatchIn(next.text)) return false
            if (last.isBold && next.runs.none { it.look.bold }) return false // a heading of the text's size
            // "am 1. Januar" can wrap before the number as well
            if (NUMBER.containsMatchIn(next.text) && (hadRoom || last.text.endsSentence() || paragraph.first().text.hasMarker())) return false
            if (isCut && (isBelow || next.page != last.page || step < 0)) return true
            if (hadRoom) return false
            if (!isBelow) return (next.page != last.page || step < 0) && !last.text.endsSentence()
            // further in than the line before: a new paragraph, but for the second line of a list's item or of a centred title
            val isFurtherIn = next.left > last.left + last.size * 0.5f
            val isCentred = abs((next.left + next.right) - (last.left + last.right)) < last.size
            return !isFurtherIn || isCentred || (paragraph.size == 1 && last.text.hasMarker())
        }

        private val Line.isBold: Boolean get() = runs.all { it.look.bold || it.text.isBlank() }

        private val Line.column: Int get() = Math.round(left / 3)
    }

    /** The lines of a paragraph as one text: a word cut at a line's end is whole again. */
    private fun textOf(lines: List<Line>): List<Run> {
        val runs = mutableListOf<Run>()
        for (line in lines) {
            val last = runs.lastOrNull()
            if (last != null) {
                val next = line.runs.first()
                if (last.text.isCutBefore(line.text)) runs[runs.lastIndex] = Run(last.text.dropLast(1), last.look)
                else if (!(last.text.last().isWrittenWithoutSpaces && next.text.first().isWrittenWithoutSpaces)) runs += Run(" ", if (last.look == next.look) last.look else Look())
            }
            runs += line.runs
        }
        return withMarkerApart(joined(runs))
    }

    /** "1. Introduction" with a tab after the marker, which is not the model's to translate. */
    private fun withMarkerApart(runs: List<Run>): List<Run> {
        val first = runs.first()
        val marker = (BULLET.find(first.text) ?: NUMBER.find(first.text))?.value ?: return runs
        val rest = first.text.substring(marker.length)
        return listOf(Run(marker.trim() + "\t", first.look)) + listOfNotNull(Run(rest, first.look).takeIf { rest.isNotEmpty() }) + runs.drop(1)
    }

    /**
     * The lines at the top and the bottom of the pages that stand on three pages alike (on both of two), but for a number that
     * grows with the pages; and what else stands at their height there: a title that changes with the chapter.
     */
    private fun runningLines(lines: List<Line>, body: Float): Set<Line> {
        val pages = lines.groupBy { it.page }
        if (pages.size < 2) return emptySet()
        val outer = pages.values.flatMap { page ->
            val sorted = page.sortedBy { it.baseline }
            (sorted.take(2) + sorted.takeLast(2)).distinct()
        }.filter { it.size.rounded() <= body * BIGGER }
        val heights = outer.groupBy { it.text.replace(DIGITS, "#") to Math.round(it.baseline) }
            .filterValues { same -> same.distinctBy { it.page }.size >= minOf(3, pages.size) && countsPages(same) }.keys.map { it.second }.toSet()
        return outer.filter { Math.round(it.baseline) in heights }.toSet()
    }

    /** Whether the numbers in [lines], alike but for them, are the same in all or count the pages. */
    private fun countsPages(lines: List<Line>): Boolean {
        val numbers = lines.map { line -> line.page to DIGITS.findAll(line.text).map { it.value.toLongOrNull() ?: 0 }.toList() }
        return numbers.first().second.indices.all { i ->
            numbers.distinctBy { (_, inLine) -> inLine[i] }.size == 1 || numbers.distinctBy { (page, inLine) -> inLine[i] - page }.size == 1
        }
    }

    private val DIGITS = Regex("\\d+")
    private const val BIGGER = 1.12f
    private const val LONGEST_HEADING = 200

    private val BULLET = Regex("""^[-*•‣◦▪●○■□–·o\uF0B7\uF0A7][\s\t]+(?=\S)""")
    private val NUMBER = Regex("""^(?:\d{1,2}(?:\.\d{1,2})*[.)]?|[a-zA-Z][.)]|\(\d{1,2}\)|\[\d{1,3}])[\s\t]+(?=\S)""")

    private fun String.hasMarker() = BULLET.containsMatchIn(this) || NUMBER.containsMatchIn(this)
    private fun String.withoutMarker() = replace(BULLET, "").replace(NUMBER, "")
    private fun String.endsSentence() = trimEnd('"', '”', '“', '’', '»', ')', ' ').lastOrNull() in setOf('.', '!', '?', ':', ';', '…', '。')

    /** Whether a word is cut at the end of this line: "transla-" and "tion". */
    private fun String.isCutBefore(next: String): Boolean =
        length >= 2 && this[length - 2].isLetter() && (last() == '\u00AD' || (last() in "-‐" && next.first().isLowerCase()))

    private val Char.isWrittenWithoutSpaces: Boolean
        get() = Character.UnicodeScript.of(code) in setOf(Character.UnicodeScript.HAN, Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.THAI) ||
                this in '\u3000'..'\u303F' || this in '\uFF00'..'\uFFEF'

    private fun Float.rounded(): Float = Math.round(this * 2) / 2f

    private fun Float.isAbout(other: Float) = abs(this - other) <= maxOf(this, other) * 0.08f
}
