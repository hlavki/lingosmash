package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.document.DocumentFiles
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test

/** The screen clicked and typed into, without a display. */
@OptIn(ExperimentalTestApi::class)
class ScreenInteractionTest {
    private fun model() =
        TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
            .also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }

    @Test
    fun `the question before a download offers the model here and the menu, and no Quit`() = runComposeUiTest {
        val clicked = mutableListOf<String>()
        var alternative by androidx.compose.runtime.mutableStateOf<String?>("Hy-MT3 7B")
        setContent {
            TranslatorTheme {
                AskDownloadScreen(
                    eu.hlavki.lingosmash.KnownModel.TRANSLATEGEMMA_12B, null, "/models", alternative,
                    download = { clicked.add("download") }, keep = { clicked.add("keep") }, chooseAnother = { clicked.add("menu") },
                )
            }
        }
        onNodeWithText("Keep using Hy-MT3 7B").performClick()
        onNodeWithText("Choose another model").performClick()
        onNodeWithText("Download 7.3 GB").performClick()
        kotlin.test.assertEquals(listOf("keep", "menu", "download"), clicked)
        onNodeWithText("Quit").assertDoesNotExist()
        // nothing downloaded yet: no model to keep, still another to choose
        alternative = null
        onNodeWithText("Keep using", substring = true).assertDoesNotExist()
        onNodeWithText("Choose another model").assertExists()
    }

    @Test
    fun `a warning follows the status line`() = runComposeUiTest {
        var warning by androidx.compose.runtime.mutableStateOf<String?>(null)
        setContent { TranslatorTheme { TranslatorScreen(model(), "status", copy = {}, paste = { null }, warning = warning) } }
        onNodeWithText("The server is out of date", substring = true).assertDoesNotExist()
        warning = eu.hlavki.lingosmash.ui.i18n.English.serverOutdated
        waitForIdle()
        onNodeWithText("The server is out of date: some settings have no effect").assertExists()
    }

    @Test
    fun `typing translates`() = runComposeUiTest {
        val model = model()
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Type or paste text to translate").performTextInput("Good morning")
        waitForIdle()
        onNodeWithText("[sk] Good morning").assertExists()
    }

    @Test
    fun `the language list opens, filters and chooses`() = runComposeUiTest {
        val model = model()
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Slovak").performClick()
        waitForIdle()
        onNodeWithText("Search").performTextInput("germ")
        waitForIdle()
        onNodeWithText("German").performClick()
        waitForIdle()
        onAllNodesWithText("German").fetchSemanticsNodes().also { check(it.isNotEmpty()) }
    }

    @Test
    fun `the source is detected until a language is chosen, and Detect language leads its list`() = runComposeUiTest {
        val model = model()
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Detect language").performClick()
        waitForIdle()
        onNodeWithText("Search").performTextInput("germ")
        waitForIdle()
        // a search is for a language: the entry to detect is not in its way (the picker itself still says it)
        onAllNodesWithText("Detect language").assertCountEquals(1)
        onNodeWithText("German").performClick()
        waitForIdle()
        check(model.source?.code == "de") { "source ${model.source?.code}" }
        // the picker now names the language, and its list starts with the way back
        onNodeWithText("German").performClick()
        waitForIdle()
        onNodeWithText("Detect language").performClick()
        waitForIdle()
        check(model.source == null) { "source ${model.source?.code}" }
        onNodeWithText("Detect language").assertExists()
    }

    @Test
    fun `while the source is detected, its picker names the language the model found`() = runComposeUiTest {
        val german = Languages.HYMT3.resolve("de")
        val model = TranslatorModel(
            FakeEngine(named = german), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0,
        ).also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Detect language").assertExists()
        onNodeWithText("Type or paste text to translate").performTextInput("Guten Morgen")
        waitForIdle()
        onNodeWithText("German · detected").assertExists()
        onNodeWithText("Detect language").assertDoesNotExist()
        // it is still the picker: its list starts with Detect language, the choice that stands
        onNodeWithText("German · detected").performClick()
        waitForIdle()
        onNodeWithText("Detect language").assertExists()
    }

    @Test
    fun `the search has the focus when the list opens, and Enter takes the first language left`() = runComposeUiTest {
        val model = model()
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Slovak").performClick()
        waitForIdle()
        // typed without a click into the field: it has the focus already (the button keeps the window's own,
        // under the list's popup)
        val focusedField = isFocused() and hasSetTextAction()
        onNode(focusedField).performTextInput("germ")
        waitForIdle()
        onNode(focusedField).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        check(model.target.code == "de") { "target ${model.target.code}" }
        onNodeWithText("Search").assertDoesNotExist()
        // nothing left to take: Enter does nothing, and the list says so
        onNodeWithText("German").performClick()
        waitForIdle()
        onNode(focusedField).performTextInput("klingon")
        waitForIdle()
        onNodeWithText("No language matches").assertExists()
        onNode(focusedField).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        check(model.target.code == "de") { "target ${model.target.code}" }
    }

    @Test
    fun `paste, clear and copy`() = runComposeUiTest {
        val model = model()
        var copied = ""
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = { copied = it }, paste = { "Thank you" }) } }
        onNodeWithText("Paste").performClick()
        waitForIdle()
        onNodeWithText("[sk] Thank you").assertExists()
        onNodeWithText("Copy").performClick()
        check(copied == "[sk] Thank you") { "copied <$copied>" }
        onNodeWithText("Clear").performClick()
        waitForIdle()
        onNodeWithText("Type or paste text to translate").assertExists()
    }

    @Test
    fun `the swap button puts the translation on the left and translates it back`() = runComposeUiTest {
        val model = model()
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
        onNodeWithText("Type or paste text to translate").performTextInput("Good morning")
        waitForIdle()
        onNodeWithContentDescription("Swap languages").performClick()
        waitForIdle()
        onNodeWithText("English").assertExists()
        onNodeWithText("[en] [sk] Good morning").assertExists()
        check(model.text == "[sk] Good morning") { "text <${model.text}>" }
    }

    @Test
    fun `a chosen document has a row, which opens its translation and goes`(@TempDir dir: Path) = runComposeUiTest {
        val model = model()
        val opened = mutableListOf<String>()
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>Good </w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>morning</w:t></w:r></w:p>")
        val documents = Documents(
            FakeEngine(), CoroutineScope(Dispatchers.Unconfined), model = { model }, askForFiles = { listOf(file) },
            openFile = { opened += "open ${it.fileName}" }, openFolderOf = { opened += "folder of ${it.fileName}" },
        )
        setContent { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }, documents = documents) } }
        onNodeWithText("report.docx", substring = true).assertDoesNotExist()
        onNodeWithText("Document…").performClick()
        waitUntil(timeoutMillis = 5_000) { documents.all.single().state is DocumentState.Translated }
        onNodeWithText("report.docx  ·  Slovak").assertExists()
        onNodeWithText("Saved as report.sk.docx, next to the original  ·  formatting lost in 1 paragraph").assertExists()
        onNodeWithText("Open").performClick()
        onNodeWithText("Show in folder").performClick()
        kotlin.test.assertEquals(listOf("open report.sk.docx", "folder of report.sk.docx"), opened)
        onNodeWithContentDescription("Take report.docx off the list").performClick()
        waitForIdle()
        onNodeWithText("report.docx", substring = true).assertDoesNotExist()
    }
}

