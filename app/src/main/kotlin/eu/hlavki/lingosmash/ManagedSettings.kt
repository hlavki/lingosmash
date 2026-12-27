package eu.hlavki.lingosmash

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

/**
 * What an administrator has set for this computer (`docs/design/managed-settings.md`): both programs [read] it once,
 * at the start, and it goes before their options, their environment variables and the window's settings. It makes the
 * organisation's way the only one in this program, and protects against nothing outside it.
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

        private const val SERVER_ONLY = "your organisation has set that this computer translates with its server only"

        private const val SERVER = "Server"
        private const val LOCAL_MODELS = "LocalModels"
        private const val MODEL_DOWNLOADS = "ModelDownloads"
        private const val UPDATES = "Updates"
        private const val VERSION = "Version"
        private val NAMES = listOf(SERVER, LOCAL_MODELS, MODEL_DOWNLOADS, UPDATES, VERSION)

        /**
         * What [source] has. A setting that cannot be understood is a [Failure] with its name: to go on as if it were
         * not set would do what the organisation forbade.
         */
        fun read(source: PolicySource = sourceOf(System.getProperty("os.name"))): ManagedSettings {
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
            return ManagedSettings(
                server, localModels, isAllowed(MODEL_DOWNLOADS), updates, version,
                unknown = source.names().filter { name -> NAMES.none { it.equals(name, ignoreCase = true) } }.sorted(),
            )
        }

        private fun isAddress(address: String): Boolean = try {
            if (LingoSmashServer.isNamedBy(address)) LingoSmashServer.parse(address) else LlamaServer.parse(address)
            true
        } catch (_: Failure) {
            false
        }

        private fun sourceOf(os: String): PolicySource = when {
            os.startsWith("Windows") -> WindowsRegistry()
            os.startsWith("Mac") -> MacPreferences()
            else -> PolicyFile()
        }
    }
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

/**
 * Linux: a JSON object in [file]. It counts only when nobody but the [administrator] (a user number; root) can have
 * written it, and one that others can write is a [Failure]: the administrator meant to set something.
 */
class PolicyFile(
    private val file: Path = Path.of("/etc/lingosmash/policy.json"),
    private val administrator: Int = 0,
) : PolicySource {
    override val place = file.toString()

    private val settings: JSONObject? by lazy(::read)

    override fun value(name: String): String? {
        return when (val value = spellingOf(name, names())?.let { settings!!.get(it) }) {
            null -> null
            is String -> value
            is Boolean -> if (value) "1" else "0"
            is Int -> value.toString()
            else -> throw Failure("cannot understand the setting $name of your organisation, in $place: it is neither a text nor a whole number")
        }
    }

    override fun names(): List<String> = settings?.keySet()?.toList().orEmpty()

    private fun read(): JSONObject? = try {
        // the folder first: who can write it can put another file in the place of this one
        requireProtected(file.parent)
        requireProtected(file)
        JSONObject(Files.readString(file))
    } catch (_: NoSuchFileException) {
        null
    } catch (e: IOException) {
        throw Failure("cannot read the settings of your organisation: ${describe(e)}")
    } catch (e: JSONException) {
        throw Failure("cannot understand the settings of your organisation in $place: ${e.message}")
    }

    private fun requireProtected(path: Path) {
        val attributes = Files.readAttributes(path, "unix:uid,mode")
        if (attributes["uid"] != administrator || (attributes["mode"] as Int) and WRITABLE_BY_OTHERS != 0) {
            throw Failure("$path has the settings of your organisation, and somebody else than root can write it: it must be root's (chown root, chmod go-w)")
        }
    }

    private companion object {
        /** The mode's bits that let the group and everybody write. */
        const val WRITABLE_BY_OTHERS = 0b000_010_010
    }
}
