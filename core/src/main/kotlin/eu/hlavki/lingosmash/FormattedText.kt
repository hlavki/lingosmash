package eu.hlavki.lingosmash

/**
 * A piece of a paragraph: a [text] with its [format], null for the format most of the paragraph has; or, with no
 * [text], a thing that stands between the words (a picture, the number of a footnote), which [format] then is.
 */
class Piece<F : Any>(val text: String?, val format: F?)

/**
 * A paragraph whose formatting is to survive its translation. For the model the formatting is numbered tags in
 * the text: `Pay the <1>full amount</1> within 14 days<2/>.` None is inside another. What a format is, only the
 * caller knows.
 */
class FormattedText<F : Any>(pieces: List<Piece<F>>) {
    val pieces: List<Piece<F>> = pieces.filter { it.text != "" }

    /** The words alone. */
    val plain: String = this.pieces.joinToString("") { it.text.orEmpty() }

    /** What has a tag, in order: the first has the number [first]. */
    private val tags = this.pieces.filter { it.format != null }

    /** The first tag's number: 1, or after the highest in a text that has such tags of its own. */
    private val first = 1 + (TAG.findAll(plain).maxOfOrNull { it.groupValues[2].toInt() } ?: 0)

    val isFormatted: Boolean get() = tags.isNotEmpty()

    /** The text with its tags, for the model. */
    val tagged: String = buildString {
        var number = first
        for (piece in this@FormattedText.pieces) when {
            piece.format == null -> append(piece.text)
            piece.text == null -> append("<${number++}/>")
            else -> append("<$number>${piece.text}</${number++}>")
        }
    }

    /**
     * The model's [answer] to [tagged] as pieces, or null when it does not have every tag once and in one piece.
     * Where its words are those of [translation], made without tags, they get that one's spaces: around a tag the
     * model is careless with them.
     */
    fun read(answer: String, translation: String): List<Piece<F>>? {
        val read = mutableListOf<Piece<F>>()
        val missing = tags.toMutableSet()
        var open: Piece<F>? = null
        var from = 0
        for (match in TAG.findAll(answer)) {
            val (closing, number, single) = match.destructured
            // not a tag of ours: the text's own
            val tag = tags.getOrNull(number.toInt() - first) ?: continue
            val before = answer.substring(from, match.range.first)
            from = match.range.last + 1
            when {
                closing.isNotEmpty() -> {
                    if (tag !== open || before.isBlank() || single.isNotEmpty()) return null
                    read += Piece(before, tag.format)
                    open = null
                }

                open != null || !missing.remove(tag) || single.isEmpty() != (tag.text != null) -> return null
                else -> {
                    read += Piece(before, null)
                    if (tag.text == null) read += tag else open = tag
                }
            }
        }
        if (open != null || missing.isNotEmpty()) return null
        read += Piece(answer.substring(from), null)
        return spacedAs(translation, read.filter { it.text != "" })
    }

    /** The [translation] made without tags, all in one format; what stood between the words comes after them. */
    fun unformatted(translation: String): List<Piece<F>> = listOf(Piece<F>(translation, null)) + pieces.filter { it.text == null }

    private fun spacedAs(translation: String, read: List<Piece<F>>): List<Piece<F>> {
        fun String.words() = filterNot(Char::isWhitespace)
        if (read.joinToString("") { it.text.orEmpty() }.words() != translation.words()) return read
        var at = 0
        return read.mapIndexed { i, piece ->
            val text = piece.text ?: return@mapIndexed piece
            // a space between two pieces is the first one's when the model wrote it there, or when the next is formatted
            val nextIsFormatted = piece.format == null && read.getOrNull(i + 1)?.text != null
            val spaces = maxOf(text.length - text.trimEnd().length, if (nextIsFormatted) 1 else 0)
            val start = at
            var left = text.words().length
            while (at < translation.length && left > 0) if (!translation[at++].isWhitespace()) left--
            val end = at
            while (at < translation.length && at - end < spaces && translation[at].isWhitespace()) at++
            // a thing with a space on both sides keeps both: without it, the translation has one
            val lostSpace = read.getOrNull(i - 1)?.text == null && read.getOrNull(i - 2)?.text?.last()?.isWhitespace() == true &&
                    text.first().isWhitespace() && !translation.startsWith(' ', start)
            Piece((if (lostSpace) " " else "") + translation.substring(start, at), piece.format)
        }.filter { it.text != "" }
    }

    private fun String.startsWith(char: Char, at: Int) = getOrNull(at) == char

    private companion object {
        val TAG = Regex("""<(/?)(\d{1,6})(/?)>""")
    }
}

/**
 * The translation of a [FormattedText]: its [pieces], and whether the formatting is where it was
 * ([formatKept]) or the model lost it. [complete] is false when the token limit cut the answer short.
 */
class FormattedTranslation<F : Any>(val pieces: List<Piece<F>>, val formatKept: Boolean, val complete: Boolean)
