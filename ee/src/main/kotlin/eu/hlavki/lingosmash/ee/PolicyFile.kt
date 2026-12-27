package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.PolicySource
import eu.hlavki.lingosmash.describe
import eu.hlavki.lingosmash.spellingOf
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path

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
