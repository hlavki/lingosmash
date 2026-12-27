package eu.hlavki.lingosmash.ui

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Timeout
import java.io.File
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * What the X server tells of copies, on an X server of the tests' own (Xvfb, never the desktop's), where a
 * second connection copies as a program does. Skipped where there is no Xvfb, or no Xlib.
 */
@Timeout(30, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class X11ClipboardTest {
    @Test
    fun `the same program copying the same twice is two copies`() {
        val clipboard = assertNotNull(X11Clipboard.open(display))
        val program = Program(display)
        program.copy()
        val first = clipboard.nextCopy()
        Thread.sleep(300)
        program.copy()
        assertApart(first, clipboard.nextCopy())
    }

    @Test
    fun `selected text and exchanged mouse buttons are no copies`() {
        val clipboard = assertNotNull(X11Clipboard.open(display))
        val program = Program(display)
        program.copy()
        val first = clipboard.nextCopy()
        // right after a copy: Xlib gives this event the memory of the last one, with the copy's selection in it
        program.turnMouseButtons()
        program.own("PRIMARY")
        Thread.sleep(300)
        program.copy()
        assertApart(first, clipboard.nextCopy())
    }

    @Test
    fun `a copy tells whether there was a newer one, and whether other text was selected before it`() {
        val clipboard = assertNotNull(X11Clipboard.open(display))
        val program = Program(display)
        program.own("PRIMARY")
        repeat(2) { program.copy() }
        program.own("PRIMARY")
        program.copy()
        clipboard.nextCopy()
        assertEquals(NewerCopy.OF_THE_SAME, clipboard.newerCopy())
        clipboard.nextCopy()
        assertEquals(NewerCopy.OF_ANOTHER_SELECTION, clipboard.newerCopy())
        clipboard.nextCopy()
        assertEquals(NewerCopy.NONE, clipboard.newerCopy())
    }

    @Test
    fun `an X server without XFixes cannot be watched`() {
        assertNull(X11Clipboard.open(startServer("-extension", "XFIXES")))
    }

    @Test
    fun `an X server that is not there cannot be watched`() {
        assertNull(X11Clipboard.open(":4711"))
    }

    /** The second copy was made after the 300 ms the test waited, not right after the first. */
    private fun assertApart(first: Long, second: Long) = assertTrue(second - first in 250..5_000, "${second - first} ms apart")

    companion object {
        /**
         * The X server the tests share. It stays until the tests' process ends: Xlib ends the process when a server goes
         * away under a connection, and the watched ones are never closed.
         */
        private val display by lazy { startServer() }

        /** Starts an Xvfb with [options] and returns its display. */
        private fun startServer(vararg options: String): String {
            assumeTrue(System.getenv("PATH").orEmpty().split(':').any { File(it, "Xvfb").canExecute() }, "no Xvfb")
            for (library in listOf("libX11.so.6", "libXfixes.so.3")) {
                assumeTrue(runCatching { SymbolLookup.libraryLookup(library, Arena.global()) }.isSuccess, "no $library")
            }
            // Xvfb takes a free display and writes its number to the standard output
            val server = ProcessBuilder("Xvfb", "-displayfd", "1", "-nolisten", "tcp", *options)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start()
            Runtime.getRuntime().addShutdownHook(Thread(server::destroy))
            return ":" + checkNotNull(server.inputStream.bufferedReader().readLine()) { "Xvfb did not start" }
        }
    }
}

/** A program with a window on the X server [name], as far as copying takes one. */
private class Program(name: String) {
    private val arena = Arena.global()
    private val x11 = SymbolLookup.libraryLookup("libX11.so.6", arena)
    private val display = call("XOpenDisplay", FunctionDescriptor.of(ADDRESS, ADDRESS))
        .invokeWithArguments(arena.allocateFrom(name)) as MemorySegment
    private val window: Long

    init {
        val root = call("XDefaultRootWindow", FunctionDescriptor.of(JAVA_LONG, ADDRESS)).invokeWithArguments(display)
        window = call(
            "XCreateSimpleWindow",
            FunctionDescriptor.of(JAVA_LONG, ADDRESS, JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_LONG, JAVA_LONG),
        ).invokeWithArguments(display, root, 0, 0, 1, 1, 0, 0L, 0L) as Long
    }

    fun copy() = own("CLIPBOARD")

    fun own(selection: String) {
        val atom = call("XInternAtom", FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS, JAVA_INT))
            .invokeWithArguments(display, arena.allocateFrom(selection), 0)
        call("XSetSelectionOwner", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG, JAVA_LONG, JAVA_LONG))
            .invokeWithArguments(display, atom, window, 0L)
        send()
    }

    /** Exchanges the mouse's buttons, as for the left hand, of which the server tells every client (MappingNotify). */
    fun turnMouseButtons() {
        val buttons = arena.allocate(256)
        val count = call("XGetPointerMapping", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT))
            .invokeWithArguments(display, buttons, 256) as Int
        val turned = buttons.asSlice(0, count.toLong()).toArray(JAVA_BYTE).apply { reverse() }
        call("XSetPointerMapping", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT))
            .invokeWithArguments(display, arena.allocateFrom(JAVA_BYTE, *turned), count)
        send()
    }

    private fun send() {
        call("XSync", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT)).invokeWithArguments(display, 0)
    }

    private fun call(function: String, descriptor: FunctionDescriptor): MethodHandle =
        Linker.nativeLinker().downcallHandle(x11.findOrThrow(function), descriptor)
}
