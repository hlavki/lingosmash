package eu.hlavki.lingosmash.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Updates
import eu.hlavki.lingosmash.Version
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The window's side of new versions: the question whether to look for them (once, at the first start), the
 * check once a day when the user said yes, "Check for updates…" in the menu, and the notice of a newer version
 * in the status line. Only in a distribution ([active]): a checkout's build has no version to compare.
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
) {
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
    var outcome by mutableStateOf<String?>(null)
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
                is UpdateCheck.Available -> "LingoSmash ${result.release.version} is available; this is $current." +
                    if (result.asset == null) " It has no build for this computer." else ""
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
        delay(firstDelay)
        while (true) {
            checkIfDue()
            delay(every)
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
                        "can change it in the menu.",
                )
            },
        )
    }
    updates.outcome?.let { outcome ->
        AlertDialog(
            onDismissRequest = updates::closeOutcome,
            confirmButton = {
                val notes = updates.notes
                if (notes != null && outcome.contains("is available")) {
                    TextButton(onClick = { open(notes); updates.closeOutcome() }) { Text("Open the download page") }
                } else {
                    TextButton(onClick = updates::closeOutcome) { Text("Close") }
                }
            },
            dismissButton = if (updates.notes != null && outcome.contains("is available")) {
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