/** The window scales its content with LocalDensity (TranslatorWindows.kt): the language list must scale with it. */
@OptIn(ExperimentalTestApi::class)
class ScaledScreenTest {
    private fun heights(scale: Float): Pair<Float, Float> {
        var result = 0f to 0f
        runComposeUiTest {
            val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined))
            model.chooseTarget(Languages.HYMT3.resolve("sk"))
            setContent {
                val base = androidx.compose.ui.platform.LocalDensity.current
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(
                        base.density * scale,
                        base.fontScale
                    ),
                ) { TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }) } }
            }
            val button = onNodeWithText("Slovak").fetchSemanticsNode().size.height.toFloat()
            onNodeWithText("Slovak").performClick()
            waitForIdle()
            val item = onNodeWithText("German").fetchSemanticsNode().size.height.toFloat()
            result = button to item
        }
        return result
    }

    @Test
    fun `the screen and the language list are drawn larger by the factor`() {
        val (button1, item1) = heights(1f)
        val (button16, item16) = heights(1.6f)
        check(button16 / button1 in 1.5f..1.7f) { "label: $button1 -> $button16" }
        check(item16 / item1 in 1.5f..1.7f) { "list entry: $item1 -> $item16" }
        println("scale 1.6: label $button1 -> $button16 px, list entry $item1 -> $item16 px")
    }
}
