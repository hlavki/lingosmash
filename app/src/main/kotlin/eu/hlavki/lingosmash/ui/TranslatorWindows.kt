package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.awt.SwingWindow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DefaultWindowExceptionHandlerFactory
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowExceptionHandler
import androidx.compose.ui.window.WindowExceptionHandlerFactory
import androidx.compose.ui.window.rememberWindowState
import eu.hlavki.lingosmash.WrappedLines
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.awt.Dimension
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.time.Duration.Companion.milliseconds

/**
 * The translator's two windows, without any drawing: the window itself and the popup of Ctrl+C+C, which of them
 * shows, and the text they are asked to translate. Both show the same [TranslatorModel], so the window has the
 * popup's text when it is opened from there. [TranslatorWindow] and [PopupWindow] draw them.
 *
 * A text is taken from the start, also during the first download: one that comes before a model is ready waits
 * for it ([modelReady]). For the UI thread only.
 */
internal class TranslatorWindows(
    startHidden: Boolean,
    /** The model of the latest composition; null while none is ready. */
    private val model: () -> TranslatorModel?,
    private val popupFrame: PopupFrame,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit,
) {
    /** Whether the window shows. Hidden, it leaves the icon in the tray, and the model stays loaded. */
    var visible by mutableStateOf(!startHidden)
        private set

    /** Counts the times the window was asked for: each one brings it to the front. */
    var raised by mutableStateOf(0)
        private set

    var popupVisible by mutableStateOf(false)
        private set

    /** A text that came before the model. */
    private var pending: String? = null

    /** The model before the one of now: the next one takes over its text and languages. */
    private var previous: TranslatorModel? = null

    fun show() {
        visible = true
        raised++
    }

    fun hide() {
        visible = false
    }

    fun hidePopup() {
        popupVisible = false
    }

    /** The popup's "Open in window": the window shows the same text, and the popup goes. */
    fun openFromPopup() {
        popupVisible = false
        show()
    }

    /** Shows the window with [copied] text, translated. */
    fun translate(copied: String) {
        show()
        deliver(copied)
    }

    /** Shows the popup with [copied] text, translated: where the mouse is, as far as the system tells. */
    fun translateInPopup(copied: String) {
        popupFrame.window.get()?.let { it.location = popupLocation(it.size) }
        popupVisible = true
        popupFrame.shows.incrementAndGet()
        deliver(copied)
    }

    /** Shows the window and translates what is in the clipboard. */
    fun translateClipboard() {
        show()
        // a moment for the window to get the focus: under Wayland, only then can it read the clipboard
        scope.launch {
            delay(200.milliseconds)
            val text = clipboardText()
            log("clipboard: ${text?.length ?: "no"} characters")
            text?.let(::translate)
        }
    }

    /**
     * A model is ready. After a switch of models it takes over the text and the languages of the one before;
     * then it gets the text that came before it was there.
     */
    fun modelReady(ready: TranslatorModel) {
        previous?.let(ready::takeOver)
        previous = ready
        pending?.let(ready::replace)
        pending = null
    }

    /** [copied] text for the model, or for the next one when none is ready. */
    private fun deliver(copied: String) {
        // its lines wrapped by a PDF or a terminal joined (as Pot does it)
        val text = WrappedLines.join(copied)
        val ready = model()
        if (ready != null) {
            pending = null // older than this text: it must not take over when the next model is ready
            ready.replace(text)
        } else {
            pending = text
        }
    }
}

/**
 * The popup's window as it is seen from outside its composition: by what places it before it shows, and by the
 * smoke test on its own thread.
 */
internal class PopupFrame {
    /** How often Ctrl+C+C asked for the popup. */
    val shows = AtomicInteger()

    /** AWT's window of the popup, once Compose has made it. */
    val window = AtomicReference<java.awt.Window?>()
}

/**
 * The window. With an icon in the tray ([hidesToTray]) closing it, or Esc, only hides it, and the model stays
 * loaded; without one, closing it [quit]s. It is 980 x 560 at the desktop's [scale], and each time it is asked
 * for ([TranslatorWindows.raised]) it comes to the front.
 */
@Composable
internal fun TranslatorWindow(
    windows: TranslatorWindows,
    hidesToTray: Boolean,
    quit: () -> Unit,
    scale: Float,
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    // the brand's app tile, for the window and the task bar
    val density = LocalDensity.current
    val icon = remember { Brand.appIcon(density) }
    Window(
        onCloseRequest = { if (hidesToTray) windows.hide() else quit() },
        visible = windows.visible,
        title = "LingoSmash",
        icon = icon,
        state = rememberWindowState(size = DpSize(980.dp * scale, 560.dp * scale)),
        onKeyEvent = { event -> (hidesToTray && event.isEscapePressed()).also { if (it) windows.hide() } },
    ) {
        LaunchedEffect(windows.raised) {
            if (windows.raised > 0) {
                // "always on top" for a moment: a window that is open but covered comes up as well
                window.isAlwaysOnTop = true
                window.toFront()
                window.requestFocus()
                window.isAlwaysOnTop = false
            }
        }
        ScaledTheme(scale, dark, content)
    }
}

