package eu.hlavki.lingosmash.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The tray's pictures, which are drawn before Compose's application starts. A class of its own, so that
 * `-Dtest=TrayImageTest` runs it in a JVM where nothing has started Compose: drawn through a Compose painter,
 * it failed there on Windows ("No Compose UI graphics implementation is registered").
 */
class TrayImageTest {
    @Test
    fun `the tray's pictures are drawn by Skia alone, in one colour or in the brand's`() {
        val mono = trayImage(TrayIcon.MONO, dark = true, size = 32)
        assertEquals(32, mono.width)
        val pixels = (0 until 32).flatMap { y -> (0 until 32).map { x -> mono.getRGB(x, y) } }
        val shown = pixels.filter { it ushr 24 > 0x80 }
        assertTrue(shown.size > 150, "${shown.size} pixels of the symbol")
        assertTrue(shown.all { it and 0xFFFFFF == 0xFFFFFF }, "white on a dark panel")
        val color = trayImage(TrayIcon.COLOR, dark = true, size = 32)
        assertTrue((0 until 32).any { y ->
            (0 until 32).any { x ->
                color.getRGB(x, y).let { it ushr 24 > 0x80 && it and 0xFF > 0xC0 && it shr 16 and 0xFF < 0x60 }
            }
        }, "a blue pixel")
    }
}
