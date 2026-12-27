package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.HandWrittenCalls
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.lang.foreign.Arena
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import kotlin.concurrent.thread

/**
 * Ctrl+C+C: the same text copied twice in quick succession. A program cannot watch the keyboard of other
 * windows under Wayland, but it can watch the clipboard, and every Ctrl+C puts the text there anew.
 *
 * Of the text copied last only a hash is kept. Two copies closer together than [shortest] milliseconds are
 * taken for one: a program that sets the clipboard twice, not a person.
 */
class DoubleCopy(private val shortest: Long = 60, private val longest: Long = 900) {
    private var previous: Int? = null
    private var previousAt = 0L

    /** Tells whether [text], copied at [now] (milliseconds), is the second of two such copies. */
    fun isSecond(text: String, now: Long): Boolean {
        if (text.isBlank()) {
            previous = null
            return false
        }
        val hash = text.hashCode() * 31 + text.length
        val second = hash == previous && now - previousAt in shortest..longest
        // after a hit the next copy starts a new pair: three presses are one request, not two
        previous = if (second) null else hash
        previousAt = now
        return second
    }
}

/**
 * Calls [onDoubleCopy] with the text whenever it is copied twice (see [DoubleCopy]): Ctrl+C+C, on macOS
 * Cmd+C+C. Returns false when the clipboard cannot be watched here (on Linux see [linuxClipboardWatch]).
 */
fun watchForDoubleCopy(onDoubleCopy: (String) -> Unit): Boolean {
    val os = System.getProperty("os.name")
    return when {
        os.startsWith("Windows") -> watchChangeNumber(WindowsClipboard::sequenceNumber, onDoubleCopy)
        os.startsWith("Mac") -> watchChangeNumber(MacPasteboard::changeCount, onDoubleCopy)
        else -> when (linuxClipboardWatch(System.getenv(), hasWlPaste = onPath("wl-paste"))) {
            LinuxClipboardWatch.WL_PASTE -> watchWithWlPaste(onDoubleCopy)
            LinuxClipboardWatch.X11 -> watchWithX11(onDoubleCopy)
            null -> false
        }
    }
}

/** What tells of a copy on Linux: wl-clipboard's `wl-paste` under Wayland, the X server under X11. */
internal enum class LinuxClipboardWatch { WL_PASTE, X11 }

/**
 * What watches the clipboard in the session [env] describes; null for nothing. A Wayland session without
 * wl-paste is not watched through its X server (XWayland): whether that one hears of a copy made in a Wayland
 * window is the compositor's decision, and Ctrl+C+C that works in some windows only is worse than none.
 */
internal fun linuxClipboardWatch(env: Map<String, String>, hasWlPaste: Boolean): LinuxClipboardWatch? {
    fun isSet(name: String) = !env[name].isNullOrEmpty()
    return when {
        isSet("WAYLAND_DISPLAY") -> LinuxClipboardWatch.WL_PASTE.takeIf { hasWlPaste }
        env["XDG_SESSION_TYPE"] == "wayland" -> null
        isSet("DISPLAY") -> LinuxClipboardWatch.X11
        else -> null
    }
}

/**
 * Windows and macOS number every change of the clipboard. A thread looks at that number 25 times a second,
 * which costs nothing measurable and needs no window of its own, and reads the text when it changed.
 * Returns false when the number cannot be read.
 */
private fun watchChangeNumber(changeNumber: () -> Long, onDoubleCopy: (String) -> Unit): Boolean {
    var last = try {
        changeNumber()
    } catch (_: Throwable) {
        return false // the system's library or function is not there
    }
    thread(isDaemon = true, name = "clipboard-watch") {
        val detector = DoubleCopy()
        while (true) {
            Thread.sleep(40)
            if (changeNumber() == last) continue
            val at = System.nanoTime() / 1_000_000
            // A program puts a copy there in several formats, one after the other, each a change of its own:
            // the formats of one copy are one change.
            Thread.sleep(20)
            last = changeNumber()
            // not text (an image, files) is "": no pair with the text before it
            val text = clipboardTextNow().orEmpty()
            if (detector.isSecond(text, at)) onDoubleCopy(text)
        }
    }
    return true
}

