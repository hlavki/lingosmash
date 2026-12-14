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
        val getCommandLineW = linker.downcallHandle(kernel32.findOrThrow("GetCommandLineW"), FunctionDescriptor.of(ValueLayout.ADDRESS))
        // LPWSTR *CommandLineToArgvW(LPCWSTR lpCmdLine, int *pNumArgs)
        val commandLineToArgvW = linker.downcallHandle(
            shell32.findOrThrow("CommandLineToArgvW"),
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS),
        )
        // HLOCAL LocalFree(HLOCAL hMem): CommandLineToArgvW's array is the caller's to free
        val localFree = linker.downcallHandle(kernel32.findOrThrow("LocalFree"), FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS))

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
