package eu.hlavki.lingosmash

import java.nio.file.Files
import java.nio.file.Path

/**
 * The model to use: [file], and the known model it is, if it is one (then it can be downloaded when the file
 * is not there yet).
 */
class ModelChoice(val file: Path, val known: KnownModel?)

/** Where the native libraries and the models are: command-line option, then environment, then defaults. */
object Locations {

    /**
     * The directory that holds `native/lib` and `models`: the system property `lingosmash.home` (the launcher
     * sets it to its own directory); else the place of the code, see [homeOf]; else the current directory.
     */
    val home: Path = absolute(System.getProperty("lingosmash.home") ?: codeLocation()?.let(::homeOf)?.toString() ?: "")

    /**
     * The llama.cpp libraries: `--lib-dir`, else `$LLAMA_LIB_DIR`, else the launcher's system property
     * `lingosmash.libdir` (the macOS app bundle keeps them in `Contents/Frameworks`, where code belongs in a
     * bundle), else `<home>/native/lib`.
     */
    fun libDir(
        option: String?,
        env: Map<String, String> = System.getenv(),
        launcher: String? = System.getProperty("lingosmash.libdir"),
    ): Path = (option ?: env.nonEmpty("LLAMA_LIB_DIR") ?: launcher?.takeIf { it.isNotEmpty() })?.let(::absolute)
        ?: home.resolve("native/lib")

    /**
     * The model of `--model` (else `$LINGOSMASH_MODEL`, else the default model): a known model's name or a
     * file. A known model is taken from `<home>/models` when it is there (a checkout of the project), else
     * from [modelsDir], where it is downloaded on first use.
     */
    fun model(option: String?, env: Map<String, String> = System.getenv()): ModelChoice {
        val given = option ?: env.nonEmpty("LINGOSMASH_MODEL")
        val known = if (given == null) KnownModel.DEFAULT else KnownModel.byId(given)
        known ?: return ModelChoice(absolute(given!!), null)
        val local = home.resolve("models").resolve(known.file)
        return ModelChoice(if (Files.isRegularFile(local)) local else modelsDir(env).resolve(known.file), known)
    }

    /**
     * Where downloaded models are kept, for every run and every copy of the program: `$LINGOSMASH_MODELS`,
     * else the user's data directory: `%LOCALAPPDATA%\lingosmash\models` on Windows,
     * `~/Library/Application Support/lingosmash/models` on macOS, `$XDG_DATA_HOME/lingosmash/models`
     * (`~/.local/share/...`) elsewhere.
     */
    fun modelsDir(env: Map<String, String> = System.getenv(), os: String = System.getProperty("os.name")): Path {
        env.nonEmpty("LINGOSMASH_MODELS")?.let { return absolute(it) }
        val userHome = Path.of(System.getProperty("user.home"))
        val data = when {
            os.startsWith("Windows") -> env.nonEmpty("LOCALAPPDATA")?.let(Path::of) ?: userHome.resolve("AppData/Local")
            os.startsWith("Mac") -> userHome.resolve("Library/Application Support")
            else -> env.nonEmpty("XDG_DATA_HOME")?.let(Path::of) ?: userHome.resolve(".local/share")
        }
        return data.resolve("lingosmash").resolve("models").toAbsolutePath().normalize()
    }

    /**
     * Where an update of the program is downloaded and unpacked before it is installed: the user's cache,
     * `%LOCALAPPDATA%\lingosmash\updates` on Windows, `~/Library/Caches/lingosmash/updates` on macOS,
     * `$XDG_CACHE_HOME/lingosmash/updates` (`~/.cache/...`) elsewhere.
     */
    fun updatesDir(env: Map<String, String> = System.getenv(), os: String = System.getProperty("os.name")): Path {
        val userHome = Path.of(System.getProperty("user.home"))
        val cache = when {
            os.startsWith("Windows") -> env.nonEmpty("LOCALAPPDATA")?.let(Path::of) ?: userHome.resolve("AppData/Local")
            os.startsWith("Mac") -> userHome.resolve("Library/Caches")
            else -> env.nonEmpty("XDG_CACHE_HOME")?.let(Path::of) ?: userHome.resolve(".cache")
        }
        return cache.resolve("lingosmash").resolve("updates").toAbsolutePath().normalize()
    }

    private fun Map<String, String>.nonEmpty(name: String): String? = this[name]?.takeIf { it.isNotEmpty() }

    private fun absolute(path: String): Path = Path.of(path).toAbsolutePath().normalize()

    /**
     * `<x>` for code in `<x>/lingosmash` or `<x>/<jar>` (a distribution: the executable next to `native/lib`),
     * and for code in `<x>/target/<file>` or `<x>/target/classes` (a build of the project).
     */
    internal fun homeOf(code: Path): Path? {
        val directory = code.parent ?: return null
        return when {
            directory.fileName?.toString() == "target" -> directory.parent
            // the native window of a distribution (NATIVE=1 ./make-dist.sh) in ui/, beside native/
            directory.fileName?.toString() == "ui" && Files.isDirectory(directory.resolveSibling("native")) -> directory.parent
            else -> directory
        }
    }

    /** The jar, the classes directory or, in a native image, the executable this class was loaded from. */
    private fun codeLocation(): Path? =
        Locations::class.java.protectionDomain.codeSource?.location?.let { Path.of(it.toURI()) }
}