/** The clipboard's text, or null for none; a few tries while the program that copies still holds it open. */
private fun clipboardTextNow(): String? {
    repeat(5) {
        try {
            return Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
        } catch (_: IllegalStateException) {
            Thread.sleep(20) // the clipboard is open in another program
        } catch (_: Exception) {
            return null // empty, or not text
        }
    }
    return null
}

/** `GetClipboardSequenceNumber` of user32: every change of the clipboard counts it up. */
private object WindowsClipboard {
    private val handle by lazy {
        Linker.nativeLinker().downcallHandle(
            SymbolLookup.libraryLookup("user32", Arena.global()).findOrThrow("GetClipboardSequenceNumber"),
            HandWrittenCalls.GET_CLIPBOARD_SEQUENCE_NUMBER,
        )
    }

    fun sequenceNumber(): Long = (handle.invoke() as Int).toLong() and 0xFFFF_FFFFL
}

/** `[[NSPasteboard generalPasteboard] changeCount]`, through the Objective-C runtime: every change counts it up. */
private object MacPasteboard {
    private val linker = Linker.nativeLinker()
    private val objc = SymbolLookup.libraryLookup("/usr/lib/libobjc.A.dylib", Arena.global())

    private val pasteboard: MemorySegment
    private val changeCountSelector: MemorySegment
    private val sendForLong = linker.downcallHandle(objc.findOrThrow("objc_msgSend"), HandWrittenCalls.OBJC_SEND_FOR_LONG)

    init {
        // NSPasteboard is AppKit's; the window loads AppKit too, perhaps later than this
        SymbolLookup.libraryLookup("/System/Library/Frameworks/AppKit.framework/AppKit", Arena.global())
        val getClass = linker.downcallHandle(objc.findOrThrow("objc_getClass"), HandWrittenCalls.OBJC_LOOKUP)
        val selector = linker.downcallHandle(objc.findOrThrow("sel_registerName"), HandWrittenCalls.OBJC_LOOKUP)
        val sendForObject = linker.downcallHandle(objc.findOrThrow("objc_msgSend"), HandWrittenCalls.OBJC_SEND_FOR_OBJECT)
        fun name(text: String) = Arena.global().allocateFrom(text)
        val pasteboardClass = getClass.invoke(name("NSPasteboard")) as MemorySegment
        check(pasteboardClass != MemorySegment.NULL) { "no NSPasteboard" }
        pasteboard = sendForObject.invoke(pasteboardClass, selector.invoke(name("generalPasteboard")) as MemorySegment) as MemorySegment
        changeCountSelector = selector.invoke(name("changeCount")) as MemorySegment
    }

    fun changeCount(): Long = sendForLong.invoke(pasteboard, changeCountSelector) as Long
}

/**
 * Linux: the clipboard is watched by `wl-paste --watch` from wl-clipboard, which runs a command for every change
 * with the content on its standard input; the command here passes it on, ended by a NUL byte.
 */
private fun watchWithWlPaste(onDoubleCopy: (String) -> Unit): Boolean {
    val watch = listOf("wl-paste", "--type", "text", "--watch", "sh", "-c", "cat; printf '\\0'")
    // setpriv makes the kernel end the watcher when the thread that started it ends, however that happens
    val command = if (onPath("setpriv")) listOf("setpriv", "--pdeathsig", "TERM") + watch else watch
    // The thread starts the process itself and lives as long as it reads from it: see setpriv above.
    thread(isDaemon = true, name = "clipboard-watch") {
        try {
            val process = ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            try {
                Runtime.getRuntime().addShutdownHook(Thread(process::destroy))
            } catch (_: IllegalStateException) {
                process.destroy() // the program is ending already
                return@thread
            }
            val detector = DoubleCopy()
            val input = process.inputStream.buffered()
            var content = ByteArrayOutputStream()
            while (true) {
                val byte = input.read()
                if (byte < 0) break
                if (byte != 0) {
                    content.write(byte)
                    continue
                }
                val text = content.toString(Charsets.UTF_8)
                // a new buffer: reset() would keep the bytes of every copied text, passwords too, in memory
                content = ByteArrayOutputStream()
                if (detector.isSecond(text, System.nanoTime() / 1_000_000)) onDoubleCopy(text)
            }
        } catch (_: IOException) {
            // the watcher could not be started or has gone: no Ctrl+C+C, everything else works
        }
    }
    return true
}

