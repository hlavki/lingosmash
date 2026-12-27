package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Installation
import eu.hlavki.lingosmash.Installer
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Updates
import eu.hlavki.lingosmash.Version
import eu.hlavki.lingosmash.describe
import eu.hlavki.lingosmash.updateKeys
import eu.hlavki.lingosmash.updateSource
import eu.hlavki.lingosmash.version
import eu.hlavki.lingosmash.ui.i18n.Texts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The starts that are a step of an update and no window: hop 2 (`--install-update`), the update's smoke test
 * (`--smoke-test-update`), and at the end of that test the old version, started again and told why the update
 * failed. Does the step, where [managed] lets the program be updated, and returns the exit code; null when this start
 * is none of them.
 */
internal fun runUpdateStep(options: UiOptions, managed: ManagedSettings): Int? {
    // hop 2 of an update: this is the new version, started from where it was unpacked, and the old one is ending
    options.installUpdate?.let { staged ->
        val old = options.oldApp
        val pid = options.waitForPid
        if (old == null || pid == null) {
            System.err.println("lingosmash-ui: --install-update needs --old-app and --wait-for-pid")
            return 2
        }
        return Installer.install(managed, staged, old, pid, log = { System.err.println("lingosmash-ui: $it") })
    }
    options.smokeTestUpdate?.let { return smokeTestUpdate(it, managed) }
    val result = smokeUpdateResult()
    val why = options.updateFailed
    if (result != null && why != null) {
        Files.writeString(result, "failed: $why\n")
        return 1
    }
    return null
}

/**
 * This copy of LingoSmash and its own updates, whose hops are in `Installer.kt`: whether the window looks for
 * new versions at all ([active]), and whether it can install one itself ([obstacle] says why not). Only a
 * distribution updates itself (its launcher sets `jpackage.app-path`), and only where it can write.
 */
internal class SelfUpdate(
    private val options: UiOptions,
    private val managed: ManagedSettings,
    private val log: (String) -> Unit,
    /** Ends the window: once the new version has taken over, and at the end of an update's smoke test. */
    private val quit: () -> Unit,
) {
    /** The window's launcher, in a distribution. */
    private val app: Path? = System.getProperty("jpackage.app-path")?.let { Path.of(it) }

    /** Whether this copy could look for new versions: a distribution, or one with a test's own server (`-Dlingosmash.updates.url`). */
    private val updatable = !options.isSmokeTest && (app != null || System.getProperty("lingosmash.updates.url") != null)

    /** Whether the window looks for new versions; never in a smoke test, and not where the organisation has updates off. */
    val active: Boolean = updatable && managed.updates

    private val installation: Installation? = app?.let { Installer.locate(it) }

    /** Why this copy cannot install an update itself, or null. */
    val obstacle: String? = if (installation != null) Installer.obstacle(installation) else "it is no distribution of LingoSmash"

    init {
        obstacle?.let { log("updates cannot be installed here: $it") }
    }

    /** The window's notice of new versions, with what this copy can do about one, in the language of [texts]. */
    fun notice(scope: CoroutineScope, settings: WindowSettings, texts: () -> Texts): UpdateNotice {
        val current = Version.parse(version())
        return UpdateNotice(
            scope, current, settings,
            active = active,
            check = { withContext(Dispatchers.IO) { Updates.check(managed, current!!, updateSource(managed), updateKeys()) } },
            log = log,
            open = ::openInBrowser,
            // without an obstacle there is an installation, and so its launcher
            install = if (app != null && obstacle == null && managed.updates) {
                { available, progress -> handOver(app, available, progress) }
            } else {
                null
            },
            obstacle = obstacle,
            updatedTo = if (options.updateDone != null) current else null,
            failedBefore = options.updateFailed,
            texts = texts,
            off = !managed.updates,
            only = managed.version,
        )
    }

    /**
     * Hop 1 of an update: downloads, checks and unpacks [available], starts the new version from where it was
     * unpacked and ends this window, which the new version waits for.
     */
    private suspend fun handOver(app: Path, available: UpdateCheck.Available, progress: (DownloadProgress) -> Unit) {
        val command = withContext(Dispatchers.IO) {
            Installer.stage(
                managed, available.release, available.asset!!, updateSource(managed), Locations.updatesDir(),
                app, ProcessHandle.current().pid(), progress,
            )
        }
        log("handing over to ${available.release.version}: $command")
        try {
            Installer.startDetached(command)
        } catch (e: IOException) {
            throw Failure("cannot start the new version: ${describe(e)}")
        }
        quit()
    }

    /**
     * Starts this copy again with [arguments], once this process has ended, and ends the window; false where there is
     * no launcher to start (a build of the sources), or it does not start.
     */
    fun startAgain(arguments: List<String>): Boolean {
        val command = listOf("${app ?: return false}", "--wait-for-pid", "${ProcessHandle.current().pid()}") + arguments
        try {
            Installer.startDetached(command)
        } catch (e: IOException) {
            log("cannot start again: ${describe(e)}")
            return false
        }
        quit()
        return true
    }

    /**
     * At the window's start. After an update (hop 3: this is the new version, installed) it tells the installer
     * that it came up, and then removes the old version and the download. At a usual start: what an interrupted
     * update left.
     */
    suspend fun finishOrSweep() = withContext(Dispatchers.IO) {
        val done = options.updateDone
        if (done != null) {
            delay(1.seconds)
            Installer.finish(done, options.updateInstaller, installation, log)
            log("updated to ${version()}")
            smokeUpdateResult()?.let { result ->
                Files.writeString(result, "ok: updated to ${version()}\n")
                quit()
            }
        } else if (updatable && installation != null) {
            Installer.sweep(installation, Locations.updatesDir(), log)
        }
    }
}

