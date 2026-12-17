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
     */
    fun copies(source: String, output: String, finished: Boolean = false): Boolean? {
        val from = words(source)
        if (from.isEmpty()) return false // only numbers and signs: nothing to tell
        val to = words(output)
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
        val compared = minOf(needed, complete.size)
        val same = (0 until compared).count { complete[it] == from[it] }
        // a short text ends before the words to compare: then its length must match too
        if (finished && complete.size < needed && complete.size != from.size) return false
        return same * 4 >= compared * 3
    }

    /**
     * Words in lower case, without what is between them: letters and digits only. Code blocks have none: they
     * come back as they are in any language ([CodeBlocks]), which says nothing about the text around them.
     */
    internal fun words(text: String): List<String> =
        CodeBlocks.without(text).lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter(String::isNotEmpty)
}
