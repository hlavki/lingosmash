package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.KnownModel
import java.nio.file.Path
import java.util.prefs.BackingStoreException
import java.util.prefs.Preferences

/**
 * What the window remembers between starts: what was chosen in its settings and its panes. Kept with Java's
 * preferences (`~/.java/.userPrefs` on Linux, the registry under HKCU on Windows, `~/Library/Preferences` on
 * macOS). A failure to read or write them is not an error: the window then starts with the default model.
 * A smoke test does not read them.
 */
class WindowSettings(private val node: () -> Preferences = { Preferences.userRoot().node("eu/hlavki/lingosmash") }) {

    /** The known model chosen last, or null. */
    var model: KnownModel?
        get() = read(null) { get(MODEL, null)?.let(KnownModel::byId) }
        set(value) = write { if (value == null) remove(MODEL) else put(MODEL, value.id) }

    /** The address of the server connected last in the settings, or null; kept while this computer translates. */
    var server: String?
        get() = read(null) { get(SERVER, null) }
        set(value) = write { if (value == null) remove(SERVER) else put(SERVER, value) }

    /** The API key of [server], in clear text as everything here, or null. */
    var serverKey: String?
        get() = read(null) { get(SERVER_KEY, null) }
        set(value) = write { if (value == null) remove(SERVER_KEY) else put(SERVER_KEY, value) }

    /** [serverKey] when [address] is the server it was given for, else null: a key goes to no other server. */
    fun keyOf(address: String?): String? = serverKey.takeIf { address != null && address == server }

    /** Whether the window translates with [server]; else with a model on this computer. */
    var serverInUse: Boolean
        get() = read(false) { getBoolean(SERVER_IN_USE, false) }
        set(value) = write { putBoolean(SERVER_IN_USE, value) }

    /** The code of the target language chosen last, in the window or the popup, or null. */
    var targetLanguage: String?
        get() = read(null) { get(TARGET_LANGUAGE, null) }
        set(value) = write { if (value == null) remove(TARGET_LANGUAGE) else put(TARGET_LANGUAGE, value) }

    /** The popup's size as the user left it, width and height in the window system's units, or null. */
    var popupSize: Pair<Int, Int>?
        get() = read(null) {
            get(POPUP_SIZE, null)?.split('x')?.mapNotNull(String::toIntOrNull)
                ?.takeIf { it.size == 2 && it.all { side -> side in 100..10_000 } }
                ?.let { (width, height) -> width to height }
        }
        set(value) = write { if (value == null) remove(POPUP_SIZE) else put(POPUP_SIZE, "${value.first}x${value.second}") }

    /**
     * The files the user chose to keep when the window offered to free space: it asks again only when something
     * else could go.
     */
    var keptFiles: Set<String>
        get() = read(emptySet()) { get(KEPT_FILES, "").split('/').filter(String::isNotEmpty).toSet() }
        set(value) = write { put(KEPT_FILES, value.sorted().joinToString("/")) }

    /** Whether the window looks for a new version once a day: null until the user was asked. */
    var checkForUpdates: Boolean?
        get() = read(null) { get(CHECK_FOR_UPDATES, null)?.toBooleanStrictOrNull() }
        set(value) = write { if (value == null) remove(CHECK_FOR_UPDATES) else put(CHECK_FOR_UPDATES, value.toString()) }

    /** When the window last asked for a new version (milliseconds since 1970), 0 before the first time. */
    var lastUpdateCheck: Long
        get() = read(0L) { getLong(LAST_UPDATE_CHECK, 0L) }
        set(value) = write { putLong(LAST_UPDATE_CHECK, value) }

    /** The latest version that check found (it was verified then), so that a notice outlives a restart; or null. */
    var latestVersion: String?
        get() = read(null) { get(LATEST_VERSION, null) }
        set(value) = write { if (value == null) remove(LATEST_VERSION) else put(LATEST_VERSION, value) }

    /** The code of the second language chosen last (for text that already is in the target), or null. */
    var secondLanguage: String?
        get() = read(null) { get(SECOND_LANGUAGE, null) }
        set(value) = write { if (value == null) remove(SECOND_LANGUAGE) else put(SECOND_LANGUAGE, value) }

    /** How translations address the reader, or null: as the model chooses. */
    var formality: eu.hlavki.lingosmash.Formality?
        get() = read(null) { get(FORMALITY, null)?.let(eu.hlavki.lingosmash.Formality::byId) }
        set(value) = write { if (value == null) remove(FORMALITY) else put(FORMALITY, value.id) }

    /** The file with the user's own terms, or null. Its path alone: the terms stay in it. */
    var glossary: Path?
        get() = read(null) { get(GLOSSARY, null)?.let(Path::of) }
        set(value) = write { if (value == null) remove(GLOSSARY) else put(GLOSSARY, value.toString()) }

    /** The code of the interface language chosen in the settings, or null: Default, the system's. */
    var interfaceLanguage: String?
        get() = read(null) { get(INTERFACE_LANGUAGE, null) }
        set(value) = write { if (value == null) remove(INTERFACE_LANGUAGE) else put(INTERFACE_LANGUAGE, value) }

    /** Whether Ctrl+C+C shows the small popup (the default) or the whole window. */
    var doubleCopyPopup: Boolean
        get() = read(true) { getBoolean(DOUBLE_COPY_POPUP, true) }
        set(value) = write { putBoolean(DOUBLE_COPY_POPUP, value) }

    /** Whether the translation of a document keeps the original, each paragraph with its translation. */
    var bilingualDocuments: Boolean
        get() = read(false) { getBoolean(BILINGUAL_DOCUMENTS, false) }
        set(value) = write { putBoolean(BILINGUAL_DOCUMENTS, value) }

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
        const val SERVER = "server"
        const val SERVER_KEY = "serverKey"
        const val SERVER_IN_USE = "serverInUse"
        const val DOUBLE_COPY_POPUP = "doubleCopyPopup"
        const val BILINGUAL_DOCUMENTS = "bilingualDocuments"
        const val TARGET_LANGUAGE = "targetLanguage"
        const val POPUP_SIZE = "popupSize"
        const val KEPT_FILES = "keptFiles"
        const val SECOND_LANGUAGE = "secondLanguage"
        const val FORMALITY = "formality"
        const val GLOSSARY = "glossary"
        const val INTERFACE_LANGUAGE = "interfaceLanguage"
        const val CHECK_FOR_UPDATES = "checkForUpdates"
        const val LAST_UPDATE_CHECK = "lastUpdateCheck"
        const val LATEST_VERSION = "latestVersion"
    }
}