/** Linux under X11: a thread waits for the X server to tell of a copy, and reads the text then. False without XFixes. */
private fun watchWithX11(onDoubleCopy: (String) -> Unit): Boolean {
    val clipboard = X11Clipboard.open() ?: return false
    thread(isDaemon = true, name = "clipboard-watch") {
        val detector = DoubleCopy()
        while (true) {
            val at = clipboard.nextCopy()
            // not text (an image, files) is "": no pair with the text before it
            val text = copiedText(::clipboardTextNow, clipboard::newerCopy).orEmpty()
            if (detector.isSecond(text, at)) onDoubleCopy(text)
        }
    }
    return true
}

/** What was copied after the copy that is being read. */
internal enum class NewerCopy { NONE, OF_THE_SAME, OF_ANOTHER_SELECTION }

/**
 * The text of a copy, from the clipboard ([read]); null for no text. Reading takes AWT up to half a second under
 * X11, and the second press of Ctrl+C+C can come before the first one's text is there ([newer], asked after it). A
 * program (Qt's do) may then refuse the older request, and [read] is asked again. When other text was selected in
 * between, what was read may be that text already: it must not count for both copies, so this one has none.
 */
internal fun copiedText(read: () -> String?, newer: () -> NewerCopy): String? {
    val text = read()
    return when (newer()) {
        NewerCopy.NONE -> text
        NewerCopy.OF_THE_SAME -> text ?: read()
        NewerCopy.OF_ANOTHER_SELECTION -> null
    }
}

/**
 * The clipboard of an X server, watched over a connection of its own: Xlib's calls, and the XFixes extension's
 * event for a new owner of the CLIPBOARD selection. A program takes the ownership with every Ctrl+C, also of the
 * text it owns already, and once for all formats of a copy: one event is one copy. The PRIMARY selection, which a
 * program takes when text is selected, tells whether two copies can be of the same text.
 *
 * The connection is used by one thread at a time. When the X server goes away, Xlib ends the process, as it does
 * through AWT's connection: without its display there is no window to keep.
 */
