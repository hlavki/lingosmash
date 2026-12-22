package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.Failure
import org.apache.fontbox.FontBoxFont
import org.apache.fontbox.ttf.OpenTypeFont
import org.apache.fontbox.ttf.TTFParser
import org.apache.fontbox.ttf.TrueTypeFont
import org.apache.pdfbox.Loader
import org.apache.pdfbox.io.RandomAccessReadBuffer
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import org.apache.pdfbox.pdmodel.font.CIDFontMapping
import org.apache.pdfbox.pdmodel.font.FontMapper
import org.apache.pdfbox.pdmodel.font.FontMappers
import org.apache.pdfbox.pdmodel.font.FontMapping
import org.apache.pdfbox.pdmodel.font.PDCIDSystemInfo
import org.apache.pdfbox.pdmodel.font.PDFont
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import org.apache.pdfbox.text.PDFTextStripper
import org.apache.pdfbox.text.TextPosition
import java.io.IOException
import java.io.Writer
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs

/** How letters look, as far as a translation can keep it. [link] is the address behind them. */
internal data class Look(val bold: Boolean = false, val italic: Boolean = false, val raised: Boolean = false, val link: String? = null)

internal class Run(val text: String, val look: Look = Look())

/**
 * A line of a page and where it is, in points from the page's top left corner. [size] is the size of most of its
 * letters, [firstWord] the width of its first word. A tab in it is a gap as wide as between the columns of a table.
 * Of a line written from the right, [left] and [right] are those of its image in a mirror.
 */
internal class Line(
    val page: Int, val left: Float, val right: Float, val baseline: Float, val size: Float, val firstWord: Float, val runs: List<Run>,
) {
    val text: String = runs.joinToString("") { it.text }
}

/** What a PDF says of its text: letters and where they are. It knows no paragraphs ([PdfParagraphs] finds them). */
internal object PdfLines {
    init {
        // PDFBox reports what is odd in a file, words of it included: nothing is to be written about a text
        System.setProperty("org.apache.commons.logging.Log", "org.apache.commons.logging.impl.NoOpLog")
        FontMappers.set(NoSystemFonts)
    }

    fun isPdf(file: Path): Boolean =
        Files.newInputStream(file).use { it.readNBytes(1024) }.toString(Charsets.ISO_8859_1).contains("%PDF-")

    fun read(file: Path): List<Line> {
        val lines = try {
            Loader.loadPDF(file.toFile()).use { document ->
                if (!document.currentAccessPermission.canExtractContent()) throw Failure("$file does not allow its text to be copied")
                LineReader().apply { writeText(document, Writer.nullWriter()) }.lines
            }
        } catch (_: InvalidPasswordException) {
            throw Failure("$file is protected with a password: save it without one")
        } catch (e: IOException) {
            throw Failure("$file is damaged: ${e.javaClass.simpleName}")
        } catch (e: RuntimeException) {
            // PDFBox meets a broken file with whatever comes of it; its messages can carry the file's words
            throw e as? Failure ?: Failure("$file is damaged: ${e.javaClass.simpleName}")
        }
        if (lines.none { line -> line.text.any(Char::isLetter) }) {
            throw Failure("$file has no text in it, only pictures of its pages, as a scanner makes them: it needs text recognition (OCR) first")
        }
        return lines
    }
}

/** A word on a page. */
private class Word(val left: Float, val right: Float, val baseline: Float, val size: Float, val runs: List<Run>) {
    val text: String = runs.joinToString("") { it.text }

    /** How many of its letters are written from the right to the left. */
    val rightToLeft: Int = text.count { it.isRightToLeft }

    val isLeftToRight: Boolean get() = rightToLeft == 0 && text.any(Char::isLetterOrDigit)

    /** The page seen in a mirror, where every line begins on the left. */
    fun mirrored() = Word(-right, -left, baseline, size, runs)
}

private val Char.isRightToLeft: Boolean
    get() = Character.getDirectionality(this).let { it == Character.DIRECTIONALITY_RIGHT_TO_LEFT || it == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC }

/** PDFBox's reader, which finds words and lines in the letters; it writes nothing here, but keeps them with their place. */
private class LineReader : PDFTextStripper() {
    val lines = mutableListOf<Line>()
    private val words = mutableListOf<Word>()
    private var links = emptyList<Link>()

