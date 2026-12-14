package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.Failure
import java.net.UnixDomainSocketAddress
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The one-window protocol in a folder of the test's own: a running window of the user is never reached. */
class SingleInstanceTest {
    private val folder: Path = createTempDirectory("lingosmash-instance")

    @AfterTest
    fun clean() {
        folder.toFile().deleteRecursively()
    }

    @Test
    fun `the first start becomes the window, a later one hands its word over and is done`() {
        val window = SingleInstance(folder)
        assertFalse(window.handOver("show"), "nobody to hand over to: this one is the window")
        val words = LinkedBlockingQueue<String>()
        window.listen { words += it }

        assertTrue(SingleInstance(folder).handOver("clipboard"))
        assertEquals("clipboard", words.poll(5, TimeUnit.SECONDS))
    }

    @Test
    fun `a start that connects and says nothing does not stop the next one from being heard`() {
        val window = SingleInstance(folder)
        window.handOver("show")
        val words = LinkedBlockingQueue<String>()
        window.listen { words += it }

        SocketChannel.open(UnixDomainSocketAddress.of(folder.resolve("lingosmash-ui.sock"))).use {
            assertTrue(SingleInstance(folder).send("quit"))
            assertEquals("quit", words.poll(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `a word is at most a few bytes`() {
        val window = SingleInstance(folder)
        window.handOver("show")
        val words = LinkedBlockingQueue<String>()
        window.listen { words += it }

        assertTrue(SingleInstance(folder).send("x".repeat(100_000)))
        val word = words.poll(5, TimeUnit.SECONDS)
        assertTrue(word != null && word.length <= 32, "${word?.length}")
    }

    @Test
    fun `XDG_RUNTIME_DIR is used only when it is an absolute path`() {
        assertEquals(Path.of("/run/user/1000"), SingleInstance.defaultDirectory(mapOf("XDG_RUNTIME_DIR" to "/run/user/1000")))
        for (bad in listOf("", "relative/dir")) {
            val chosen = SingleInstance.defaultDirectory(mapOf("XDG_RUNTIME_DIR" to bad))
            assertTrue(chosen.isAbsolute && chosen.fileName.toString().startsWith("lingosmash-"), "$chosen")
        }
    }

    @Test
    fun `the private folder is the user's alone, and a link in its place is refused`() {
        val private = SingleInstance.privateFolder(folder.resolve("own"))
        if ("posix" in private.fileSystem.supportedFileAttributeViews()) {
            assertEquals("rwx------", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(private)))
        }
        val link = Files.createSymbolicLink(folder.resolve("link"), private)
        assertContains(assertFailsWith<Failure> { SingleInstance.privateFolder(link) }.message!!, "not a folder of lingosmash-ui's")
    }
}
