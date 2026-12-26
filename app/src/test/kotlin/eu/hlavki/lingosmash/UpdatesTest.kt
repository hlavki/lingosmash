package eu.hlavki.lingosmash

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URI
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** New versions: their order, the signature of update.json, reading it, and asking a server for it. */
class UpdatesTest {
    private val keys = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
    private val publicKey = Base64.getEncoder().encodeToString(keys.public.encoded)

    private fun sign(bytes: ByteArray): String = Base64.getEncoder().encodeToString(
        Signature.getInstance("Ed25519").run {
            initSign(keys.private)
            update(bytes)
            sign()
        },
    )

    private fun manifest(version: String) = """
        {
          "version": "$version",
          "released": "2027-01-20T10:00:00Z",
          "notes": "https://github.com/hlavki/lingosmash/releases/tag/app/v$version",
          "assets": {
            "linux-x86_64": {"file": "lingosmash-linux-x86_64.tar.gz", "size": 98765432, "sha256": "${"a".repeat(64)}"},
            "windows-x64": {"file": "lingosmash-windows-x64.zip", "size": 94765432, "sha256": "${"b".repeat(64)}"}
          }
        }
    """.trimIndent()

    private fun v(text: String) = Version.parse(text)!!

    @Test
    fun `versions are ordered as semantic versioning says`() {
        val ordered = listOf(
            "0.1.0-SNAPSHOT", "0.1.0", "0.1.1", "0.2.0-alpha", "0.2.0-alpha.1", "0.2.0-alpha.beta", "0.2.0-rc.1",
            "0.2.0-rc.2", "0.2.0-rc.10", "0.2.0", "0.10.0", "1.0.0",
        ).map(::v)
        assertEquals(ordered, ordered.shuffled(kotlin.random.Random(7)).sorted())
        assertEquals(0, v("1.2.3").compareTo(v("1.2.3")))
        assertEquals("1.3.0-rc.1", v("1.3.0-rc.1").toString())
        for (none in listOf("(not packaged)", "1.2", "01.2.3", "1.2.3-", "1.2.3-a..b", "v1.2.3")) assertNull(Version.parse(none), none)
    }

    @Test
    fun `each computer has its build's key`() {
        assertEquals("linux-x86_64", Updates.platform("Linux", "amd64"))
        assertEquals("windows-x64", Updates.platform("Windows 11", "amd64"))
        assertEquals("macos-arm64", Updates.platform("Mac OS X", "aarch64"))
        assertNull(Updates.platform("Mac OS X", "x86_64"))
        assertNull(Updates.platform("Linux", "aarch64"))
    }

    @Test
    fun `only a signature of a known key over the very bytes counts`() {
        val json = manifest("0.3.0").toByteArray()
        val signature = sign(json)
        assertTrue(Updates.verified(json, signature, listOf(publicKey)))
        assertTrue(
            Updates.verified(
                json,
                "$signature\n",
                listOf("MCowBQYDK2VwAyEAfDc+uZa31qL3t2/LoBChPEqPFEeiRsGLfh1MClqkUa8=", publicKey)
            ), "any key of the list"
        )
        val changed = json.copyOf().also { it[20] = (it[20] + 1).toByte() }
        assertFalse(Updates.verified(changed, signature, listOf(publicKey)))
        assertFalse(Updates.verified(json, signature), "the app's own key did not sign it")
        assertFalse(Updates.verified(json, "not base64 !", listOf(publicKey)))
        assertFalse(Updates.verified(json, Base64.getEncoder().encodeToString(ByteArray(64)), listOf(publicKey)))
        // the app's own keys are keys
        assertFalse(Updates.verified(json, signature, Updates.KEYS))
    }

