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
 * Cmd+C+C. Returns false when the clipboard cannot be watched here: on Linux without a Wayland session or
 * without wl-paste.
 */
fun watchForDoubleCopy(onDoubleCopy: (String) -> Unit): Boolean {
    val os = System.getProperty("os.name")
    return when {
        os.startsWith("Windows") -> watchChangeNumber(WindowsClipboard::sequenceNumber, onDoubleCopy)
        os.startsWith("Mac") -> watchChangeNumber(MacPasteboard::changeCount, onDoubleCopy)
        else -> watchWithWlPaste(onDoubleCopy)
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
 * with the content on its standard input; the command here passes it on, ended by a NUL byte. Returns false
 * when that is not possible: no Wayland session, or no wl-paste.
 */
private fun watchWithWlPaste(onDoubleCopy: (String) -> Unit): Boolean {
    if (System.getenv("WAYLAND_DISPLAY").isNullOrEmpty() || !onPath("wl-paste")) return false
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

private fun onPath(program: String): Boolean =
    System.getenv("PATH").orEmpty().split(':').any { java.io.File(it, program).canExecute() }
