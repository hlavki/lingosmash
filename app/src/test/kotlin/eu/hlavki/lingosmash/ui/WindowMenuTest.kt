package eu.hlavki.lingosmash.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.Gpu
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.Verdict
import java.nio.file.Path
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun verdict(model: KnownModel, fit: Fit, speed: Double? = 20.0) =
    Verdict(model, fit, speed, "CPU: Test CPU", emptyList(), if (fit.usable) null else "${model.id} would not run here")

private fun verdicts(big: Fit, small: Fit, gemma: Fit = small) = listOf(
    verdict(KnownModel.HYMT3_7B, big, 6.0),
    verdict(KnownModel.HYMT3_1_8B, small, 25.0),
    verdict(KnownModel.TRANSLATEGEMMA_4B, gemma, 12.0),
)

private val machine = Machine(
    "Test CPU", 8, "AVX2", 32L shl 30, 20L shl 30, listOf(Gpu("Test iGPU", integrated = true, 0, 0)), 90e9,
    Path.of("/models"), 100_000_000_000,
)

/** What the window says about the fit of the models: the menu's lines, the status note, the advice. */
class FitAdviceTest {
    @Test
    fun `the status line says nothing about a model that runs well, or was not checked`() {
        assertNull(FitAdvice.statusNote(null))
        assertNull(FitAdvice.statusNote(verdict(KnownModel.HYMT3_7B, Fit.GOOD)))
    }

    @Test
    fun `the status line notes a slow model mildly and one that does not fit as a problem`() {
        val slow = FitAdvice.statusNote(verdict(KnownModel.HYMT3_7B, Fit.SLOW, 5.4))!!
        assertEquals("Slow on this computer, about 5 tokens/s", slow.text)
        assertFalse(slow.severe)
        assertTrue(FitAdvice.statusNote(verdict(KnownModel.HYMT3_7B, Fit.TOO_SLOW, 1.0))!!.severe)
        assertTrue(FitAdvice.statusNote(verdict(KnownModel.HYMT3_7B, Fit.NO_MEMORY))!!.severe)
    }

    @Test
    fun `the advice proposes the best model that runs well, and says where to choose it`() {
        assertEquals(
            "Hy-MT3 7B, the best of the models, runs well here.",
            FitAdvice.advice(verdicts(Fit.GOOD, Fit.GOOD), KnownModel.HYMT3_7B, local = true)
        )
        assertEquals(
            "Hy-MT3 7B, the best of the models, runs well here: choose it in the menu.",
            FitAdvice.advice(verdicts(Fit.GOOD, Fit.GOOD), KnownModel.HYMT3_1_8B, local = true),
        )
        assertEquals(
            "Hy-MT3 1.8B runs well here: choose it in the menu. Hy-MT3 7B translates better, but slowly on this computer.",
            FitAdvice.advice(verdicts(Fit.SLOW, Fit.GOOD), KnownModel.HYMT3_7B, local = true),
        )
    }

    @Test
    fun `on a computer where nothing runs well the advice is another computer of one's own network`() {
        val slow = FitAdvice.advice(verdicts(Fit.SLOW, Fit.SLOW), null, local = true)
        assertTrue(slow.startsWith("The models run slowly here. "), slow)
        assertContains(slow, "--server http://")
        val small = FitAdvice.advice(verdicts(Fit.NO_MEMORY, Fit.TOO_SLOW), null, local = true)
        assertTrue(small.startsWith("This computer is too small for the models. "), small)
        assertContains(small, "The text stays in your network.")
    }

    @Test
    fun `with a llama-server the advice says where the model runs`() {
        val advice = FitAdvice.advice(verdicts(Fit.SLOW, Fit.GOOD), null, local = false)
        assertEquals(
            "The model runs on the llama-server: this computer only sends it the text. Hy-MT3 1.8B would also run well on this computer.",
            advice
        )
    }
}