    @Test
    fun `update json is read, and something else is a failure`() {
        val release = Updates.parse(manifest("0.3.0"))
        assertEquals(v("0.3.0"), release.version)
        assertEquals(98765432, release.assets.getValue("linux-x86_64").size)
        assertEquals(setOf("linux-x86_64", "windows-x64"), release.assets.keys)
        assertContains(assertFailsWith<Failure> { Updates.parse("""{"version": "soon", "assets": {}}""") }.message!!, "no version")
        assertFailsWith<Failure> { Updates.parse("<html>") }
        assertFailsWith<Failure> { Updates.parse("""{"version": "1.0.0"}""") }
    }

    @Test
    fun `a newer release is an update, with this computer's build if it has one`() {
        val release = Updates.parse(manifest("0.3.0"))
        val available = assertIs<UpdateCheck.Available>(Updates.compare(v("0.2.1"), release, "linux-x86_64"))
        assertEquals("lingosmash-linux-x86_64.tar.gz", available.asset!!.file)
        assertNull(assertIs<UpdateCheck.Available>(Updates.compare(v("0.2.1"), release, "macos-arm64")).asset)
        assertIs<UpdateCheck.Available>(Updates.compare(v("0.3.0-rc.2"), release, "linux-x86_64"))
        assertEquals(v("0.3.0"), assertIs<UpdateCheck.UpToDate>(Updates.compare(v("0.3.0"), release, "linux-x86_64")).latest)
        assertIs<UpdateCheck.UpToDate>(Updates.compare(v("0.4.0-rc.1"), release, "linux-x86_64"))
    }

    private var server: HttpServer? = null
    private val agents = mutableListOf<String>()

    @AfterTest
    fun stop() {
        server?.stop(0)
    }

    /** Serves [files] under /files/, and /latest/download/NAME as a redirect to them, as GitHub does. */
    private fun serve(files: Map<String, ByteArray>): URI {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).also { this.server = it }
        server.createContext("/latest/download/") { exchange ->
            agents.add(exchange.requestHeaders.getFirst("User-Agent") ?: "")
            exchange.responseHeaders.add("Location", "/files/" + exchange.requestURI.path.substringAfterLast('/'))
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/files/") { exchange ->
            val body = files[exchange.requestURI.path.substringAfterLast('/')]
            if (body == null) {
                exchange.sendResponseHeaders(404, -1)
            } else {
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        server.start()
        return URI("http://127.0.0.1:${server.address.port}/latest/download/")
    }

    @Test
    fun `it asks the latest release through its redirect, and trusts only a signed answer`() {
        val json = manifest("0.3.0").toByteArray()
        var base = serve(mapOf("update.json" to json, "update.json.sig" to sign(json).toByteArray()))
        val found = assertIs<UpdateCheck.Available>(Updates.check(ManagedSettings.NONE, v("0.2.1"), base, listOf(publicKey), "windows-x64"))
        assertEquals(v("0.3.0"), found.release.version)
        assertEquals("lingosmash-windows-x64.zip", found.asset!!.file)
        assertEquals(listOf("lingosmash/0.2.1", "lingosmash/0.2.1"), agents, "only the program's name and version")
        assertIs<UpdateCheck.UpToDate>(Updates.check(ManagedSettings.NONE, v("0.3.0"), base, listOf(publicKey), "windows-x64"))

        stop()
        base = serve(mapOf("update.json" to manifest("9.0.0").toByteArray(), "update.json.sig" to sign(json).toByteArray()))
        assertContains(assertIs<UpdateCheck.Failed>(Updates.check(ManagedSettings.NONE, v("0.2.1"), base, listOf(publicKey))).message, "could not be verified")

        stop()
        base = serve(mapOf("update.json" to json))
        assertContains(assertIs<UpdateCheck.Failed>(Updates.check(ManagedSettings.NONE, v("0.2.1"), base, listOf(publicKey))).message, "no update.json.sig")

        stop()
        base = serve(mapOf("update.json" to ByteArray(70_000), "update.json.sig" to ByteArray(10)))
        assertContains(assertIs<UpdateCheck.Failed>(Updates.check(ManagedSettings.NONE, v("0.2.1"), base, listOf(publicKey))).message, "larger than")

        stop()
        assertContains(assertIs<UpdateCheck.Failed>(Updates.check(ManagedSettings.NONE, v("0.2.1"), base, listOf(publicKey))).message, "could not be reached")
    }

    @Test
    fun `where the organisation has updates off nobody is asked`() {
        val json = manifest("0.3.0").toByteArray()
        val base = serve(mapOf("update.json" to json, "update.json.sig" to sign(json).toByteArray()))
        val result = Updates.check(ManagedSettings(updates = false), v("0.2.1"), base, listOf(publicKey), "windows-x64")
        assertContains(assertIs<UpdateCheck.Failed>(result).message, "your organisation has set")
        assertEquals(emptyList(), agents)
    }

    /** Releases as GitHub has them: each under its tag, and the latest, 99.0.0, under latest/download/. */
    private fun releases(vararg tagged: Pair<String, String>): URI {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).also { this.server = it }
        val versions = mapOf("latest/download" to "99.0.0") + tagged.associate { (tag, version) -> "download/app/v$tag" to version }
        server.createContext("/releases/") { exchange ->
            val path = exchange.requestURI.path.removePrefix("/releases/")
            asked += path
            val json = versions[path.substringBeforeLast('/')]?.let { manifest(it).toByteArray() }
            val body = if (json != null && path.endsWith(".sig")) sign(json).toByteArray() else json
            exchange.sendResponseHeaders(if (body == null) 404 else 200, body?.size?.toLong() ?: -1)
            body?.let { bytes -> exchange.responseBody.use { it.write(bytes) } }
            exchange.close()
        }
        server.start()
        return URI("http://127.0.0.1:${server.address.port}/releases/")
    }

