package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.GlossaryFile
import eu.hlavki.lingosmash.ui.i18n.Texts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Path

/**
 * The file with the user's own terms, as the settings choose it. It is read once when it is chosen, and only one that
 * is a glossary takes the place of the one in use; from then on the engine reads it for every translation
 * ([TranslationEngine.glossary]). State and actions only; [SettingsDialog] draws it.
 */
class GlossarySettings(
    private val scope: CoroutineScope,
    /** The file chosen last; it need not be there any more. */
    file: Path? = null,
    /** Asks the user for a file; null when they change their mind. */
    private val askForFile: suspend () -> Path? = { null },
    /** Told of every choice, the same file again included, with the number of its terms; null and 0: no glossary any more. */
    private val onChange: (file: Path?, terms: Int) -> Unit = { _, _ -> },
) {
    /** The file in use, or null. */
    var file by mutableStateOf(file)
        private set

    /** Why the file chosen last was not taken: a [Failure]'s message; null when it was. */
    var failure by mutableStateOf<String?>(null)
        private set

    private var choosing: Job? = null

    /** Asks for a file and uses it. While the system's dialog is open, another click opens no second one. */
    fun choose() {
        if (choosing?.isActive == true) return
        choosing = scope.launch {
            val chosen = askForFile()?.toAbsolutePath() ?: return@launch
            failure = try {
                val terms = withContext(Dispatchers.IO) { GlossaryFile.read(chosen) }.size
                file = chosen
                onChange(chosen, terms)
                null
            } catch (e: Failure) {
                e.message
            }
        }
    }

    /** Translates without a glossary from now on. The file stays where it is. */
    fun remove() {
        choosing?.cancel()
        failure = null
        file = null
        onChange(null, 0)
    }

    /** The settings are opened again: what a file chosen before was refused for is no news any more. */
    fun forgetFailure() {
        failure = null
    }
}

/** Why the glossary is not used, for the settings and the status line. */
internal fun NoTerms.wordedIn(texts: Texts): String = when (this) {
    NoTerms.MODEL -> texts.glossaryNotForModel
    NoTerms.SERVER -> texts.glossaryNotForServer
}
