package eu.hlavki.lingosmash

import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Where tests find the native libraries and the models: `native/lib` and `models` of the project (or
 * `-Dllama.lib.dir=...` / `-Dlingosmash.models.dir=...`), and the user's models directory. A test that needs
 * something that is not there is skipped, not failed.
 */
object TestEnv {
    val libDir: Path = System.getProperty("llama.lib.dir")?.let(Path::of) ?: Locations.home.resolve("native/lib")
    val modelsDir: Path = System.getProperty("lingosmash.models.dir")?.let(Path::of) ?: Locations.home.resolve("models")

    /** Loads llama.cpp (once per test JVM), or skips the calling test when the libraries were not fetched. */
    fun requireNativeLibs() {
        assumeTrue(Files.exists(libDir.resolve(NativeLibs.LLAMA)), "no llama.cpp libraries in $libDir (run ./get-llama.sh)")
        NativeLibs.load(libDir)
    }

    /**
     * The model file, from [modelsDir] or else from the user's models directory (where lingosmash downloads
     * it); skips the calling test when it is in neither: tests do not download 4 GB.
     */
    fun requireModel(fileName: String): Path {
        val file = listOf(modelsDir, Locations.modelsDir()).map { it.resolve(fileName) }.firstOrNull(Files::isRegularFile)
        assumeTrue(file != null, "no model $fileName in $modelsDir or ${Locations.modelsDir()} (lingosmash downloads it on first use)")
        return file!!
    }
}

/** The text that [block] writes, and what it returns. */
fun <T> capture(block: (OutputStream) -> T): Pair<String, T> {
    val bytes = ByteArrayOutputStream()
    val result = block(bytes)
    return bytes.toString(Charsets.UTF_8) to result
}
