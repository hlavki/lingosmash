package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every text of every language the window speaks. The tests run over the members of [Texts], so that a text added
 * there is covered without a new test.
 */
class TextsTest {
    /** The members that give a text: all but the decimal separator, and not Kotlin's static helpers for default arguments. */
    private val texts: List<Method> = Texts::class.java.methods
        .filter { it.returnType == String::class.java && !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        .sortedBy { it.name }

    /** A value for a parameter of [type], one that can be found again in the text: the [index]th. */
    private fun argument(type: Class<*>, index: Int): Any = when (type) {
        String::class.java -> "«$index»"
        Int::class.javaPrimitiveType -> 7
        Long::class.javaPrimitiveType -> 42L
        Double::class.javaPrimitiveType, Double::class.javaObjectType -> 12.5
        Boolean::class.javaPrimitiveType -> true
        Language::class.java -> Language("de", "German")
        else -> error("no value for a parameter of $type")
    }

    private fun Method.wordedIn(language: InterfaceLanguage): Pair<String, List<Any>> {
        val arguments = parameterTypes.mapIndexed { i, type -> argument(type, i) }
        return invoke(language.texts, *arguments.toTypedArray()) as String to arguments
    }

    @Test
    fun `every language has every text, none blank, each with what is put into it`() {
        for (language in InterfaceLanguage.entries) {
            for (member in texts) {
                val (text, arguments) = member.wordedIn(language)
                val where = "${language.name}: ${member.name}"
                assertTrue(text.isNotBlank(), "$where is blank")
                for (argument in arguments.filterIsInstance<String>()) assertContains(text, argument, message = where)
            }
        }
    }

    @Test
    fun `the other languages translate the English, and do not copy it`() {
        val fixed = texts.filter { it.parameterCount == 0 }
        for (language in InterfaceLanguage.entries - InterfaceLanguage.ENGLISH) {
            // a few words are the same in English, as Menu in French and Danish, or Disk in Swedish
            val same = fixed.filter { it.wordedIn(language).first == it.wordedIn(InterfaceLanguage.ENGLISH).first }.map { it.name }
            assertTrue(same.size <= 3, "${language.name} has the English of ${same.joinToString()}")
        }
    }

    /** The texts of Chinese, Japanese and Korean with the values put into them taken out again, by the member's name. */
    private fun eastAsian(language: InterfaceLanguage): Map<String, String> = texts
        // a language's name comes from its table, a time and a speed from their own members, and a size reads the same
        .filter { it.name !in setOf("languageName", "timeAndSpeed", "gigabytes", "gibibytes", "megabytesPerSecond") }
        .associate { member -> member.name to member.wordedIn(language).first.replace(Regex("«\\d+»"), "X") }

    private val letters = mapOf(
        InterfaceLanguage.CHINESE_SIMPLIFIED to Regex("\\p{IsHan}"),
        InterfaceLanguage.JAPANESE to Regex("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}]"),
        InterfaceLanguage.KOREAN to Regex("\\p{IsHangul}"),
    )

    @Test
    fun `every Chinese, Japanese and Korean text is in the language's letters, and in no other's`() {
        // The old national character sets tell the scripts apart: GB 2312 has no traditional characters, Shift JIS
        // no simplified ones, and EUC-KR no letters but Korean's and the hanja nobody writes in an interface.
        val sets = mapOf(
            InterfaceLanguage.CHINESE_SIMPLIFIED to "GB2312", InterfaceLanguage.JAPANESE to "Shift_JIS", InterfaceLanguage.KOREAN to "EUC-KR",
        )
        for ((language, own) in letters) {
            val set = Charset.forName(sets.getValue(language)).newEncoder()
            for ((name, text) in eastAsian(language)) {
                // N / M needs no word
                if (name !in setOf("doneOf", "downloaded")) assertTrue(own.containsMatchIn(text), "${language.name}: $name is not translated: $text")
                val foreign = text.filter { it.isLetter() && !set.canEncode(it) }
                assertEquals("", foreign, "${language.name}: $name has letters of another script: $text")
                if (language != InterfaceLanguage.JAPANESE) {
                    assertFalse(Regex("[\\p{IsHiragana}\\p{IsKatakana}]").containsMatchIn(text), "${language.name}: $name has kana: $text")
                }
                if (language == InterfaceLanguage.KOREAN) assertFalse(Regex("\\p{IsHan}").containsMatchIn(text), "$name has hanja: $text")
            }
        }
    }

    @Test
    fun `Chinese and Japanese have their full-width punctuation, Korean the Latin one`() {
        val east = "[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}ー]"
        val narrow = Regex("$east\\s*[,;:!?()]|[,;:!?()]\\s*$east|$east\\.(?![a-z])|\\s[，。：？（）、]|[，。：？（）、]\\s")
        val wide = Regex("[，。：？（）、]")
        for ((language, _) in letters) {
            val wrong = if (language == InterfaceLanguage.KOREAN) wide else narrow
            for ((name, text) in eastAsian(language)) {
                assertFalse(wrong.containsMatchIn(text), "${language.name}: $name has another language's punctuation: $text")
            }
        }
    }

    @Test
    fun `sentences stand together as the language writes them`() {
        assertEquals("One. Two.", English.sentences(English.sentence("One"), null, "Two."))
        assertEquals("更新失败：X。当前仍是 LingoSmash 1。", ChineseSimplified.run { sentences(sentence(updateFailed("X")), stillThisVersion("1")) })
        assertEquals("更新は見つかりませんでした。", Japanese.sentence(Japanese.noUpdateFound))
        assertEquals("업데이트 실패: X. 현재 버전은 여전히 LingoSmash 1입니다.", Korean.run { sentences(sentence(updateFailed("X")), stillThisVersion("1")) })
    }

    @Test
    fun `Chinese, Japanese and Korean count and measure with their own units`() {
        val measured = listOf(ChineseSimplified, Japanese, Korean).map {
            listOf(it.characters(1), it.timeAndSpeed(it.seconds(1.26), it.tokensPerSecond(19.84, digits = 1), complete = true), it.gigabytes(5_145_531_232))
        }
        assertEquals(
            listOf(
                listOf("1 个字符", "1.3 秒，19.8 token/秒", "5.1 GB"),
                listOf("1文字", "1.3秒、19.8トークン/秒", "5.1 GB"),
                listOf("1자", "1.3초, 19.8토큰/초", "5.1 GB"),
            ),
            measured,
        )
        assertEquals("1.3 秒，2 token/秒（达到 token 上限，译文被截断）", ChineseSimplified.timeAndSpeed("1.3 秒", "2 token/秒", complete = false))
        assertEquals("1.3 s, 2 tokens/s (cut short at the token limit)", English.timeAndSpeed("1.3 s", "2 tokens/s", complete = false))
        assertEquals("在本机上运行流畅，约 17 token/秒", ChineseSimplified.runsWellHere(17.2))
    }

    @Test
    fun `numbers have the language's decimal separator and units`() {
        assertEquals("1.3 s", English.seconds(1.26))
        assertEquals("1,3 s", Slovak.seconds(1.26))
        assertEquals("5.1 GB", English.gigabytes(5_145_531_232))
        assertEquals("5,1 GB", German.gigabytes(5_145_531_232))
        assertEquals("5,1 Go", French.gigabytes(5_145_531_232))
        assertEquals("70 MB/s", English.megabytesPerSecond(70.2e6))
        assertEquals("19,8 tokenov/s", Slovak.tokensPerSecond(19.8, digits = 1))
    }

    @Test
    fun `a slow model's few tokens are counted with their plurals`() {
        assertEquals(listOf("1 token/s", "2 tokens/s"), listOf(1.2, 2.0).map { English.tokensPerSecond(it) })
        assertEquals(listOf("1 token/s", "3 tokeny/s", "5 tokenov/s"), listOf(1.2, 3.0, 5.0).map { Slovak.tokensPerSecond(it) })
        assertEquals(listOf("1 token/s", "3 tokeny/s", "5 tokenů/s"), listOf(1.2, 3.0, 5.0).map { Czech.tokensPerSecond(it) })
        assertEquals("1 jeton/s", French.tokensPerSecond(1.2))
    }

    @Test
    fun `Slovak and Czech count characters with their plurals`() {
        assertEquals(listOf("1 znak", "3 znaky", "5 znakov", "0 znakov"), listOf(1, 3, 5, 0).map(Slovak::characters))
        assertEquals(listOf("1 znak", "4 znaky", "12 znaků"), listOf(1, 4, 12).map(Czech::characters))
        assertEquals(listOf("1 caractère", "2 caractères"), listOf(1, 2).map(French::characters))
    }
}
