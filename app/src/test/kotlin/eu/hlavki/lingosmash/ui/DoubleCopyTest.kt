package eu.hlavki.lingosmash.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DoubleCopyTest {
    @Test
    fun `the same text twice within a second is a double copy`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 1_000))
        assertTrue(detector.isSecond("Good morning", 1_300))
    }

    @Test
    fun `a single copy, another text, or a slow second copy are not`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("one", 0))
        assertFalse(detector.isSecond("two", 300))
        assertFalse(detector.isSecond("two", 300 + 2_000), "too late")
        assertFalse(detector.isSecond("three", 5_000))
    }

    @Test
    fun `two copies within milliseconds come from a program, not from two key presses`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 1_000))
        assertFalse(detector.isSecond("Good morning", 1_010))
        assertTrue(detector.isSecond("Good morning", 1_310), "but the next one, at a human distance, counts")
    }

    @Test
    fun `three presses are one request`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 0))
        assertTrue(detector.isSecond("Good morning", 250))
        assertFalse(detector.isSecond("Good morning", 500))
        assertTrue(detector.isSecond("Good morning", 750), "the third and a fourth make the next pair")
    }

    @Test
    fun `an empty clipboard is nothing to translate and breaks a pair`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("  ", 0))
        assertFalse(detector.isSecond("  ", 250))
        assertFalse(detector.isSecond("text", 300))
        assertFalse(detector.isSecond("", 400))
        assertFalse(detector.isSecond("text", 500))
    }

    @Test
    fun `on Linux wl-paste watches a Wayland session and the X server an X11 one`() {
        val wayland = mapOf("WAYLAND_DISPLAY" to "wayland-0", "DISPLAY" to ":0", "XDG_SESSION_TYPE" to "wayland")
        assertEquals(LinuxClipboardWatch.WL_PASTE, linuxClipboardWatch(wayland, hasWlPaste = true))
        for (session in listOf(mapOf("DISPLAY" to ":0"), mapOf("DISPLAY" to ":0", "XDG_SESSION_TYPE" to "x11", "WAYLAND_DISPLAY" to ""))) {
            assertEquals(LinuxClipboardWatch.X11, linuxClipboardWatch(session, hasWlPaste = true), "$session")
        }
        assertNull(linuxClipboardWatch(emptyMap(), hasWlPaste = true))
    }

    @Test
    fun `a Wayland session is not watched through its X server`() {
        assertNull(linuxClipboardWatch(mapOf("WAYLAND_DISPLAY" to "wayland-0", "DISPLAY" to ":0"), hasWlPaste = false))
        assertNull(linuxClipboardWatch(mapOf("XDG_SESSION_TYPE" to "wayland", "DISPLAY" to ":0"), hasWlPaste = false))
    }

    @Test
    fun `two presses while the X server's clock starts again are a pair`() {
        val detector = DoubleCopy()
        val first = X11Clipboard.timeAfter(previous = 0, serverTime = 0xFFFF_FF80)
        assertEquals(0xFFFF_FF80, first)
        assertFalse(detector.isSecond("Good morning", first))
        // 128 ms to the clock's end, and 172 after it
        val second = X11Clipboard.timeAfter(first, serverTime = 172)
        assertEquals(300, second - first)
        assertTrue(detector.isSecond("Good morning", second))
        assertEquals(1_000, X11Clipboard.timeAfter(second, serverTime = 1_172) - second, "and it goes on from there")
    }

    @Test
    fun `a copy whose text was refused because of the next one is read again`() {
        val answers = mutableListOf(null, "Good morning")
        assertEquals("Good morning", copiedText({ answers.removeFirst() }, newer = { NewerCopy.OF_THE_SAME }))
    }

    @Test
    fun `two texts copied in quick succession are no pair, though the first read finds the second`() {
        val detector = DoubleCopy()
        val first = copiedText({ "the next line" }, newer = { NewerCopy.OF_ANOTHER_SELECTION })
        assertFalse(detector.isSecond(first.orEmpty(), 1_000))
        val second = copiedText({ "the next line" }, newer = { NewerCopy.NONE })
        assertFalse(detector.isSecond(second.orEmpty(), 1_400))
    }

    @Test
    fun `a copy that is no text is read once`() {
        var reads = 0
        assertNull(copiedText({ reads++; null }, newer = { NewerCopy.NONE }))
        assertEquals(1, reads)
    }
}
