package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import eu.hlavki.lingosmash.Languages
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

/** The behaviour of the window without the window: typing, pausing, changing one's mind. */
class TranslatorModelTest {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val languages = Languages.HYMT3
    private val slovak = languages.resolve("sk")
    private val german = languages.resolve("de")

    @AfterTest
    fun stop() = scope.cancel()

    private fun model(engine: Engine, typingPause: Long = 100) =
        TranslatorModel(engine, languages, needsSource = false, scope, typingPause).also { it.chooseTarget(slovak) }

    /** Waits until [condition] holds; the model works on other threads. */
    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("timed out waiting for: $what")
            Thread.sleep(5)
        }
    }

    @Test
    fun `a text is translated once the typing has paused`() {
        val engine = FakeEngine()
        val model = model(engine)
        for (soFar in listOf("G", "Go", "Good", "Good morning")) model.edit(soFar)
        await("the translation") { model.translation == "[sk] Good morning" && !model.busy }
        assertEquals(listOf("sk:Good morning"), engine.requests, "only the last of the quick edits is translated")
        assertFalse(model.failed)
        assertContains(model.note, "tokens/s")
    }

    @Test
    fun `text already in the target goes into the second language, and the copy is stopped early`() {
        val engine = FakeEngine(pausePerWord = 30, already = setOf("sk"))
        val model = model(engine)
        val text = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť a nová sála ešte nie je hotová."
        model.replace(text)
        await("the English translation") { model.translation == "[en] $text" && !model.busy }
        assertEquals(listOf("sk:$text", "en:$text"), engine.requests)
        assertEquals("en", model.redirected?.code)
        assertContains(model.note, "Already Slovak, so English")
        // the copy never showed: what was shown came from the English translation only
        assertEquals(slovak, model.target, "the chosen target stays")
        // a text in another language goes into the target as usual
        val other = FakeEngine(already = setOf("de"))
        val plain = model(other)
        plain.replace("Good morning, how are you today?")
        await("the Slovak translation") { plain.translation == "[sk] Good morning, how are you today?" }
        assertEquals(null, plain.redirected)
    }

    @Test
    fun `a short text decides when it ends, and another second language translates again`() {
        val engine = FakeEngine(already = setOf("sk"))
        val model = model(engine)
        model.replace("Ďakujem.")
        await("the English translation") { model.translation == "[en] Ďakujem." }
        model.chooseSecond(german)
        await("the German translation") { model.translation == "[de] Ďakujem." }
        assertEquals("de", model.second?.code)
        // the second language of a target of English is not English
        model.chooseTarget(languages.resolve("en"))
        assertEquals("de", model.secondFor(languages.resolve("en"))?.code)
        assertEquals("en", TranslatorModel(engine, languages, needsSource = false, scope).secondFor(slovak)?.code)
    }

    @Test
    fun `with a model that is told the source, source = target goes into the second language at once`() {
        val engine = FakeEngine()
        val gemma = Languages.TRANSLATEGEMMA
        val model = TranslatorModel(engine, gemma, needsSource = true, scope, 0).also {
            it.chooseTarget(gemma.resolve("sk"))
            it.chooseSource(gemma.resolve("sk"))
        }
        model.replace("Dobrý deň")
        await("the English translation") { model.translation == "[en] Dobrý deň" }
        assertTrue(engine.requests.none { it.startsWith("sk:") })
    }

    @Test
    fun `a pasted text is translated at once`() {
        val engine = FakeEngine()
        val model = model(engine, typingPause = 60_000)
        model.replace("Thank you")
        await("the translation") { model.translation == "[sk] Thank you" }
    }

    @Test
    fun `a new text gives up the translation that is under way`() {
        val engine = FakeEngine(pausePerWord = 40)
        val model = model(engine)
        model.replace("one two three four five six seven eight nine ten")
        await("the first words") { model.translation.startsWith("[sk] one") }
        assertTrue(model.busy)
        model.replace("Hello")
        await("the second translation") { model.translation == "[sk] Hello" && !model.busy }
        assertEquals(listOf("sk:one two three four five six seven eight nine ten", "sk:Hello"), engine.requests)
        Thread.sleep(200) // the first one must not come back
        assertEquals("[sk] Hello", model.translation)
    }

    @Test
    fun `another target language translates the same text again`() {
        val engine = FakeEngine()
        val model = model(engine)
        model.replace("Good morning")
        await("the first translation") { model.translation == "[sk] Good morning" }
        model.chooseTarget(german)
        await("the second translation") { model.translation == "[de] Good morning" }
        assertEquals(german, model.target)
    }

    @Test
    fun `an empty text clears the translation and asks for nothing`() {
        val engine = FakeEngine()
        val model = model(engine)
        model.replace("Good morning")
        await("the translation") { model.translation.isNotEmpty() && !model.busy }
        model.edit("   ")
        assertEquals("", model.translation)
        assertEquals("", model.note)
        assertFalse(model.busy)
        Thread.sleep(250)
        assertEquals(1, engine.requests.size)
    }

    @Test
    fun `a failure is shown instead of a speed`() {
        val model = model(FakeEngine(failure = "the paragraph is too long for the context"))
        model.replace("Good morning")
        await("the failure") { model.failed && !model.busy }
        assertEquals("the paragraph is too long for the context", model.note)
        assertEquals("", model.translation)
    }

    @Test
    fun `the target language chosen last is the target again, and a choice is told to be remembered`() {
        val chosen = mutableListOf<String>()
        val model = TranslatorModel(
            FakeEngine(),
            Languages.HYMT3,
            needsSource = false,
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            typingPause = 0,
            remembered = "de",
            onTargetChosen = { chosen += it.code },
        )
        kotlin.test.assertEquals("de", model.target.code)
        model.chooseTarget(Languages.HYMT3.resolve("sk"))
        kotlin.test.assertEquals(listOf("sk"), chosen)
        // a code the model's table does not have (one of another model): the system's language
        val other = TranslatorModel(
            FakeEngine(),
            Languages.HYMT3,
            needsSource = false,
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            remembered = "xx-no-such"
        )
        kotlin.test.assertEquals(Languages.HYMT3.defaultFor(java.util.Locale.getDefault()), other.target)
    }
}
