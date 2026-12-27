package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.PolicySource
import eu.hlavki.lingosmash.Updates
import org.json.JSONObject
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.time.LocalDate
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whom the settings of a test are licensed to, where the licence is not what it is about. */
internal val LICENSED = LicensedTo("Example s.r.o.", LocalDate.of(2027, 12, 31), ranOut = false)

private fun keyPair(): KeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

private val KeyPair.pinned: String get() = Base64.getEncoder().encodeToString(public.encoded)

private fun KeyPair.licence(payload: String): String {
    val signature = Signature.getInstance("Ed25519").run {
        initSign(private)
        update(payload.toByteArray())
        sign()
    }
    val base64 = Base64.getUrlEncoder().withoutPadding()
    return "${base64.encodeToString(payload.toByteArray())}.${base64.encodeToString(signature)}"
}

private const val PAYLOAD = """{"id": "7", "organisation": "Škola & syn s.r.o.", "expires": "2027-12-31"}"""
private val day = LocalDate.of(2027, 1, 1)

/** A licence: signed by a key made for the test, read, and refused when it is damaged. */
class LicenceTest {
    private val owner = keyPair()

    private fun check(text: String, today: LocalDate = day) = Licence.check(text, listOf(owner.pinned), today)

    @Test
    fun `a signed licence tells the organisation and is good through its last day`() {
        val licence = assertNotNull(check(" ${owner.licence(PAYLOAD)}\n"))
        assertEquals("Škola & syn s.r.o.", licence.organisation)
        assertEquals(LocalDate.of(2027, 12, 31), licence.expires)
        assertFalse(licence.ranOut)
        assertFalse(check(owner.licence(PAYLOAD), LocalDate.of(2027, 12, 31))!!.ranOut)
        assertTrue(check(owner.licence(PAYLOAD), LocalDate.of(2028, 1, 1))!!.ranOut)
    }

    @Test
    fun `what is damaged, or signed by another key, is no licence`() {
        val licence = owner.licence(PAYLOAD)
        val (payload, signature) = licence.split('.')
        val longer = Base64.getUrlEncoder().withoutPadding().encodeToString(PAYLOAD.replace("2027-12", "2099-12").toByteArray())
        for (text in listOf("", "x", payload, "$payload.", ".$signature", "$payload.$signature.$signature", "$longer.$signature", "č.č", "$signature.$payload")) {
            assertNull(check(text), text)
        }
        assertNull(check(keyPair().licence(PAYLOAD)))
        for (other in listOf("no json", "{}", """{"organisation": "x", "expires": "soon"}""", """{"expires": "2027-12-31"}""")) {
            assertNull(check(owner.licence(other)), other)
        }
    }

    @Test
    fun `the pinned keys are none of the update's`() {
        assertEquals(emptySet(), Licence.KEYS.toSet() intersect Updates.KEYS.toSet())
    }
}

/** What the program does with the settings of an organisation, with a licence and without one. */
class OrganisationPolicyTest {
    private val owner = keyPair()

    private class Settings(private val settings: Map<String, String>) : PolicySource {
        override val place = "the test's settings"
        val asked = mutableListOf<String>()
        override fun value(name: String): String? = settings[name].also { asked += name }
        override fun names(): List<String> = settings.keys.toList()
    }

    private fun read(settings: Settings, today: LocalDate = day) = OrganisationPolicy.read(settings, listOf(owner.pinned), today)

    private fun read(vararg settings: Pair<String, String>, today: LocalDate = day) = read(Settings(mapOf(*settings)), today)

    @Test
    fun `without settings the licence is not looked at, and one alone sets nothing`() {
        val none = Settings(emptyMap())
        assertNull(read(none).summary)
        assertFalse("Licence" in none.asked)
        for (licence in listOf("damaged", owner.licence(PAYLOAD))) {
            val alone = Settings(mapOf("licence" to licence))
            val managed = read(alone)
            assertNull(managed.licence)
            assertEquals(emptyList(), managed.unknown)
            assertFalse("Licence" in alone.asked)
        }
    }

