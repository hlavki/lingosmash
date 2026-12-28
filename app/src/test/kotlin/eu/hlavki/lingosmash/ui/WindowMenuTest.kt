package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.Gpu
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.Release
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.Version
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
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
            "Hy-MT3 7B, the best of the models, runs well here: choose it in the settings.",
            FitAdvice.advice(verdicts(Fit.GOOD, Fit.GOOD), KnownModel.HYMT3_1_8B, local = true),
        )
        assertEquals(
            "Hy-MT3 1.8B runs well here: choose it in the settings. Hy-MT3 7B translates better, but slowly on this computer.",
            FitAdvice.advice(verdicts(Fit.SLOW, Fit.GOOD), KnownModel.HYMT3_7B, local = true),
        )
    }

    @Test
    fun `on a computer where nothing runs well the advice is another computer of one's own network`() {
        val slow = FitAdvice.advice(verdicts(Fit.SLOW, Fit.SLOW), null, local = true)
        assertTrue(slow.startsWith("The models run slowly here. "), slow)
        assertContains(slow, "enter its address in the settings")
        val small = FitAdvice.advice(verdicts(Fit.NO_MEMORY, Fit.TOO_SLOW), null, local = true)
        assertTrue(small.startsWith("This computer is too small for the models. "), small)
        assertContains(small, "The text stays in your network.")
    }

    @Test
    fun `with a llama-server the advice says where the model runs`() {
        val advice = FitAdvice.advice(verdicts(Fit.SLOW, Fit.GOOD), null, local = false)
        assertEquals(
            "The model runs on the server: this computer only sends it the text. Hy-MT3 1.8B would also run well on this computer.",
            advice
        )
    }
}

