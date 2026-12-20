package eu.hlavki.lingosmash.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Updates
import eu.hlavki.lingosmash.Version
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

/**
 * The window's side of new versions: the question whether to look for them (once, at the first start), the
 * check once a day when the user said yes, "Check for updates…" in the menu and the tray's, and the notice of a
 * newer version in the status line. Only in a distribution ([active]): a checkout's build has no version to
 * compare.
 */
class UpdateNotice(
    private val scope: CoroutineScope,
    /** The running version; null when the build has none. */
    private val current: Version?,
    private val settings: WindowSettings,
    /** Whether this is a build that can be updated (a distribution, not a smoke test). */
    val active: Boolean,
    private val check: suspend () -> UpdateCheck,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
    /** Opens a web page: a release's notes and downloads. */
    private val open: (String) -> Unit = {},
    /**
     * Downloads, checks and unpacks a release and hands over to it, which ends this process; it returns only
     * with a failure ([eu.hlavki.lingosmash.Failure]). Null when this copy cannot update itself ([obstacle] says why).
     */
    private val install: (suspend (UpdateCheck.Available, (DownloadProgress) -> Unit) -> Unit)? = null,
    /** Why this copy cannot update itself, or null. */
    val obstacle: String? = null,
    /** At the start after an update: the version it updated to. */
    updatedTo: Version? = null,
    /** At the start after a failed update: why it failed. */
    failedBefore: String? = null,
) {
    /** The last check's find, with what an update needs; null before a check found one. */
    private var found: UpdateCheck.Available? = null

    /** What the update is doing ("Downloading LingoSmash 0.3.0… 42 %"), or null. */
    var progress by mutableStateOf<String?>(null)
        private set

    /** Why the last update failed, or null. */
    var failure by mutableStateOf(failedBefore?.let { "The update failed: $it" })
        private set

    /** The version this start was updated to, until its notice is clicked. */
    var updated by mutableStateOf(updatedTo)
        private set

    /** Whether this copy updates itself (else the notice leads to the download page). */
    val canInstall: Boolean get() = install != null

    /** A newer version that a check found, also an earlier one (remembered), or null. */
    var available by mutableStateOf(settings.latestVersion?.let(Version::parse)?.takeIf { current != null && it > current })
        private set

    /** Whether it looks once a day. */
    var daily by mutableStateOf(settings.checkForUpdates == true)
        private set

    /** Whether the question about looking for new versions is shown. */
    var asking by mutableStateOf(false)
        private set

    /** The outcome of "Check for updates…", for its dialog; null when the dialog is closed. */
    var outcome by mutableStateOf<String?>(failedBefore?.let { "The update failed: $it. This is still LingoSmash $current." })
        private set

    var checking by mutableStateOf(false)
        private set

    /** Asks whether to look for new versions, when the user was never asked. */
    fun askIfNeeded() {
        if (active && current != null && settings.checkForUpdates == null) asking = true
    }

    fun answer(yes: Boolean) {
        asking = false
        settings.checkForUpdates = yes
        daily = yes
        log("checks for updates daily: $yes")
        if (yes) scope.launch { checkIfDue() }
    }

    fun toggleDaily() {
        daily = !daily
        settings.checkForUpdates = daily
        if (daily) scope.launch { checkIfDue() }
    }

    /** "Check for updates…": checks now and says what it found. */
    fun checkNow() {
        if (checking) return
        scope.launch {
            outcome = when (val result = run()) {
                is UpdateCheck.Available -> "LingoSmash ${result.release.version} is available; this is $current." + when {
                    result.asset == null -> " It has no build for this computer."
                    obstacle != null -> " This copy cannot update itself: $obstacle."
                    else -> ""
                }

                is UpdateCheck.UpToDate -> "LingoSmash $current is the latest version."
                is UpdateCheck.Failed -> "Could not check for a new version: ${result.message}."
                null -> "This build has no version to compare."
            }
        }
    }

    fun closeOutcome() {
        outcome = null
    }

    /** The daily check: a minute after the start, then whenever a day has passed since the last one. */
    suspend fun watch(firstDelay: Long = 60_000, every: Long = 3_600_000) {
        if (!active || current == null) return
        delay(firstDelay.milliseconds)
        while (true) {
            checkIfDue()
            delay(every.milliseconds)
        }
    }

    private suspend fun checkIfDue() {
        if (daily && now() - settings.lastUpdateCheck >= DAY) run()
    }

    private suspend fun run(): UpdateCheck? {
        if (current == null) return null
        checking = true
        try {
            val result = check()
            settings.lastUpdateCheck = now()
            when (result) {
                is UpdateCheck.Available -> {
                    log("a newer version: ${result.release.version}")
                    found = result
                    settings.latestVersion = result.release.version.toString()
                    available = result.release.version
                }

                is UpdateCheck.UpToDate -> {
                    log("up to date: latest ${result.latest}")
                    settings.latestVersion = result.latest.toString()
                    available = null
                }

                is UpdateCheck.Failed -> log("update check failed: ${result.message}")
            }
            return result
        } finally {
            checking = false
        }
    }

    /** The page of [available], with its notes and downloads. */
    val notes: String? get() = available?.let(Updates::notesOf)

    /** Whether the outcome's dialog offers to update now. */
    val offersUpdate: Boolean get() = canInstall && available != null && found?.asset?.install != null

    /**
     * Updates to [available]: downloads, checks and unpacks it, then hands over and the window ends; the new
     * version starts in its place. Progress and failure show in [progress] and [failure].
     */
    fun update() {
        val install = install ?: return
        if (progress != null) return
        outcome = null
        failure = null
        scope.launch {
            try {
                progress = "Looking for the update…"
                val available = found ?: (run() as? UpdateCheck.Available)
                if (available == null) {
                    failure = "No update was found"
                    progress = null
                    return@launch
                }
                if (available.asset?.install == null) {
                    failure = "LingoSmash ${available.release.version} cannot install itself here: download it from its page"
                    progress = null
                    return@launch
                }
                val version = available.release.version
                install(available) { step ->
                    val percent = if (step.total > 0) (step.done * 100 / step.total).toInt() else 0
                    progress =
                        if (step.checking) "Checking LingoSmash $version… $percent %" else "Downloading LingoSmash $version… $percent %"
                }
                // it hands over and the window ends
                progress = "Restarting…"
            } catch (e: eu.hlavki.lingosmash.Failure) {
                log("update failed: ${e.message}")
                failure = "The update failed: ${e.message}"
                progress = null
            }
        }
    }

    /** The line in the status bar: what an update is doing, or what there is to do; null when nothing. */
    val status: String?
        get() = when {
            progress != null -> progress
            failure != null -> "$failure (details)"
            available != null && canInstall -> "Update to LingoSmash $available"
            available != null -> "LingoSmash $available is available"
            updated != null -> "Updated to LingoSmash $updated · What's new"
            else -> null
        }

    /** A click on [status]. */
    fun statusClicked() {
        val updated = updated
        when {
            progress != null -> {}
            failure != null -> outcome = "$failure." + (available?.let { " LingoSmash $it can also be downloaded from its page." } ?: "")
            available != null && canInstall -> update()
            available != null -> notes?.let(open)
            updated != null -> {
                open(Updates.notesOf(updated))
                this.updated = null
            }
        }
    }

    private companion object {
        const val DAY = 24L * 3_600_000
    }
}

