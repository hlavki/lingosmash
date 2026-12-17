package eu.hlavki.lingosmash

/**
 * Whether a translation copies its source back: what the models do with text that already is in the target
 * language (Hy-MT3 asked for Slovak gives Slovak text back word for word). Read while the translation streams,
 * so that the window can stop it after a few words and translate into the second language instead, without a
 * language detector of its own.
 */
object SameLanguage {
    /** Words compared, at most: enough to tell, few enough to decide early. */
    private const val WORDS = 6

    /**
     * True when [output] (the translation so far, or all of it when [finished]) repeats [source], false when it
     * does not, null when it is too early to tell (fewer words than are needed).
     *
     * One word in four may differ: of text that already is in the target the models change a word now and then
     * ("Toto je iba test." came back as "Toto je len test."). A name or a number is not among the words that
     * count when it comes back as it is, unless the text begins with it: it stays what it is in any language,
     * and "Abgesagt: ÖGD Architecture Weekly" is "Zrušené: ÖGD Architecture Weekly" in Slovak, three words of
     * four the same and still a translation.
     */
    fun copies(source: String, output: String, finished: Boolean = false): Boolean? {
        val written = words(source)
        if (written.isEmpty()) return false // only signs: nothing to tell
        val from = written.map(String::lowercase)
        val to = words(output).map(String::lowercase)
        val needed = minOf(WORDS, from.size)
        // the last word of a stream may still grow
        val complete = if (finished) to else to.dropLast(1)
        if (complete.size < needed) {
            if (!finished) {
                // a word that differs already decides
                return if (complete.indices.all { complete[it] == from[it] }) null else false
            }
            if (to.isEmpty()) return false
        }
        // the first word has its capital from where it stands
        val compared = (0 until minOf(needed, complete.size))
            .filter { it == 0 || complete[it] != from[it] || !isNameOrNumber(written[it]) }
        val same = compared.count { complete[it] == from[it] }
        // a short text ends before the words to compare: then its length must match too
        if (finished && complete.size < needed && complete.size != from.size) return false
        return same * 4 >= compared.size * 3
    }

    /**
     * Whether [word] is written as a name or a number is: with a capital or a digit first. That takes every
     * German noun for a name too, and leaves the words between them to tell.
     */
    private fun isNameOrNumber(word: String): Boolean {
        val first = word.codePointAt(0)
        return Character.isUpperCase(first) || Character.isTitleCase(first) || !Character.isLetter(first)
    }

    /**
     * Words as they are written, without what is between them: letters and digits only. Code blocks have none:
     * they come back as they are in any language ([CodeBlocks]), which says nothing about the text around them.
     */
    internal fun words(text: String): List<String> =
        CodeBlocks.without(text).split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotEmpty)
}
