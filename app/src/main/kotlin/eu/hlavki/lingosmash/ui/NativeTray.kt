package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.Texts
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

/**
 * What the tray's menu offers, and a click on the icon. [checkForUpdates] is null in a build that has no
 * versions to look for (a checkout's; see [UpdateNotice]): the menu then has no such entry.
 */
class TrayActions(
    val open: () -> Unit,
    val translateClipboard: () -> Unit,
    val quit: () -> Unit,
    val checkForUpdates: (() -> Unit)? = null,
)

/** The menu's entries for [actions] in the language of [texts], the same on every system; a null label is a separator. */
internal fun trayMenu(actions: TrayActions, texts: Texts = English): List<Pair<String?, () -> Unit>> = buildList {
    add(texts.openTranslator to actions.open)
    add(texts.translateClipboard to actions.translateClipboard)
    actions.checkForUpdates?.let {
        add(null to {})
        add(texts.checkForUpdatesItem to it)
    }
    add(null to {})
    add(texts.quit to actions.quit)
}

/** A message by the tray: what it is about, and what happened. */
class TrayMessage(val title: String, val text: String)

/**
 * A tray icon of the system's own, with a menu the system draws, as JetBrains Toolbox has: on Linux a
 * StatusNotifierItem over D-Bus ([LinuxTray]), on Windows a notification-area icon with a Win32 menu
 * ([WindowsTray]). Compose's tray is AWT's, whose menu AWT draws itself on both, unlike the desktop around it.
 */
interface NativeTray : AutoCloseable {
    /** A click on the icon, through the system's own way to the program: for the smoke test. */
    fun simulateClick()

    /** Shows [message] the desktop's way. It may take a while and fail (no desktop that shows any): not for the UI thread. */
    fun show(message: TrayMessage)

    /** The window speaks another language: the menu's words, and the tooltip's, are asked for again. */
    fun relabel()
}

/**
 * The system's own tray, or null where there is none (macOS, whose tray Compose makes with a native menu
 * already; a Linux desktop without a StatusNotifierWatcher; the experimental native window, whose image
 * does not carry D-Bus's reflection): Compose's tray then. Its words are those of [texts] when it asks.
 */
fun startNativeTray(icon: TrayIcon, dark: Boolean, actions: TrayActions, texts: () -> Texts, log: (String) -> Unit): NativeTray? {
    if (System.getProperty("org.graalvm.nativeimage.imagecode") != null) return null
    val os = System.getProperty("os.name")
    return try {
        when {
            os.startsWith("Windows") -> WindowsTray.start({ size -> trayImage(icon, dark, size) }, actions, texts)
            os.startsWith("Linux") -> LinuxTray.start({ size -> trayImage(icon, dark, size) }, actions, texts = texts)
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

/**
 * The tray's symbol as a picture of [size] pixels: the brand's, in one colour for a [dark] panel or a light one,
 * or in its colours. Drawn by Skia directly, not through a Compose painter: the tray starts before Compose's
 * application, and Compose's drawing is not there yet ("No Compose UI graphics implementation is registered").
 */
internal fun trayImage(icon: TrayIcon, dark: Boolean, size: Int): BufferedImage {
    val symbol = Brand.symbolSvg()
    val svg = when (icon) {
        TrayIcon.MONO -> Brand.monochromeSvg(symbol, dark)
        TrayIcon.COLOR -> symbol
    }
    val dom = SVGDOM(Data.makeFromBytes(svg.toByteArray(Charsets.UTF_8)))
    val side = dom.root?.width?.value ?: 320f
    val png = Surface.makeRasterN32Premul(size, size).use { surface ->
        surface.canvas.scale(size / side, size / side)
        dom.setContainerSize(side, side)
        dom.render(surface.canvas)
        surface.makeImageSnapshot().use { image -> image.encodeToData(EncodedImageFormat.PNG)!!.bytes }
    }
    return ImageIO.read(ByteArrayInputStream(png))
}
