package eu.hlavki.lingosmash.ui

import java.io.ByteArrayOutputStream
import java.io.IOException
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
 * Calls [onDoubleCopy] with the text whenever it is copied twice (see [DoubleCopy]).
 *
 * The clipboard is watched by `wl-paste --watch` from wl-clipboard, which runs a command for every change
 * with the content on its standard input; the command here passes it on, ended by a NUL byte. Returns false
 * when that is not possible: no Wayland session, or no wl-paste.
 */
fun watchForDoubleCopy(onDoubleCopy: (String) -> Unit): Boolean {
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
