package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_h
import java.lang.foreign.SymbolLookup
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads the llama.cpp shared libraries from a directory chosen at run time and initialises llama.cpp.
 *
 * The generated bindings in `eu.hlavki.lingosmash.ffi` look symbols up in the libraries that were loaded with
 * `System.load` by a class of their own class loader (`SymbolLookup.loaderLookup()`). This object is such a
 * class, so [load] has to run before the first call into `llama_h`.
 */
object NativeLibs {
    private val windows = System.getProperty("os.name").startsWith("Windows")
    private val macos = System.getProperty("os.name").startsWith("Mac")

    /**
     * The libraries in dependency order: llama needs ggml, both need ggml-base. Once a library is loaded the
     * system does not search for it again, so loading them by absolute path decides which files are used:
     * a foreign LD_LIBRARY_PATH (Linux) or another llama.cpp on the PATH (Windows) cannot slip in.
     *
     * On Linux the names are the SONAMEs. On Windows ggml-base.dll needs LLVM's OpenMP runtime, which the
     * llama.cpp release puts next to it; Windows would look for it only next to java.exe and on the PATH,
     * so it is loaded first as well. The backends (ggml-cpu-*.dll) find all of them loaded. On macOS libggml
     * links its backends (CPU, Metal, BLAS, RPC), which the system finds next to it (@rpath = @loader_path).
     */
    private val LIBRARIES = when {
        windows -> listOf("libomp.dll", "ggml-base.dll", "ggml.dll", "llama.dll")
        macos -> listOf("libggml-base.1.dylib", "libggml.1.dylib", "libllama.1.dylib")
        else -> listOf("libggml-base.so.1", "libggml.so.1", "libllama.so.1")
    }

    /** The file of llama itself, to tell whether a directory has the libraries. */
    val LLAMA: String get() = LIBRARIES.last()

    private var loadedFrom: Path? = null

    /** Once per process; a second call with the same directory does nothing. */
    @Synchronized
    fun load(libDir: Path) {
        val dir = libDir.toAbsolutePath().normalize()
        loadedFrom?.let {
            check(it == dir) { "llama.cpp is already loaded from $it" }
            return
        }

        val files = LIBRARIES.map(dir::resolve)
        files.firstOrNull { !Files.isRegularFile(it) }?.let {
            throw Failure(
                "llama.cpp library not found: $it (--lib-dir or \$LLAMA_LIB_DIR names their folder; " +
                        "in a checkout of the project, ./get-llama.sh fetches them)",
            )
        }
        // The backends' own imports (vulkan-1.dll, for one) are searched for by Windows' default order, which
        // includes the current directory: a DLL planted where the user runs the program would be loaded.
        if (windows) withoutCurrentDirectoryInDllSearch()
        for (file in files) {
            try {
                System.load(file.toString())
            } catch (e: UnsatisfiedLinkError) {
                // The JVM's message names the file and why; a native image only says that it failed.
                val reason = e.message.orEmpty().removePrefix("$file: ")
                val needs = when {
                    windows -> "the Visual C++ runtime, which comes with Java"
                    macos -> "macOS on Apple silicon (arm64)"
                    else -> "glibc 2.34, libstdc++.so.6 and libgomp.so.1"
                }
                throw Failure("cannot load $file: $reason (llama.cpp needs $needs)")
            }
        }

        // A failed assertion in ggml aborts the process; on Linux it first starts gdb against the JVM.
        if (!windows) setenv("GGML_NO_BACKTRACE", "1")

        // Before anything that logs.
        NativeLog.install()

        // The CPU and GPU backends are separate libggml-*.so (ggml-*.dll) files, picked at run time. Left to itself,
        // llama_backend_init() would look for them next to the java executable and in the current directory.
        Arena.ofConfined().use { arena ->
            llama_h.ggml_backend_load_all_from_path(arena.allocateFrom(dir.toString()))
        }
        if (llama_h.ggml_backend_reg_count() == 0L) {
            throw Failure("no usable backend in $dir: its libggml-cpu-* files are missing; unpack the distribution again")
        }

        // llama_backend_free() is never called: llama.cpp stays initialised until the process ends.
        llama_h.llama_backend_init()
        loadedFrom = dir
    }

    /** `BOOL SetDllDirectoryW(LPCWSTR lpPathName)` with "": the current directory leaves the DLL search order. */
    private fun withoutCurrentDirectoryInDllSearch() = Arena.ofConfined().use { arena ->
        val linker = Linker.nativeLinker()
        val setDllDirectoryW = linker.downcallHandle(
            SymbolLookup.libraryLookup("kernel32", arena).findOrThrow("SetDllDirectoryW"),
            HandWrittenCalls.SET_DLL_DIRECTORY_W,
        )
        val ok = setDllDirectoryW.invoke(arena.allocateFrom("", Charsets.UTF_16LE)) as Int
        check(ok != 0) { "SetDllDirectoryW failed" }
    }


    /**
     * setenv() from libc, called through a hand-written downcall handle: the same thing jextract generates
     * for every llama.cpp function. Java itself has no way to change the environment of its own process.
     */
    private fun setenv(name: String, value: String) {
        val linker = Linker.nativeLinker()
        val setenv = linker.downcallHandle(linker.defaultLookup().findOrThrow("setenv"), HandWrittenCalls.SETENV)
        Arena.ofConfined().use { arena ->
            val result = setenv.invoke(arena.allocateFrom(name), arena.allocateFrom(value), 1) as Int
            check(result == 0) { "setenv($name) failed" }
        }
    }
}
