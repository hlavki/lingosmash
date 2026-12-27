package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ui.i18n.Texts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * A window lives for weeks, and what the organisation sets may change meanwhile: this reads it again once an hour and
 * when a later start asks for the window, and starts the program again when it is not what the window [started] with.
 * It also has the licence, and asks for it again as long as the server has not answered. State and actions only;
 * [SettingsDialog] draws the licence.
 */
class OrganisationWatch(
    private val started: ManagedSettings,
    /** What the server said of the licence at the start; null: it did not answer. */
    licence: LicensedTo? = null,
    /** The API key the server wants, as it is now: the user may have typed it since. */
    private val key: () -> String? = { null },
    /** What is set now; a [Failure] when it cannot be understood any more. */
    private val read: () -> ManagedSettings = ManagedSettings::ofThisComputer,
    /** Whether something is under way that takes long and would be lost, such as a document: then a change waits. */
    private val isBusy: () -> Boolean = { false },
    /** Starts this copy again with the arguments and ends the window; false where it cannot, in a build of the sources. */
    private val startAgain: (List<String>) -> Boolean = { false },
    /** Ends the window with a last message, a failure or not. */
    private val end: (message: String, isFailure: Boolean) -> Unit = { _, _ -> },
    private val texts: () -> Texts,
    private val log: (String) -> Unit = {},
) {
    /** Whether the organisation has set something, so that there is a licence to speak of. */
    val hasSettings: Boolean get() = started.isSet

    /** The licence the settings are in force with; null while it could not be checked. */
    var licence by mutableStateOf(licence)
        private set

    /** Looks [every] hour whether the settings changed, for as long as the window lives; [isHidden]: only its icon shows. */
    suspend fun watch(every: Duration = 1.hours, isHidden: () -> Boolean) {
        while (true) {
            delay(every)
            if (hasChanged(if (isHidden()) listOf("--hidden") else emptyList())) return
            askAgain()
        }
    }

    /**
     * Whether the organisation has set something else meanwhile. Then the program is on its way out, to start again with
     * [arguments]; settings that cannot be understood any more are a change too, which the new start explains.
     */
    suspend fun hasChanged(arguments: List<String> = emptyList()): Boolean {
        val isSame = withContext(Dispatchers.IO) {
            try {
                read().isSameAs(started)
            } catch (_: Failure) {
                false
            }
        }
        if (isSame || isBusy()) return false
        log("the organisation's settings changed")
        if (!startAgain(arguments)) end(texts().settingsChanged, false)
        return true
    }

    /** Asks the server for the licence where it did not answer before; without a valid one the program ends. */
    suspend fun askAgain() {
        if (!hasSettings || licence != null) return
        try {
            licence = withContext(Dispatchers.IO) { started.askForLicence(key()) }
            licence?.let { log("licence of ${it.organisation} until ${it.expires}") }
        } catch (e: Failure) {
            end(e.message.orEmpty(), true)
        }
    }
}
