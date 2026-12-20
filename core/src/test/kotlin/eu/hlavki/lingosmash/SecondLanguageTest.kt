package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Where a text goes that may already be in the target: the rule the window and the server share. */
class SecondLanguageTest {
    private val slovak = Languages.HYMT3.resolve("sk")
    private val english = Languages.HYMT3.resolve("en")
    private val german = Languages.HYMT3.resolve("de")

    @Test
    fun `a source that is the target goes into the second language at once, unwatched`() {
        val route = SecondLanguage(slovak, slovak, english, needsSource = false)
        assertEquals(english, route.first)
        assertFalse(route.watched)
        assertEquals(slovak, route.textWasIn(route.first), "it was in the target, as its source said")
    }

    @Test
    fun `a text whose source the model detects is watched, and a copy goes into the second language`() {
        val route = SecondLanguage(null, slovak, english, needsSource = false)
        assertEquals(slovak, route.first)
        assertTrue(route.watched)
        assertEquals(english, route.afterCopy)
        assertEquals(slovak, route.textWasIn(route.afterCopy), "a copy says the text was in the target")
        assertNull(route.textWasIn(route.first), "a translation says nothing: the model is to be asked")
    }

    @Test
    fun `a source given to a model that detects it is believed, one given to a model that needs it is not`() {
        assertFalse(SecondLanguage(german, slovak, english, needsSource = false).watched, "a copy is the model's mistake")
        assertTrue(SecondLanguage(german, slovak, english, needsSource = true).watched, "the source may be only a default")
    }

    @Test
    fun `without a second language, or with the target as the second, the text goes into the target unwatched`() {
        for (second in listOf(null, slovak)) {
            val route = SecondLanguage(slovak, slovak, second, needsSource = false)
            assertEquals(slovak, route.first)
            assertFalse(route.watched)
            assertFailsWith<IllegalStateException> { route.afterCopy }
        }
        assertFalse(SecondLanguage(null, slovak, null, needsSource = false).watched)
    }
}
