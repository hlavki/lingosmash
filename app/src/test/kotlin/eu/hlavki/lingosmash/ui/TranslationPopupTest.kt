package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.languageTitle
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The popup of Ctrl+C+C, clicked without a display. */
@OptIn(ExperimentalTestApi::class)
class TranslationPopupTest {
    private fun model() =
        TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
            .also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }

    @Test
    fun `it shows the translation, and Copy copies it and closes`() = runComposeUiTest {
        val model = model().also { it.replace("Good morning") }
        var copied = ""
        var closed = false
        setContent { TranslatorTheme { TranslationPopup(model, copy = { copied = it }, openWindow = {}, close = { closed = true }) } }
        onNodeWithText("[sk] Good morning").assertExists()
        // both languages: the text's, detected unless one is chosen, and the target
        onNodeWithText("Detect language").assertExists()
        onNodeWithText("Slovak").assertExists()
        onNodeWithText("Copy").performClick()
        assertEquals("[sk] Good morning", copied)
        assertEquals(true, closed)
    }

    @Test
    fun `the arrows between the languages swap them and translate the translation back`() = runComposeUiTest {
        val model = model().also { it.replace("Good morning") }
        setContent { TranslatorTheme { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
        onNodeWithText("[sk] Good morning").assertExists()
        onNodeWithContentDescription("Swap languages").performClick()
        onNodeWithText("[en] [sk] Good morning").assertExists()
        onNodeWithText("English").assertExists()
        // the window, which shows the same model, has the text that is translated now
        assertEquals("[sk] Good morning", model.text)
    }

    @Test
    fun `at its smallest the popup still shows the target, the arrows and the close button`() = runComposeUiTest {
        val model = TranslatorModel(
            FakeEngine(named = Languages.HYMT3.resolve("zh-Hant")), Languages.HYMT3, needsSource = false,
            CoroutineScope(Dispatchers.Unconfined), typingPause = 0,
        ).also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }
        model.replace("早安")
        setContent {
            TranslatorTheme { Box(Modifier.size(360.dp, 180.dp)) { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
        }
        val target = onNodeWithText("Slovak").getBoundsInRoot()
        val swap = onNodeWithContentDescription("Swap languages").getBoundsInRoot()
        val close = onNodeWithContentDescription("Close").getBoundsInRoot()
        assertTrue(swap.right <= target.left + 8.dp && target.right <= close.left + 1.dp && close.right <= 360.dp, "$swap, $target, $close")
        assertTrue(target.right - target.left > 40.dp, "the target's name is cut: $target")
    }

    @Test
    fun `at its smallest it shows the target, the arrows, the buttons and the close button in every language`() {
        for (language in InterfaceLanguage.entries) runComposeUiTest {
            val texts = language.texts
            val slovak = Languages.HYMT3.resolve("sk")
            val model = TranslatorModel(
                FakeEngine(named = Languages.HYMT3.resolve("zh-Hant")), Languages.HYMT3, needsSource = false,
                CoroutineScope(Dispatchers.Unconfined), typingPause = 0, texts = { texts },
            ).also { it.chooseTarget(slovak) }
            model.replace("早安")
            setContent {
                TranslatorTheme {
                    CompositionLocalProvider(LocalTexts provides texts) {
                        Box(Modifier.size(360.dp, 180.dp)) { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) }
                    }
                }
            }
            val target = onNodeWithText(texts.languageTitle(slovak)).getBoundsInRoot()
            val swap = onNodeWithContentDescription(texts.swapLanguages).getBoundsInRoot()
            val close = onNodeWithContentDescription(texts.close).getBoundsInRoot()
            assertTrue(swap.right <= target.left + 8.dp && target.right <= close.left + 1.dp && close.right <= 360.dp, "$language: $swap, $target, $close")
            assertTrue(target.right - target.left > 40.dp, "$language: the target's name is cut: $target")
            val copy = onNodeWithText(texts.copy).getBoundsInRoot()
            val open = onNodeWithText(texts.openInWindow).getBoundsInRoot()
            assertTrue(copy.right <= open.left && open.right <= 360.dp && open.bottom <= 180.dp, "$language: $copy, $open")
        }
    }

    @Test
    fun `the text copied next starts with Translating, not with the translation before`() = runComposeUiTest {
        val held = CompletableDeferred<Unit>()
        val fake = FakeEngine()
        val engine = object : Engine by FakeEngine() {
            override suspend fun translate(
                text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
            ): Translated {
                if (text == "Thank you") held.await()
                return fake.translate(text, source, target, second, onText)
            }
        }
        val model = TranslatorModel(engine, Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
            .also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }
        model.replace("Good morning")
        setContent { TranslatorTheme { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
        onNodeWithText("[sk] Good morning").assertExists()
        runOnIdle { model.replace("Thank you") }
        onNodeWithText("Translating…").assertExists()
        onNodeWithText("[sk] Good morning").assertDoesNotExist()
        onNodeWithContentDescription("Swap languages").assertIsNotEnabled()
        onNodeWithText("Copy").assertIsNotEnabled()
        runOnIdle { held.complete(Unit) }
        onNodeWithText("[sk] Thank you").assertExists()
    }

    @Test
    fun `it names the language the model found, beside the target`() = runComposeUiTest {
        val model = TranslatorModel(
            FakeEngine(named = Languages.HYMT3.resolve("de")), Languages.HYMT3, needsSource = false,
            CoroutineScope(Dispatchers.Unconfined), typingPause = 0,
        ).also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }
        model.replace("Guten Morgen")
        setContent { TranslatorTheme { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
        onNodeWithText("German · detected").assertExists()
        onNodeWithText("Slovak").assertExists()
        onNodeWithContentDescription("Close").assertExists()
    }

    @Test
    fun `the corner's grip resizes it and the top bar moves it`() = runComposeUiTest {
        val model = model().also { it.replace("Thank you") }
        var grown = 0f to 0f
        var moved = 0f to 0f
        setContent {
            TranslatorTheme {
                TranslationPopup(
                    model, copy = {}, openWindow = {}, close = {},
                    move = { dx, dy -> moved = moved.first + dx to moved.second + dy },
                    resize = { dx, dy -> grown = grown.first + dx to grown.second + dy },
                )
            }
        }
        onNodeWithContentDescription("Resize").performTouchInput {
            down(center); moveBy(
            androidx.compose.ui.geometry.Offset(
                60f,
                40f
            )
        ); up()
        }
        assertTrue(grown.first > 30f && grown.second > 20f, "grown by $grown")
        assertEquals(0f to 0f, moved, "resizing is no move")
        onNodeWithText("Slovak").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(50f, 30f)); up() }
        assertTrue(moved.first > 20f && moved.second > 10f, "moved by $moved")
    }

    @Test
    fun `Open in window and the close button`() = runComposeUiTest {
        val model = model().also { it.replace("Thank you") }
        var opened = false
        var closed = 0
        setContent { TranslatorTheme { TranslationPopup(model, copy = {}, openWindow = { opened = true }, close = { closed++ }) } }
        onNodeWithText("Open in window").performClick()
        assertEquals(true, opened)
        onNodeWithContentDescription("Close").performClick()
        assertEquals(1, closed)
    }

    @Test
    fun `while the model loads it says so, and there is nothing to copy`() = runComposeUiTest {
        setContent { TranslatorTheme { TranslationPopup(null, copy = {}, openWindow = {}, close = {}) } }
        onNodeWithText("Loading the model…").assertExists()
        onNodeWithText("Copy").assertIsNotEnabled()
    }

    @Test
    fun `a failed translation shows why`() = runComposeUiTest {
        val model = TranslatorModel(
            FakeEngine(failure = "the llama-server at http://box:8080/ answered 503"),
            Languages.HYMT3,
            needsSource = false,
            CoroutineScope(Dispatchers.Unconfined),
            typingPause = 0
        )
        model.replace("Good morning")
        setContent { TranslatorTheme { TranslationPopup(model, copy = {}, openWindow = {}, close = {}) } }
        onNodeWithText("the llama-server at http://box:8080/ answered 503").assertExists()
    }
}

/** Where the popup goes. */
class PopupPlacementTest {
    private val screen = Rectangle(0, 0, 1920, 1040) // a 1080p screen without its 40-pixel taskbar
    private val size = Dimension(440, 270)

    @Test
    fun `below and right of the mouse`() {
        assertEquals(Point(512, 316), placePopup(Point(500, 300), screen, size))
    }

    @Test
    fun `on the mouse's other side where the screen ends`() {
        assertEquals(Point(1900 - 440 - 12, 1000 - 270 - 16), placePopup(Point(1900, 1000), screen, size))
    }

    @Test
    fun `on a second screen, within it`() {
        val right = Rectangle(1920, 0, 1280, 1024)
        val at = placePopup(Point(1925, 5), right, size)
        assertEquals(Point(1937, 21), at)
    }

    @Test
    fun `without the mouse's place, in the upper middle of the screen`() {
        assertEquals(Point((1920 - 440) / 2, 1040 / 5), placePopup(null, screen, size))
    }
}
