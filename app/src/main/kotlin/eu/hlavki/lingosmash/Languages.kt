package eu.hlavki.lingosmash

import java.util.Locale

data class Language(val code: String, val name: String)

/**
 * The languages of a model, read from a resource with one `code<TAB>English name` line per language.
 *
 * The Hy-MT3 prompt contains only the language name, so codes are matched loosely there. TranslateGemma's
 * prompt contains the code itself ("German (de-AT)"), so only the codes of its table are accepted.
 */
class Languages private constructor(resource: String, private val exactCodes: Boolean) {
    val all: List<Language> = Languages::class.java.getResourceAsStream(resource)!!.bufferedReader(Charsets.UTF_8)
        .useLines { lines -> lines.map { it.split('\t') }.map { (code, name) -> Language(code, name) }.toList() }

    /** The language for a code ("sk", "pt_BR") or an English name ("Slovak"); upper and lower case are the same. */
    fun resolve(input: String): Language =
        find(input) ?: throw usageError("unknown language \"$input\" (see --list-languages)")

    /** The language of [locale] when the model knows it, otherwise English. */
    fun defaultFor(locale: Locale): Language = find(locale.language) ?: resolve("en")

    /** The language for a code or an English name, as [resolve], or null for one the model does not know. */
    fun find(input: String): Language? {
        val code = input.trim().replace('_', '-')
        return byCode(code)
            ?: all.firstOrNull { it.name.equals(input.trim(), ignoreCase = true) }
            // an alias, or the code without its region: "pt-BR" is Portuguese, "sk-SK" Slovak
            ?: if (exactCodes) null else byCode(ALIASES[code.lowercase()] ?: code.substringBefore('-'))
    }

    private fun byCode(code: String): Language? = all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    companion object {
        val HYMT3 = Languages("hymt3-languages.tsv", exactCodes = false)
        val TRANSLATEGEMMA = Languages("translategemma-languages.tsv", exactCodes = true)

        /** Other common spellings of codes in the Hy-MT3 table. */
        private val ALIASES = mapOf(
            "cz" to "cs", "iw" to "he", "no" to "nb", "fil" to "tl", "zh-hant" to "zh-TR", "zh-tw" to "zh-TR",
        )
    }
}