    @Test
    fun `settings without a valid licence stop the program and say where to get one`() {
        for ((licence, why) in listOf(null to "is not among them", "damaged" to "is damaged", keyPair().licence(PAYLOAD) to "not one of LingoSmash's")) {
            val settings = listOfNotNull("LocalModels" to "0", "Server" to "https://ours", licence?.let { "Licence" to it })
            val failure = assertFailsWith<Failure> { read(*settings.toTypedArray()) }
            assertEquals(1, failure.exitCode)
            assertContains(failure.message!!, "the settings of your organisation need a licence of LingoSmash Enterprise")
            assertContains(failure.message!!, why)
            assertContains(failure.message!!, "https://lingosmash.app")
        }
    }

    @Test
    fun `with a licence they are in force, also when it ran out`() {
        val settings = arrayOf("Server" to "https://ours", "LocalModels" to "0", "Licence" to owner.licence(PAYLOAD))
        val managed = read(*settings)
        assertEquals("the server https://ours, no model on this computer", managed.summary)
        assertEquals("Škola & syn s.r.o.", managed.licence?.organisation)
        assertEquals(emptyList(), managed.unknown)
        val later = read(*settings, today = LocalDate.of(2028, 1, 1))
        assertEquals(managed.summary, later.summary)
        assertTrue(later.licence!!.ranOut)
    }

    @Test
    fun `one line of the app names this folder's code`() {
        val app = Path.of("src/main")
        val naming = Files.walk(app).use { files ->
            files.filter { it.toString().endsWith(".kt") || it.toString().endsWith(".java") }.toList()
        }.flatMap { file -> Files.readAllLines(file).filter { "lingosmash.ee" in it }.map { "${file.fileName}: ${it.trim()}" } }
        assertEquals(
            listOf("ManagedSettings.kt: fun ofThisComputer(): ManagedSettings = eu.hlavki.lingosmash.ee.OrganisationPolicy.read()"), naming,
            "a build under the AGPL alone changes this line (ee/README.md)",
        )
    }
}

/** `issue-licence.sh`, with a key it makes for the test; skipped without bash and an openssl that knows Ed25519. */
class IssueLicenceTest {
    @TempDir
    lateinit var dir: Path

    private fun script(vararg arguments: String): Pair<Int, String> {
        val process = ProcessBuilder("bash", "../ee/issue-licence.sh", *arguments).redirectError(dir.resolve("err").toFile()).start()
        val out = process.inputStream.readAllBytes().toString(Charsets.UTF_8).trim()
        return process.waitFor() to out
    }

    private fun requireOpenssl() {
        val ends = try {
            ProcessBuilder("bash", "-c", "openssl genpkey -algorithm ed25519 > /dev/null 2>&1").start().waitFor() == 0
        } catch (_: IOException) {
            false
        }
        assumeTrue(ends, "no bash, or no openssl with Ed25519")
    }

    @Test
    fun `what it signs with the key it made is a licence for the key it printed`() {
        requireOpenssl()
        val key = dir.resolve("licences.pem")
        val (made, public) = script("--new-key", "$key")
        assertEquals(0, made, Files.readString(dir.resolve("err")))
        assertEquals("rw-------", java.nio.file.attribute.PosixFilePermissions.toString(Files.getPosixFilePermissions(key)))
        val organisation = """Škola "U dvoch" \ syn, s.r.o."""
        val (signed, licence) = script(organisation, "2027-12-31", "--key", "$key")
        assertEquals(0, signed, Files.readString(dir.resolve("err")))
        val licensed = assertNotNull(Licence.check(licence, listOf(public), day))
        assertEquals(organisation, licensed.organisation)
        assertEquals(LocalDate.of(2027, 12, 31), licensed.expires)
        val payload = JSONObject(String(Base64.getUrlDecoder().decode(licence.substringBefore('.')), Charsets.UTF_8))
        assertEquals(setOf("id", "organisation", "expires"), payload.keySet())
        assertTrue(payload.getString("id").isNotEmpty())
    }

    @Test
    fun `it replaces no key, keeps none in the repository, and signs for no day that is none`() {
        requireOpenssl()
        val key = dir.resolve("licences.pem")
        script("--new-key", "$key")
        val before = Files.readString(key)
        assertEquals(1, script("--new-key", "$key").first)
        assertEquals(before, Files.readString(key))
        val inside = Path.of("target/licences-of-a-test.pem")
        assertEquals(1, script("--new-key", "$inside").first)
        assertFalse(Files.exists(inside))
        for (wrong in listOf("2027-02-30", "31.12.2027", "")) assertEquals(1 to "", script("Example", wrong, "--key", "$key"), wrong)
        assertEquals(1 to "", script("", "2027-12-31", "--key", "$key"))
    }
}
