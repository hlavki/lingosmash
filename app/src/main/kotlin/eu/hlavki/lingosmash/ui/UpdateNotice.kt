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
import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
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
    /** The language of what it says: [progress], [failure], [outcome] and [status]. */
    private val texts: () -> Texts = { English },
) {
    /** The last check's find, with what an update needs; null before a check found one. */
    private var found: UpdateCheck.Available? = null

    /** What the update is doing, or null. */
    private var step by mutableStateOf<Step?>(null)

    /** What the update is doing ("Downloading LingoSmash 0.3.0… 42 %"), or null. */
    val progress: String?
        get() = when (val step = step) {
            null -> null
            Step.Looking -> texts().lookingForUpdate
            is Step.Checking -> texts().checkingUpdate("${step.version}", step.percent)
            is Step.Downloading -> texts().downloadingUpdate("${step.version}", step.percent)
            Step.Restarting -> texts().restarting
        }

    /** Why the last update failed, or null. */
    private var problem by mutableStateOf<Problem?>(failedBefore?.let(Problem::Failed))

    /** Why the last update failed, or null. */
    val failure: String? get() = problem?.let { wording(it, texts()) }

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

    /** What the dialog of "Check for updates…" says, or null when it is closed. */
    private var shown by mutableStateOf<Outcome?>(failedBefore?.let { Outcome.FailedBefore(it) })

    /** The outcome of "Check for updates…", for its dialog; null when the dialog is closed. */
    val outcome: String? get() = shown?.let { wording(it, texts()) }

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
            shown = when (val result = run()) {
                is UpdateCheck.Available -> Outcome.Available(result.release.version, noBuild = result.asset == null)
                is UpdateCheck.UpToDate -> Outcome.UpToDate
                is UpdateCheck.Failed -> Outcome.CheckFailed(result.message)
                null -> Outcome.NoVersion
            }
        }
    }

    fun closeOutcome() {
        shown = null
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
        if (step != null) return
        shown = null
        problem = null
        scope.launch {
            try {
                step = Step.Looking
                val available = found ?: (run() as? UpdateCheck.Available)
                if (available == null) {
                    problem = Problem.NotFound
                    step = null
                    return@launch
                }
                if (available.asset?.install == null) {
                    problem = Problem.CannotInstall(available.release.version)
                    step = null
                    return@launch
                }
                val version = available.release.version
                install(available) { download ->
                    val percent = if (download.total > 0) download.done * 100 / download.total else 0L
                    step = if (download.checking) Step.Checking(version, percent) else Step.Downloading(version, percent)
                }
                // it hands over and the window ends
                step = Step.Restarting
            } catch (e: eu.hlavki.lingosmash.Failure) {
                log("update failed: ${e.message}")
                problem = Problem.Failed("${e.message}")
                step = null
            }
        }
    }

    /** The line in the status bar: what an update is doing, or what there is to do; null when nothing. */
    val status: String?
        get() = when {
            step != null -> progress
            failure != null -> texts().details(failure!!)
            available != null && canInstall -> texts().updateTo("$available")
            available != null -> texts().versionAvailable("$available")
            updated != null -> texts().updatedTo("$updated")
            else -> null
        }

    /** A click on [status]. */
    fun statusClicked() {
        val updated = updated
        val problem = problem
        when {
            step != null -> {}
            problem != null -> shown = Outcome.FailedUpdate(problem, available)
            available != null && canInstall -> update()
            available != null -> notes?.let(open)
            updated != null -> {
                open(Updates.notesOf(updated))
                this.updated = null
            }
        }
    }

    /** What an update is doing: [progress]. */
    private sealed interface Step {
        data object Looking : Step
        class Checking(val version: Version, val percent: Long) : Step
        class Downloading(val version: Version, val percent: Long) : Step
        data object Restarting : Step
    }

    /** Why an update did not happen: [failure]. */
    private sealed interface Problem {
        /** [why] is the failure's own message, from the code below the window, or from the version that failed. */
        class Failed(val why: String) : Problem
        data object NotFound : Problem
        class CannotInstall(val version: Version) : Problem
    }

    /** What the dialog of "Check for updates…" says: [outcome]. */
    private sealed interface Outcome {
        class FailedBefore(val why: String) : Outcome
        class Available(val version: Version, val noBuild: Boolean) : Outcome
        data object UpToDate : Outcome
        class CheckFailed(val message: String) : Outcome
        data object NoVersion : Outcome

        /** A click on the status line's failure: [available] is what was known of a newer version then. */
        class FailedUpdate(val problem: Problem, val available: Version?) : Outcome
    }

    private fun wording(problem: Problem, texts: Texts): String = when (problem) {
        is Problem.Failed -> texts.updateFailed(problem.why)
        Problem.NotFound -> texts.noUpdateFound
        is Problem.CannotInstall -> texts.cannotInstallHere("${problem.version}")
    }

    private fun wording(outcome: Outcome, texts: Texts): String = when (outcome) {
        is Outcome.FailedBefore -> "${texts.updateFailed(outcome.why)}. ${texts.stillThisVersion("$current")}"
        is Outcome.Available -> listOfNotNull(
            texts.available("${outcome.version}", "$current"),
            when {
                outcome.noBuild -> texts.noBuildHere
                obstacle != null -> texts.cannotUpdateItself(obstacle)
                else -> null
            },
        ).joinToString(" ")

        Outcome.UpToDate -> texts.latestVersion("$current")
        is Outcome.CheckFailed -> texts.checkFailed(outcome.message)
        Outcome.NoVersion -> texts.noVersionToCompare
        is Outcome.FailedUpdate ->
            listOfNotNull("${wording(outcome.problem, texts)}.", outcome.available?.let { texts.alsoOnItsPage("$it") }).joinToString(" ")
    }

    private companion object {
        const val DAY = 24L * 3_600_000
    }
}

/** The question at the first start, and the outcome of "Check for updates…". */
@Composable
fun UpdateDialogs(updates: UpdateNotice, open: (String) -> Unit) {
    val texts = LocalTexts.current
    if (updates.asking) {
        AlertDialog(
            onDismissRequest = { updates.answer(false) },
            confirmButton = { TextButton(onClick = { updates.answer(true) }) { Text(texts.checkDaily) } },
            dismissButton = { TextButton(onClick = { updates.answer(false) }) { Text(texts.no) } },
            title = { Text(texts.lookForNewVersions) },
            text = { Text(texts.lookQuestion) },
        )
    }
    updates.outcome?.let { outcome ->
        val notes = updates.notes
        AlertDialog(
            onDismissRequest = updates::closeOutcome,
            confirmButton = {
                when {
                    updates.offersUpdate -> TextButton(onClick = updates::update) { Text(texts.updateAndRestart) }
                    notes != null -> TextButton(onClick = { open(notes); updates.closeOutcome() }) { Text(texts.openDownloadPage) }
                    else -> TextButton(onClick = updates::closeOutcome) { Text(texts.close) }
                }
            },
            dismissButton = if (notes != null) {
                { TextButton(onClick = updates::closeOutcome) { Text(texts.notNow) } }
            } else {
                null
            },
            title = { Text(texts.updates) },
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
