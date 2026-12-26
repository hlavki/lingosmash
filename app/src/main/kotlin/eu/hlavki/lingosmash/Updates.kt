package eu.hlavki.lingosmash

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.time.Duration
import java.util.Base64

/**
 * A version as releases have it: three numbers and an optional pre-release part (semantic versioning), compared
 * as semantic versioning says: 0.3.0-rc.1 < 0.3.0 < 0.3.1, a build of the project (0.1.0-SNAPSHOT) before its
 * release.
 */
data class Version(val major: Int, val minor: Int, val patch: Int, val pre: List<String> = emptyList()) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        compareValues(major, other.major).let { if (it != 0) return it }
        compareValues(minor, other.minor).let { if (it != 0) return it }
        compareValues(patch, other.patch).let { if (it != 0) return it }
        // a pre-release comes before its release
        if (pre.isEmpty() || other.pre.isEmpty()) return compareValues(other.pre.size, pre.size).coerceIn(-1, 1)
        for ((mine, theirs) in pre.zip(other.pre)) {
            val a = mine.toIntOrNull()
            val b = theirs.toIntOrNull()
            val order = when {
                a != null && b != null -> compareValues(a, b)
                a != null -> -1 // numbers before words
                b != null -> 1
                else -> mine.compareTo(theirs)
            }
            if (order != 0) return order
        }
        return compareValues(pre.size, other.pre.size)
    }

    override fun toString() = "$major.$minor.$patch" + if (pre.isEmpty()) "" else "-" + pre.joinToString(".")

    companion object {
        private val pattern = Regex("""(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?""")

        /** [text] as a version, or null when it is none (a build that is not packaged has none). */
        fun parse(text: String): Version? = pattern.matchEntire(text.trim())?.let { match ->
            val (major, minor, patch, pre) = match.destructured
            Version(major.toInt(), minor.toInt(), patch.toInt(), if (pre.isEmpty()) emptyList() else pre.split('.'))
        }
    }
}

/**
 * A file of a release, as its `update.json` names it: name, size in bytes, SHA-256 in hex, where it is ([url],
 * else beside `update.json`), and [install], the command that installs it: its program inside the unpacked
 * archive, then its arguments, with `{staged}` (the unpacked folder), `{app}` (the running version's launcher)
 * and `{pid}` (its process). Without [install] the release can only be downloaded by hand.
 */
class ReleaseAsset(val file: String, val size: Long, val sha256: String, val url: String? = null, val install: List<String>? = null)

/** A release, as its `update.json` describes it (see `docs/design/auto-update.md`). */
class Release(val version: Version, val notes: String, val assets: Map<String, ReleaseAsset>)

/** What [Updates.check] found. */
sealed interface UpdateCheck {
    /** [latest] is the newest release, and not newer than the running one. */
    class UpToDate(val latest: Version) : UpdateCheck

    /** [release] is newer; [asset] is its build for this computer, null when it has none. */
    class Available(val release: Release, val asset: ReleaseAsset?) : UpdateCheck

    /** No answer, or none to trust: [message] says why. */
    class Failed(val message: String) : UpdateCheck
}

/**
 * Whether there is a newer release: `update.json` of the latest release on GitHub, signed with a key the app
 * knows (Ed25519, the JDK checks it), compared with the running version. One request for the file and one for
 * its signature, with nothing in them but the program's name and version.
 */
object Updates {
    private val RELEASES = URI("https://github.com/hlavki/lingosmash/releases/")

    /**
     * Where the files of the release of [version] are, under [releases]; without one the latest's: GitHub sends
     * releases/latest to the newest that is no pre-release. Every release has an `update.json` of its own.
     */
    fun source(version: Version?, releases: URI = RELEASES): URI =
        releases.resolve(if (version == null) "latest/download/" else "download/app/v$version/")

    /**
     * The public keys (X.509, base64) whose signature an `update.json` may carry. The release workflow signs with
     * the private half of the first (the secret UPDATE_SIGNING_KEY) and checks the signature against it; a new
     * key comes into this list one release before it signs.
     */
    val KEYS: List<String> = listOf("MCowBQYDK2VwAyEAfDc+uZa31qL3t2/LoBChPEqPFEeiRsGLfh1MClqkUa8=")

    /** A release's page, with its notes. */
    fun notesOf(version: Version) = "https://github.com/hlavki/lingosmash/releases/tag/app/v$version"

    /** The key of this computer's build in `update.json`, or null when releases have none for it. */
    fun platform(os: String = System.getProperty("os.name"), arch: String = System.getProperty("os.arch")): String? = when {
        os.startsWith("Linux") && arch in setOf("amd64", "x86_64") -> "linux-x86_64"
        os.startsWith("Windows") && arch in setOf("amd64", "x86_64") -> "windows-x64"
        os.startsWith("Mac") && arch == "aarch64" -> "macos-arm64"
        else -> null
    }

