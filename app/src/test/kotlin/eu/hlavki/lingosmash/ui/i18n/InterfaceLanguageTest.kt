package eu.hlavki.lingosmash.ui.i18n

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which language the window speaks: the system's, or the one chosen in the settings. */
class InterfaceLanguageTest {
    @Test
    fun `they are the website's languages, in its order, then the window's own`() {
        assertEquals(
            listOf("en", "fr", "de", "sk", "cs", "sv", "da", "no") + listOf("zh-Hans", "ja", "ko"),
            InterfaceLanguage.entries.map { it.code },
        )
    }

    @Test
    fun `the system's language is spoken where the window has it, else English`() {
        assertEquals(InterfaceLanguage.SLOVAK, InterfaceLanguage.of(Locale.forLanguageTag("sk-SK")))
        assertEquals(InterfaceLanguage.GERMAN, InterfaceLanguage.of(Locale.forLanguageTag("de-AT")))
        // Bokmål, Nynorsk and plain Norwegian, as the website takes them
        for (tag in listOf("nb-NO", "nn-NO", "no")) {
            assertEquals(InterfaceLanguage.NORWEGIAN, InterfaceLanguage.of(Locale.forLanguageTag(tag)), tag)
        }
        assertEquals(InterfaceLanguage.ENGLISH, InterfaceLanguage.of(Locale.forLanguageTag("pt-BR")))
        assertEquals(InterfaceLanguage.ENGLISH, InterfaceLanguage.of(Locale.ROOT))
    }

    @Test
    fun `Simplified Chinese is spoken where it is read, and Traditional Chinese is not taken for it`() {
        for (tag in listOf("zh-CN", "zh-SG", "zh", "zh-Hans", "zh-Hans-CN", "zh-Hans-HK")) {
            assertEquals(InterfaceLanguage.CHINESE_SIMPLIFIED, InterfaceLanguage.of(Locale.forLanguageTag(tag)), tag)
        }
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW", "zh-Hant-CN")) {
            assertEquals(InterfaceLanguage.ENGLISH, InterfaceLanguage.of(Locale.forLanguageTag(tag)), tag)
        }
        assertEquals(InterfaceLanguage.JAPANESE, InterfaceLanguage.of(Locale.forLanguageTag("ja-JP")))
        assertEquals(InterfaceLanguage.KOREAN, InterfaceLanguage.of(Locale.forLanguageTag("ko-KR")))
    }

    @Test
    fun `a language no font here can draw is not offered, not the system's and not kept from before`() {
        val noJapanese = { language: InterfaceLanguage -> language != InterfaceLanguage.JAPANESE }
        val language = WindowLanguage(chosen = InterfaceLanguage.JAPANESE, system = InterfaceLanguage.JAPANESE, hasFont = noJapanese)
        assertEquals(InterfaceLanguage.entries - InterfaceLanguage.JAPANESE, language.offered)
        assertNull(language.chosen)
        assertEquals(English, language.texts)
        assertEquals(InterfaceLanguage.ENGLISH, language.system)
        // with the font, all of it
        val drawn = WindowLanguage(chosen = InterfaceLanguage.JAPANESE, system = InterfaceLanguage.KOREAN)
        assertEquals(InterfaceLanguage.entries.toList(), drawn.offered)
        assertEquals(Japanese, drawn.texts)
        assertEquals(InterfaceLanguage.KOREAN, drawn.system)
    }

    @Test
    fun `the languages without a font are the ones left out, in the list's order, and none with every font`() {
        val eastAsian = listOf(InterfaceLanguage.CHINESE_SIMPLIFIED, InterfaceLanguage.JAPANESE, InterfaceLanguage.KOREAN)
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH, hasFont = { it !in eastAsian })
        assertEquals(eastAsian, language.withoutFont)
        assertEquals(emptyList(), WindowLanguage(system = InterfaceLanguage.ENGLISH).withoutFont)
    }

    @Test
    fun `every language has its name in the window's language`() {
        assertEquals(
            listOf("English", "French", "German", "Slovak", "Czech", "Swedish", "Danish", "Norwegian", "Chinese", "Japanese", "Korean"),
            InterfaceLanguage.entries.map { English.languageName(it.language) },
        )
        assertEquals("čínština", Slovak.languageName(InterfaceLanguage.CHINESE_SIMPLIFIED.language))
    }

    @Test
    fun `Default is the system's language, a choice counts at once and is told, and Default goes back`() {
        val told = mutableListOf<InterfaceLanguage?>()
        val language = WindowLanguage(system = InterfaceLanguage.CZECH, onChosen = { told += it })
        assertNull(language.chosen)
        assertEquals(Czech, language.texts)
        language.choose(InterfaceLanguage.FRENCH)
        assertEquals(InterfaceLanguage.FRENCH, language.current)
        assertEquals(French, language.texts)
        // what is chosen already is not told again
        language.choose(InterfaceLanguage.FRENCH)
        language.choose(null)
        assertEquals(Czech, language.texts)
        assertEquals(listOf(InterfaceLanguage.FRENCH, null), told)
    }

    @Test
    fun `a language chosen before is where the window starts, and one it does not know is Default`() {
        assertEquals(InterfaceLanguage.DANISH, InterfaceLanguage.byCode("da"))
        assertNull(InterfaceLanguage.byCode("pt"))
        assertEquals(Danish, WindowLanguage(InterfaceLanguage.byCode("da"), system = InterfaceLanguage.ENGLISH).texts)
    }
}
