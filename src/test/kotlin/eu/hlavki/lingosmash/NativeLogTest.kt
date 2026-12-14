package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_h
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which llama.cpp log levels reach stderr. Needs no native library: the levels are constants of the bindings. */
class NativeLogTest {
    private val debug = llama_h.GGML_LOG_LEVEL_DEBUG()
    private val info = llama_h.GGML_LOG_LEVEL_INFO()
    private val warn = llama_h.GGML_LOG_LEVEL_WARN()
    private val error = llama_h.GGML_LOG_LEVEL_ERROR()
    private val cont = llama_h.GGML_LOG_LEVEL_CONT()

    @AfterTest
    fun reset() {
        NativeLog.verbose = false
    }

    private fun shown(vararg levels: Int): List<Boolean> = levels.map(NativeLog::shows)

    @Test
    fun `by default only errors are shown`() {
        NativeLog.verbose = false
        assertEquals(listOf(false, false, false, true), shown(debug, info, warn, error))
    }

    @Test
    fun `verbose adds INFO and WARN but never DEBUG`() {
        NativeLog.verbose = true
        assertEquals(listOf(false, true, true, true), shown(debug, info, warn, error))
    }

    @Test
    fun `a continuation is shown exactly when the line it continues was`() {
        NativeLog.verbose = false
        assertEquals(listOf(true, true, true, false, false, false), shown(error, cont, cont, warn, cont, cont))
        NativeLog.verbose = true
        assertEquals(listOf(true, true, false, false), shown(info, cont, debug, cont))
    }
}