    /** Whether [signature] (base64) is one of [keys] over exactly [json]. */
    fun verified(json: ByteArray, signature: String, keys: List<String> = KEYS): Boolean {
        val bytes = try {
            Base64.getDecoder().decode(signature.trim())
        } catch (_: IllegalArgumentException) {
            return false
        }
        return keys.any { key ->
            try {
                val publicKey = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(key)))
                Signature.getInstance("Ed25519").run {
                    initVerify(publicKey)
                    update(json)
                    verify(bytes)
                }
            } catch (_: GeneralSecurityException) {
                false
            }
        }
    }

    /** `update.json` read; a [Failure] when it is not one. */
    fun parse(json: String): Release = try {
        val root = JSONObject(json)
        val version =
            Version.parse(root.getString("version")) ?: throw Failure("update.json names no version: ${root.getString("version")}")
        val assets = root.getJSONObject("assets").let { assets ->
            assets.keySet().associateWith { key ->
                assets.getJSONObject(key).let { asset ->
                    ReleaseAsset(
                        asset.getString("file"), asset.getLong("size"), asset.getString("sha256"),
                        asset.optString("url").takeIf(String::isNotEmpty),
                        asset.optJSONArray("install")?.let { command -> (0 until command.length()).map(command::getString) }
                            ?.takeIf(List<String>::isNotEmpty),
                    )
                }
            }
        }
        Release(version, root.optString("notes", notesOf(version)), assets)
    } catch (e: JSONException) {
        throw Failure("update.json cannot be read: ${e.message}")
    }

    /** [release] against the running [current] version, for [platform]. */
    fun compare(current: Version, release: Release, platform: String? = platform()): UpdateCheck =
        if (release.version > current) UpdateCheck.Available(
            release,
            platform?.let(release.assets::get)
        ) else UpdateCheck.UpToDate(release.version)

    /**
     * Asks [base] (the [source] of the version [managed] sets, else of the latest release) whether its release is newer
     * than [current]: its `update.json` and `update.json.sig`, trusted only with a signature of one of [keys], and, where a
     * version is set, only when they are that version's. Where updates are off, nobody is asked.
     */
    fun check(managed: ManagedSettings, current: Version, base: URI = source(managed.version), keys: List<String> = KEYS, platform: String? = platform()): UpdateCheck {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL) // releases/latest/download/... is a redirect to the file
            .connectTimeout(Duration.ofSeconds(15))
            .proxy(ModelDownload.proxy())
            .build()
        val asked = managed.version?.let { "LingoSmash $it, which your organisation has set," } ?: "the latest release"
        return try {
            managed.requireUpdates()
            val json = fetch(client, base.resolve("update.json"), current, asked)
            val signature = fetch(client, base.resolve("update.json.sig"), current, asked)
            if (!verified(json, String(signature, Charsets.US_ASCII), keys)) {
                UpdateCheck.Failed("the answer about the latest version could not be verified (its signature is not LingoSmash's)")
            } else {
                val release = parse(String(json, Charsets.UTF_8))
                // the signature is LingoSmash's for every release: a redirect could hand over another one
                managed.requireUpdateTo(release.version)
                compare(current, release, platform)
            }
        } catch (e: Failure) {
            UpdateCheck.Failed(e.message ?: "no answer")
        } catch (e: IOException) {
            UpdateCheck.Failed("GitHub could not be reached: ${describe(e)}")
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            UpdateCheck.Failed("interrupted")
        }
    }

    /** The file at [uri] of the release that is [asked] for, in words. */
    private fun fetch(client: HttpClient, uri: URI, current: Version, asked: String): ByteArray {
        val request = HttpRequest.newBuilder(uri)
            .header("User-Agent", "lingosmash/$current")
            .timeout(Duration.ofSeconds(30))
            .GET()
            .build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        response.body().use { body ->
            if (response.statusCode() == 404) throw Failure("$asked has no ${uri.path.substringAfterLast('/')} yet")
            if (response.statusCode() != 200) throw Failure("GitHub answered ${response.statusCode()} for ${uri.path.substringAfterLast('/')}")
            // a few hundred bytes; more is no update.json
            val bytes = body.readNBytes(MAX_SIZE + 1)
            if (bytes.size > MAX_SIZE) throw Failure("${uri.path.substringAfterLast('/')} is larger than $MAX_SIZE bytes")
            return bytes
        }
    }

    private const val MAX_SIZE = 64 * 1024
}