internal class X11Clipboard private constructor(
    private val display: MemorySegment, private val newOwner: Int, private val clipboard: Long,
) {
    private val event = Arena.global().allocate(X_EVENT_SIZE, 8)

    /** When the last copy was made, as [nextCopy] tells it. */
    private var last = 0L

    /** The new owners the server told of that [nextCopy] has not come to: which selection, and when. */
    private val waiting = ArrayDeque<Pair<Long, Long>>()

    /** Waits for the next copy; when it was made, in milliseconds of the X server's clock (see [timeAfter]). */
    fun nextCopy(): Long {
        while (true) {
            while (waiting.isEmpty()) takeEvent()
            val (selection, at) = waiting.removeFirst()
            if (selection != clipboard) continue
            last = timeAfter(last, at)
            return last
        }
    }

    /** What was copied after the copy [nextCopy] told of, as far as the server has told. */
    fun newerCopy(): NewerCopy {
        while (Xlib.pending.invoke(display) as Int > 0) takeEvent()
        val copy = waiting.indexOfFirst { (selection, _) -> selection == clipboard }
        return if (copy < 0) NewerCopy.NONE else if (copy == 0) NewerCopy.OF_THE_SAME else NewerCopy.OF_ANOTHER_SELECTION
    }

    /** Takes the server's next event, and waits for it when there is none. */
    private fun takeEvent() {
        Xlib.nextEvent.invoke(display, event) as Int
        // the server tells every client of exchanged mouse buttons too, asked or not
        if (event.get(ValueLayout.JAVA_INT, 0) != newOwner) return
        waiting += event.get(ValueLayout.JAVA_LONG, SELECTION_OFFSET) to event.get(ValueLayout.JAVA_LONG, TIMESTAMP_OFFSET)
    }

    companion object {
        /** `sizeof(XEvent)` on 64-bit: a union padded to 24 longs. */
        private const val X_EVENT_SIZE = 192L

        /** `offsetof(XFixesSelectionNotifyEvent, selection)` and `timestamp` on 64-bit. */
        private const val SELECTION_OFFSET = 56L
        private const val TIMESTAMP_OFFSET = 64L

        /** `XFixesSetSelectionOwnerNotifyMask`; the event itself, XFixesSelectionNotify, is the extension's first. */
        private const val NEW_OWNER = 1L

        /**
         * The time [serverTime] of the X server as a number that goes on from the [previous] one: the server counts
         * in 32 bits, which start again at 0 every 49.7 days.
         */
        internal fun timeAfter(previous: Long, serverTime: Long): Long = previous + ((serverTime - previous) and 0xFFFF_FFFFL)

        /** Watches the X server [name], by default `$DISPLAY`'s; null when it, its XFixes or the libraries are not there. */
        fun open(name: String? = null): X11Clipboard? = try {
            Arena.ofConfined().use { arena ->
                // Must come before every other call of Xlib in the process. AWT makes it too, later than this.
                Xlib.initThreads.invoke() as Int
                val display = Xlib.openDisplay.invoke(name?.let(arena::allocateFrom) ?: MemorySegment.NULL) as MemorySegment
                if (display == MemorySegment.NULL) null else watch(display, arena)
            }
        } catch (_: Throwable) {
            null // a library or a function is not there
        }

        private fun watch(display: MemorySegment, arena: Arena): X11Clipboard? {
            val firstEvent = arena.allocate(ValueLayout.JAVA_INT)
            val firstError = arena.allocate(ValueLayout.JAVA_INT)
            if (Xlib.queryXFixes.invoke(display, firstEvent, firstError) as Int == 0) {
                Xlib.closeDisplay.invoke(display) as Int
                return null
            }
            fun selection(name: String) = Xlib.internAtom.invoke(display, arena.allocateFrom(name), 0) as Long
            val clipboard = selection("CLIPBOARD")
            val root = Xlib.defaultRootWindow.invoke(display) as Long
            for (watched in listOf(clipboard, selection("PRIMARY"))) Xlib.selectSelectionInput.invoke(display, root, watched, NEW_OWNER)
            // Xlib keeps its requests until it waits for something: after this the server has them
            Xlib.sync.invoke(display, 0) as Int
            return X11Clipboard(display, newOwner = firstEvent.get(ValueLayout.JAVA_INT, 0), clipboard)
        }
    }
}

/** The functions of the system's libX11 and libXfixes that [X11Clipboard] calls. */
private object Xlib {
    private val linker = Linker.nativeLinker()
    private val x11 = SymbolLookup.libraryLookup("libX11.so.6", Arena.global())
    private val xfixes = SymbolLookup.libraryLookup("libXfixes.so.3", Arena.global())

    val initThreads = linker.downcallHandle(x11.findOrThrow("XInitThreads"), HandWrittenCalls.X_INIT_THREADS)
    val openDisplay = linker.downcallHandle(x11.findOrThrow("XOpenDisplay"), HandWrittenCalls.X_OPEN_DISPLAY)
    val closeDisplay = linker.downcallHandle(x11.findOrThrow("XCloseDisplay"), HandWrittenCalls.X_CLOSE_DISPLAY)
    val defaultRootWindow = linker.downcallHandle(x11.findOrThrow("XDefaultRootWindow"), HandWrittenCalls.X_DEFAULT_ROOT_WINDOW)
    val internAtom = linker.downcallHandle(x11.findOrThrow("XInternAtom"), HandWrittenCalls.X_INTERN_ATOM)
    val sync = linker.downcallHandle(x11.findOrThrow("XSync"), HandWrittenCalls.X_SYNC)
    val pending = linker.downcallHandle(x11.findOrThrow("XPending"), HandWrittenCalls.X_PENDING)
    val nextEvent = linker.downcallHandle(x11.findOrThrow("XNextEvent"), HandWrittenCalls.X_NEXT_EVENT)
    val queryXFixes = linker.downcallHandle(xfixes.findOrThrow("XFixesQueryExtension"), HandWrittenCalls.X_FIXES_QUERY_EXTENSION)
    val selectSelectionInput =
        linker.downcallHandle(xfixes.findOrThrow("XFixesSelectSelectionInput"), HandWrittenCalls.X_FIXES_SELECT_SELECTION_INPUT)
}

private fun onPath(program: String): Boolean =
    System.getenv("PATH").orEmpty().split(':').any { java.io.File(it, program).canExecute() }
