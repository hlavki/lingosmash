package eu.hlavki.lingosmash.server

/** A language of a model: its code ("de", "pt-BR") and English name. */
data class Language(val code: String, val name: String)

/**
 * The languages of a model, from the app's tables (`hymt3-languages.tsv` and `translategemma-languages.tsv` in
 * `app/src/main/resources/eu/hlavki/lingosmash`, which the build puts into the server's jar): one
 * `code<TAB>English name` line each.
 */
class Languages private constructor(resource: String, private val exactCodes: Boolean) {
    val all: List<Language> = Languages::class.java.getResourceAsStream("/eu/hlavki/lingosmash/$resource")!!
        .bufferedReader(Charsets.UTF_8)
        .useLines { lines -> lines.filter { it.isNotBlank() }.map { it.split('\t') }.map { (code, name) -> Language(code, name) }.toList() }

    /**
     * The language for a code or an English name, upper and lower case alike; for Hy-MT3 also a code with a
     * region the table does not have ("sk-SK"). Null for a language the model does not know.
     */
    fun find(input: String): Language? {
        val wanted = input.trim()
        val code = wanted.replace('_', '-')
        return byCode(code)
            ?: all.firstOrNull { it.name.equals(wanted, ignoreCase = true) }
            ?: if (exactCodes) null else byCode(code.substringBefore('-'))
    }

    private fun byCode(code: String) = all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    companion object {
        val HYMT3 = Languages("hymt3-languages.tsv", exactCodes = false)
        val TRANSLATEGEMMA = Languages("translategemma-languages.tsv", exactCodes = true)
    }
}
