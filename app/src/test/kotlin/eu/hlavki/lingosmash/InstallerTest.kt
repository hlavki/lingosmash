package eu.hlavki.lingosmash

import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.stream.Stream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The update's install: where an installation is, the two hops of the new version, putting the old one back. */
class InstallerTest {
    private val dir: Path = createTempDirectory("lingosmash-installer")

    private fun touch(path: Path, text: String = "x"): Path {
        Files.createDirectories(path.parent)
        Files.writeString(path, text)
        return path
    }

    /** A process that runs until [destroy], or one that has ended already. */
    private class FakeProcess(private var alive: Boolean, private val code: Int = 0) : Process() {
        var destroyed = false
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        override fun waitFor(): Int = code
        override fun exitValue(): Int = if (alive) throw IllegalThreadStateException() else code
        override fun isAlive() = alive
        override fun destroy() {
            destroyed = true
            alive = false
        }

        override fun descendants(): Stream<ProcessHandle> = Stream.empty()
    }

    @Test
    fun `the installation of each system's layout`() {
        val linux = dir.resolve("a/lingosmash-linux-x86_64")
        touch(linux.resolve("bin/lingosmash-ui"))
        Files.createDirectories(linux.resolve("lib/app"))
        Installer.locate(linux.resolve("bin/lingosmash-ui"), "linux-x86_64")!!.let {
            assertEquals(linux, it.root)
            assertEquals("lingosmash-linux-x86_64", it.fromArchive)
            assertEquals(linux.resolve("bin/lingosmash-ui"), it.launcher)
            assertEquals(dir.resolve("a/.lingosmash-linux-x86_64.lingosmash-old"), it.aside)
        }
        assertNull(Installer.locate(dir.resolve("a/lingosmash-ui"), "linux-x86_64"), "no bin/ and lib/app/")

        val windows = dir.resolve("b/LingoSmash")
        touch(windows.resolve("lingosmash-ui.exe"))
        Files.createDirectories(windows.resolve("app"))
        assertEquals(windows, Installer.locate(windows.resolve("lingosmash-ui.exe"), "windows-x64")!!.root)

        // macOS: the unpacked folder as a whole, or the bundle alone when it was moved out of it
        val folder = dir.resolve("c/lingosmash-macos-arm64")
        touch(folder.resolve("LingoSmash.app/Contents/MacOS/lingosmash-ui"))
        touch(folder.resolve("lingosmash"))
        touch(folder.resolve("README.txt"))
        Installer.locate(folder.resolve("LingoSmash.app/Contents/MacOS/lingosmash-ui"), "macos-arm64")!!.let {
            assertEquals(folder, it.root)
            assertEquals("lingosmash-macos-arm64", it.fromArchive)
        }
        val applications = dir.resolve("Applications/LingoSmash.app")
        touch(applications.resolve("Contents/MacOS/lingosmash-ui"))
        Installer.locate(applications.resolve("Contents/MacOS/lingosmash-ui"), "macos-arm64")!!.let {
            assertEquals(applications, it.root)
            assertEquals("lingosmash-macos-arm64/LingoSmash.app", it.fromArchive)
            assertEquals(applications.resolve("Contents/MacOS/lingosmash-ui"), it.launcher)
        }
        assertNull(Installer.locate(windows.resolve("lingosmash-ui.exe"), null))
    }

    @Test
    fun `a copy it cannot write, or one macOS moved away, cannot update itself`() {
        val root = Files.createDirectories(dir.resolve("ok/lingosmash-linux-x86_64"))
        assertNull(Installer.obstacle(Installation(root, "lingosmash-linux-x86_64", "bin/lingosmash-ui")))
        val moved = Installation(Path.of("/private/var/folders/xy/AppTranslocation/ABC/d/LingoSmash.app"), "x", "y")
        assertContains(Installer.obstacle(moved)!!, "read-only")
        assertNotNull(Installer.obstacle(Installation(dir.resolve("missing/folder/lingosmash"), "x", "y")))
    }

    /** An installation of version [text] (Linux layout), and an update unpacked beside the updates folder. */
    private inner class Setup(newVersion: Boolean = true) {
        val root: Path = dir.resolve("install/lingosmash-linux-x86_64")
        val launcher: Path = touch(root.resolve("bin/lingosmash-ui"), "old launcher")
        val oldJar: Path = touch(root.resolve("lib/app/old.jar"))
        val update: Path = dir.resolve("updates/0.3.0")
        val staged: Path = update.resolve("unpacked")
        val installation = Installer.locate(launcher, LINUX)!!
        val started = mutableListOf<List<String>>()

        init {
            if (newVersion) {
                touch(staged.resolve("lingosmash-linux-x86_64/bin/lingosmash-ui"), "new launcher")
                touch(staged.resolve("lingosmash-linux-x86_64/lib/app/new.jar"))
            }
        }
    }

