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
        get() = try {
            node().get(MODEL, null)?.let(KnownModel::byId)
        } catch (_: Exception) {
            null
        } catch (_: InternalError) {
            null // the preferences' factory could not be made (a native image without it)
        }
        set(value) {
            try {
                node().run {
                    if (value == null) remove(MODEL) else put(MODEL, value.id)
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
    }
}