/** The question at the first start, and the outcome of "Check for updates…". */
@Composable
fun UpdateDialogs(updates: UpdateNotice, open: (String) -> Unit) {
    if (updates.asking) {
        AlertDialog(
            onDismissRequest = { updates.answer(false) },
            confirmButton = { TextButton(onClick = { updates.answer(true) }) { Text("Check daily") } },
            dismissButton = { TextButton(onClick = { updates.answer(false) }) { Text("No") } },
            title = { Text("Look for new versions?") },
            text = {
                Text(
                    "Once a day LingoSmash can ask GitHub whether there is a new version, and say so here. The request " +
                            "carries only the program's name and version; what you translate stays on this computer. You " +
                            "can change it in the settings.",
                )
            },
        )
    }
    updates.outcome?.let { outcome ->
        val notes = updates.notes
        AlertDialog(
            onDismissRequest = updates::closeOutcome,
            confirmButton = {
                when {
                    updates.offersUpdate -> TextButton(onClick = updates::update) { Text("Update and restart") }
                    notes != null -> TextButton(onClick = { open(notes); updates.closeOutcome() }) { Text("Open the download page") }
                    else -> TextButton(onClick = updates::closeOutcome) { Text("Close") }
                }
            },
            dismissButton = if (notes != null) {
                { TextButton(onClick = updates::closeOutcome) { Text("Not now") } }
            } else {
                null
            },
            title = { Text("Updates") },
            text = { Text(outcome) },
        )
    }
}

/** Opens [url] in the browser: the desktop's own way, else xdg-open. */
fun openInBrowser(url: String) {
    try {
        val desktop = if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop() else null
        if (desktop != null && desktop.isSupported(java.awt.Desktop.Action.BROWSE)) {
            desktop.browse(java.net.URI(url))
            return
        }
    } catch (_: Exception) {
        // below
    }
    try {
        ProcessBuilder("xdg-open", url).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    } catch (_: java.io.IOException) {
        // no browser to open: the page's address is in the dialog's text
    }
}