    private fun gone() = Long.MAX_VALUE // no such process: the old version has ended

    private companion object {
        const val LINUX = "linux-x86_64"
    }

    @Test
    fun `hop 2 puts the new version in and starts it, hop 3 clears up`() {
        val setup = Setup()
        val code = Installer.install(ManagedSettings.NONE, setup.staged, setup.launcher, gone(), log = {}, platform = LINUX) { command ->
            setup.started.add(command)
            // the new version comes up and says so
            Files.writeString(Path.of(command[command.indexOf("--update-done") + 1]).resolve("started"), "ok")
            FakeProcess(alive = true)
        }
        assertEquals(0, code)
        assertEquals("new launcher", Files.readString(setup.root.resolve("bin/lingosmash-ui")))
        assertTrue(Files.exists(setup.root.resolve("lib/app/new.jar")))
        assertFalse(Files.exists(setup.root.resolve("lib/app/old.jar")))
        assertEquals(setup.launcher.toString(), setup.started.single().first())
        assertEquals(setup.update.toString(), setup.started.single()[2])
        assertTrue(Files.exists(setup.installation.aside), "the old version waits until the new one runs")

        Installer.finish(setup.update, null, setup.installation)
        assertFalse(Files.exists(setup.installation.aside))
        assertFalse(Files.exists(setup.update))
        assertTrue(Files.exists(setup.root.resolve("lib/app/new.jar")))
    }

    @Test
    fun `a new version that does not come up is taken back, and the old one started and told`() {
        val setup = Setup()
        Installer.waitForNew = 1
        try {
            val crashing = Installer.install(ManagedSettings.NONE, setup.staged, setup.launcher, gone(), log = {}, platform = LINUX) { command ->
                setup.started.add(command)
                FakeProcess(alive = "--update-done" !in command, code = 1)
            }
            assertEquals(1, crashing)
            assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
            assertFalse(Files.exists(setup.root.resolve("lib/app/new.jar")))
            assertFalse(Files.exists(setup.installation.aside))
            assertEquals(listOf(setup.launcher.toString(), "--update-failed", "the new version did not start"), setup.started.last())

            // one that hangs: stopped after the wait
            val hanging = FakeProcess(alive = true)
            assertEquals(
                1,
                Installer.install(
                    ManagedSettings.NONE,
                    setup.staged,
                    setup.launcher,
                    gone(),
                    log = {},
                    platform = LINUX
                ) { command -> if ("--update-done" in command) hanging else FakeProcess(true) })
            assertTrue(hanging.destroyed)
            assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
        } finally {
            Installer.waitForNew = 120
        }
    }

    @Test
    fun `an old version that does not end is left alone, and an update without files changes nothing`() {
        val setup = Setup()
        Installer.waitForOld = 1
        try {
            val code = Installer.install(
                ManagedSettings.NONE,
                setup.staged,
                setup.launcher,
                ProcessHandle.current().parent().get().pid(),
                log = {},
                platform = LINUX
            ) { command ->
                setup.started.add(command)
                FakeProcess(true)
            }
            assertEquals(1, code)
            assertTrue(setup.started.isEmpty(), "nothing started beside the running one")
            assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
        } finally {
            Installer.waitForOld = 60
        }
        val empty = Setup(newVersion = false)
        Installer.deleteTree(empty.staged)
        assertEquals(
            1,
            Installer.install(
                ManagedSettings.NONE,
                empty.staged,
                empty.launcher,
                gone(),
                log = {},
                platform = LINUX
            ) { command -> empty.started.add(command); FakeProcess(true) })
        assertEquals("--update-failed", empty.started.single()[1])
        assertTrue(Files.exists(empty.root.resolve("lib/app/old.jar")))
    }

    @Test
    fun `where the organisation has updates off an unpacked update is not installed, and the old version starts again`() {
        val setup = Setup()
        val code = Installer.install(ManagedSettings(updates = false), setup.staged, setup.launcher, gone(), log = {}, platform = LINUX) { command ->
            setup.started.add(command)
            FakeProcess(true)
        }
        assertEquals(1, code)
        assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
        assertEquals(listOf(setup.launcher.toString(), "--update-failed"), setup.started.single().take(2))
        assertContains(setup.started.single().last(), "your organisation has set")
    }

    @Test
    fun `a new version that is not the one the organisation sets does not install itself`() {
        val setup = Setup()
        val managed = ManagedSettings(version = Version.parse("0.9.0"))
        fun install(version: String) = Installer.install(
            managed, setup.staged, setup.launcher, gone(), log = {}, platform = LINUX, version = Version.parse(version),
        ) { command ->
            setup.started.add(command)
            if ("--update-done" in command) Files.writeString(setup.update.resolve("started"), "ok")
            FakeProcess(true)
        }
        assertEquals(1, install("1.0.0"))
        assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
        assertEquals("your organisation has set that LingoSmash is updated to 0.9.0 only", setup.started.single().last())
        assertEquals(0, install("0.9.0"))
        assertTrue(Files.exists(setup.root.resolve("lib/app/new.jar")))
    }

