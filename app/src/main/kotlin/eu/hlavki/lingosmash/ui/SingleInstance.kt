package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.Failure
import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * One window per user. The first start becomes the window and listens on a Unix socket; a later start sends it
 * one word ("show", "clipboard", "quit") and exits. That is what makes a keyboard shortcut possible: the desktop
 * runs `lingosmash-ui --clipboard`, and the window that is already there, with its model loaded, answers.
 *
 * Which start becomes the window is decided by an OS lock on `lingosmash-ui.lock`, held until the process ends,
 * so two starts at the same moment cannot both listen. Socket and lock live in [directory]: `$XDG_RUNTIME_DIR`
 * (per user, mode 0700), else a folder of the user's own in the temporary directory, which on Linux every user
 * shares.
 */
class SingleInstance(val directory: Path = defaultDirectory()) {
    private val socket = directory.resolve("lingosmash-ui.sock")
    private val lockFile = directory.resolve("lingosmash-ui.lock")

    /** Held while this process is the window. */
    private var lock: FileLock? = null

    /**
     * Hands [command] to the window that runs, or makes this process the window: true when another window took
     * the command (this start is done), false when this process is the window now. A window that another start
     * is still bringing up gets five seconds to answer.
     */
    fun handOver(command: String): Boolean {
        Files.createDirectories(directory)
        repeat(50) {
            if (send(command)) return true
            val channel = FileChannel.open(lockFile, CREATE, WRITE)
            // null when another process holds it; within one process (the tests), an exception instead
            val taken = try {
                channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            }
            if (taken != null) {
                lock = taken // its channel stays open with it, until the process ends
                return false
            }
            channel.close()
            Thread.sleep(100)
        }
        throw Failure("another lingosmash-ui is starting and does not answer (its socket: $socket)")
    }

    /** Hands [command] to the window that runs; false when there is none. */
    fun send(command: String): Boolean = try {
        SocketChannel.open(UnixDomainSocketAddress.of(socket)).use { it.write(ByteBuffer.wrap("$command\n".toByteArray())) }
        true
    } catch (_: IOException) {
        false
    }

    /**
     * Listens for later starts; [onCommand] gets each word on a thread of its own. Only after [handOver] made this
     * process the window: the lock is what allows removing a socket left behind by a window that was killed.
     */
    fun listen(onCommand: (String) -> Unit) {
        check(lock != null) { "listen() without the lock of handOver()" }
        Files.deleteIfExists(socket)
        val server = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(UnixDomainSocketAddress.of(socket))
        socket.toFile().deleteOnExit()
        thread(isDaemon = true, name = "single-instance") {
            while (true) {
                val client = try {
                    server.accept()
                } catch (_: IOException) {
                    continue
                }
                // Each client on its own short-lived thread, at most 32 bytes and 2 seconds: one that connects and
                // says nothing must not stop the next start from being heard.
                Thread.ofVirtual().name("single-instance-client").start { serve(client, onCommand) }
            }
        }
    }

    private fun serve(client: SocketChannel, onCommand: (String) -> Unit) {
        client.use {
            val deadline = timeouts.schedule({ client.close() }, 2, TimeUnit.SECONDS)
            val buffer = ByteBuffer.allocate(32)
            try {
                while (buffer.hasRemaining() && client.read(buffer) >= 0 && '\n'.code.toByte() !in buffer.array()
                        .copyOf(buffer.position())
                ) {
                    // more bytes of the word
                }
            } catch (_: IOException) {
                // closed by the deadline, or a start that went away
            } finally {
                deadline.cancel(false)
            }
            val word = String(buffer.array(), 0, buffer.position(), Charsets.UTF_8).substringBefore('\n').trim()
            if (word.isNotEmpty()) onCommand(word)
        }
    }

    companion object {
        private val timeouts =
            Executors.newSingleThreadScheduledExecutor { Thread(it, "single-instance-timeout").apply { isDaemon = true } }

        /** `$XDG_RUNTIME_DIR` when it is set to an absolute path, else a private folder in the temporary directory. */
        fun defaultDirectory(env: Map<String, String> = System.getenv()): Path {
            env["XDG_RUNTIME_DIR"]?.takeIf { it.isNotEmpty() }?.let(Path::of)?.takeIf { it.isAbsolute }?.let { return it }
            return privateFolder(Path.of(System.getProperty("java.io.tmpdir"), "lingosmash-" + System.getProperty("user.name")))
        }

        /**
         * [folder], made only this user's: created with mode 0700 where the file system has POSIX permissions, and
         * refused when it is a link or belongs to someone else (another user could have created it first in a
         * shared /tmp). On Windows the temporary directory is the user's own already.
         */
        internal fun privateFolder(folder: Path): Path {
            val posix = "posix" in folder.fileSystem.supportedFileAttributeViews()
            if (!Files.exists(folder, NOFOLLOW_LINKS)) {
                try {
                    if (posix) {
                        Files.createDirectory(folder, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
                    } else {
                        Files.createDirectory(folder)
                    }
                } catch (_: FileAlreadyExistsException) {
                    // created by another start in the meantime: checked below like any other
                }
            }
            if (!Files.isDirectory(folder, NOFOLLOW_LINKS)) throw Failure("$folder is not a folder of lingosmash-ui's (a link, or a file)")
            if (posix) {
                val me = folder.fileSystem.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
                val owner = Files.getOwner(folder, NOFOLLOW_LINKS)
                if (owner != me) throw Failure("$folder belongs to $owner, not to you: remove it, or set XDG_RUNTIME_DIR")
                Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString("rwx------"))
            }
            return folder
        }
    }
}
