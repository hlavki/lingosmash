package eu.hlavki.lingosmash

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The model download against a web server on localhost that can answer ranges, ignore them and break off. */
class ModelDownloadTest {
    private val content = Random(42).nextBytes(3_000_000)
    private val sha256 = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
    private val directory: Path = createTempDirectory("lingosmash-download")
    private val file = directory.resolve("models").resolve("test.gguf")

    private lateinit var server: HttpServer
    private val ranges = CopyOnWriteArrayList<String?>() // the Range header of every request
    private var honourRanges = true
    private var failWith: Int? = null // every request answers this HTTP status
    private val breakOffs = AtomicInteger(0) // so many requests end after half of what they should send

    private fun source(sha256: String = this.sha256) = object : ModelSource {
        override val title = "Test model"
        override val url = "http://127.0.0.1:${server.address.port}/test.gguf"
        override val bytes = content.size.toLong()
        override val sha256 = sha256
        override val licence = "none"
    }

    @BeforeTest
    fun start() {
        ModelDownload.retryPause = 10
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/test.gguf") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            ranges += range
            failWith?.let {
                exchange.sendResponseHeaders(it, -1)
                exchange.close()
                return@createContext
            }
            val from = if (honourRanges && range != null) range.removePrefix("bytes=").removeSuffix("-").toInt() else 0
            val body = content.copyOfRange(from, content.size)
            exchange.sendResponseHeaders(if (from > 0) 206 else 200, body.size.toLong())
            exchange.responseBody.use { out ->
                if (breakOffs.getAndDecrement() > 0) {
                    out.write(body, 0, body.size / 2)
                    out.flush()
                    exchange.close() // the connection ends before the promised length
                } else {
                    out.write(body)
                }
            }
        }
        server.start()
    }

    @AfterTest
    fun stop() {
        server.stop(0)
        directory.toFile().deleteRecursively()
    }

    private fun leftovers() = Files.list(file.parent).use { it.map { p -> p.fileName.toString() }.toList() } - "test.gguf"

    @Test
    fun `a missing model is downloaded, checked and given its name`() {
        val progress = CopyOnWriteArrayList<DownloadProgress>()
        assertEquals(file, ModelDownload.ensure(source(), file) { progress += it })
        assertContentEquals(content, file.readBytes())
        assertEquals(listOf<String?>(null), ranges)
        // the lock file stays: deleted, it would let a later process lock a new one while another waits on the old
        assertEquals(listOf("test.gguf.lock"), leftovers(), "no .part")
    }

    @Test
    fun `once downloaded, it removes the earlier version it replaces, and what arrived of it`() {
        Files.createDirectories(file.parent)
        val old = file.resolveSibling("test-old.gguf")
        Files.writeString(old, "the earlier version")
        Files.writeString(file.resolveSibling("test-old.gguf.part"), "half of it")
        val keep = file.resolveSibling("someone-elses.gguf").also { Files.writeString(it, "not ours to remove") }
        val replacing = object : ModelSource by source() {
            override val replaces = listOf("test-old.gguf")
        }
        val removed = CopyOnWriteArrayList<Path>()
        ModelDownload.ensure(replacing, file, onRemoved = { removed.add(it) }) {}
        assertEquals(listOf(old), removed.toList())
        assertFalse(Files.exists(old))
        assertFalse(Files.exists(file.resolveSibling("test-old.gguf.part")))
        assertTrue(Files.exists(keep))
        assertContentEquals(content, file.readBytes())
    }

    @Test
    fun `a model that is there is not downloaded again`() {
        Files.createDirectories(file.parent)
        file.writeBytes(byteArrayOf(1, 2, 3)) // not checked: it is the user's
        ModelDownload.ensure(source(), file) {}
        assertTrue(ranges.isEmpty())
        assertEquals(3, Files.size(file))
    }

    @Test
    fun `an interrupted download continues where it stopped`() {
        Files.createDirectories(file.parent)
        file.resolveSibling("test.gguf.part").writeBytes(content.copyOf(1_000_000))
        ModelDownload.ensure(source(), file) {}
        assertEquals(listOf<String?>("bytes=1000000-"), ranges)
        assertContentEquals(content, file.readBytes())
    }

    @Test
    fun `a server that ignores the range sends everything again`() {
        honourRanges = false
        Files.createDirectories(file.parent)
        file.resolveSibling("test.gguf.part").writeBytes(content.copyOf(1_000_000))
        ModelDownload.ensure(source(), file) {}
        assertContentEquals(content, file.readBytes())
    }

    @Test
    fun `a broken connection is retried from where it broke`() {
        breakOffs.set(2)
        ModelDownload.ensure(source(), file) {}
        assertContentEquals(content, file.readBytes())
        assertEquals(3, ranges.size)
        assertEquals(null, ranges[0])
        assertTrue(ranges.drop(1).all { it != null && it.startsWith("bytes=") }, "$ranges")
    }

    @Test
    fun `a file with the wrong checksum is deleted, not used`() {
        val failure = assertFailsWith<Failure> { ModelDownload.ensure(source(sha256 = "0".repeat(64)), file) {} }
        assertContains(failure.message!!, "is not the expected file")
        assertFalse(Files.exists(file))
        assertEquals(listOf("test.gguf.lock"), leftovers(), "no .part")
    }

    @Test
    fun `a server that keeps failing is a Failure after five attempts, and what arrived is kept`() {
        breakOffs.set(5)
        val failure = assertFailsWith<Failure> { ModelDownload.ensure(source(), file) {} }
        assertContains(failure.message!!, "the next run continues it")
        assertEquals(5, ranges.size)
        val part = file.resolveSibling("test.gguf.part")
        assertTrue(Files.size(part) > 0, "the arrived part is kept")
        // the next run continues it
        ModelDownload.ensure(source(), file) {}
        assertContentEquals(content, file.readBytes())
    }

    @Test
    fun `an HTTP error is reported with its status`() {
        failWith = 500
        val failure = assertFailsWith<Failure> { ModelDownload.ensure(source(), file) {} }
        assertContains(failure.message!!, "answered HTTP 500")
    }

    @Test
    fun `a folder that cannot be written is a Failure that says so, not an exception`() {
        val folder = file.parent
        Files.createDirectories(folder)
        folder.toFile().setWritable(false)
        try {
            if (folder.toFile().canWrite()) return // as root: no permissions to test
            val failure = assertFailsWith<Failure> { ModelDownload.ensure(source(), file) {} }
            assertContains(failure.message!!, "cannot store Test model in $folder")
            assertContains(failure.message!!, "permission denied")
            assertContains(failure.message!!, "LINGOSMASH_MODELS")
        } finally {
            folder.toFile().setWritable(true)
        }
    }

    @Test
    fun `progress ends with the check`() {
        val progress = CopyOnWriteArrayList<DownloadProgress>()
        ModelDownload.ensure(source(), file) { progress += it }
        assertTrue(progress.isNotEmpty(), "some progress")
        assertTrue(progress.zipWithNext().all { (a, b) -> !a.checking || b.checking }, "downloading, then checking")
    }
}
