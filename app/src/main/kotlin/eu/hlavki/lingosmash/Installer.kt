package eu.hlavki.lingosmash

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardCopyOption.COPY_ATTRIBUTES
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * A copy of LingoSmash as an update replaces it: [root] is the folder (or, on macOS, the bundle) that the
 * unpacked archive's [fromArchive] takes the place of, and [launcherPath] the window's program inside it.
 */
class Installation(val root: Path, val fromArchive: String, private val launcherPath: String) {
    val launcher: Path get() = root.resolve(launcherPath)

    /** Where the installation waits while the new one goes in, until the new one runs. */
    val aside: Path get() = root.resolveSibling(".${root.fileName}.lingosmash-old")
}

/**
 * Installing an update (`docs/design/auto-update.md`). The running version only downloads, checks and unpacks
 * the new one and starts it (`update.json` names the command); everything after that is the new version's own
 * code: [install] in the new version started from where it was unpacked (hop 2), [finish] in the new version
 * started from the installation (hop 3). So a release can change how it installs itself.
 */
object Installer {
    /** How long hop 2 waits for the old version to end, and for the new one to come up. */
    internal var waitForOld = 60L
    internal var waitForNew = 120L

    /** Pauses between attempts to move a folder that Windows still holds (a virus scanner, a closing handle). */
    internal var movePause = 500L

    /**
     * The installation the window's launcher [app] (`jpackage.app-path`) belongs to, on [platform]; null when
     * it is no distribution's layout.
     */
    fun locate(app: Path, platform: String? = Updates.platform()): Installation? {
        val launcher = app.toAbsolutePath().normalize()
        val dir = launcher.parent ?: return null
        return when (platform) {
            "linux-x86_64" -> dir.parent?.takeIf { dir.fileName?.toString() == "bin" && Files.isDirectory(it.resolve("lib/app")) }
                ?.let { Installation(it, "lingosmash-linux-x86_64", "bin/lingosmash-ui") }

            "windows-x64" -> dir.takeIf { Files.isDirectory(it.resolve("app")) }
                ?.let { Installation(it, "lingosmash-windows-x64", "lingosmash-ui.exe") }

            "macos-arm64" -> {
                // LingoSmash.app/Contents/MacOS/lingosmash-ui
                val bundle = dir.parent?.parent ?: return null
                if (dir.fileName?.toString() != "MacOS" || !bundle.fileName.toString().endsWith(".app")) return null
                val folder = bundle.parent
                // the archive's folder as it was unpacked: replaced as a whole; else the bundle alone (moved to
                // Applications, say), and the files beside it stay
                if (folder != null && bundle.fileName.toString() == "LingoSmash.app" &&
                    Files.isRegularFile(folder.resolve("lingosmash")) && Files.isRegularFile(folder.resolve("README.txt"))
                ) {
                    Installation(folder, "lingosmash-macos-arm64", "LingoSmash.app/Contents/MacOS/lingosmash-ui")
                } else {
                    Installation(bundle, "lingosmash-macos-arm64/LingoSmash.app", "Contents/MacOS/lingosmash-ui")
                }
            }

            else -> null
        }
    }

    /** Why [installation] cannot be updated where it is, or null when it can. */
    fun obstacle(installation: Installation): String? {
        val root = installation.root
        if ("/AppTranslocation/" in root.toString()) {
            return "macOS runs this copy from a read-only place; move LingoSmash.app into another folder (Applications) and start it there"
        }
        val parent = root.parent ?: return "$root has no folder around it"
        return try {
            Files.deleteIfExists(Files.createTempFile(parent, ".lingosmash-write-test", ""))
            if (Files.isWritable(root)) null else "$root cannot be written"
        } catch (e: IOException) {
            "$parent cannot be written: ${describe(e)}"
        }
    }

