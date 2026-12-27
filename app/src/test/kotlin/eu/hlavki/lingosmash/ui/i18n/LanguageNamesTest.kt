package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.ui.languagesFound
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The names of the models' languages in the window's languages, and the lists that show them. */
class LanguageNamesTest {
    @Test
    fun `every language of both models has a name in every table`() {
        val codes = (Languages.HYMT3.all + Languages.TRANSLATEGEMMA.all).map { it.code }.toSet()
        for (language in InterfaceLanguage.entries - InterfaceLanguage.ENGLISH) {
            val table = javaClass.getResourceAsStream("language-names-${language.code}.tsv")!!.bufferedReader().readLines()
                .filter { it.isNotBlank() }.associate { line -> line.substringBefore('\t') to line.substringAfter('\t') }
            val missing = codes.filter { table[it].isNullOrBlank() }
            // a language added to a model's table: run app/scripts/LanguageNames.java again
            assertTrue(missing.isEmpty(), "${language.name} has no name for ${missing.joinToString()}")
        }
    }

    @Test
    fun `a name stands small in a sentence and with a capital in a list, and English keeps the model's`() {
        val german = Languages.HYMT3.resolve("de")
        assertEquals("nemčina", Slovak.languageName(german))
        assertEquals("Nemčina", Slovak.languageTitle(german))
        assertEquals("Deutsch", German.languageTitle(german))
        assertEquals("allemand", French.languageName(german))
        assertEquals("tysk", Norwegian.languageName(german))
        assertEquals(german.name, English.languageName(german))
    }

    @Test
    fun `Hy-MT3's Traditional Chinese has its name, not that of its code, which says Turkey`() {
        val traditional = Languages.HYMT3.resolve("zh-Hant")
        assertEquals("zh-TR", traditional.code)
        assertEquals("čínština (tradičné)", Slovak.languageName(traditional))
        assertEquals("Chinesisch (Traditionell)", German.languageName(traditional))
    }

    @Test
    fun `Chinese, Japanese and Korean name the languages too, and their lists find a name by its first letters`() {
        val traditional = Languages.HYMT3.resolve("zh-Hant")
        assertEquals("中文（繁体）", ChineseSimplified.languageTitle(traditional))
        assertEquals("中国語（繁体字）", Japanese.languageTitle(traditional))
        assertEquals("중국어 (번체)", Korean.languageTitle(traditional))
        // (not the whole 德语: 库尔德语, Kurdish, ends in it)
        for ((texts, typed) in listOf(ChineseSimplified to "匈牙", Japanese to "ハンガ", Korean to "헝가")) {
            assertEquals(listOf("hu"), languagesFound(Languages.HYMT3, texts, typed).map { it.code }, typed)
            assertEquals(listOf("hu"), languagesFound(Languages.HYMT3, texts, "Hungarian").map { it.code }, typed)
        }
    }

    @Test
    fun `a list finds names without their accents and by their English, and sorts an accent by its letter`() {
        assertEquals(listOf("cs"), languagesFound(Languages.HYMT3, Slovak, "cestina").map { it.code })
        assertEquals(listOf("de"), languagesFound(Languages.HYMT3, Slovak, "German").map { it.code })
        assertEquals(listOf("de"), languagesFound(Languages.HYMT3, Slovak, "de").map { it.code })
        val names = languagesFound(Languages.HYMT3, Slovak, "").map { Slovak.languageTitle(it) }
        assertTrue(names.indexOf("Čeština") in names.indexOf("Cebuánčina") + 1..<names.indexOf("Dánčina"), names.toString())
        assertEquals("Afrikánčina", names.first())
    }
}
