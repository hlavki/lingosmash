package eu.hlavki.lingosmash.ui

import java.util.concurrent.TimeUnit

/**
 * How much larger than 96 dpi the window has to draw beyond what Java does by itself.
 *
 * Under KDE Plasma on Wayland, X11 programs (Java's window is one) get the screen at full resolution and the
 * desktop's scale as the X resource Xft.dpi (153 for a scale of 1.6). Java ignores it, and OpenJDK accepts
 * only whole numbers for `sun.java2d.uiScale` on Linux, so the window would be drawn at 1.0: small text.
 * The window therefore scales its content by this factor itself (TranslatorWindows.kt).
 *
 * 1 when Java already scales (`sun.java2d.uiScale` or `GDK_SCALE` is set), off Linux, and without Xft.dpi.
 */
fun desktopScale(): Float {
    if (System.getProperty("sun.java2d.uiScale") != null || System.getenv("GDK_SCALE") != null) return 1f
    if (!System.getProperty("os.name").startsWith("Linux") || System.getenv("DISPLAY").isNullOrEmpty()) return 1f
    val dpi = xftDpi() ?: return 1f
    return (dpi / 96f).coerceIn(1f, 4f)
}

/** The Xft.dpi resource of the X server, from `xrdb -query`; null when there is none. */
private fun xftDpi(): Float? = try {
    val process = ProcessBuilder("xrdb", "-query").redirectError(ProcessBuilder.Redirect.DISCARD).start()
    // waited for first: reading until the end would wait for a hung xrdb forever (its output is a few lines)
    if (!process.waitFor(2, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return null
    }
    process.inputStream.bufferedReader().readText().lineSequence().firstOrNull { it.startsWith("Xft.dpi:") }?.substringAfter(':')?.trim()
        ?.toFloatOrNull()
} catch (_: Exception) {
    null // no xrdb
}