    /**
     * Hop 1, in the running version: downloads [asset] of [release] (beside `update.json` at [base] unless it
     * names its URL) into [updates]`/<version>`, checks size and SHA-256, unpacks it there, and returns the
     * command that hands over to the new version ([ReleaseAsset.install]) for this version's launcher [app] and
     * process [pid]. Every failure is a [Failure], updates off in [managed] too, and nothing is installed yet.
     */
    fun stage(
        managed: ManagedSettings,
        release: Release,
        asset: ReleaseAsset,
        base: java.net.URI,
        updates: Path,
        app: Path,
        pid: Long,
        onProgress: (DownloadProgress) -> Unit = {},
    ): List<String> {
        managed.requireUpdateTo(release.version)
        val install = asset.install ?: throw Failure("LingoSmash ${release.version} cannot install itself; download it from its page")
        val folder = updates.resolve(release.version.toString())
        val source = object : ModelSource {
            override val title = "LingoSmash ${release.version}"
            override val url = asset.url ?: base.resolve(asset.file).toString()
            override val bytes = asset.size
            override val sha256 = asset.sha256
            override val licence = "AGPL-3.0-or-later"
        }
        val archive = ModelDownload.ensure(source, folder.resolve(asset.file), elsewhere = "the cache folder", onProgress = onProgress)
        val unpacked = folder.resolve("unpacked")
        try {
            deleteTree(unpacked)
            Files.deleteIfExists(folder.resolve(STARTED))
        } catch (e: IOException) {
            throw Failure("cannot clear $unpacked: ${describe(e)}")
        }
        Archives.unpack(archive, unpacked)
        val program = Archives.inside(unpacked, install.first())
        if (!Files.isRegularFile(program)) throw Failure("the update has no ${install.first()}")
        return listOf(program.toString()) + install.drop(1).map { argument ->
            argument.replace("{staged}", unpacked.toString()).replace("{app}", app.toString()).replace("{pid}", pid.toString())
        }
    }

    /**
     * Hop 2, in the new version, started from [staged] (the unpacked archive) by the old version [oldApp]
     * (process [oldPid]) as it ended: waits for it to end, moves the installation aside, copies the new one in,
     * starts it (hop 3, [finish]) and waits for it to come up. When anything fails the old version goes back
     * and is started again, told why. [start] starts a program (tests replace it); the exit code: 0 when the new
     * version came up. Where [managed] has updates off, sets another version than this one ([version]) or has no licence,
     * the old one stays and is started again.
     */
    fun install(
        managed: ManagedSettings,
        staged: Path,
        oldApp: Path,
        oldPid: Long,
        log: (String) -> Unit = System.err::println,
        platform: String? = Updates.platform(),
        version: Version? = Version.parse(version()),
        start: (List<String>) -> Process = { startDetached(it) },
    ): Int {
        val installation = locate(oldApp, platform) ?: run {
            log("not a LingoSmash installation: $oldApp")
            return 1
        }
        val source = staged.resolve(installation.fromArchive)
        val root = installation.root
        fun failed(why: String): Int {
            log("update failed: $why")
            try {
                start(listOf(installation.launcher.toString(), "--update-failed", why))
            } catch (e: IOException) {
                log("cannot start ${installation.launcher}: ${describe(e)}")
            }
            return 1
        }
        if (!Files.isDirectory(source)) return failed("the update has no $source")
        log("waiting for the old version (process $oldPid) to end")
        try {
            ProcessHandle.of(oldPid).ifPresent { it.onExit().get(waitForOld, TimeUnit.SECONDS) }
        } catch (_: TimeoutException) {
            // it still runs: nothing is changed, and nothing is started beside it
            log("the old version did not end within $waitForOld s; nothing was changed")
            return 1
        }
        // The old version may be one that does not know these settings. And without a licence the new one would not come
        // up: the old one would be back only after two minutes, and could not say why.
        try {
            managed.requireUpdateTo(version)
            managed.askForLicence(LlamaServer.keyOf())
        } catch (e: Failure) {
            return failed("${e.message}")
        }
        try {
            deleteTree(installation.aside)
            move(root, installation.aside)
        } catch (e: IOException) {
            return failed("cannot move $root aside: ${describe(e)}")
        }
        try {
            log("copying $source to $root")
            copyTree(source, root)
        } catch (e: IOException) {
            return rollBack(installation, "cannot copy the new version into $root: ${describe(e)}", log, ::failed)
        }
        val done = staged.resolveSibling(STARTED)
        Files.deleteIfExists(done)
        val process = try {
            start(
                listOf(
                    installation.launcher.toString(), "--update-done", staged.parent.toString(),
                    "--update-installer", ProcessHandle.current().pid().toString(),
                ),
            )
        } catch (e: IOException) {
            return rollBack(installation, "cannot start the new version: ${describe(e)}", log, ::failed)
        }
        // the new version says it came up by writing the file; if it ends first, or takes too long, it did not
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(waitForNew)
        while (!Files.exists(done)) {
            if (!process.isAlive || System.nanoTime() > deadline) {
                process.descendants().forEach(ProcessHandle::destroyForcibly)
                process.destroyForcibly()
                process.waitFor(10, TimeUnit.SECONDS)
                return rollBack(installation, "the new version did not start", log, ::failed)
            }
            Thread.sleep(200)
        }
        log("the new version runs")
        return 0
    }