    private val asked = mutableListOf<String>()

    private fun checkFor(version: String, current: String, releases: URI): UpdateCheck {
        val managed = ManagedSettings(version = v(version))
        return Updates.check(managed, v(current), Updates.source(managed.version, releases), listOf(publicKey), "linux-x86_64")
    }

    @Test
    fun `the version the organisation sets is the one that is looked for, and a newer release is not offered`() {
        val releases = releases("0.9.0" to "0.9.0")
        assertEquals(v("0.9.0"), assertIs<UpdateCheck.Available>(checkFor("0.9.0", "0.8.0", releases)).release.version)
        assertEquals(listOf("download/app/v0.9.0/update.json", "download/app/v0.9.0/update.json.sig"), asked)
        assertIs<UpdateCheck.UpToDate>(checkFor("0.9.0", "0.9.0", releases), "never to the same one")
        assertIs<UpdateCheck.UpToDate>(checkFor("0.9.0", "0.10.0", releases), "and never backwards")
        val latest = Updates.check(ManagedSettings.NONE, v("0.8.0"), Updates.source(null, releases), listOf(publicKey), "linux-x86_64")
        assertEquals(v("99.0.0"), assertIs<UpdateCheck.Available>(latest).release.version, "it is there for everybody else")
        assertEquals("https://github.com/hlavki/lingosmash/releases/download/app/v0.9.0/", Updates.source(v("0.9.0")).toString())
        assertEquals("https://github.com/hlavki/lingosmash/releases/latest/download/", Updates.source(null).toString())
    }

    @Test
    fun `a signed answer for another version than the one that is set is refused, and one that is not there is named`() {
        val releases = releases("0.9.0" to "0.9.1")
        assertContains(assertIs<UpdateCheck.Failed>(checkFor("0.9.0", "0.8.0", releases)).message, "updated to 0.9.0 only")
        assertContains(assertIs<UpdateCheck.Failed>(checkFor("0.9.5", "0.8.0", releases)).message, "LingoSmash 0.9.5, which your organisation has set, has no update.json")
    }
}
