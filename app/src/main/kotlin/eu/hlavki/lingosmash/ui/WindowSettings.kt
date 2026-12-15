package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.KnownModel
import java.util.prefs.BackingStoreException
import java.util.prefs.Preferences

/**
 * What the window remembers between starts: the model chosen in its menu. Kept with Java's preferences
 * (`~/.java/.userPrefs` on Linux, the registry under HKCU on Windows, `~/Library/Preferences` on macOS).
 * A failure to read or write them is not an error: the window then starts with the default model.
 * A smoke test does not read them.
 */
class WindowSettings(private val node: () -> Preferences = { Preferences.userRoot().node("eu/hlavki/lingosmash") }) {

    /** The known model chosen last, or null. */
    var model: KnownModel?
        get() = read(null) { get(MODEL, null)?.let(KnownModel::byId) }
        set(value) = write { if (value == null) remove(MODEL) else put(MODEL, value.id) }

    /** The code of the target language chosen last, in the window or the popup, or null. */
    var targetLanguage: String?
        get() = read(null) { get(TARGET_LANGUAGE, null) }
        set(value) = write { if (value == null) remove(TARGET_LANGUAGE) else put(TARGET_LANGUAGE, value) }

    /** Whether Ctrl+C+C shows the small popup (the default) or the whole window. */
    var doubleCopyPopup: Boolean
        get() = read(true) { getBoolean(DOUBLE_COPY_POPUP, true) }
        set(value) = write { putBoolean(DOUBLE_COPY_POPUP, value) }

    private fun <T> read(otherwise: T, get: Preferences.() -> T): T = try {
        node().get()
    } catch (_: Exception) {
        otherwise
    } catch (_: InternalError) {
        otherwise // the preferences' factory could not be made (a native image without it)
    }

    private fun write(set: Preferences.() -> Unit) {
        try {
            node().run {
                set()
                flush()
            }
        } catch (_: BackingStoreException) {
        } catch (_: SecurityException) {
        } catch (_: IllegalStateException) {
        } catch (_: InternalError) {
        }
    }

    private companion object {
        const val MODEL = "model"
        const val DOUBLE_COPY_POPUP = "doubleCopyPopup"
        const val TARGET_LANGUAGE = "targetLanguage"
    }
}
