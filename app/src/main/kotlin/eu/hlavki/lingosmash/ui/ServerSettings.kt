package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LingoSmashServer
import eu.hlavki.lingosmash.LlamaServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Where the window translates, as its settings choose it: with a model on this computer, or with a server's. This
 * computer counts at once. A server needs its address first, so choosing it only shows the form; [connect] tries
 * the server, and only one that answers takes the place of what translates now. State and actions only;
 * [SettingsDialog] draws it.
 */
class ServerSettings(
    private val scope: CoroutineScope,
    address: String = "",
    key: String = "",
    /** Whether the window started with the server; it need not have answered. */
    inUse: Boolean = false,
    /** Connects to the server at an address, with a key or null, and translates with it from then on; a [Failure] says why not. */
    private val connectTo: suspend (address: String, key: String?) -> Unit = { _, _ -> },
    /** Goes back to the model on this computer. */
    private val leave: () -> Unit = {},
    /** Whether the organisation has set the address ([eu.hlavki.lingosmash.ManagedSettings]): it cannot be changed here. */
    val addressIsSet: Boolean = false,
    /** Whether this computer may translate; else there is only the server. */
    val offersThisComputer: Boolean = true,
) {
    /** Whether a server translates; else this computer. */
    var inUse by mutableStateOf(inUse)
        private set

    /** Whether the settings show the server's form; else the models of this computer. */
    var shown by mutableStateOf(inUse || !offersThisComputer)
        private set

    var address by mutableStateOf(address)
        private set

    /** The server's API key; empty: it wants none. */
    var key by mutableStateOf(key)
        private set

    var connecting by mutableStateOf(false)
        private set

    /** Whether the address or the key was changed since the server in use was connected. */
    var edited by mutableStateOf(false)
        private set

    /** Why the last try did not connect, until something is changed. */
    var failure by mutableStateOf<Problem?>(null)
        private set

    sealed interface Problem {
        /** What was typed is no address of a server. */
        data object NoAddress : Problem

        /** The server's or the connection's own [message]; null when it had none. */
        class Refused(val message: String?) : Problem
    }

    private var attempt: Job? = null

    /** The number of the last try: one that was given up no longer changes anything here. */
    private var tries = 0

    fun type(address: String) {
        if (addressIsSet) return
        this.address = address
        changed()
    }

    fun typeKey(key: String) {
        this.key = key
        changed()
    }

    private fun changed() {
        giveUp()
        edited = true
        failure = null
    }

    fun chooseServer() {
        shown = true
    }

    fun chooseThisComputer() {
        if (!offersThisComputer) return
        giveUp()
        failure = null
        shown = false
        if (!inUse) return
        inUse = false
        leave()
    }

    fun connect() {
        val address = address.trim()
        if (connecting || address.isEmpty()) return
        if (!isAddress(address)) {
            failure = Problem.NoAddress
            return
        }
        val key = key.trim().ifEmpty { null }
        val number = ++tries
        connecting = true
        failure = null
        attempt = scope.launch {
            val problem = try {
                connectTo(address, key)
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Problem.Refused(e.message)
            }
            if (number != tries) return@launch
            connecting = false
            failure = problem
            if (problem == null) {
                inUse = true
                edited = false
            }
        }
    }

    private fun giveUp() {
        tries++
        attempt?.cancel()
        connecting = false
    }

    private fun isAddress(address: String): Boolean = try {
        if (LingoSmashServer.isNamedBy(address)) LingoSmashServer.parse(address) else LlamaServer.parse(address)
        true
    } catch (_: Failure) {
        false
    }
}
