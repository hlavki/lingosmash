package eu.hlavki.lingosmash.ui.i18n

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which language the window speaks: the system's, or the one chosen in the settings. */
class InterfaceLanguageTest {
    @Test
    fun `they are the website's languages, in its order`() {
        assertEquals(listOf("en", "fr", "de", "sk", "cs", "sv", "da", "no"), InterfaceLanguage.entries.map { it.code })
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
