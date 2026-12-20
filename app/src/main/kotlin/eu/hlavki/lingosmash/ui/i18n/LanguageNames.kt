package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/**
 * The names of the models' languages in the window's language of [code], from `language-names-<code>.tsv`, which
 * `app/scripts/LanguageNames.java` makes from the JDK's CLDR data. The window does not ask the JDK itself: the
 * runtime of a distribution is linked without that data. The table is read when a name is first asked for.
 */
internal class LanguageNames(private val code: String) {
    private val names: Map<String, String> by lazy {
        val table = LanguageNames::class.java.getResourceAsStream("language-names-$code.tsv")
            ?: error("language-names-$code.tsv is not in the window's jar")
        table.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { it.isNotBlank() }.map { it.split('\t', limit = 2) }.associate { (code, name) -> code to name }
        }
    }

    /** The name of [language] as it stands in a sentence; the model's English name for one the table lacks. */
    fun of(language: Language): String = names[language.code] ?: language.name
}
