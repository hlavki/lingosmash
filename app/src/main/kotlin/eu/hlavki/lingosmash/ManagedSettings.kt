package eu.hlavki.lingosmash

import java.nio.file.Files
import java.time.LocalDate

/**
 * What an administrator has set for this computer (`docs/design/managed-settings.md`): both programs read it at the
 * start ([ofThisComputer]), and it goes before their options, their environment variables and the window's settings. It
 * makes the organisation's way the only one in this program, and protects against nothing outside it.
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
    /** Asks for the licence the settings need, with the API key of [server]: see [askForLicence]. */
    private val licence: (key: String?) -> LicensedTo? = { null },
) {
    /** Whether anything is set, also something this version does not know. */
    val isSet: Boolean get() = summary != null || unknown.isNotEmpty()

    /** Whether [other] sets the same. */
    fun isSameAs(other: ManagedSettings): Boolean = summary == other.summary && unknown == other.unknown

    /**
     * Whom the settings are licensed to, as the organisation's server tells it to a caller with the API [key]; null when it
     * did not answer, and where nothing is set, which nobody is asked about. A server without a valid licence is a
     * [Failure]. It is a call over the network.
     */
    fun askForLicence(key: String?): LicensedTo? = if (isSet) licence(key) else null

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
     * [server] takes the place of `--server` and `$LINGOSMASH_SERVER`. Where models may run here, one that is named, also by
     * `$LINGOSMASH_MODEL`, goes before it; where none may, it is a usage error.
     */
    fun serverUrl(option: String?, model: String?, env: Map<String, String> = System.getenv()): String? {
        if (!localModels) {
            if (model != null) throw usageError("$SERVER_ONLY (no --model)")
            if (!env["LINGOSMASH_MODEL"].isNullOrEmpty()) throw usageError("$SERVER_ONLY (no LINGOSMASH_MODEL)")
        }
        val given = LlamaServer.urlOf(option, model, env)
        if (server == null) return given
        val namesModel = model != null || (option == null && !env["LINGOSMASH_MODEL"].isNullOrEmpty())
        return server.takeUnless { namesModel }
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
         * not set would do what the organisation forbade. [licensing] is
         * called only where something is set: it gets the `Server`, says who is to be asked for a licence there
         * ([askForLicence]), and throws a [Failure] where nobody is.
         */
        fun read(source: PolicySource, licensing: (server: String?) -> (key: String?) -> LicensedTo?): ManagedSettings {
            fun notUnderstood(name: String, needs: String) =
                Failure("cannot understand the setting $name of your organisation, in ${source.place}: $needs")

            fun isAllowed(name: String): Boolean = when (source.value(name)?.trim()) {
                null, "1" -> true
                "0" -> false
                else -> throw notUnderstood(name, "it takes 0, or 1, which is the same as not set")
            }

            val server = source.value(SERVER)?.trim()
            if (server != null && !isAddress(server)) {
                throw notUnderstood(SERVER, "it needs an address such as grpc://host:8070 or grpcs://host")
            }
            val localModels = isAllowed(LOCAL_MODELS)
            val updates = isAllowed(UPDATES)
            val version = source.value(VERSION)?.let { Version.parse(it) ?: throw notUnderstood(VERSION, "it needs a version such as 0.9.0") }
            if (!updates && version != null) throw notUnderstood(VERSION, "$UPDATES is 0, which is no version at all")
            val modelDownloads = isAllowed(MODEL_DOWNLOADS)
            val unknown = source.names().filter { name -> NAMES.none { it.equals(name, ignoreCase = true) } }.sorted()
            // a name this version does not know was meant to set something as well
            if (!ManagedSettings(server, localModels, modelDownloads, updates, version, unknown).isSet) return NONE
            val licence = licensing(server)
            if (!localModels && server == null) throw notUnderstood(LOCAL_MODELS, "0 needs a $SERVER to translate with")
            return ManagedSettings(server, localModels, modelDownloads, updates, version, unknown, licence)
        }

        private fun isAddress(address: String): Boolean = try {
            if (LingoSmashServer.isNamedBy(address)) LingoSmashServer.parse(address) else LlamaServer.parse(address)
            true
        } catch (_: Failure) {
            false
        }
    }
}

/** The [organisation] a licence of LingoSmash Enterprise was issued to, and the last day it is good for. */
class LicensedTo(val organisation: String, val expires: LocalDate) {
    /** Whether that day is over on the day [today]. */
    fun ranOut(today: LocalDate = LocalDate.now()): Boolean = today > expires
}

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
