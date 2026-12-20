package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Freeable
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ModelStore
import eu.hlavki.lingosmash.describe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The window's offer at its start to free space: [items] that could go from the models folder, all of them chosen
 * at first. Remove takes the chosen ones ([remove], which returns the bytes freed); Keep them remembers the
 * whole list ([keep]), so that the offer comes again only when something else could go.
 */
class FreeSpace(
    val items: List<Freeable>,
    private val scope: CoroutineScope,
    private val remove: suspend (List<Freeable>) -> Long,
    private val keep: (List<Freeable>) -> Unit,
) {
    var chosen by mutableStateOf(items.toSet())
        private set
    var shown by mutableStateOf(items.isNotEmpty())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    val chosenBytes get() = items.filter { it in chosen }.sumOf { it.bytes }

    fun toggle(item: Freeable) {
        chosen = if (item in chosen) chosen - item else chosen + item
    }

    fun confirm() {
        if (busy || chosen.isEmpty()) return
        busy = true
        val removing = items.filter { it in chosen }
        scope.launch {
            try {
                remove(removing)
                // what the user did not choose stays: not asked about again
                keep(items - removing.toSet())
                shown = false
            } catch (e: Failure) {
                error = e.message
            } catch (e: java.io.IOException) {
                error = describe(e)
            } finally {
                busy = false
            }
        }
    }

    fun keepAll() {
        keep(items)
        shown = false
    }
}

/**
 * The offer for a window that translates with [inUse]: what the models folder could do without, looked up once.
 * Null when there is nothing, or nothing but what the user chose to keep before ([WindowSettings.keptFiles]).
 */
internal suspend fun freeSpaceOffer(inUse: KnownModel, settings: WindowSettings, scope: CoroutineScope, log: (String) -> Unit): FreeSpace? {
    val dir = Locations.modelsDir()
    val items = withContext(Dispatchers.IO) { ModelStore.freeable(dir, inUse) }
    val kept = settings.keptFiles
    if (items.all { it.file.fileName.toString() in kept }) return null
    log("could free: ${items.joinToString { "${it.file.fileName} (${it.bytes} bytes)" }}")
    return FreeSpace(
        items, scope,
        remove = { chosen ->
            withContext(Dispatchers.IO) { ModelStore.free(chosen, dir) }
                .also { log("freed $it bytes: ${chosen.joinToString { item -> item.file.fileName.toString() }}") }
        },
        keep = { left -> settings.keptFiles = left.map { it.file.fileName.toString() }.toSet() },
    )
}

@Composable
fun FreeSpaceDialog(free: FreeSpace?) {
    if (free == null || !free.shown) return
    AlertDialog(
        onDismissRequest = free::keepAll,
        confirmButton = {
            TextButton(onClick = free::confirm, enabled = !free.busy && free.chosen.isNotEmpty()) {
                Text("Remove ${gigabytes(free.chosenBytes)}")
            }
        },
        dismissButton = { TextButton(onClick = free::keepAll, enabled = !free.busy) { Text("Keep them") } },
        title = { Text("Free ${gigabytes(free.items.sumOf { it.bytes })}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("These models are on this computer and the translator does not use them now. One that is removed is downloaded again when you choose it.")
                Spacer(Modifier.width(4.dp))
                for (item in free.items) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(item in free.chosen, { free.toggle(item) }, enabled = !free.busy)
                        Text(item.label, Modifier.weight(1f))
                        Text(gigabytes(item.bytes), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                free.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
    )
}