    /** A link's place, measured from the lower left corner of the page as it is before it is turned. */
    private class Link(val left: Float, val right: Float, val bottom: Float, val top: Float, val address: String) {
        /** Whether the middle of [letter] is in it, whichever way the letter is written. */
        fun isOver(letter: TextPosition, size: Float): Boolean {
            val along = letter.widthDirAdj / 2
            val up = size / 4
            val (x, y) = when (letter.dir) {
                90f -> -up to along
                180f -> -along to -up
                270f -> up to -along
                else -> along to up
            }
            return letter.textMatrix.translateX + x in left..right && letter.textMatrix.translateY + y in bottom..top
        }
    }

    override fun startPage(page: PDPage) {
        val box = page.cropBox
        links = page.annotations.filterIsInstance<PDAnnotationLink>().mapNotNull { link ->
            val address = (link.action as? PDActionURI)?.uri?.takeIf { ADDRESS.containsMatchIn(it) } ?: return@mapNotNull null
            val place = link.rectangle ?: return@mapNotNull null
            Link(
                place.lowerLeftX - box.lowerLeftX, place.upperRightX - box.lowerLeftX,
                place.lowerLeftY - box.lowerLeftY, place.upperRightY - box.lowerLeftY, address,
            )
        }
    }

    /** [text] is what PDFBox takes for a word: some programs write a whole line at once, spaces and all. */
    override fun writeString(text: String, letters: List<TextPosition>) {
        if (text.isBlank() || letters.isEmpty()) return
        val size = letters.groupingBy { it.size }.eachCount().maxBy { it.value }.key
        val baseline = letters.filter { it.size == size }.map { it.yDirAdj }.average().toFloat()
        val inText = text.trim().split(SPACES)
        val placed = letters.fold(mutableListOf(mutableListOf<TextPosition>())) { words, letter ->
            if (letter.unicode.isNullOrBlank()) words += mutableListOf<TextPosition>() else words.last() += letter
            words
        }.filter { it.isNotEmpty() }
        // PDFBox's words are better than their letters: ligatures are apart in them, accents are on their letters
        val inOrder = if (text.any { it.isRightToLeft }) placed.asReversed() else placed
        if (inText.size == placed.size) inOrder.zip(inText).forEach { (word, itsText) -> words += wordOf(word, itsText, size, baseline) }
        else words += wordOf(letters, text.trim(), size, baseline)
    }

    private fun wordOf(letters: List<TextPosition>, text: String, usualSize: Float, usualBaseline: Float): Word {
        val size = letters.groupingBy { it.size }.eachCount().maxBy { it.value }.key
        val looks = letters.map { letter ->
            val link = links.firstOrNull { it.isOver(letter, size) }
            Look(letter.font.isBold, letter.font.isItalic, isRaised(letter.size, letter.yDirAdj, usualSize, usualBaseline), link?.address)
        }
        val runs = if (looks.distinct().size == 1 || text.any { it.isRightToLeft }) listOf(Run(text, looks.first()))
        else letters.zip(looks).map { (letter, look) -> Run(letter.unicode.orEmpty(), look) }
        val baseline = letters.filter { it.size == size }.map { it.yDirAdj }.average().toFloat()
        return Word(letters.minOf { it.xDirAdj }, letters.maxOf { it.xDirAdj + it.widthDirAdj }, baseline, size, runs)
    }

    override fun writeWordSeparator() {}

    override fun writeLineSeparator() = endLine()

    override fun endPage(page: PDPage) = endLine()

    private fun endLine() {
        if (words.isEmpty()) return
        val fromTheRight = words.sumOf { it.rightToLeft } * 2 > words.sumOf { word -> word.text.count(Char::isLetter) }
        val inOrder = if (fromTheRight) words.map { it.mirrored() }.sortedBy { it.left } else words.toList()
        val size = inOrder.groupBy { it.size }.maxBy { (_, same) -> same.sumOf { it.text.length } }.key
        val baseline = inOrder.first { it.size == size }.baseline
        val gaps = inOrder.zipWithNext { a, b -> b.left - a.right }
        val usualGap = gaps.sorted().getOrElse((gaps.size - 1) / 2) { 0f }.coerceAtMost(size * 0.5f)

        // the words and what is between them, each a list of runs
        val pieces = mutableListOf<List<Run>>()
        inOrder.forEachIndexed { i, word ->
            val raised = isRaised(word.size, word.baseline, size, baseline)
            val runs = if (raised) word.runs.map { Run(it.text, it.look.copy(raised = true)) } else word.runs
            if (i > 0) pieces += listOfNotNull(between(gaps[i - 1], usualGap, size, pieces.last().last().look, runs.first().look))
            pieces += runs
        }
        if (fromTheRight) turnBack(pieces) { it % 2 == 0 && inOrder[it / 2].isLeftToRight }
        lines += Line(
            currentPageNo, inOrder.minOf { it.left }, inOrder.maxOf { it.right }, baseline, size,
            inOrder.first().let { it.right - it.left },
            // the dots of a table of contents, from a title to its page
            joined(pieces.flatten()).map { Run(it.text.replace(LEADERS, "\t"), it.look) },
        )
        words.clear()
    }

