package eu.hlavki.lingosmash

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocationsTest {
    private val cwd = Path.of("").toAbsolutePath()

    @Test
    fun `home is the project directory when the classes are in target`() {
        assertTrue(Files.isRegularFile(Locations.home.resolve("pom.xml")), "${Locations.home}")
    }

    @Test
    fun `home is where the executable or the jar is, or above target`() {
        assertEquals(Path.of("/opt/lingosmash"), Locations.homeOf(Path.of("/opt/lingosmash/lingosmash")))
        assertEquals(Path.of("/opt/lingosmash"), Locations.homeOf(Path.of("/opt/lingosmash/lingosmash.jar")))
        assertEquals(Path.of("/work/project"), Locations.homeOf(Path.of("/work/project/target/lingosmash")))
        assertEquals(Path.of("/work/project"), Locations.homeOf(Path.of("/work/project/target/classes")))
    }

    @Test
    fun `library directory - option, then environment, then home`() {
        val env = mapOf("LLAMA_LIB_DIR" to "/from/env")
        assertEquals(cwd.resolve("from/option"), Locations.libDir("from/option", env))
        assertEquals(Path.of("/from/env"), Locations.libDir(null, env))
        assertEquals(Locations.home.resolve("native/lib"), Locations.libDir(null, emptyMap()))
        assertEquals(Locations.home.resolve("native/lib"), Locations.libDir(null, mapOf("LLAMA_LIB_DIR" to "")))
    }

    @Test
    fun `model - option, then environment, then the default model in home`() {
        val env = mapOf("LINGOSMASH_MODEL" to "/from/env.gguf")
        assertEquals(cwd.resolve("some.gguf"), Locations.model("dir/../some.gguf", env))
        assertEquals(Path.of("/from/env.gguf"), Locations.model(null, env))
        assertEquals(Locations.home.resolve("models/Hy-MT3-7B-IQ2.gguf"), Locations.model(null, emptyMap()))
    }
}
