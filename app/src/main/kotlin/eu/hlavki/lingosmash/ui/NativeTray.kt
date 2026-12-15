package eu.hlavki.lingosmash.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.awt.image.BufferedImage

/** What the tray's menu offers, and a click on the icon. */
class TrayActions(val open: () -> Unit, val translateClipboard: () -> Unit, val quit: () -> Unit)

/** The menu's entries, the same everywhere; a null label is a separator. */
internal val TRAY_MENU: List<Pair<String?, (TrayActions) -> Unit>> = listOf(
    "Open translator" to { it.open() },
    "Translate clipboard" to { it.translateClipboard() },
    null to {},
    "Quit" to { it.quit() },
)

/**
 * A tray icon of the system's own, with a menu the system draws, as JetBrains Toolbox has: on Linux a
 * StatusNotifierItem over D-Bus ([LinuxTray]), on Windows a notification-area icon with a Win32 menu
 * ([WindowsTray]). Compose's tray is AWT's, whose menu AWT draws itself on both, unlike the desktop around it.
 */
interface NativeTray : AutoCloseable {
    /** A click on the icon, through the system's own way to the program: for the smoke test. */
    fun simulateClick()
}

/**
 * The system's own tray, or null where there is none (macOS, whose tray Compose makes with a native menu
 * already; a Linux desktop without a StatusNotifierWatcher; the experimental native window, whose image
 * does not carry D-Bus's reflection): Compose's tray then.
 */
fun startNativeTray(icon: TrayIcon, dark: Boolean, actions: TrayActions, log: (String) -> Unit): NativeTray? {
    if (System.getProperty("org.graalvm.nativeimage.imagecode") != null) return null
    val os = System.getProperty("os.name")
    return try {
        when {
            os.startsWith("Windows") -> WindowsTray.start({ size -> trayImage(icon, dark, size) }, actions)
            os.startsWith("Linux") -> LinuxTray.start({ size -> trayImage(icon, dark, size) }, actions)
            else -> null
        }
    } catch (e: Exception) {
        // ExecutionException of the tray thread: its cause is what went wrong
        val cause = (e as? java.util.concurrent.ExecutionException)?.cause ?: e
        nativeTrayFailure = cause.message ?: cause.javaClass.simpleName
        log("no tray of the system's own ($nativeTrayFailure): Compose's tray")
        null
    }
}

/** Why the system's own tray did not start, for the smoke test (the Windows window has no console to log to). */
@Volatile
internal var nativeTrayFailure: String? = null

/** The tray's symbol as a picture of [size] pixels: the brand's, in one colour for a [dark] panel or a light one, or in its colours. */
internal fun trayImage(icon: TrayIcon, dark: Boolean, size: Int): BufferedImage {
    val density = Density(1f)
    val painter = when (icon) {
        TrayIcon.MONO -> Brand.monochromeSymbol(density, dark)
        TrayIcon.COLOR -> Brand.symbol(density)
    }
    val drawn = painter.toAwtImage(density, LayoutDirection.Ltr, Size(size.toFloat(), size.toFloat()))
    return BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB).also { image ->
        val graphics = image.createGraphics()
        try {
            graphics.drawImage(drawn, 0, 0, size, size, null)
        } finally {
            graphics.dispose()
        }
    }
}