/** The window's menu, its dialogs and the status note, clicked without a display. */
@OptIn(ExperimentalTestApi::class)
class WindowMenuScreenTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun menu(chosen: MutableList<KnownModel> = mutableListOf(), local: Boolean = true) = WindowMenu(
        scope, local,
        options = {
            listOf(
                ModelOption(verdict(KnownModel.HYMT3_7B, Fit.SLOW, 6.0), downloaded = true),
                ModelOption(verdict(KnownModel.HYMT3_1_8B, Fit.GOOD, 25.0), downloaded = false),
                ModelOption(verdict(KnownModel.TRANSLATEGEMMA_4B, Fit.NO_MEMORY), downloaded = false),
            )
        },
        measure = { CheckResult(machine, verdicts(Fit.SLOW, Fit.GOOD), librariesLoaded = true) },
        choose = { chosen += it },
        version = "1.2.3",
    )

    private fun translator() = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, scope, typingPause = 0)

    @Test
    fun `the menu lists the models with how they run here, and switches to one`() = runComposeUiTest {
        val chosen = mutableListOf<KnownModel>()
        val menu = menu(chosen)
        setContent { TranslatorTheme { MenuButton(menu, current = KnownModel.HYMT3_7B) } }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Slow here, about 6 tokens/s").assertExists()
        onNodeWithText("Runs well here, about 25 tokens/s · 1.3 GB download").assertExists()
        // a model that cannot run here is not offered, and says why
        onNode(hasText("Needs more memory than this computer has · asks for the source language")).assertExists()
        onNode(hasText("TranslateGemma 4B")).assertIsNotEnabled()
        onNodeWithText("Hy-MT3 1.8B").performClick()
        waitForIdle()
        assertEquals(listOf(KnownModel.HYMT3_1_8B), chosen)
        assertFalse(menu.open)
    }

    @Test
    fun `a downloaded model not in use can be removed, after a yes`() = runComposeUiTest {
        val removedModels = mutableListOf<KnownModel>()
        var stored = listOf(
            ModelOption(verdict(KnownModel.HYMT3_7B, Fit.GOOD), downloaded = true, stored = 5_145_531_232),
            ModelOption(verdict(KnownModel.TRANSLATEGEMMA_12B, Fit.SLOW), downloaded = true, stored = 7_300_794_112),
        )
        val menu = WindowMenu(
            scope, true, options = { stored }, measure = { error("not measured") }, choose = {}, version = "1",
            removeModel = { model ->
                removedModels += model
                stored = stored.filter { it.verdict.model != model }
                7_300_794_112
            },
        )
        setContent {
            TranslatorTheme {
                MenuButton(menu, current = KnownModel.HYMT3_7B)
                RemoveModelDialog(menu)
            }
        }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Model · 12.4 GB on this computer").assertExists()
        // the model in use cannot go; the other one can
        onNodeWithText("Remove 5.1 GB").assertDoesNotExist()
        onNodeWithText("Remove 7.3 GB").performClick()
        waitForIdle()
        onNodeWithText("Remove TranslateGemma 12B?").assertExists()
        onNodeWithText("Keep it").performClick()
        waitForIdle()
        assertEquals(emptyList(), removedModels)

        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Remove 7.3 GB").performClick()
        waitForIdle()
        onNodeWithText("Remove").performClick()
        waitForIdle()
        assertEquals(listOf(KnownModel.TRANSLATEGEMMA_12B), removedModels)
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Removed TranslateGemma 12B: 7.3 GB freed").assertExists()
        onNodeWithText("Model · 5.1 GB on this computer").assertExists()
    }

    @Test
    fun `the menu switches what Ctrl+C+C opens`() = runComposeUiTest {
        val chosen = mutableListOf<Boolean>()
        val menu = WindowMenu(
            scope, true, options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            doubleCopyPopup = true, onDoubleCopyPopup = { chosen += it },
        )
        setContent { TranslatorTheme { MenuButton(menu, current = null) } }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Ctrl+C+C opens a popup").performClick()
        waitForIdle()
        assertEquals(listOf(false), chosen)
        assertFalse(menu.doubleCopyPopup)
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Now it opens this window").assertExists()
    }

    @Test
    fun `with a llama-server the menu has no models to choose`() = runComposeUiTest {
        val menu = menu(local = false)
        setContent { TranslatorTheme { MenuButton(menu, current = null) } }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("The llama-server's model").assertIsNotEnabled()
        onNodeWithText("Hy-MT3 7B").assertDoesNotExist()
    }

    @Test
    fun `the check shows the computer, each model and the advice`() = runComposeUiTest {
        val menu = menu()
        setContent {
            TranslatorTheme {
                MenuButton(menu, current = KnownModel.HYMT3_7B)
                CheckDialog(menu, current = KnownModel.HYMT3_7B)
            }
        }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Check this computer…").performClick()
        waitForIdle()
        onNodeWithText("This computer").assertExists()
        onNodeWithText("Test CPU, 8 threads").assertExists()
        onNodeWithText("Test iGPU, integrated").assertExists()
        onNodeWithText("Runs well here, about 25 tokens/s · on the CPU: Test CPU").assertExists()
        onNodeWithText(
            "Hy-MT3 1.8B runs well here: choose it in the menu. Hy-MT3 7B translates better, but slowly on this computer.",
        ).assertExists()
        onNodeWithText("Close").performClick()
        waitForIdle()
        assertFalse(menu.checkShown)
    }

    @Test
    fun `the status note of a slow model opens the check`() = runComposeUiTest {
        val menu = menu()
        val note = FitAdvice.statusNote(verdict(KnownModel.HYMT3_7B, Fit.SLOW, 6.0))
        setContent {
            TranslatorTheme {
                TranslatorScreen(
                    translator(),
                    "Hy-MT3-7B-Q4_K_M.gguf  ·  CPU",
                    copy = {},
                    paste = { null },
                    note = note,
                    showNote = menu::showCheck
                )
                CheckDialog(menu, current = KnownModel.HYMT3_7B)
            }
        }
        onNodeWithText("Slow on this computer, about 6 tokens/s (details)").performClick()
        waitForIdle()
        assertTrue(menu.checkShown)
        onNodeWithText("Test CPU, 8 threads").assertExists()
    }

    @Test
    fun `about names the version, the licence and the source`() = runComposeUiTest {
        val menu = menu()
        setContent {
            TranslatorTheme {
                MenuButton(menu, current = null)
                AboutDialog(menu)
            }
        }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("About LingoSmash").performClick()
        waitForIdle()
        onNodeWithText("LingoSmash 1.2.3").assertExists()
        onNodeWithText("Source code: https://github.com/hlavki/lingosmash").assertExists()
    }
}

