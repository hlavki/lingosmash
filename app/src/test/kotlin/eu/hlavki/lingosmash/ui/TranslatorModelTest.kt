package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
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
        // the next text starts from nothing: where this one went says nothing about it
        model.replace("Dobrý deň, ako sa máte?")
        assertEquals(null, model.redirected)
        assertEquals("", model.note)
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
    fun `another second language chosen while the text is still being translated counts for it`() {
        val engine = FakeEngine(pausePerWord = 40, already = setOf("sk"))
        val model = model(engine)
        val text = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť."
        model.replace(text)
        await("the first English words") { model.translation.startsWith("[en] Schôdza") }
        assertTrue(model.busy)
        model.chooseSecond(german)
        await("the German translation") { model.translation == "[de] $text" && !model.busy }
        assertEquals("de", model.redirected?.code)
        assertContains(model.note, "Already Slovak, so German")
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
    fun `a model that detects the source is told the language the user chose, until they choose to detect again`() {
        val engine = FakeEngine()
        val model = model(engine)
        assertEquals(null, model.source, "detected at the start")
        model.replace("Gift")
        await("the translation") { model.translation == "[sk] Gift" && !model.busy }
        model.chooseSource(german)
        await("the translation again, told the source") { engine.sources.toList() == listOf("detect", "de") && !model.busy }
        assertEquals(german, model.source)
        // the next text is still German: the choice lasts until the user chooses again
        model.replace("Rat")
        await("the next text") { model.translation == "[sk] Rat" && !model.busy }
        assertEquals("de", engine.sources.last())
        model.chooseSource(null)
        await("detected again") { engine.sources.last() == "detect" && !model.busy }
        assertEquals(null, model.source)
    }

    @Test
    fun `a chosen source that is the target goes into the second language at once, without asking for the target`() {
        val engine = FakeEngine(already = setOf("sk"))
        val model = model(engine)
        model.chooseSource(slovak)
        model.replace("Ďakujem za vaše pochopenie.")
        await("the English translation") { model.translation == "[en] Ďakujem za vaše pochopenie." && !model.busy }
        assertEquals(listOf("en:Ďakujem za vaše pochopenie."), engine.requests, "no pass that only finds the copy")
        assertEquals("sk", engine.sources.single())
        assertEquals("en", model.redirected?.code)
        assertContains(model.note, "Already Slovak, so English")
    }

    @Test
    fun `with a chosen source unlike the target a copy is the model's answer, not text already in the target`() {
        // the fake gives everything asked into Slovak back unchanged, as a model does with a name
        val engine = FakeEngine(already = setOf("sk"))
        val model = model(engine)
        model.chooseSource(german)
        val text = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť."
        model.replace(text)
        await("the answer") { model.translation == text && !model.busy }
        assertEquals(listOf("sk:$text"), engine.requests, "nothing asked into the second language")
        assertEquals(null, model.redirected)
        assertFalse("Already" in model.note)
        // TranslateGemma's source may be no more than its start: there a copy still counts
        val gemma = Languages.TRANSLATEGEMMA
        val gemmaEngine = FakeEngine(already = setOf("sk"), needsSource = true)
        val told = TranslatorModel(gemmaEngine, gemma, needsSource = true, scope, 0).also { it.chooseTarget(gemma.resolve("sk")) }
        told.replace(text)
        await("the English translation") { told.translation == "[en] $text" && !told.busy }
        assertEquals("en", told.redirected?.code)
        // and it cannot do without a source
        told.chooseSource(null)
        assertEquals("en", told.source?.code)
    }

    @Test
    fun `the language the model names follows the translation as detected, and goes with the text`() {
        val engine = FakeEngine(pausePerWord = 100, named = german)
        val model = model(engine)
        model.replace("Guten Morgen")
        await("the translation") { model.translation == "[sk] Guten Morgen" && !model.busy }
        await("the language the model named") { model.detected == german }
        assertEquals(listOf("Guten Morgen"), engine.asked, "asked once the translation stood")
        // another text: what was detected was the text before
        model.replace("Hallo")
        assertEquals(null, model.detected)
        await("the next text's language") { model.detected == german && !model.busy }
        // a source the user chose is not detected, and nothing is asked
        model.chooseSource(german)
        await("translated as German") { engine.sources.last() == "de" && model.translation == "[sk] Hallo" && !model.busy }
        Thread.sleep(150)
        assertEquals(null, model.detected)
        assertEquals(listOf("Guten Morgen", "Hallo"), engine.asked)
    }

    @Test
    fun `a text that came back as a copy was in the target, which nobody needs to be asked`() {
        val engine = FakeEngine(already = setOf("sk"), named = german)
        val model = model(engine)
        model.replace("Ďakujem za vaše pochopenie.")
        await("the English translation") { model.translation == "[en] Ďakujem za vaše pochopenie." && !model.busy }
        await("the language") { model.detected == slovak }
        assertEquals(emptyList(), engine.asked)
    }

    @Test
    fun `a model that cannot tell, or a question that fails, leaves the translation as it is and nothing detected`() {
        val silent = model(FakeEngine())
        silent.replace("Guten Morgen")
        await("the translation") { silent.translation == "[sk] Guten Morgen" && !silent.busy }
        Thread.sleep(150)
        assertEquals(null, silent.detected)

        val fake = FakeEngine()
        val failing = object : Engine by fake {
            override suspend fun languageOf(text: String): Language? = throw eu.hlavki.lingosmash.Failure("the llama-server went away")
        }
        val model = model(failing)
        model.replace("Guten Morgen")
        await("the translation") { model.translation == "[sk] Guten Morgen" && !model.busy }
        Thread.sleep(150)
        assertFalse(model.failed)
        assertContains(model.note, "tokens/s")
        assertEquals(null, model.detected)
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
    fun `another text or language empties what is shown at once, typing keeps it until new words come`() {
        val engine = FakeEngine(pausePerWord = 100)
        val model = model(engine)
        model.replace("Good morning")
        await("the first translation") { model.translation == "[sk] Good morning" && !model.busy }
        assertContains(model.note, "tokens/s")

        model.replace("Thank you")
        assertEquals("", model.translation, "the translation of the text before is not this text's")
        assertEquals("", model.note)
        await("the second translation") { model.translation == "[sk] Thank you" && !model.busy }

        model.chooseTarget(german)
        assertEquals("", model.translation, "the Slovak translation is not what is asked for now")
        assertEquals("", model.note)
        await("the German translation") { model.translation == "[de] Thank you" && !model.busy }

        model.edit("Thank you very much")
        assertEquals("[de] Thank you", model.translation, "the pane does not empty at every key")
        await("the translation of the longer text") { model.translation == "[de] Thank you very much" && !model.busy }
    }

    @Test
    fun `the last words of a translation that was given up do not come back`() {
        // the engine's thread can be between its check for a cancellation and its write when the next request comes
        val givenUp = CompletableDeferred<Unit>()
        val wroteLate = CompletableDeferred<Unit>()
        val engine = object : Engine by FakeEngine() {
            override suspend fun translate(
                text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
            ): Translated {
                onText("[sk] Good")
                withContext(NonCancellable) { givenUp.await() }
                onText("[sk] Good morning")
                wroteLate.complete(Unit)
                awaitCancellation()
            }
        }
        val model = model(engine)
        model.replace("Good morning")
        await("the first word") { model.translation == "[sk] Good" }
        model.replace("")
        assertEquals("", model.translation)
        givenUp.complete(Unit)
        runBlocking { wroteLate.await() }
        assertEquals("", model.translation, "nothing to translate, and nothing shown")
    }

    /** An engine whose translation is what [say] says of it, piece by piece. */
    private fun engineThat(say: suspend (onText: (String) -> Unit) -> String) = object : Engine by FakeEngine() {
        override suspend fun translate(
            text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
        ) = Translated(say(onText), complete = true, generatedTokens = 1, seconds = 1.0, language = target)
    }

    @Test
    fun `a translation is shown while it comes, but not anew after every token`() {
        val seen = mutableListOf<String>()
        lateinit var model: TranslatorModel
        var millis = 0L
        model = model(engineThat { onText ->
            val start = System.nanoTime()
            var soFar = ""
            repeat(300) {
                soFar += "word "
                onText(soFar)
                delay(1)
                model.translation.let { if (it != seen.lastOrNull()) seen += it }
            }
            millis = (System.nanoTime() - start) / 1_000_000
            soFar + "end"
        })
        model.replace("Good morning")
        await("the whole translation") { model.translation.endsWith("end") && !model.busy }
        assertTrue(seen.size >= 3, "it grows before the eyes: ${seen.size} times in $millis ms")
        assertTrue(seen.size <= millis / 50 + 2, "each time the window is drawn anew: ${seen.size} times in $millis ms")
    }

    @Test
    fun `all that has come is shown when the engine pauses, and when it fails`() {
        val goOn = CompletableDeferred<Unit>()
        val model = model(engineThat { onText ->
            onText("Dobré")
            onText("Dobré ráno")
            goOn.await()
            onText("Dobré ráno,")
            onText("Dobré ráno, ako")
            throw Failure("the connection is lost")
        })
        model.replace("Good morning, how are you?")
        await("both words") { model.translation == "Dobré ráno" }
        goOn.complete(Unit)
        await("the failure") { model.failed && !model.busy }
        assertEquals("Dobré ráno, ako", model.translation)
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

    @Test
    fun `a swap translates the translation into the second language, remembers both, and a second swap goes back`() {
        val targets = mutableListOf<String>()
        val seconds = mutableListOf<String>()
        val model = TranslatorModel(
            FakeEngine(), languages, needsSource = false, scope, typingPause = 100,
            remembered = "sk", onTargetChosen = { targets += it.code }, onSecondChosen = { seconds += it.code },
        )
        model.replace("Good morning")
        await("the Slovak translation") { model.translation == "[sk] Good morning" && model.canSwap }
        model.swap()
        assertEquals("[sk] Good morning", model.text)
        assertEquals("en", model.target.code, "Hy-MT3 does not say what it found: the second language stands for it")
        assertEquals("sk", model.second?.code)
        await("the English translation") { model.translation == "[en] [sk] Good morning" && model.canSwap }
        model.swap()
        assertEquals(slovak, model.target)
        assertEquals("en", model.second?.code)
        await("the Slovak translation again") { model.translation == "[sk] [en] [sk] Good morning" }
        assertEquals(listOf("en", "sk"), targets)
        assertEquals(listOf("sk", "en"), seconds)
    }

    @Test
    fun `a text that was already in the target keeps the target when swapped`() {
        val engine = FakeEngine(already = setOf("sk"))
        val model = model(engine)
        model.replace("Ďakujem za vaše pochopenie.")
        await("the English translation") { model.translation == "[en] Ďakujem za vaše pochopenie." && model.canSwap }
        model.swap()
        assertEquals("[en] Ďakujem za vaše pochopenie.", model.text)
        assertEquals(slovak, model.target, "the text was Slovak: that much is certain")
        assertEquals("en", model.second?.code)
        // (this fake takes every text for Slovak already, so only the request tells)
        await("the request into Slovak") { "sk:[en] Ďakujem za vaše pochopenie." in engine.requests }
    }

    @Test
    fun `with a model that is told the source, a swap exchanges source and target`() {
        val gemma = Languages.TRANSLATEGEMMA
        val model = TranslatorModel(FakeEngine(), gemma, needsSource = true, scope, 0).also { it.chooseTarget(gemma.resolve("sk")) }
        assertEquals("en", model.source?.code)
        model.replace("Good morning")
        await("the Slovak translation") { model.translation == "[sk] Good morning" && model.canSwap }
        model.swap()
        assertEquals("sk", model.source?.code)
        assertEquals("en", model.target.code)
        await("the English translation") { model.translation == "[en] [sk] Good morning" }
    }

    @Test
    fun `a swap exchanges a chosen source with the target, also for a model that would detect it`() {
        val model = model(FakeEngine())
        model.chooseSource(german)
        model.replace("Guten Morgen")
        await("the Slovak translation") { model.translation == "[sk] Guten Morgen" && model.canSwap }
        model.swap()
        assertEquals(slovak, model.source)
        assertEquals(german, model.target, "the text was German: the user said so")
        await("the German translation") { model.translation == "[de] [sk] Guten Morgen" }
    }

    @Test
    fun `a swap goes back into the language the model named, not the one assumed`() {
        val model = model(FakeEngine(named = german))
        model.replace("Guten Morgen")
        await("the Slovak translation and its language") { model.translation == "[sk] Guten Morgen" && model.detected == german }
        assertTrue(model.canSwap)
        model.swap()
        assertEquals(german, model.target, "English would have been the guess")
        assertEquals(null, model.source, "still detected: nobody chose a source")
        await("the German translation") { model.translation == "[de] [sk] Guten Morgen" }
    }

    @Test
    fun `no swap before a translation has finished or after a failure, and with no text the languages alone`() {
        val engine = FakeEngine(pausePerWord = 40)
        val model = model(engine)
        model.edit("one two three four five")
        assertFalse(model.canSwap, "the typing pause: the translation shown is not of this text")
        await("the first words") { model.translation.startsWith("[sk] one") }
        assertFalse(model.canSwap, "under way")
        model.swap()
        assertEquals("one two three four five", model.text)
        assertEquals(slovak, model.target)
        await("the whole translation") { model.translation == "[sk] one two three four five" && model.canSwap }
        model.chooseTarget(german)
        assertFalse(model.canSwap, "into another language now: the Slovak one no longer counts")

        val failing = model(FakeEngine(failure = "the paragraph is too long for the context"))
        failing.replace("Good morning")
        await("the failure") { failing.failed && !failing.busy }
        assertFalse(failing.canSwap)

        val empty = model(engine)
        val asked = engine.requests.size
        assertTrue(empty.canSwap)
        empty.swap()
        assertEquals("en", empty.target.code)
        assertEquals(slovak, empty.second)
        assertEquals("", empty.text)
        Thread.sleep(150)
        assertEquals(asked, engine.requests.size, "nothing to translate")
    }

    @Test
    fun `the note follows a change of the interface language, also once it is shown`() {
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH)
        val model = TranslatorModel(
            FakeEngine(already = setOf("sk")), languages, needsSource = false, scope, typingPause = 0, texts = { language.texts },
        ).also { it.chooseTarget(slovak) }
        model.replace("Ďakujem za vaše pochopenie.")
        await("the translation") { model.redirected != null && !model.busy }
        assertContains(model.note, "Already Slovak, so English · ")
        assertContains(model.note, " tokens/s")
        language.choose(InterfaceLanguage.SLOVAK)
        assertTrue(model.note.startsWith("Už je to slovenčina, preto angličtina · "), model.note)
        assertTrue(Regex("\\d+,\\d s, \\d+,\\d tokenov/s").containsMatchIn(model.note), model.note)
    }
}
