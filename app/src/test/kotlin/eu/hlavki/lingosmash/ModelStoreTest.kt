package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The models folder, with small files in the catalog's names. */
class ModelStoreTest {
    private val dir: Path = createTempDirectory("lingosmash-models")

    private fun put(name: String, bytes: Int) = dir.resolve(name).also { Files.write(it, ByteArray(bytes)) }

    @Test
    fun `it finds the catalog's models, complete or partly downloaded, and nothing else`() {
        put(KnownModel.HYMT3_7B.file, 5_000)
        put(KnownModel.TRANSLATEGEMMA_4B.file + ".part", 800)
        put("my-own-model.gguf", 1_000)
        val stored = ModelStore.stored(dir).associateBy { it.model }
        assertEquals(setOf(KnownModel.HYMT3_7B, KnownModel.TRANSLATEGEMMA_4B), stored.keys)
        assertEquals(5_000, stored.getValue(KnownModel.HYMT3_7B).bytes)
        assertFalse(stored.getValue(KnownModel.TRANSLATEGEMMA_4B).complete)
    }

    @Test
    fun `what could be freed is earlier versions and the other models, not the one in use or the user's own`() {
        put(KnownModel.HYMT3_7B.file, 5_000)
        put("Hy-MT3-7B-IQ2.gguf", 3_900)
        put(KnownModel.TRANSLATEGEMMA_12B.file, 7_300)
        put(KnownModel.HYMT3_1_8B.file + ".part", 400)
        put("my-own-model.gguf", 1_000)
        val items = ModelStore.freeable(dir, inUse = KnownModel.HYMT3_7B)
        assertEquals(listOf(7_300L, 3_900L, 400L), items.map { it.bytes }, "largest first")
        assertEquals(KnownModel.TRANSLATEGEMMA_12B.title, items[0].label)
        assertEquals("Hy-MT3-7B-IQ2.gguf, an earlier version of Hy-MT3 7B", items[1].label)
        assertContains(items[2].label, "did not finish")
        assertTrue(items.none { it.model == KnownModel.HYMT3_7B })
        assertEquals(11_200, ModelStore.free(items.take(2), dir))
        assertFalse(Files.exists(dir.resolve(KnownModel.TRANSLATEGEMMA_12B.file)))
        assertFalse(Files.exists(dir.resolve("Hy-MT3-7B-IQ2.gguf")))
        assertTrue(Files.exists(dir.resolve(KnownModel.HYMT3_7B.file)))
        assertTrue(Files.exists(dir.resolve("my-own-model.gguf")))
        assertEquals(listOf(400L), ModelStore.freeable(dir, inUse = KnownModel.HYMT3_7B).map { it.bytes })
    }

    @Test
    fun `removing a model frees its file and what arrived of it, and leaves the rest`() {
        put(KnownModel.HYMT3_1_8B.file, 3_000)
        put(KnownModel.HYMT3_1_8B.file + ".part", 200)
        val own = put("my-own-model.gguf", 1_000)
        assertEquals(3_200, ModelStore.remove(KnownModel.HYMT3_1_8B, dir))
        assertEquals(emptyList(), ModelStore.stored(dir))
        assertTrue(Files.exists(own), "a file of one's own is not touched")
        assertEquals(0, ModelStore.remove(KnownModel.HYMT3_1_8B, dir), "nothing to remove")
    }

    @Test
    fun `a model being downloaded is not removed`() {
        put(KnownModel.TRANSLATEGEMMA_12B.file + ".part", 500)
        FileChannel.open(dir.resolve(KnownModel.TRANSLATEGEMMA_12B.file + ".lock"), CREATE, WRITE).use { channel ->
            channel.lock().use {
                val failure = assertFailsWith<Failure> { ModelStore.remove(KnownModel.TRANSLATEGEMMA_12B, dir) }
                assertContains(failure.message!!, "is being downloaded")
            }
        }
        assertEquals(500, ModelStore.remove(KnownModel.TRANSLATEGEMMA_12B, dir), "once the download has let go")
    }

    @Test
    fun `an earlier version goes once its replacement is there, or when asked`() {
        val old = put("Hy-MT3-7B-IQ2.gguf", 3_000)
        assertEquals(emptyList(), ModelStore.removeReplaced(dir), "without its replacement it stays")
        assertEquals(listOf(old), ModelStore.earlierVersions(dir))
        put(KnownModel.HYMT3_7B.file, 5_000)
        assertEquals(listOf(old), ModelStore.removeReplaced(dir))
        assertFalse(Files.exists(old))

        put("Hy-MT3-7B-IQ2.gguf.part", 700)
        assertEquals(700, ModelStore.removeEarlierVersions(dir))
        assertEquals(emptyList(), ModelStore.earlierVersions(dir))
    }

    @Test
    fun `the report lists every model, the earlier versions and the space they take`() {
        put(KnownModel.HYMT3_7B.file, 5_100_000_000.toInt().coerceAtMost(5_000))
        put("Hy-MT3-7B-IQ2.gguf", 3_000)
        val out = ByteArrayOutputStream()
        ModelStore.report(PrintStream(out, true, Charsets.UTF_8), dir)
        val report = out.toString(Charsets.UTF_8)
        KnownModel.entries.forEach { assertContains(report, "${it.id}:") }
        assertContains(report, "hymt3-7b:           downloaded")
        assertContains(report, "translategemma-12b: not downloaded (7.3 GB)")
        assertContains(report, "Hy-MT3-7B-IQ2.gguf: an earlier version, unused")
        assertContains(report, "--remove-model old")
    }
}
