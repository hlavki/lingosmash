package eu.hlavki.lingosmash

import java.text.Normalizer
import java.util.Locale

/** A word or a few of the source language, and the [translation] the user wants for them. */
class Term(val text: String, val translation: String)

/**
 * The user's own terms, for one direction of translation. Only those that are in a text go to the model with it
 * ([termsIn]): given all of them, a text without any came out in other words (docs/research/glossary.md).
 *
 * The terms are the user's text, as what is translated is: nothing logs or prints them, only how many there are.
 */
class Glossary(terms: List<Term>) {
    private class Entry(val term: Term, val words: List<String>)

    private val entries = terms.map { Entry(it, wordsOf(it.text)) }.filter { it.words.isNotEmpty() }

    /** How many terms there are. */
    val size: Int get() = entries.size

    /**
     * The terms that are in [text], in the glossary's order: their words stand in it one after the other, whatever
     * their endings ([isFormOf]). A term inside a longer one (*notice* in *notice period*) is not there by itself.
     */
    fun termsIn(text: String): List<Term> {
        val words = wordsOf(text)
        val places = entries.associateWith { it.placesIn(words) }.filterValues { it.isNotEmpty() }
        return places.filter { (entry, own) ->
            val longer = places.filterKeys { it.words.size > entry.words.size }.values.flatten()
            own.any { place -> longer.none { place.first >= it.first && place.last <= it.last } }
        }.keys.map { it.term }
    }

    private fun Entry.placesIn(text: List<String>): List<IntRange> = (0..text.size - words.size)
        .filter { from -> words.indices.all { isFormOf(words[it], text[from + it]) } }
        .map { it until it + words.size }

    companion object {
        /** Whether [text] has a word, by which a term is found. */
        fun hasWords(text: String): Boolean = WORD.containsMatchIn(text)

        /** The scripts that write no spaces between words. */
        private const val UNSPACED = """\p{IsHan}\p{IsHiragana}\p{IsKatakana}\p{IsThai}\p{IsLao}\p{IsKhmer}\p{IsMyanmar}"""

        /** A word: letters and digits together, or one character of an [UNSPACED] script: there a term is found by its characters. */
        private val WORD = Regex("""[$UNSPACED]|[\p{L}\p{M}\p{N}&&[^$UNSPACED]]+""")

        /**
         * Accents and umlauts, which an ending can change: *lehota*, *lehôt*; *Vertrag*, *Verträge*. Not the vowel signs of
         * other scripts, nor the breve, which makes the Cyrillic й another letter.
         */
        private val ACCENTS = Regex("[\u0300-\u0305\u0307-\u036F]")

        /** Without accents, Latin and Cyrillic: an ending puts a vowel in a vowel's place, *leas-e* is not *leas-t*. */
        private const val VOWELS = "aeiouyаеиоуыэюя"

        /** What all forms of a word have in common at least, in letters: *cen-a*, *cen-y*. */
        private const val STEM = 3

        /** The longest ending a form may have in place of the term's: *nájomc-a*, *nájomc-ovia*. */
        private const val ENDING = 4

        private fun wordsOf(text: String): List<String> = WORD.findAll(text).map { found ->
            val letters = Normalizer.normalize(found.value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            Normalizer.normalize(letters.replace(ACCENTS, ""), Normalizer.Form.NFC)
        }.toList()

        /**
         * Whether [word] can be [term] with another ending. The term gives up its last letter at most, so that
         * *nájomca* is *nájomcovia* and not *nájomné*, or the vowel before it as well (*zamestnan-ec*,
         * *zamestnan-ca*). In a vowel's place comes a vowel. The word may add four letters, and no more than the two have
         * in common. The table of what is found and what only looks alike is GlossaryTest's.
         */
        private fun isFormOf(term: String, word: String): Boolean {
            if (term == word) return true
            if (term.any(Char::isDigit) || word.any(Char::isDigit)) return false
            val stem = term.commonPrefixWith(word)
            if (stem.length < STEM) return false
            val lost = term.substring(stem.length)
            val ending = word.substring(stem.length)
            return when (lost.length) {
                0 -> ending.length <= minOf(ENDING, stem.length)
                // the last letter just gone is a form of a longer word only: else every "not" is a "note"
                1 -> if (ending.isEmpty()) stem.length > STEM
                else ending.length <= minOf(ENDING, stem.length) && (lost[0] !in VOWELS || ending[0] in VOWELS)
                2 -> ending.length <= ENDING && ending.startsWith(lost[1])
                else -> false
            }
        }
    }
}
