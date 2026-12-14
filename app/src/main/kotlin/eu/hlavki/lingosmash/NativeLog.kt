package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.ggml_log_callback
import eu.hlavki.lingosmash.ffi.llama_h
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment

/**
 * Receives llama.cpp's log. Without a callback llama.cpp writes every message, DEBUG included, to stderr:
 * about 2,900 lines for one model load.
 *
 * What is passed on to stderr: ERROR only; with [verbose] also INFO and WARN; DEBUG never.
 */
object NativeLog {
    @Volatile
    var verbose = false

    /** Whether the line that is being written is shown; a message of level CONT continues that line. */
    private var showing = false

    /** Registers [onLog] with llama.cpp (which passes it on to ggml and the backends). Call before anything logs. */
    fun install() {
        // An upcall stub is a piece of native code that calls back into the JVM. llama.cpp keeps the pointer
        // for the rest of the process, so the stub lives in the global arena and is never freed.
        val stub = ggml_log_callback.allocate(::onLog, Arena.global())
        llama_h.llama_log_set(stub, MemorySegment.NULL)
    }

    /** `void (*ggml_log_callback)(enum ggml_log_level level, const char * text, void * user_data)` */
    @Suppress("UNUSED_PARAMETER")
    private fun onLog(level: Int, text: MemorySegment, userData: MemorySegment) {
        try {
            if (shows(level)) System.err.print(text.getString(0)) // the text brings its own line end
        } catch (_: Throwable) {
            // an exception that leaves an upcall terminates the JVM
        }
    }

    @Synchronized
    internal fun shows(level: Int): Boolean {
        if (level != llama_h.GGML_LOG_LEVEL_CONT()) {
            val lowest = if (verbose) llama_h.GGML_LOG_LEVEL_INFO() else llama_h.GGML_LOG_LEVEL_ERROR()
            showing = level >= lowest
        }
        return showing
    }
}
