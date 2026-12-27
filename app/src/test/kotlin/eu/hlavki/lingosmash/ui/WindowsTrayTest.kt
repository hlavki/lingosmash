package eu.hlavki.lingosmash.ui

import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_INT
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the Windows tray hands to Shell_NotifyIconW for a message, without Windows: the fields of NOTIFYICONDATAW
 * at their places in shellapi.h on x64.
 */
class WindowsTrayTest {
    private fun balloon(arena: Arena, title: String, text: String) =
        WindowsTray.balloon(arena, MemorySegment.ofAddress(0x1234), TrayMessage(title, text))

    private fun MemorySegment.text() = getString(304, Charsets.UTF_16LE)

    private fun MemorySegment.title() = getString(820, Charsets.UTF_16LE)

    @Test
    fun `a message goes to the tray's icon and changes nothing else of it`() = Arena.ofConfined().use { arena ->
        val data = balloon(arena, "report.docx", "Gespeichert als Übersicht.sk.docx")
        assertEquals(976, data.byteSize())
        assertEquals(976, data.get(JAVA_INT, 0))
        assertEquals(0x1234, data.get(ADDRESS, 8).address())
        assertEquals(1, data.get(JAVA_INT, 16), "the icon's number")
        assertEquals(0x10, data.get(JAVA_INT, 20), "NIF_INFO alone: icon, tooltip and clicks stay")
        assertEquals("report.docx" to "Gespeichert als Übersicht.sk.docx", data.title() to data.text())
    }

    @Test
    fun `a text that is too long ends in dots, within its field and never in half a character`() = Arena.ofConfined().use { arena ->
        val whole = balloon(arena, "a".repeat(63), "b".repeat(255))
        assertEquals("a".repeat(63) to "b".repeat(255), whole.title() to whole.text())
        val cut = balloon(arena, "a".repeat(61) + "😀.docx", "b".repeat(300))
        assertEquals("a".repeat(61) + "…", cut.title())
        assertEquals("b".repeat(254) + "…", cut.text())
    }
}
