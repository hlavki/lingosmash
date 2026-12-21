package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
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