/** A model switch keeps what the user was doing. */
class ModelSwitchTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    @Test
    fun `the new model takes over the text and the languages, and translates the text again`() {
        val engine = FakeEngine()
        val old = TranslatorModel(engine, Languages.HYMT3, needsSource = false, scope, typingPause = 0)
        old.chooseTarget(Languages.HYMT3.resolve("sk"))
        old.replace("Good morning")
        val new = TranslatorModel(engine, Languages.TRANSLATEGEMMA, needsSource = true, scope, typingPause = 0)
        new.takeOver(old)
        assertEquals("Good morning", new.text)
        assertEquals("sk", new.target.code)
        assertEquals("[sk] Good morning", new.translation)
    }
}

/** The window's remembered model, in preferences of its own (an in-memory store here). */
class WindowSettingsTest {
    @Test
    fun `it remembers the model chosen last, and forgets an unknown one`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.model)
        settings.model = KnownModel.HYMT3_1_8B
        assertEquals("hymt3-1.8b", store.values["model"])
        assertEquals(KnownModel.HYMT3_1_8B, settings.model)
        store.values["model"] = "a-model-of-an-older-version"
        assertNull(settings.model)
        settings.model = null
        assertNull(store.values["model"])
    }

    @Test
    fun `Ctrl+C+C opens the popup unless one chose the window`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertTrue(settings.doubleCopyPopup)
        settings.doubleCopyPopup = false
        assertEquals("false", store.values["doubleCopyPopup"])
        assertFalse(settings.doubleCopyPopup)
    }

    @Test
    fun `the popup's size and the files kept are remembered`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.popupSize)
        settings.popupSize = 700 to 420
        assertEquals("700x420", store.values["popupSize"])
        assertEquals(700 to 420, settings.popupSize)
        store.values["popupSize"] = "3x99999" // no size a window can have: the default instead
        assertNull(settings.popupSize)
        assertEquals(emptySet(), settings.keptFiles)
        settings.keptFiles = setOf("b.gguf", "a.gguf.part")
        assertEquals("a.gguf.part/b.gguf", store.values["keptFiles"])
        assertEquals(setOf("a.gguf.part", "b.gguf"), settings.keptFiles)
    }

    @Test
    fun `the second language and the form of address are remembered`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.secondLanguage)
        assertNull(settings.formality)
        settings.secondLanguage = "de"
        settings.formality = eu.hlavki.lingosmash.Formality.FORMAL
        assertEquals("de", store.values["secondLanguage"])
        assertEquals("formal", store.values["formality"])
        assertEquals(eu.hlavki.lingosmash.Formality.FORMAL, WindowSettings { store }.formality)
        settings.formality = null
        assertNull(store.values["formality"])
    }

    @Test
    fun `preferences that cannot be read are no model`() {
        val settings = WindowSettings { throw IllegalStateException("no preferences here") }
        assertNull(settings.model)
        settings.model = KnownModel.HYMT3_7B // and no error
        assertTrue(Preferences::class.java.isAssignableFrom(MemoryPreferences::class.java))
    }
}