    private fun rollBack(installation: Installation, why: String, log: (String) -> Unit, failed: (String) -> Int): Int {
        try {
            deleteTree(installation.root)
            move(installation.aside, installation.root)
        } catch (e: IOException) {
            log("cannot put the old version back from ${installation.aside}: ${describe(e)}")
        }
        return failed(why)
    }

    /**
     * Hop 3, in the new version started from the installation: says to hop 2 that it came up, and once hop 2
     * ([installerPid]) has ended removes the old version and the downloaded update ([update], the folder of
     * the archive and of what it unpacked to).
     */
    fun finish(update: Path, installerPid: Long?, installation: Installation?, log: (String) -> Unit = {}) {
        try {
            Files.writeString(update.resolve(STARTED), "ok\n")
        } catch (e: IOException) {
            log("cannot tell the installer: ${describe(e)}")
            return
        }
        try {
            installerPid?.let { pid -> ProcessHandle.of(pid).ifPresent { it.onExit().get(waitForOld, TimeUnit.SECONDS) } }
        } catch (_: TimeoutException) {
            // its folder stays; the next update's download starts with a clean one
        }
        installation?.let { removeQuietly(it.aside, log) }
        removeQuietly(update, log)
    }

    /** At a usual start: what an interrupted update left behind, beside the installation and in [updates]. */
    fun sweep(installation: Installation?, updates: Path, log: (String) -> Unit = {}) {
        installation?.let { removeQuietly(it.aside, log) }
        try {
            Files.list(updates).use { entries -> entries.filter(Files::isDirectory).toList() }.forEach { removeQuietly(it, log) }
        } catch (_: IOException) {
            // no folder of updates
        }
    }

    private fun removeQuietly(path: Path, log: (String) -> Unit) {
        try {
            if (Files.exists(path, NOFOLLOW_LINKS)) {
                deleteTree(path)
                log("removed $path")
            }
        } catch (e: IOException) {
            log("cannot remove $path: ${describe(e)}")
        }
    }

    /** Starts [command] on its own: its output to `install.log` in the updates folder, its folder its program's. */
    fun startDetached(command: List<String>, environment: Map<String, String> = emptyMap()): Process {
        val log = Locations.updatesDir().also(Files::createDirectories).resolve("install.log")
        return ProcessBuilder(command)
            .apply {
                // jpackage's launcher sets _JPACKAGE_LAUNCHER for what it starts, and a launcher that finds it
                // set acts as plain java: it would take --install-update for an option of the JVM
                environment().remove("_JPACKAGE_LAUNCHER")
                environment().putAll(environment)
            }
            .directory(File(command.first()).parentFile)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile()))
            .start()
    }

    /** A rename, tried again for a while: Windows refuses one while a scanner or a closing process holds a file. */
    private fun move(from: Path, to: Path) {
        var failure: IOException? = null
        repeat(40) {
            try {
                Files.move(from, to)
                return
            } catch (e: IOException) {
                failure = e
                Thread.sleep(movePause)
            }
        }
        throw failure!!
    }

    /** Copies the tree [from] to [to]: files with their permissions, links as links. */
    internal fun copyTree(from: Path, to: Path) {
        Files.walkFileTree(
            from,
            object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.createDirectories(to.resolve(from.relativize(dir).toString()))
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    val target = to.resolve(from.relativize(file).toString())
                    if (attrs.isSymbolicLink) {
                        Files.createSymbolicLink(target, Files.readSymbolicLink(file))
                    } else {
                        Files.copy(file, target, COPY_ATTRIBUTES, NOFOLLOW_LINKS)
                    }
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }

    /** Deletes [path] and everything in it, links without what they point to; nothing when it is not there. */
    internal fun deleteTree(path: Path) {
        if (!Files.exists(path, NOFOLLOW_LINKS)) return
        Files.walkFileTree(
            path,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                    if (exc != null) throw exc
                    Files.delete(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }

    /** The file hop 3 writes in the update's folder when it came up. */
    private const val STARTED = "started"
}
