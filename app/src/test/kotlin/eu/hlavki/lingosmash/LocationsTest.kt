package eu.hlavki.lingosmash

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
        // the native window of a distribution, in ui/ beside native/; a folder named ui elsewhere is a home
        val dist = kotlin.io.path.createTempDirectory("lingosmash-dist")
        Files.createDirectories(dist.resolve("native/lib"))
        assertEquals(dist, Locations.homeOf(dist.resolve("ui/lingosmash-ui")))
        assertEquals(Path.of("/opt/ui"), Locations.homeOf(Path.of("/opt/ui/lingosmash-ui")))
    }

    @Test
    fun `library directory - option, then environment, then the launcher's, then home`() {
        val env = mapOf("LLAMA_LIB_DIR" to "/from/env")
        val launcher = "/App.app/Contents/app/../Frameworks"
        assertEquals(cwd.resolve("from/option"), Locations.libDir("from/option", env, launcher))
        assertEquals(Path.of("/from/env"), Locations.libDir(null, env, launcher))
        assertEquals(Path.of("/App.app/Contents/Frameworks"), Locations.libDir(null, emptyMap(), launcher))
        assertEquals(Locations.home.resolve("native/lib"), Locations.libDir(null, emptyMap(), null))
        assertEquals(Locations.home.resolve("native/lib"), Locations.libDir(null, mapOf("LLAMA_LIB_DIR" to ""), ""))
    }

    @Test
    fun `model - option, then environment, then the default model`() {
        val env = mapOf("LINGOSMASH_MODEL" to "/from/env.gguf")
        Locations.model("dir/../some.gguf", env).let {
            assertEquals(cwd.resolve("some.gguf"), it.file)
            assertNull(it.known, "a file of the user's is not downloaded")
        }
        assertEquals(Path.of("/from/env.gguf"), Locations.model(null, env).file)
        assertEquals(KnownModel.HYMT3_1_8B, Locations.model("hymt3-1.8b", env).known)
    }

    @Test
    fun `a known model is used from the project's models when it is there, else from the user's directory`() {
        val users = Path.of("/users/models")
        for (model in KnownModel.entries) {
            val choice = Locations.model(model.id, mapOf("LINGOSMASH_MODELS" to "$users"))
            val inProject = Locations.home.resolve("models").resolve(model.file)
            assertEquals(model, choice.known)
            assertEquals(if (Files.isRegularFile(inProject)) inProject else users.resolve(model.file), choice.file)
        }
        assertEquals(KnownModel.DEFAULT, Locations.model(null, emptyMap()).known)
    }
}
