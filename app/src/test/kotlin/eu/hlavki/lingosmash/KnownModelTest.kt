package eu.hlavki.lingosmash

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KnownModelTest {
    @Test
    fun `the catalog is consistent`() {
        assertEquals(KnownModel.entries.size, KnownModel.entries.map { it.id }.toSet().size)
        assertEquals(KnownModel.entries.size, KnownModel.entries.map { it.file }.toSet().size)
        for (model in KnownModel.entries) {
            assertTrue(model.url.startsWith("https://") && model.url.endsWith("/" + model.file), model.url)
            assertTrue(Regex("[0-9a-f]{64}").matches(model.sha256), model.sha256)
            assertEquals(model, KnownModel.byId(model.id))
        }
        assertEquals(KnownModel.HYMT3_7B, KnownModel.DEFAULT)
    }

    @Test
    fun `the oracle covers the prompt of every model in the catalog`() {
        // The golden texts prove that the prompt and its tokens are llama.cpp's own: that depends on the model's
        // prompt and tokenizer, not on how its weights are quantized (the oracle's Hy-MT3-7B is the IQ2 file).
        assertEquals(KnownModel.entries.map { it.profile }.toSet(), Oracle.entries.map { it.profile }.toSet())
    }

    @Test
    fun `the 7B model replaces its IQ2 file of earlier versions`() {
        assertEquals(listOf("Hy-MT3-7B-IQ2.gguf"), KnownModel.HYMT3_7B.replaces)
        assertTrue(KnownModel.entries.flatMap { it.replaces }.none { old -> KnownModel.entries.any { it.file == old } })
    }

    @Test
    fun `models are kept in the user's data directory`() {
        val home = Path.of(System.getProperty("user.home"))
        assertEquals(Path.of("/data/models"), Locations.modelsDir(mapOf("LINGOSMASH_MODELS" to "/data/models"), "Linux"))
        assertEquals(Path.of("/xdg/lingosmash/models"), Locations.modelsDir(mapOf("XDG_DATA_HOME" to "/xdg"), "Linux"))
        assertEquals(home.resolve(".local/share/lingosmash/models"), Locations.modelsDir(emptyMap(), "Linux"))
        assertEquals(home.resolve("Library/Application Support/lingosmash/models"), Locations.modelsDir(emptyMap(), "Mac OS X"))
        assertEquals(
            Path.of("/appdata/local/lingosmash/models"),
            Locations.modelsDir(mapOf("LOCALAPPDATA" to "/appdata/local"), "Windows 11")
        )
    }
}
