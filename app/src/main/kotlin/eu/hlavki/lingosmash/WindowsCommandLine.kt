package eu.hlavki.lingosmash

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout

/**
 * The arguments as they were typed, on Windows.
 *
 * Java's launcher on Windows decodes the command line in the "ANSI" code page: 1252 on an English Windows,
 * which has no "ň", so "Dobrý deň" arrives as "Dobrý de?". Windows keeps the command line in UTF-16 as well.
 * [arguments] reads it with GetCommandLineW and splits it with CommandLineToArgvW, both through FFM, the same
 * way as llama.cpp is called, and uses its last arguments in place of Java's.
 */
object WindowsCommandLine {
    fun arguments(javaArgs: Array<String>): Array<String> {
        if (!System.getProperty("os.name").startsWith("Windows") || javaArgs.isEmpty()) return javaArgs
        val wide = try {
            wideArguments()
        } catch (_: Throwable) {
            return javaArgs // whatever went wrong, Java's arguments are still there
        }
        return choose(wide, javaArgs)
    }

    /**
     * The last of [wide] in place of [javaArgs], if they are the same arguments: character for character,
     * except where Java has another character for one that is not ASCII. Anything else, such as a file
     * pattern the launcher has expanded, leaves Java's arguments as they are.
     */
    internal fun choose(wide: List<String>, javaArgs: Array<String>): Array<String> {
        if (wide.size < javaArgs.size) return javaArgs
        val tail = wide.takeLast(javaArgs.size)
        val same = tail.zip(javaArgs).all { (w, j) -> w.length == j.length && w.indices.all { w[it] == j[it] || w[it].code > 127 } }
        return if (same) tail.toTypedArray() else javaArgs
    }

    private fun wideArguments(): List<String> = Arena.ofConfined().use { arena ->
        val linker = Linker.nativeLinker()
        val kernel32 = SymbolLookup.libraryLookup("kernel32", arena)
        val shell32 = SymbolLookup.libraryLookup("shell32", arena)
        // LPWSTR GetCommandLineW(void)
        val getCommandLineW = linker.downcallHandle(kernel32.findOrThrow("GetCommandLineW"), HandWrittenCalls.GET_COMMAND_LINE_W)
        // LPWSTR *CommandLineToArgvW(LPCWSTR lpCmdLine, int *pNumArgs)
        val commandLineToArgvW = linker.downcallHandle(
            shell32.findOrThrow("CommandLineToArgvW"),
            HandWrittenCalls.COMMAND_LINE_TO_ARGV_W,
        )
        // HLOCAL LocalFree(HLOCAL hMem): CommandLineToArgvW's array is the caller's to free
        val localFree = linker.downcallHandle(kernel32.findOrThrow("LocalFree"), HandWrittenCalls.LOCAL_FREE)

        val count = arena.allocate(ValueLayout.JAVA_INT)
        val argv = commandLineToArgvW.invoke(getCommandLineW.invoke() as MemorySegment, count) as MemorySegment
        if (argv == MemorySegment.NULL) return emptyList()
        try {
            val n = count.get(ValueLayout.JAVA_INT, 0)
            // argv is an array of n pointers to NUL-terminated UTF-16 strings; FFM sees zero-length segments
            val pointers = argv.reinterpret(n * ValueLayout.ADDRESS.byteSize())
            (0 until n).map { i ->
                pointers.getAtIndex(ValueLayout.ADDRESS, i.toLong()).reinterpret(Long.MAX_VALUE).getString(0, Charsets.UTF_16LE)
            }
        } finally {
            localFree.invoke(argv)
        }
    }
}

/**
 * The Windows console in UTF-8 while the program runs, as `chcp 65001` would set it: lingosmash writes its
 * translation as UTF-8 bytes, and a console in the "OEM" code page (437, 852) would show them as other letters.
 * Both code pages are set back when the program ends; the console belongs to whoever started it.
 */
object WindowsConsole {
    private const val UTF_8 = 65001

    fun <T> inUtf8(run: () -> T): T {
        if (!System.getProperty("os.name").startsWith("Windows")) return run()
        val restore = try {
            switchToUtf8()
        } catch (_: Throwable) {
            null // no console (output redirected, a service): nothing to switch
        }
        try {
            return run()
        } finally {
            restore?.invoke()
        }
    }

    /** Sets both code pages to UTF-8; returns what sets the earlier ones back. */
    private fun switchToUtf8(): () -> Unit {
        val linker = Linker.nativeLinker()
        val kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global())
        fun call(name: String, descriptor: java.lang.foreign.FunctionDescriptor) =
            linker.downcallHandle(kernel32.findOrThrow(name), descriptor)

        val getOutput = call("GetConsoleOutputCP", HandWrittenCalls.GET_CODE_PAGE)
        val getInput = call("GetConsoleCP", HandWrittenCalls.GET_CODE_PAGE)
        val setOutput = call("SetConsoleOutputCP", HandWrittenCalls.SET_CODE_PAGE)
        val setInput = call("SetConsoleCP", HandWrittenCalls.SET_CODE_PAGE)
        val output = getOutput.invoke() as Int
        val input = getInput.invoke() as Int
        if (output == 0 && input == 0) return {} // no console
        setOutput.invoke(UTF_8)
        setInput.invoke(UTF_8)
        return {
            if (output != 0) setOutput.invoke(output)
            if (input != 0) setInput.invoke(input)
        }
    }
}
