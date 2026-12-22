package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.Piece

/** What the model translates as one text: a paragraph, or what is between two tabs of it. */
internal class Passage private constructor(
    private val before: List<Inline>,
    private val after: List<Inline>,
    /** The format most of the passage has: its words need no tag. */
    private val base: Format,
    val text: FormattedText<Inline>,
    /** What stays as it is and has words the model reads: the fields. */
    private val fields: List<Kept>,
) {
    fun inlines(translation: FormattedTranslation<Inline>): List<Inline> = before + translation.pieces.flatMap { piece ->
        when (val format = piece.format) {
            is Kept, is Tab -> listOf(format)
            is Words? -> {
                val words = Words(writable(piece.text!!), format?.format ?: base)
                if (translation.formatKept) listOf(words) else withFields(words)
            }
        }
    } + after

    /**
     * The model lost the tags, and [words] have the fields' words among the others: a page number would be the same on
     * every page. Where they are as they were, the field is put back; one whose words were translated stays words.
     */
    private fun withFields(words: Words): List<Inline> {
        val inlines = mutableListOf<Inline>()
        var from = 0
        for (field in fields) {
            val shown = Regex("""(?<![\p{L}\p{N}])${Regex.escape(field.shown.trim())}(?![\p{L}\p{N}])""")
            val place = shown.find(words.text, from)?.range ?: continue
            if (place.first > from) inlines += Words(words.text.substring(from, place.first), words.format)
            inlines += field
            from = place.last + 1
        }
        if (from < words.text.length) inlines += Words(words.text.substring(from), words.format)
        return inlines
    }

    /** What XML can hold of an answer: one control character, and Word opens nothing of the file. A line break the passage did not have is the model's. */
    private fun writable(answer: String): String {
        val lines = '\n' in text.plain
        return answer.map { if (it == '\t' || (it == '\n' && !lines)) ' ' else it }
            .filter { it == '\n' || (it >= ' ' && it != '\uFFFE' && it != '\uFFFF') }.joinToString("")
    }

    companion object {
        /** The passage in [inlines], none of which is a [Tab]; null when nothing in it is to be translated. */
        fun of(inlines: List<Inline>): Passage? {
            fun Inline.isRead() = if (this is Kept) shown.any(Char::isLetter) else this is Words && text.isNotBlank()
            val between = inlines.filterNot { it is Kept && it.place != Place.BETWEEN_WORDS }
            val words = between.filterIsInstance<Words>().filter { it.text.isNotBlank() }
            if (!isTranslatable(words.joinToString("") { it.text })) return null

            // the format of the most letters; not a link, which would be the whole text when the model loses the tags
            val lookingTheSame = words.groupBy { it.format.key }.values.sortedByDescending { same -> same.sumOf { it.text.length } }
            val base = (lookingTheSame.firstOrNull { !it.first().format.isLink } ?: lookingTheSame.first()).first().format

            val first = between.indexOfFirst(Inline::isRead)
            val last = between.indexOfLast(Inline::isRead)
            fun space(at: Int, of: (String) -> String) = listOfNotNull((between[at] as? Words)?.let { Words(of(it.text), it.format) })
            return Passage(
                before = inlines.filter { it is Kept && it.place == Place.BEFORE } + between.subList(0, first) +
                        space(first) { it.takeWhile(Char::isWhitespace) },
                after = space(last) { it.takeLastWhile(Char::isWhitespace) } + between.drop(last + 1) +
                        inlines.filter { it is Kept && it.place == Place.AFTER },
                base = base,
                text = FormattedText(pieces(joined(between.subList(first, last + 1)), base)),
                fields = between.subList(first, last + 1).filterIsInstance<Kept>().filter { it.shown.isNotBlank() },
            )
        }

        /** [inlines] with neighbours that look the same as one, also with a space between them. */
        private fun joined(inlines: List<Inline>): List<Inline> = inlines.fold(mutableListOf()) { joined, inline ->
            val last = joined.lastOrNull() as? Words
            val beforeLast = joined.getOrNull(joined.size - 2) as? Words
            if (inline is Words && last != null && inline.format.key == last.format.key) {
                joined[joined.lastIndex] = Words(last.text + inline.text, last.format)
            } else if (inline is Words && last != null && last.text.isBlank() && inline.format.key == beforeLast?.format?.key) {
                joined.removeLast()
                joined[joined.lastIndex] = Words(beforeLast.text + last.text + inline.text, beforeLast.format)
            } else {
                joined += inline
            }
            joined
        }

        /** [inlines] for the model: only words have a format, not the spaces around them, and there is none at either end. */
        private fun pieces(inlines: List<Inline>, base: Format): List<Piece<Inline>> = inlines.flatMap { inline ->
            if (inline !is Words) return@flatMap listOf(Piece<Inline>((inline as? Kept)?.shown?.ifBlank { null }, inline))
            val words = inline.text.trim()
            val from = inline.text.indexOf(words)
            listOf(
                Piece<Inline>(inline.text.substring(0, from), null),
                Piece<Inline>(words, inline.takeUnless { it.format.key == base.key }),
                Piece<Inline>(inline.text.substring(from + words.length), null),
            )
        }.filter { it.text != "" }.dropWhile { it.text?.isBlank() == true }.dropLastWhile { it.text?.isBlank() == true }

        /** Not a number, a date in figures, an address on the web or an e-mail address. */
        private fun isTranslatable(text: String) = text.any(Char::isLetter) && !ADDRESS.matches(text.trim())

        private val ADDRESS = Regex("""(?:https?://|www\.)\S+|\S+@\S+\.\S+""")
    }
}
