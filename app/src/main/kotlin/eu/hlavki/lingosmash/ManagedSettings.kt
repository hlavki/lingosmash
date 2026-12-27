package eu.hlavki.lingosmash

import java.nio.file.Files
import java.time.LocalDate

/**
 * What an administrator has set for this computer (`docs/design/managed-settings.md`): both programs ask for it once
 * ([ofThisComputer]), at the start, and it goes before their options, their environment variables and the window's settings. It makes the
 * organisation's way the only one in this program, and protects against nothing outside it.
 *
 * What a setting forbids is here; where a computer keeps the settings, and the licence they need, is LingoSmash
 * Enterprise's.
 */
class ManagedSettings(
    /** The address of the server to translate with, as it was set; null: not set. */
    val server: String? = null,
    /** Whether a model may run on this computer. False only together with [server]. */
    val localModels: Boolean = true,
    /** Whether models may be downloaded; one that is there runs either way. */
    val modelDownloads: Boolean = true,
    /** Whether the program may look for a new version and install one. */
    val updates: Boolean = true,
    /** The only version the program looks for and installs; null: the latest. Never together with [updates] off. */
    val version: Version? = null,
    /** The names that are set and that this version does not know. */
    val unknown: List<String> = emptyList(),
    /** Whose licence the settings are in force with; null where nothing is set. */
    val licence: LicensedTo? = null,
) {
    /** What is set, in words, for `--info`; null when nothing is. */
    val summary: String?
        get() = listOfNotNull(
            server?.let { "the server $it" },
            "no model on this computer".takeUnless { localModels },
            "no model downloads".takeUnless { modelDownloads },
            "no updates".takeUnless { updates },
            version?.let { "updates to $it only" },
        ).ifEmpty { null }?.joinToString()

    /**
     * The address of the server to translate with, null for a model on this computer: [LlamaServer.urlOf] of what the
     * user gives, `--server` ([option]), `--model` ([model]) and the environment, as far as it is the user's to choose.
     * [server] takes the place of `--server` and `$LINGOSMASH_SERVER`; a model is a usage error where none may run.
     */
    fun serverUrl(option: String?, model: String?, env: Map<String, String> = System.getenv()): String? {
        if (!localModels) {
            if (model != null) throw usageError("$SERVER_ONLY (no --model)")
            if (!env["LINGOSMASH_MODEL"].isNullOrEmpty()) throw usageError("$SERVER_ONLY (no LINGOSMASH_MODEL)")
        }
        val given = LlamaServer.urlOf(option, model, env)
        return if (model == null) server ?: given else given
    }

    /** Whether `--server` ([option]) names a server that gives way to [server]. */
    fun replaces(option: String?): Boolean = server != null && option != null && option.trim() != server

    /** Refuses to load [choice] where no model may run, and to download it where it is not there and may not be downloaded. */
    fun requireAllowed(choice: ModelChoice) {
        if (!localModels) throw Failure(SERVER_ONLY)
        if (!modelDownloads && choice.known != null && !Files.isRegularFile(choice.file)) {
            throw Failure("${choice.known.title} is not in ${choice.file.parent}, and your organisation has set that models are not downloaded")
        }
    }

    /** Refuses to look for a new version, or to install one, where updates are off. */
    fun requireUpdates() {
        if (!updates) throw Failure("your organisation has set that LingoSmash is not updated from here")
    }

    /** Refuses to install [release] where updates are off, or where another version is set. */
    fun requireUpdateTo(release: Version?) {
        requireUpdates()
        if (version != null && release != version) throw Failure("your organisation has set that LingoSmash is updated to $version only")
    }

    companion object {
        /** Nothing is set. */
        val NONE = ManagedSettings()

        /** What is set for the computer the program runs on. For a build under the AGPL alone, make it [NONE] (`ee/README.md`). */
        fun ofThisComputer(): ManagedSettings = eu.hlavki.lingosmash.ee.OrganisationPolicy.read()

        private const val SERVER_ONLY = "your organisation has set that this computer translates with its server only"

        private const val SERVER = "Server"
        private const val LOCAL_MODELS = "LocalModels"
        private const val MODEL_DOWNLOADS = "ModelDownloads"
        private const val UPDATES = "Updates"
        private const val VERSION = "Version"
        private val NAMES = listOf(SERVER, LOCAL_MODELS, MODEL_DOWNLOADS, UPDATES, VERSION)

        /**
         * What [source] has. A setting that cannot be understood is a [Failure] with its name: to go on as if it were
         * not set would do what the organisation forbade. [licence] is asked only where something is set; without one it is
         * a [Failure] too, for the same reason.
         */
        fun read(source: PolicySource, licence: () -> LicensedTo): ManagedSettings {
            fun notUnderstood(name: String, needs: String) =
                Failure("cannot understand the setting $name of your organisation, in ${source.place}: $needs")

            fun isAllowed(name: String): Boolean = when (source.value(name)?.trim()) {
                null, "1" -> true
                "0" -> false
                else -> throw notUnderstood(name, "it takes 0, or 1, which is the same as not set")
            }

            val server = source.value(SERVER)?.trim()
            if (server != null && !isAddress(server)) {
                throw notUnderstood(SERVER, "it needs an address such as https://host or grpc://host:8070")
            }
            val localModels = isAllowed(LOCAL_MODELS)
            if (!localModels && server == null) throw notUnderstood(LOCAL_MODELS, "0 needs a $SERVER to translate with")
            val updates = isAllowed(UPDATES)
            val version = source.value(VERSION)?.let { Version.parse(it) ?: throw notUnderstood(VERSION, "it needs a version such as 0.9.0") }
            if (!updates && version != null) throw notUnderstood(VERSION, "$UPDATES is 0, which is no version at all")
            val modelDownloads = isAllowed(MODEL_DOWNLOADS)
            val unknown = source.names().filter { name -> NAMES.none { it.equals(name, ignoreCase = true) } }.sorted()
            // a name this version does not know was meant to set something as well
            val isSet = server != null || !localModels || !modelDownloads || !updates || version != null || unknown.isNotEmpty()
            return if (isSet) ManagedSettings(server, localModels, modelDownloads, updates, version, unknown, licence()) else NONE
        }

        private fun isAddress(address: String): Boolean = try {
            if (LingoSmashServer.isNamedBy(address)) LingoSmashServer.parse(address) else LlamaServer.parse(address)
            true
        } catch (_: Failure) {
            false
        }
    }
}

/** The [organisation] a licence of LingoSmash Enterprise was issued to, the last day it is good for, and whether that day is over. */
class LicensedTo(val organisation: String, val expires: LocalDate, val ranOut: Boolean)

/** Where a system keeps what an administrator sets, a place a user cannot write. What cannot be read is a [Failure]. */
interface PolicySource {
    /** The place in the words of the system, for messages. */
    val place: String

    /** The value of the setting [name] as text (`0` for a number or a false), or null when it is not set. */
    fun value(name: String): String?

    /** The names of all that is set, also what this version does not know; empty where the system does not tell. */
    fun names(): List<String>
}

/** The one of [names] that is [name] in whatever case, or null; more than one is a [Failure], as nobody can tell which counts. */
internal fun PolicySource.spellingOf(name: String, names: List<String>): String? {
    val found = names.filter { it.equals(name, ignoreCase = true) }
    if (found.size > 1) throw Failure("$place has $name more than once")
    return found.firstOrNull()
}
