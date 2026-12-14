package eu.hlavki.lingosmash.ui

import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.nio.file.Path
import kotlin.concurrent.thread

/**
 * One window per login session. The first start listens on a Unix socket; a later start sends it one word
 * ("show", "clipboard") and exits. That is what makes a keyboard shortcut possible: the desktop runs
 * `lingosmash-ui --clipboard`, and the window that is already there, with its model loaded, answers.
 */
object SingleInstance {
    private val socket: Path =
        Path.of(System.getenv("XDG_RUNTIME_DIR") ?: System.getProperty("java.io.tmpdir"), "lingosmash-ui.sock")

    /** Hands [command] to the running window; false when there is none. */
    fun send(command: String): Boolean = try {
        SocketChannel.open(UnixDomainSocketAddress.of(socket)).use { it.write(ByteBuffer.wrap("$command\n".toByteArray())) }
        true
    } catch (_: IOException) {
        false
    }

    /** Becomes the running window: [onCommand] gets what later starts send, on a thread of its own. */
    fun listen(onCommand: (String) -> Unit) {
        Files.deleteIfExists(socket) // left behind by a window that was killed; nobody answered on it
        val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(socket))
        socket.toFile().deleteOnExit()
        thread(isDaemon = true, name = "single-instance") {
            while (true) {
                try {
                    server.accept().use { client ->
                        Channels.newReader(client, Charsets.UTF_8).buffered().readLine()?.let(onCommand)
                    }
                } catch (_: IOException) {
                    // a start that went away before it said anything
                }
            }
        }
    }
}
