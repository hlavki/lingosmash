package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.Updates
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate
import java.util.Base64

/**
 * A licence of LingoSmash Enterprise, as `issue-licence.sh` prints it: `BASE64URL(payload).BASE64URL(signature)`, the
 * payload JSON with an id, the organisation and the last day, the signature Ed25519 over the payload's bytes. It is
 * checked here, with the public keys below: the server that has it gives it to every client, and does not check it.
 */
object Licence {
    /**
     * The public keys (X.509, base64) a licence may be signed for. The owner's pair is made outside this repository, and its
     * private half is only with the owner; what `issue-licence.sh --new-key` prints is for a test, and not pinned here. Another
     * pair than the update's ([Updates.KEYS]). The first is the pair `l01` of the owner's ceremony, of 2026-12-29.
     */
    val KEYS: List<String> = listOf("MCowBQYDK2VwAyEATdohZqzprVlkqW+4ceTpiTw+kpbtCQOMA7jdD5FbTwk=")

    /** Whom [text] was issued to and until when, with a signature of one of [keys]; null when it is no licence. */
    fun check(text: String, keys: List<String> = KEYS): LicensedTo? = try {
        val parts = text.trim().split('.')
        val (payload, signature) = parts.map(Base64.getUrlDecoder()::decode)
        if (parts.size == 2 && Updates.verified(payload, Base64.getEncoder().encodeToString(signature), keys)) {
            val json = JSONObject(String(payload, Charsets.UTF_8))
            val organisation = json.getString("organisation")
            LicensedTo(organisation, LocalDate.parse(json.getString("expires"))).takeUnless { organisation.isBlank() || json.getString("id").isBlank() }
        } else {
            null
        }
    } catch (_: IndexOutOfBoundsException) {
        null // one part
    } catch (_: IllegalArgumentException) {
        null // no base64
    } catch (_: JSONException) {
        null
    } catch (_: DateTimeException) {
        null
    }
}