/** Waits for the process [pid], the window this start takes the place of, to end; not for ever. */
internal fun waitForEnd(pid: Long, patience: Duration = 60.seconds) {
    try {
        ProcessHandle.of(pid).ifPresent { it.onExit().get(patience.inWholeMilliseconds, TimeUnit.MILLISECONDS) }
    } catch (_: TimeoutException) {
        // it still runs, and takes the request of this start as of any other
    }
}

/** With --smoke-test-update the file for its outcome, which the versions of the update hand on to each other. */
private fun smokeUpdateResult(): Path? = System.getenv("LINGOSMASH_SMOKE_UPDATE")?.takeIf { it.isNotEmpty() }?.let { Path.of(it) }

/**
 * `--smoke-test-update FILE`: hop 1 without a window. Asks -Dlingosmash.updates.url for a newer version, stages
 * it and hands over to it; the new version writes `ok: ...` to FILE once it runs installed (or the old one,
 * started again, `failed: ...`).
 */
private fun smokeTestUpdate(result: Path, managed: ManagedSettings): Int {
    fun fail(why: String): Int {
        System.err.println("lingosmash-ui: update smoke test: $why")
        Files.writeString(result, "failed: $why\n")
        return 1
    }
    return try {
        Files.deleteIfExists(result)
        val app = System.getProperty("jpackage.app-path")?.let { Path.of(it) } ?: return fail("not started from a distribution")
        val installation = Installer.locate(app) ?: return fail("$app is in no installation")
        Installer.obstacle(installation)?.let { return fail(it) }
        val current = Version.parse(version()) ?: return fail("this build has no version")
        val found = Updates.check(managed, current, updateSource(managed), updateKeys())
        if (found !is UpdateCheck.Available) return fail("no newer version: $found")
        val asset = found.asset ?: return fail("no build for ${Updates.platform()}")
        val command = Installer.stage(managed, found.release, asset, updateSource(managed), Locations.updatesDir(), app, ProcessHandle.current().pid())
        System.err.println("lingosmash-ui: update smoke test: handing over: $command")
        Installer.startDetached(command, mapOf("LINGOSMASH_SMOKE_UPDATE" to result.toAbsolutePath().toString()))
        0
    } catch (e: Failure) {
        fail(e.message ?: "failed")
    } catch (e: IOException) {
        fail(describe(e))
    }
}