/**
 * The popup's window around [TranslationPopup]: borderless, above the other windows, a tool window (no button in
 * the taskbar), made once and shown when Ctrl+C+C asks. It goes when it loses the focus, with Esc, Copy, or its
 * close button. [memory] keeps its size for the next time; null (a smoke test) remembers nothing.
 */
@Composable
internal fun PopupWindow(
    windows: TranslatorWindows,
    frame: PopupFrame,
    model: TranslatorModel?,
    scale: Float,
    dark: Boolean,
    memory: WindowSettings?,
    log: (String) -> Unit,
) {
    SwingWindow(
        visible = windows.popupVisible,
        onPreviewKeyEvent = { false },
        onKeyEvent = { event -> event.isEscapePressed().also { if (it) windows.hidePopup() } },
        create = {
            ComposeWindow().apply {
                type = java.awt.Window.Type.UTILITY
                isUndecorated = true
                isAlwaysOnTop = true
                isResizable = true
                title = "LingoSmash"
                iconImage = null
                // as the user left it, else 440 x 270 at the desktop's scale
                val (width, height) = memory?.popupSize ?: ((440 * scale).toInt() to (270 * scale).toInt())
                size = Dimension(width, height)
                // no narrower than its top bar: both languages and the close button
                minimumSize = Dimension((360 * scale).toInt(), (180 * scale).toInt())
                addWindowFocusListener(object : WindowAdapter() {
                    override fun windowLostFocus(e: WindowEvent) {
                        windows.hidePopup()
                    }
                })
                frame.window.set(this)
            }
        },
        dispose = { it.dispose() },
    ) {
        LaunchedEffect(windows.popupVisible) {
            if (windows.popupVisible) {
                roundWindowsCorners(window.windowHandle)
                window.toFront()
                window.requestFocus()
                log("popup at ${window.x},${window.y}, ${window.width}x${window.height}")
            } else if (frame.shows.get() > 0) {
                // its size, for the next time
                memory?.popupSize = window.width to window.height
            }
        }
        ScaledTheme(scale, dark) {
            TranslationPopup(
                model,
                copy = ::copyToClipboard,
                openWindow = windows::openFromPopup,
                close = windows::hidePopup,
                move = window::moveBy,
                resize = window::resizeBy,
            )
        }
    }
}

/**
 * A window's [content] in the brand's theme, drawn [scale] times larger (see [desktopScale]); an error in it is
 * reported on standard error as well as in Compose's own dialog.
 */
@OptIn(ExperimentalComposeUiApi::class) // LocalWindowExceptionHandlerFactory
@Composable
internal fun ScaledTheme(scale: Float, dark: Boolean, content: @Composable () -> Unit) {
    val base = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(base.density * scale, base.fontScale),
        LocalWindowExceptionHandlerFactory provides LoggingExceptionHandlerFactory,
    ) {
        TranslatorTheme(dark, content)
    }
}

private fun KeyEvent.isEscapePressed(): Boolean = type == KeyEventType.KeyDown && key == Key.Escape

/**
 * How many pixels of the canvas one unit of the window system is. A drag comes in the former and the window is
 * placed in the latter, which on a display that scales (Windows at 150 %) are larger.
 */
private fun java.awt.Window.displayScale(): Double = graphicsConfiguration?.defaultTransform?.scaleX ?: 1.0

/** Moves the window by a drag of [dx], [dy] pixels of the canvas. */
private fun java.awt.Window.moveBy(dx: Float, dy: Float) {
    val scale = displayScale()
    setLocation(x + (dx / scale).toInt(), y + (dy / scale).toInt())
}

/** Resizes the window by a drag of [dx], [dy] pixels of the canvas, no smaller than its minimum size. */
private fun java.awt.Window.resizeBy(dx: Float, dy: Float) {
    val scale = displayScale()
    setSize(
        maxOf(minimumSize.width, width + (dx / scale).toInt()),
        maxOf(minimumSize.height, height + (dy / scale).toInt()),
    )
}

/** Errors the windows reported, for --smoke-test. */
internal val windowErrors = AtomicInteger()

/** Compose shows an error in the window in a dialog; this prints it on standard error first. */
@OptIn(ExperimentalComposeUiApi::class)
private object LoggingExceptionHandlerFactory : WindowExceptionHandlerFactory {
    override fun exceptionHandler(window: java.awt.Window) = WindowExceptionHandler { throwable ->
        windowErrors.incrementAndGet()
        System.err.println("lingosmash-ui: error in the window:")
        throwable.printStackTrace()
        DefaultWindowExceptionHandlerFactory.exceptionHandler(window).onException(throwable)
    }
}

/** The clipboard's text; null when it is empty or holds something that is no text. */
internal fun clipboardText(): String? = try {
    Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
} catch (_: Exception) {
    null
}

internal fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}
