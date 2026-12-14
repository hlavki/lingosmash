package eu.hlavki.lingosmash

import java.nio.file.Path

/** Where the native libraries and the model are looked for: command-line option, then environment, then `<home>`. */
object Locations {
    const val DEFAULT_MODEL = "Hy-MT3-7B-IQ2.gguf"

    /**
     * The directory that holds `native/lib` and `models`: the system property `lingosmash.home` (the launcher
     * sets it to its own directory); else the place of the code, see [homeOf]; else the current directory.
     */
    val home: Path = absolute(System.getProperty("lingosmash.home") ?: codeLocation()?.let(::homeOf)?.toString() ?: "")

    fun libDir(option: String?, env: Map<String, String> = System.getenv()): Path =
        (option ?: env.nonEmpty("LLAMA_LIB_DIR"))?.let(::absolute) ?: home.resolve("native/lib")

    fun model(option: String?, env: Map<String, String> = System.getenv()): Path =
        (option ?: env.nonEmpty("LINGOSMASH_MODEL"))?.let(::absolute) ?: home.resolve("models").resolve(DEFAULT_MODEL)

    private fun Map<String, String>.nonEmpty(name: String): String? = this[name]?.takeIf { it.isNotEmpty() }

    private fun absolute(path: String): Path = Path.of(path).toAbsolutePath().normalize()

    /**
     * `<x>` for code in `<x>/lingosmash` or `<x>/<jar>` (a distribution: the executable next to `native/lib`
     * and `models`), and for code in `<x>/target/<file>` or `<x>/target/classes` (a build of the project).
     */
    internal fun homeOf(code: Path): Path? {
        val directory = code.parent ?: return null
        return if (directory.fileName?.toString() == "target") directory.parent else directory
    }

    /** The jar, the classes directory or, in a native image, the executable this class was loaded from. */
    private fun codeLocation(): Path? =
        Locations::class.java.protectionDomain.codeSource?.location?.let { Path.of(it.toURI()) }
}