/** The window's menu, the settings, their dialogs and the status note, clicked without a display. */
@OptIn(ExperimentalTestApi::class)
class WindowMenuScreenTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun menu(chosen: MutableList<KnownModel> = mutableListOf(), local: Boolean = true) = WindowMenu(
        scope, ServerSettings(scope, inUse = !local),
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

    /** A distribution's updates; [found] is what a check finds, and what was found before this start. */
    private fun updates(found: String? = null, store: MemoryPreferences = MemoryPreferences()): UpdateNotice {
        found?.let { store.values["latestVersion"] = it }
        val current = Version.parse("0.4.1")!!
        return UpdateNotice(
            scope, current, WindowSettings { store }, active = true,
            check = {
                found?.let { UpdateCheck.Available(Release(Version.parse(it)!!, "", emptyMap()), null) } ?: UpdateCheck.UpToDate(current)
            },
        )
    }

    /** Opens the settings through the menu, at the page of that name when one is given. */
    private fun ComposeUiTest.openSettings(page: String? = null) {
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Settings…").performClick()
        waitForIdle()
        if (page != null) {
            onNodeWithText(page).performClick()
            waitForIdle()
        }
    }

    @Test
    fun `the menu is what can be done, one line each, and nothing to choose`() = runComposeUiTest {
        val menu = menu()
        setContent { TranslatorTheme { MenuButton(menu) } }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        onNodeWithText("Settings…").assertExists()
        onNodeWithText("About LingoSmash").assertExists()
        // a checkout's build has no versions to look for
        onNodeWithText("Check for updates…").assertDoesNotExist()
        onNodeWithText("Hy-MT3 7B").assertDoesNotExist()
        onNodeWithText("Settings…").performClick()
        waitForIdle()
        assertFalse(menu.open)
        assertEquals(SettingsPage.GENERAL, menu.settings)
    }

    @Test
    fun `in a distribution the menu checks for updates, and a newer version leads it`() = runComposeUiTest {
        val menu = menu()
        val updates = updates(found = "0.5.0")
        setContent {
            TranslatorTheme {
                MenuButton(menu, updates = updates)
                UpdateDialogs(updates) {}
            }
        }
        onNodeWithContentDescription("Menu").performClick()
        waitForIdle()
        // this copy cannot install it: the entry leads to what the check says, with the way to its page
        onNodeWithText("LingoSmash 0.5.0 is available").assertExists()
        onNodeWithText("Check for updates…").performClick()
        waitForIdle()
        assertFalse(menu.open)
        onNodeWithText("LingoSmash 0.5.0 is available; this is 0.4.1. It has no build for this computer.").assertExists()
    }

    @Test
    fun `the settings list the models with how they run here, and switch to one`() = runComposeUiTest {
        val chosen = mutableListOf<KnownModel>()
        val menu = menu(chosen)
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = KnownModel.HYMT3_7B)
            }
        }
        openSettings("Models")
        onNode(hasText("Slow here, about 6 tokens/s")).assertIsSelected()
        onNodeWithText("Runs well here, about 25 tokens/s · 1.3 GB download").assertExists()
        // a model that cannot run here is not offered, and says why
        onNode(hasText("Needs more memory than this computer has · asks for the source language")).assertExists()
        onNode(hasText("TranslateGemma 4B")).assertIsNotEnabled()
        onNodeWithText("Hy-MT3 1.8B").performClick()
        waitForIdle()
        assertEquals(listOf(KnownModel.HYMT3_1_8B), chosen)
        assertNull(menu.settings, "the settings close: the window shows the model loading")
    }

    @Test
    fun `a downloaded model not in use can be removed, after a yes`() = runComposeUiTest {
        val removedModels = mutableListOf<KnownModel>()
        var stored = listOf(
            ModelOption(verdict(KnownModel.HYMT3_7B, Fit.GOOD), downloaded = true, stored = 5_145_531_232),
            ModelOption(verdict(KnownModel.TRANSLATEGEMMA_12B, Fit.SLOW), downloaded = true, stored = 7_300_794_112),
        )
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { stored }, measure = { error("not measured") }, choose = {}, version = "1",
            removeModel = { model ->
                removedModels += model
                stored = stored.filter { it.verdict.model != model }
                7_300_794_112
            },
        )
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = KnownModel.HYMT3_7B)
                RemoveModelDialog(menu)
            }
        }
        openSettings("Models")
        onNodeWithText("12.4 GB on this computer").assertExists()
        // the model in use cannot go; the other one can
        onNodeWithText("Remove 5.1 GB").assertDoesNotExist()
        onNodeWithText("Remove 7.3 GB").performClick()
        waitForIdle()
        onNodeWithText("Remove TranslateGemma 12B?").assertExists()
        onNodeWithText("Keep it").performClick()
        waitForIdle()
        assertEquals(emptyList(), removedModels)

        // the settings stayed open under the question
        onNodeWithText("Remove 7.3 GB").performClick()
        waitForIdle()
        onNodeWithText("Remove").performClick()
        waitForIdle()
        assertEquals(listOf(KnownModel.TRANSLATEGEMMA_12B), removedModels)
        onNodeWithText("Removed TranslateGemma 12B: 7.3 GB freed").assertExists()
        onNodeWithText("5.1 GB on this computer").assertExists()
        onNodeWithText("TranslateGemma 12B").assertDoesNotExist()
    }

    @Test
    fun `the settings choose what Ctrl+C+C opens`() = runComposeUiTest {
        val chosen = mutableListOf<Boolean>()
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            doubleCopyPopup = true, onDoubleCopyPopup = { chosen += it },
        )
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = null)
            }
        }
        openSettings()
        onNodeWithText("A popup").assertIsSelected()
        onNodeWithText("This window").performClick()
        waitForIdle()
        assertEquals(listOf(false), chosen)
        assertFalse(menu.doubleCopyPopup)
        onNodeWithText("This window").assertIsSelected()
        // what is chosen already is not told again
        onNodeWithText("This window").performClick()
        waitForIdle()
        assertEquals(listOf(false), chosen)
        assertEquals(SettingsPage.GENERAL, menu.settings, "a choice leaves the settings open")
    }

    @Test
    fun `a click on its row in the settings keeps the original in translated documents, and another one does not`() = runComposeUiTest {
        val chosen = mutableListOf<Boolean>()
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            onBilingualDocuments = { chosen += it },
        )
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = null)
            }
        }
        openSettings()
        val row = onNodeWithText("Keep the original in translated documents")
        row.assertIsOff().performClick().assertIsOn()
        assertTrue(menu.bilingualDocuments)
        row.performClick().assertIsOff()
        assertEquals(listOf(true, false), chosen)
    }

    @Test
    fun `the settings offer Chinese, Japanese and Korean by their own names, and none this computer has no font for`() = runComposeUiTest {
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH, hasFont = { it != InterfaceLanguage.KOREAN })
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            language = language,
        )
        setContent {
            TranslatorTheme {
                CompositionLocalProvider(LocalTexts provides language.texts) {
                    MenuButton(menu)
                    SettingsDialog(menu, current = null)
                }
            }
        }
        openSettings()
        onNodeWithText("Default").performClick()
        waitForIdle()
        onNodeWithText("简体中文").assertExists()
        onNodeWithText("한국어").assertDoesNotExist()
        onNodeWithText("日本語").performClick()
        waitForIdle()
        assertEquals(InterfaceLanguage.JAPANESE, language.chosen)
        onNodeWithText("表示言語").assertExists()
    }

    /** The settings with the interface languages [hasFont] finds a font for. */
    private fun ComposeUiTest.openSettingsWithFonts(hasFont: (InterfaceLanguage) -> Boolean): WindowLanguage {
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH, hasFont = hasFont)
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            language = language,
        )
        setContent {
            TranslatorTheme {
                CompositionLocalProvider(LocalTexts provides language.texts) {
                    MenuButton(menu)
                    SettingsDialog(menu, current = null)
                }
            }
        }
        openSettings()
        return language
    }

    @Test
    fun `the settings name the languages this computer has no font for, in the language the window speaks`() = runComposeUiTest {
        val language = openSettingsWithFonts { it != InterfaceLanguage.JAPANESE && it != InterfaceLanguage.KOREAN }
        onNodeWithText("Default follows the system: English\nNo font on this computer for Japanese, Korean").assertExists()
        language.choose(InterfaceLanguage.SLOVAK)
        waitForIdle()
        onNodeWithText("Predvolený je jazyk systému: English\nBez písma na tomto počítači: japončina, kórejčina").assertExists()
    }

    @Test
    fun `the settings say nothing of fonts when this computer has them all`() = runComposeUiTest {
        openSettingsWithFonts { true }
        onNodeWithText("Default follows the system: English").assertExists()
        onNodeWithText("No font", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the settings choose the interface language, which the dialog speaks at once, and Default goes back`() = runComposeUiTest {
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH)
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            language = language,
        )
        setContent {
            TranslatorTheme {
                CompositionLocalProvider(LocalTexts provides language.texts) {
                    MenuButton(menu)
                    SettingsDialog(menu, current = null)
                }
            }
        }
        openSettings()
        onNodeWithText("Interface language").assertExists()
        onNodeWithText("Default follows the system: English").assertExists()
        onNodeWithText("Default").performClick()
        waitForIdle()
        onNodeWithText("Slovenčina").performClick()
        waitForIdle()
        assertEquals(InterfaceLanguage.SLOVAK, language.chosen)
        onNodeWithText("Nastavenia").assertExists()
        onNodeWithText("Jazyk rozhrania").assertExists()
        onNodeWithText("Predvolený je jazyk systému: English").assertExists()
        assertEquals(SettingsPage.GENERAL, menu.settings, "a choice leaves the settings open")

        onNodeWithText("Slovenčina").performClick()
        waitForIdle()
        onNodeWithText("Predvolený").performClick()
        waitForIdle()
        assertNull(language.chosen)
        onNodeWithText("Settings").assertExists()
    }

    @Test
    fun `the settings choose the form of address, the second language and the daily look for versions`() = runComposeUiTest {
        val addressed = mutableListOf<Formality?>()
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1",
            onFormality = { addressed += it },
        )
        val translator = translator().also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }
        val store = MemoryPreferences()
        val updates = updates(store = store)
        setContent {
            TranslatorTheme {
                MenuButton(menu, updates = updates)
                SettingsDialog(menu, current = null, updates, translator, formality = true)
            }
        }
        openSettings()
        onNodeWithText("Model's choice").assertIsSelected()
        onNodeWithText("Formal").performClick()
        waitForIdle()
        assertEquals(listOf<Formality?>(Formality.FORMAL), addressed)
        onNodeWithText("Formal").assertIsSelected()

        // text already in Slovak goes into English, until another language is chosen
        onNodeWithText("Text already in Slovak").assertExists()
        onNodeWithText("English").performClick()
        waitForIdle()
        onNodeWithText("Search").performTextInput("germ")
        waitForIdle()
        onNodeWithText("German").performClick()
        waitForIdle()
        assertEquals("de", translator.second?.code)
        onNodeWithText("German").assertExists()

        assertFalse(updates.daily)
        // the last row of a page that is longer than the dialog
        onNodeWithText("Look for new versions daily").performScrollTo().performClick()
        waitForIdle()
        assertTrue(updates.daily)
        assertEquals("true", store.values["checkForUpdates"])
    }

    @Test
    fun `a model without a form of address, and a build without updates, have no such settings`() = runComposeUiTest {
        val menu = menu()
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = null)
            }
        }
        openSettings()
        onNodeWithText("Form of address").assertDoesNotExist()
        onNodeWithText("Look for new versions daily").assertDoesNotExist()
        onNodeWithText("Ctrl+C+C opens").assertExists()
    }

    @Test
    fun `with a server the settings show its form and no models to choose`() = runComposeUiTest {
        val menu = menu(local = false)
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = null)
            }
        }
        openSettings("Models")
        onNodeWithText("Address").assertExists()
        onNodeWithText("Hy-MT3 7B").assertDoesNotExist()
    }

    @Test
    fun `the check shows the computer, each model and the advice, over the settings it was asked from`() = runComposeUiTest {
        val menu = menu()
        setContent {
            TranslatorTheme {
                MenuButton(menu)
                SettingsDialog(menu, current = KnownModel.HYMT3_7B)
                CheckDialog(menu, current = KnownModel.HYMT3_7B)
            }
        }
        openSettings("Models")
        onNodeWithText("Check this computer…").performClick()
        waitForIdle()
        // the check's title, and the choice in the settings below it
        onAllNodesWithText("This computer").assertCountEquals(2)
        onNodeWithText("Test CPU, 8 threads").assertExists()
        onNodeWithText("Test iGPU, integrated").assertExists()
        onNodeWithText("Runs well here, about 25 tokens/s · on the CPU: Test CPU").assertExists()
        onNodeWithText(
            "Hy-MT3 1.8B runs well here: choose it in the settings. Hy-MT3 7B translates better, but slowly on this computer.",
        ).assertExists()
        assertTrue(menu.checkShown)
        assertEquals(SettingsPage.MODELS, menu.settings, "closing the check leads back to the models")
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
                MenuButton(menu)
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

    @Test
    fun `a chosen source goes along, and what a model had to be told does not become a choice`() {
        val engine = FakeEngine()
        val german = Languages.HYMT3.resolve("de")
        val old = TranslatorModel(engine, Languages.HYMT3, needsSource = false, scope, typingPause = 0).also { it.chooseSource(german) }
        // to another model that detects: the choice stays a choice
        val small = TranslatorModel(engine, Languages.HYMT3, needsSource = false, scope, typingPause = 0)
        small.takeOver(old)
        assertEquals(german, small.source)
        // to one that has to be told: it is told the same
        val gemma = TranslatorModel(engine, Languages.TRANSLATEGEMMA, needsSource = true, scope, typingPause = 0)
        gemma.takeOver(old)
        assertEquals("de", gemma.source?.code)
        // and back from one whose source may be no more than its start: detected again
        val told = TranslatorModel(engine, Languages.TRANSLATEGEMMA, needsSource = true, scope, typingPause = 0)
        val detecting = TranslatorModel(engine, Languages.HYMT3, needsSource = false, scope, typingPause = 0)
        detecting.takeOver(told)
        assertNull(detecting.source)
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
    fun `whether translated documents keep the original is remembered, and they do not until it is chosen`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertFalse(settings.bilingualDocuments)
        settings.bilingualDocuments = true
        assertEquals("true", store.values["bilingualDocuments"])
        assertTrue(settings.bilingualDocuments)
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
    fun `the server is remembered while this computer translates, and its key can be none`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.server)
        assertFalse(settings.serverInUse)
        settings.server = "grpc://host:8070"
        settings.serverKey = "k"
        settings.serverInUse = true
        assertEquals("grpc://host:8070", WindowSettings { store }.server)
        assertEquals("k", WindowSettings { store }.serverKey)
        settings.serverInUse = false
        settings.serverKey = null
        assertEquals("grpc://host:8070", settings.server)
        assertNull(store.values["serverKey"])
    }

    @Test
    fun `the glossary is remembered by its path, and leaves no entry when it is taken away`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.glossary)
        val file = Path.of("/home/user/môj slovník/lease.tsv")
        settings.glossary = file
        assertEquals("$file", store.values["glossary"])
        assertEquals(file, WindowSettings { store }.glossary)
        settings.glossary = null
        assertNull(store.values["glossary"])
    }

    @Test
    fun `the interface language is remembered, and Default leaves no entry`() {
        val store = MemoryPreferences()
        val settings = WindowSettings { store }
        assertNull(settings.interfaceLanguage)
        settings.interfaceLanguage = "sv"
        assertEquals("sv", store.values["interfaceLanguage"])
        assertEquals("sv", WindowSettings { store }.interfaceLanguage)
        settings.interfaceLanguage = null
        assertNull(store.values["interfaceLanguage"])
    }

    @Test
    fun `preferences that cannot be read are no model`() {
        val settings = WindowSettings { throw IllegalStateException("no preferences here") }
        assertNull(settings.model)
        settings.model = KnownModel.HYMT3_7B // and no error
        assertTrue(Preferences::class.java.isAssignableFrom(MemoryPreferences::class.java))
    }
}
