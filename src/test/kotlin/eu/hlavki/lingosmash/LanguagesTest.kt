package eu.hlavki.lingosmash

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LanguagesTest {
    private val hymt3 = Languages.HYMT3
    private val gemma = Languages.TRANSLATEGEMMA

    private fun Languages.codeAndName(input: String) = resolve(input).let { "${it.code} ${it.name}" }

    @Test
    fun `the tables are complete`() {
        assertEquals(102, hymt3.all.size)
        assertEquals(581, gemma.all.size)
        for (language in hymt3.all + gemma.all) assertTrue(language.code.isNotBlank() && language.name.isNotBlank())
    }

    @Test
    fun `codes and English names, in any case`() {
        for (input in listOf("sk", "SK", "Slovak", "slovak", " sk ")) assertEquals("sk Slovak", hymt3.codeAndName(input))
        assertEquals("de German", hymt3.codeAndName("German"))
        assertEquals("zh-TR Traditional Chinese", hymt3.codeAndName("zh-tr"))
        assertEquals("kk-Cyrl Cyrillic Kazakh", hymt3.codeAndName("kk_cyrl"))
        assertEquals("ht Haitian Creole", hymt3.codeAndName("haitian creole"))
        assertEquals("sk Slovak", gemma.codeAndName("Slovak"))
        assertEquals("de German", gemma.codeAndName("german"))
        assertEquals("fil-PH Filipino", gemma.codeAndName("Filipino"))
    }

    @Test
    fun `Hy-MT3 ignores a region it does not know and accepts aliases`() {
        assertEquals("sk Slovak", hymt3.codeAndName("sk-SK"))
        assertEquals("sk Slovak", hymt3.codeAndName("sk_SK"))
        assertEquals("pt Portuguese", hymt3.codeAndName("pt-BR"))
        assertEquals("cs Czech", hymt3.codeAndName("cz"))
        assertEquals("he Hebrew", hymt3.codeAndName("iw"))
        assertEquals("nb Norwegian", hymt3.codeAndName("no"))
        assertEquals("tl Filipino", hymt3.codeAndName("fil"))
        assertEquals("zh-TR Traditional Chinese", hymt3.codeAndName("zh-Hant"))
        assertEquals("zh-TR Traditional Chinese", hymt3.codeAndName("zh_TW"))
        assertEquals("zh Chinese", hymt3.codeAndName("zh-CN"))
    }

    @Test
    fun `TranslateGemma accepts only the codes of its table and writes them as the table does`() {
        assertEquals("de-AT German", gemma.codeAndName("de-AT"))
        assertEquals("de-AT German", gemma.codeAndName("de_at"))
        assertEquals("pt-BR Portuguese", gemma.codeAndName("pt-BR"))
        assertEquals("zh-TW Chinese", gemma.codeAndName("zh-tw"))
        for (input in listOf("en-US", "zh-CN", "sk-XX", "cz", "iw", "fil")) {
            assertFailsWith<Failure>(input) { gemma.resolve(input) }
        }
    }

    @Test
    fun `an unknown language is a usage error that points to the list`() {
        for (input in listOf("xx", "Klingon", "", "-", "xx-SK")) {
            val failure = assertFailsWith<Failure>(input) { hymt3.resolve(input) }
            assertEquals(2, failure.exitCode)
            assertContains(failure.message!!, "unknown language \"$input\"")
            assertContains(failure.message!!, "--list-languages")
        }
    }

    @Test
    fun `the default target is the language of the locale, or English`() {
        assertEquals("sk", hymt3.defaultFor(Locale.of("sk", "SK")).code)
        assertEquals("de", gemma.defaultFor(Locale.GERMANY).code)
        assertEquals("nb", hymt3.defaultFor(Locale.of("no", "NO")).code)
        assertEquals("en", hymt3.defaultFor(Locale.ROOT).code)
        assertEquals("en", hymt3.defaultFor(Locale.of("xx")).code)
        assertEquals("en", gemma.defaultFor(Locale.of("xx")).code)
    }
}