    @Test
    fun `where the organisation has no licence the new version does not install itself, and the old one says why`() {
        val setup = Setup()
        val unlicensed = ManagedSettings(server = "grpc://ours", licence = { throw Failure("the settings need a licence") })
        Installer.waitForNew = 1
        val code = try {
            Installer.install(unlicensed, setup.staged, setup.launcher, gone(), log = {}, platform = LINUX) { command ->
                setup.started.add(command)
                FakeProcess(true)
            }
        } finally {
            Installer.waitForNew = 120
        }
        assertEquals(1, code)
        assertTrue(Files.exists(setup.root.resolve("lib/app/old.jar")))
        assertEquals(listOf(setup.launcher.toString(), "--update-failed", "the settings need a licence"), setup.started.single())
    }

    @Test
    fun `a usual start clears what an interrupted update left`() {
        val setup = Setup()
        Files.createDirectories(setup.installation.aside.resolve("lib"))
        touch(setup.update.resolve("lingosmash-linux-x86_64.tar.gz.part"))
        val log = touch(dir.resolve("updates/install.log"))
        Installer.sweep(setup.installation, dir.resolve("updates"))
        assertFalse(Files.exists(setup.installation.aside))
        assertFalse(Files.exists(setup.update))
        assertTrue(Files.exists(log), "the log stays")
        assertTrue(Files.exists(setup.root))
    }

    private var server: HttpServer? = null

    @AfterTest
    fun stop() {
        server?.stop(0)
    }

    @Test
    fun `hop 1 downloads, checks and unpacks the update, and says how to hand over`() {
        val archive = TarWriter()
            .file("lingosmash-linux-x86_64/bin/lingosmash-ui", "new", mode = 0b111_101_101)
            .file("lingosmash-linux-x86_64/lib/app/new.jar", "jar")
            .gzip(dir.resolve("lingosmash-linux-x86_64.tar.gz"))
        val bytes = Files.readAllBytes(archive)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).also { this.server = it }
        server.createContext("/download/") { exchange ->
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val base = URI("http://127.0.0.1:${server.address.port}/download/")
        val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val install = listOf(
            "lingosmash-linux-x86_64/bin/lingosmash-ui",
            "--install-update",
            "{staged}",
            "--old-app",
            "{app}",
            "--wait-for-pid",
            "{pid}"
        )
        val asset = ReleaseAsset("lingosmash-linux-x86_64.tar.gz", bytes.size.toLong(), sha256, install = install)
        val release = Release(Version.parse("0.3.0")!!, "", mapOf("linux-x86_64" to asset))
        val updates = dir.resolve("updates")
        val app = dir.resolve("old/bin/lingosmash-ui")
        val command = Installer.stage(ManagedSettings.NONE, release, asset, base, updates, app, 4242)
        val staged = updates.resolve("0.3.0/unpacked")
        assertEquals(
            listOf(
                staged.resolve("lingosmash-linux-x86_64/bin/lingosmash-ui").toString(),
                "--install-update",
                staged.toString(),
                "--old-app",
                app.toString(),
                "--wait-for-pid",
                "4242"
            ),
            command,
        )
        assertEquals("jar", Files.readString(staged.resolve("lingosmash-linux-x86_64/lib/app/new.jar")))

        // where the organisation has updates off, one that is here already is not unpacked again
        val off = assertFailsWith<Failure> { Installer.stage(ManagedSettings(updates = false), release, asset, base, updates, app, 4242) }
        assertContains(off.message!!, "your organisation has set")
        // nor a release that is not the version it sets
        val other = assertFailsWith<Failure> {
            Installer.stage(ManagedSettings(version = Version.parse("0.2.9")), release, asset, base, updates, app, 4242)
        }
        assertContains(other.message!!, "updated to 0.2.9 only")

        // a download that is not the file update.json names is not unpacked
        val wrong = ReleaseAsset("lingosmash-linux-x86_64.tar.gz", bytes.size.toLong(), "0".repeat(64), install = install)
        ModelDownload.retryPause = 1
        assertFailsWith<Failure> { Installer.stage(ManagedSettings.NONE, Release(Version.parse("0.3.1")!!, "", emptyMap()), wrong, base, updates, app, 1) }
        assertFalse(Files.exists(updates.resolve("0.3.1/unpacked")))
        // nor one that cannot install itself
        assertContains(
            assertFailsWith<Failure> {
                Installer.stage(
                    ManagedSettings.NONE,
                    release,
                    ReleaseAsset("x.tar.gz", 1, "0".repeat(64)),
                    base,
                    updates,
                    app,
                    1
                )
            }.message!!,
            "cannot install itself",
        )
    }
}
