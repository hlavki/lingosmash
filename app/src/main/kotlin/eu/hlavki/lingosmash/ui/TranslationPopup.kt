package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT

/**
 * What Ctrl+C+C shows: a small window with the translation of the copied text as it comes, the languages (the
 * text's, detected unless one is chosen, and the target), Copy (which copies the translation and closes it) and
 * Open in window. [model] is the main window's, so the
 * window shows the same text and translation; null while the model loads.
 */
@Composable
fun TranslationPopup(
    model: TranslatorModel?,
    copy: (String) -> Unit,
    openWindow: () -> Unit,
    close: () -> Unit,
    /** Dragging the top bar: moves the popup by so many pixels of its canvas. */
    move: (Float, Float) -> Unit = { _, _ -> },
    /** Dragging the corner's grip: makes the popup so many pixels larger. */
    resize: (Float, Float) -> Unit = { _, _ -> },
) {
    val texts = LocalTexts.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 2.dp)
                .pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); move(drag.x, drag.y) } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Symbol(18.dp)
            Spacer(Modifier.width(6.dp))
            // the languages take what the symbol and the close button leave; the text's gives way when it is long
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (model != null) {
                    Box(Modifier.weight(1f, fill = false)) { SourcePicker(model) }
                    Text("→", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LanguagePicker(model.target, model.languages, model::chooseTarget)
                } else {
                    Text("LingoSmash", Modifier.padding(start = 6.dp), fontWeight = FontWeight.SemiBold)
                }
            }
            IconButton(onClick = close, modifier = Modifier.semantics { contentDescription = texts.close }) { CloseMark() }
        }
        // the bar keeps its place, so that the text does not jump when a translation starts
        Box(Modifier.fillMaxWidth().height(2.dp)) {
            if (model == null || model.busy) LinearProgressIndicator(Modifier.fillMaxSize())
        }
        val text = model?.translation.orEmpty()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (text.isEmpty()) {
                Text(
                    when {
                        model == null -> texts.loadingModel
                        model.failed -> model.note
                        else -> texts.translating
                    },
                    Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (model?.failed == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                SelectionContainer {
                    Text(
                        text,
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            // the guide's one accent on the screen, as on the window's Copy
            Button(
                onClick = {
                    copy(text)
                    close()
                },
                enabled = text.isNotEmpty() && model?.busy == false,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                shape = RoundedCornerShape(8.dp),
            ) { Text(texts.copy, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = openWindow) { Text(texts.openInWindow) }
            Spacer(Modifier.weight(1f))
            // the speed, as under the window's translation
            if (model != null && !model.failed && text.isNotEmpty()) {
                Text(
                    model.note,
                    Modifier.padding(end = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ResizeGrip(
                Modifier.semantics { contentDescription = texts.resize }
                    .pointerHoverIcon(PointerIcon(java.awt.Cursor(java.awt.Cursor.SE_RESIZE_CURSOR)))
                    .pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); resize(drag.x, drag.y) } },
            )
        }
    }
}

/** Three short diagonals in the corner, as a window's resize grip has them. */
@Composable
private fun ResizeGrip(modifier: Modifier) {
    val color = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(16.dp)) {
        val stroke = 1.4.dp.toPx()
        for (i in 1..3) {
            val inset = size.width * i / 4
            drawLine(color, Offset(size.width, inset), Offset(inset, size.height), stroke, StrokeCap.Round)
        }
    }
}

@Composable
internal fun CloseMark() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(14.dp)) {
        val stroke = 1.6.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
    }
}

/** Where the popup goes on the screens as they are: by the mouse, where the system tells where it is. */
internal fun popupLocation(size: Dimension): Point {
    // Under Wayland a program learns where the mouse is only while it is over one of its own windows: what AWT
    // reports then is old. The popup goes to the upper middle of the screen instead.
    val pointer = if (System.getenv("WAYLAND_DISPLAY").isNullOrEmpty()) {
        try {
            MouseInfo.getPointerInfo()
        } catch (_: Exception) {
            null
        }
    } else {
        null
    }
    val config =
        pointer?.device?.defaultConfiguration ?: GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(config)
    val bounds = config.bounds
    val usable = Rectangle(
        bounds.x + insets.left,
        bounds.y + insets.top,
        bounds.width - insets.left - insets.right,
        bounds.height - insets.top - insets.bottom
    )
    return placePopup(pointer?.location, usable, size)
}

/**
 * The popup's top left corner: below and right of [pointer], or on its other side where the screen ends there,
 * always within [screen] (the screen without its panels); with no pointer, the upper middle of [screen].
 */
internal fun placePopup(pointer: Point?, screen: Rectangle, size: Dimension): Point {
    if (pointer == null) return Point(screen.x + (screen.width - size.width) / 2, screen.y + screen.height / 5)
    var x = pointer.x + 12
    var y = pointer.y + 16
    if (x + size.width > screen.x + screen.width) x = pointer.x - size.width - 12
    if (y + size.height > screen.y + screen.height) y = pointer.y - size.height - 16
    x = x.coerceIn(screen.x, maxOf(screen.x, screen.x + screen.width - size.width))
    y = y.coerceIn(screen.y, maxOf(screen.y, screen.y + screen.height - size.height))
    return Point(x, y)
}

/**
 * Windows 11 rounds a window's corners when asked (DwmSetWindowAttribute, DWMWA_WINDOW_CORNER_PREFERENCE): a
 * borderless window is square otherwise. Older Windows does not know the attribute; nothing changes there.
 */
internal fun roundWindowsCorners(windowHandle: Long) {
    if (!System.getProperty("os.name").startsWith("Windows") || windowHandle == 0L) return
    try {
        Arena.ofConfined().use { arena ->
            val dwm = SymbolLookup.libraryLookup("dwmapi", arena)
            val set = Linker.nativeLinker().downcallHandle(
                dwm.findOrThrow("DwmSetWindowAttribute"),
                FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT),
            )
            val round = arena.allocate(JAVA_INT).also { it.set(JAVA_INT, 0, 2) } // DWMWCP_ROUND
            set.invoke(MemorySegment.ofAddress(windowHandle), 33, round, 4)
        }
    } catch (_: Throwable) {
    }
}