    /** What is between two words: nothing, a space, or a tab for the gap between two columns. */
    private fun between(gap: Float, usual: Float, size: Float, before: Look, after: Look): Run? = when {
        gap > size * COLUMN_GAP || gap > maxOf(size * 0.6f, usual * 2.5f) || gap < -size -> Run("\t")
        abs(gap) < size * 0.08f -> null
        else -> Run(" ", if (before == after) before else Look())
    }

    /** Names and numbers in a line written from the right are written from the left: each such row of [pieces] is turned back. */
    private fun turnBack(pieces: MutableList<List<Run>>, isLeftToRight: (Int) -> Boolean) {
        var from = 0
        while (from < pieces.size) {
            var to = from
            if (isLeftToRight(from)) {
                while (to + 2 < pieces.size && isLeftToRight(to + 2)) to += 2
                pieces.subList(from, to + 1).reverse()
            }
            from = to + 1
        }
    }

    private companion object {
        /** A gap between two words is a column's from so many times the size of the letters on. */
        const val COLUMN_GAP = 1.5f

        val SPACES = Regex("\\s+")
        val LEADERS = Regex("""\s*(\.\s?){5,}\s*""")

        /** A footnote's number: small, and above the line. */
        fun isRaised(size: Float, baseline: Float, usualSize: Float, usualBaseline: Float) =
            size < usualSize * 0.8f && baseline < usualBaseline - usualSize * 0.15f

        /** What a link may open: a page or a letter, not a program. */
        val ADDRESS = Regex("^(https?://|mailto:)", RegexOption.IGNORE_CASE)

        val BOLD = Regex("bold|black|heavy|demi", RegexOption.IGNORE_CASE)
        val ITALIC = Regex("italic|oblique", RegexOption.IGNORE_CASE)

        /** PDFBox's is below zero for a letter that stands on its head, as on a page that is turned by 180 degrees. */
        val TextPosition.size: Float get() = abs(yScale)

        val PDFont.isBold: Boolean get() = BOLD.containsMatchIn(name.orEmpty()) || fontDescriptor?.let { it.isForceBold || it.fontWeight >= 600 } == true
        val PDFont.isItalic: Boolean get() = ITALIC.containsMatchIn(name.orEmpty()) || fontDescriptor?.isItalic == true
    }
}

/** [runs] with neighbours that look the same as one. */
internal fun joined(runs: List<Run>): List<Run> = runs.fold(mutableListOf()) { joined, run ->
    val last = joined.lastOrNull()
    if (last != null && last.look == run.look) joined[joined.lastIndex] = Run(last.text + run.text, run.look) else joined += run
    joined
}

/**
 * For a font that is not in the file PDFBox looks through all the fonts of the system, for seconds, and writes a list of them
 * into the user's home folder. Only the letters are wanted here, not their shapes: its own font stands in for any.
 */
private object NoSystemFonts : FontMapper {
    private val font: TrueTypeFont by lazy {
        val bytes = FontMapper::class.java.getResourceAsStream("/org/apache/pdfbox/resources/ttf/LiberationSans-Regular.ttf")!!.use { it.readBytes() }
        TTFParser().parse(RandomAccessReadBuffer(bytes))
    }

    override fun getTrueTypeFont(baseFont: String?, descriptor: PDFontDescriptor?) = FontMapping(font, true)

    override fun getFontBoxFont(baseFont: String?, descriptor: PDFontDescriptor?) = FontMapping<FontBoxFont>(font, true)

    override fun getCIDFont(baseFont: String?, descriptor: PDFontDescriptor?, info: PDCIDSystemInfo?) =
        CIDFontMapping(null as OpenTypeFont?, font, true)
}
