package eu.hlavki.lingosmash.ee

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

internal fun keyPair(): KeyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

internal val KeyPair.pinned: String get() = Base64.getEncoder().encodeToString(public.encoded)

internal fun KeyPair.licence(payload: String): String {
    val signature = Signature.getInstance("Ed25519").run {
        initSign(private)
        update(payload.toByteArray())
        sign()
    }
    val base64 = Base64.getUrlEncoder().withoutPadding()
    return "${base64.encodeToString(payload.toByteArray())}.${base64.encodeToString(signature)}"
}

internal const val PAYLOAD = """{"id": "7", "organisation": "Škola & syn s.r.o.", "expires": "2099-12-31"}"""

/** A licence: signed by a key made for the test, read, and refused when it is damaged. */
class LicenceTest {
    private val owner = keyPair()

    private fun check(text: String) = Licence.check(text, listOf(owner.pinned))

    @Test
    fun `a signed licence tells the organisation and its last day`() {
        val licence = assertNotNull(check(" ${owner.licence(PAYLOAD)}\n"))
        assertEquals("Škola & syn s.r.o.", licence.organisation)
        assertEquals(LocalDate.of(2099, 12, 31), licence.expires)
    }

    @Test
    fun `what is damaged, or signed by another key, is no licence`() {
        val licence = owner.licence(PAYLOAD)
        val (payload, signature) = licence.split('.')
        val longer = Base64.getUrlEncoder().withoutPadding().encodeToString(PAYLOAD.replace("2099-12", "2199-12").toByteArray())
        for (text in listOf("", "x", payload, "$payload.", ".$signature", "$payload.$signature.$signature", "$longer.$signature", "č.č", "$signature.$payload")) {
            assertNull(check(text), text)
        }
        assertNull(check(keyPair().licence(PAYLOAD)))
        for (other in listOf("no json", "{}", """{"id": "7", "organisation": "x", "expires": "soon"}""", """{"id": "7", "expires": "2099-12-31"}""",
            """{"organisation": "x", "expires": "2099-12-31"}""", """{"id": " ", "organisation": "x", "expires": "2099-12-31"}""",
            """{"id": "7", "organisation": "", "expires": "2099-12-31"}""")) {
            assertNull(check(owner.licence(other)), other)
        }
    }

    @Test
    fun `a key is pinned, and each pinned key is an Ed25519 public key`() {
        assertTrue(Licence.KEYS.isNotEmpty())
        for (key in Licence.KEYS) {
            val spec = java.security.spec.X509EncodedKeySpec(Base64.getDecoder().decode(key))
            assertEquals("EdDSA", java.security.KeyFactory.getInstance("Ed25519").generatePublic(spec).algorithm, key)
        }
    }

    @Test
    fun `the pinned keys are none of the update's`() {
        assertEquals(emptySet(), Licence.KEYS.toSet() intersect Updates.KEYS.toSet())
    }
}

/** `issue-licence.sh`, with a key it makes for the test; skipped without bash and an openssl that knows Ed25519. */
class IssueLicenceTest {
    @TempDir
    lateinit var dir: Path

    /** Runs the script; [variable] is the key in its environment, and a key the tests were started with never gets there. */
    private fun script(vararg arguments: String, variable: String? = null, programs: Path? = null): Pair<Int, String> {
        val builder = ProcessBuilder("bash", "../ee/issue-licence.sh", *arguments).redirectError(dir.resolve("err").toFile())
        builder.environment().remove(VARIABLE)
        if (variable != null) builder.environment()[VARIABLE] = variable
        if (programs != null) builder.environment()["PATH"] = "$programs${java.io.File.pathSeparator}${System.getenv("PATH")}"
        val process = builder.start()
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
        val licensed = assertNotNull(Licence.check(licence, listOf(public)))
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

    @Test
    fun `a key in the environment signs as one in a file does, and the file wins`() {
        requireOpenssl()
        val key = dir.resolve("licences.pem")
        val (_, public) = script("--new-key", "$key")
        val convert = ProcessBuilder("bash", "-c", "openssl pkey -in \"\$1\" -outform DER | base64 -w0", "bash", "$key").start()
        val variable = convert.inputStream.readAllBytes().toString(Charsets.UTF_8)
        assertEquals(0, convert.waitFor())
        assertEquals(64, variable.length)
        val (signed, licence) = script("Example s.r.o.", "2027-12-31", variable = variable)
        assertEquals(0, signed, Files.readString(dir.resolve("err")))
        val licensed = assertNotNull(Licence.check(licence, listOf(public)))
        assertEquals("Example s.r.o.", licensed.organisation)
        assertEquals(LocalDate.of(2027, 12, 31), licensed.expires)
        val (_, byFile) = script("Example s.r.o.", "2027-12-31", "--key", "$key", variable = "no key")
        assertNotNull(Licence.check(byFile, listOf(public)))
    }

    @Test
    fun `the programs it starts do not get the key in their environment`() {
        requireOpenssl()
        val key = dir.resolve("licences.pem")
        val (_, public) = script("--new-key", "$key")
        val convert = ProcessBuilder("bash", "-c", "openssl pkey -in \"\$1\" -outform DER | base64 -w0", "bash", "$key").start()
        val variable = convert.inputStream.readAllBytes().toString(Charsets.UTF_8)
        assertEquals(0, convert.waitFor())
        // stand-ins for the programs the script starts, which say whether they were given the variable, then do their work
        val programs = Files.createDirectory(dir.resolve("programs"))
        val seen = dir.resolve("seen")
        for (name in listOf("date", "mktemp", "openssl", "base64")) {
            val real = ProcessBuilder("bash", "-c", "command -v $name").start().inputStream.readAllBytes().toString(Charsets.UTF_8).trim()
            val standIn = programs.resolve(name)
            Files.writeString(standIn, "#!/usr/bin/env bash\n[ -z \"\${$VARIABLE+set}\" ] || echo $name >> '$seen'\nexec '$real' \"\$@\"\n")
            standIn.toFile().setExecutable(true)
        }
        val (signed, licence) = script("Example s.r.o.", "2027-12-31", variable = variable, programs = programs)
        assertEquals(0, signed, Files.readString(dir.resolve("err")))
        assertNotNull(Licence.check(licence, listOf(public)))
        assertFalse(Files.exists(seen), "given the key: " + if (Files.exists(seen)) Files.readString(seen) else "")
    }

    @Test
    fun `without a key it signs nothing, and names both ways to give one`() {
        requireOpenssl()
        for (none in listOf(null, "")) {
            assertEquals(1 to "", script("Example s.r.o.", "2027-12-31", variable = none))
            val error = Files.readString(dir.resolve("err"))
            assertContains(error, VARIABLE)
            assertContains(error, "--key FILE")
        }
    }

    @Test
    fun `a variable that is no key signs nothing, and is not printed`() {
        requireOpenssl()
        val noKey = Base64.getEncoder().encodeToString("these bytes are no private key".toByteArray())
        for (wrong in listOf("this is no base64!", noKey)) {
            val (ended, out) = script("Example s.r.o.", "2027-12-31", variable = wrong)
            assertEquals(1, ended)
            assertEquals("", out)
            val error = Files.readString(dir.resolve("err"))
            assertContains(error, "cannot sign with $VARIABLE")
            assertFalse(wrong in error, error)
        }
    }

    private companion object {
        const val VARIABLE = "LINGOSMASH_LICENCE_PRIVATE_KEY"
    }
}
