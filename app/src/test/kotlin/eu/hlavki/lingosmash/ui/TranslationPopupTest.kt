package eu.hlavki.lingosmash.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Languages
import java.awt.Dimension
import java.awt.Point
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

/** The popup of Ctrl+C+C, clicked without a display. */
@OptIn(ExperimentalTestApi::class)
class TranslationPopupTest {
    private fun model() = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
        .also { it.chooseTarget(Languages.HYMT3.resolve("sk")) }

    @Test
    fun `it shows the translation, and Copy copies it and closes`() = runComposeUiTest {
        val model = model().also { it.replace("Good morning") }
        var copied = ""
        var closed = false
        setContent { TranslatorTheme { TranslationPopup(model, copy = { copied = it }, openWindow = {}, close = { closed = true }) } }
        onNodeWithText("[sk] Good morning").assertExists()
        onNodeWithText("Slovak").assertExists()
        onNodeWithText("Copy").performClick()
        assertEquals("[sk] Good morning", copied)
        assertEquals(true, closed)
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
        val model = TranslatorModel(FakeEngine(failure = "the llama-server at http://box:8080/ answered 503"), Languages.HYMT3, needsSource = false, CoroutineScope(Dispatchers.Unconfined), typingPause = 0)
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
