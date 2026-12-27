package eu.hlavki.lingosmash

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What an organisation has set, as text and names from a source in memory. */
internal class FakePolicy(vararg settings: Pair<String, String>) : PolicySource {
    private val settings = mapOf(*settings)
    override val place = "the test's settings"
    override fun value(name: String): String? = settings[name]
    override fun names(): List<String> = settings.keys.toList()
}

/** A licence the tests need not check. */
internal val TEST_LICENCE = LicensedTo("Example s.r.o.", LocalDate.of(2027, 12, 31))

/** The settings of an organisation: read, not understood, and put before what the user gives. */
class ManagedSettingsTest {
    private fun read(vararg settings: Pair<String, String>) = ManagedSettings.read(FakePolicy(*settings)) { { TEST_LICENCE } }

    private fun refusal(vararg settings: Pair<String, String>): String {
        val failure = assertFailsWith<Failure> { read(*settings) }
        assertEquals(1, failure.exitCode)
        assertContains(failure.message!!, "the test's settings")
        return failure.message!!
    }

    @Test
    fun `where nothing is set nothing changes`() {
        val none = read()
        assertNull(none.summary)
        assertEquals("http://other:1", none.serverUrl("http://other:1", null, emptyMap()))
        assertEquals("http://env:1", none.serverUrl(null, null, mapOf("LINGOSMASH_SERVER" to "http://env:1")))
        assertNull(none.serverUrl(null, "hymt3-7b", mapOf("LINGOSMASH_SERVER" to "http://env:1")))
        none.requireUpdates()
    }

    @Test
    fun `a licence is a question only where something is set, and a server nobody can ask a failure`() {
        fun unlicensed(vararg settings: Pair<String, String>) = ManagedSettings.read(FakePolicy(*settings)) { throw Failure("no licence") }
        assertFalse(unlicensed().isSet)
        assertNull(unlicensed().askForLicence(null))
        assertFalse(unlicensed("Updates" to "1", "LocalModels" to "1").isSet, "1 is the same as not set")
        for (set in listOf("Server" to "https://ours", "ModelDownloads" to "0", "Updates" to "0", "Version" to "0.9.0", "Sever" to "x")) {
            assertEquals("no licence", assertFailsWith<Failure>(set.first) { unlicensed(set) }.message)
        }
        val asked = mutableListOf<String?>()
        val managed = ManagedSettings.read(FakePolicy("Server" to "grpc://ours", "Updates" to "0")) { server -> { key -> asked += "$server $key"; TEST_LICENCE } }
        assertEquals(emptyList(), asked, "to read the settings is to ask nobody")
        assertEquals("Example s.r.o.", managed.askForLicence("secret")?.organisation)
        assertEquals(listOf<String?>("grpc://ours secret"), asked)
    }

    @Test
    fun `the summary names everything that is set`() {
        val all = read("Server" to " https://translate.example.org ", "LocalModels" to "0", "ModelDownloads" to "0", "Updates" to "0")
        assertEquals("the server https://translate.example.org, no model on this computer, no model downloads, no updates", all.summary)
        assertEquals("updates to 0.9.0 only", read("Version" to "0.9.0").summary)
        assertNull(read("Updates" to "1", "ModelDownloads" to "1", "LocalModels" to "1").summary, "1 is the same as not set")
    }

    @Test
    fun `a setting that cannot be understood is a failure with its name and not its value`() {
        for (address in listOf("translate.example.org", "ftp://host", "grpc://host/a/path", "")) {
            val message = refusal("Server" to address)
            assertContains(message, "setting Server ")
            if (address.isNotEmpty()) assertFalse(address in message, message)
        }
        for (name in listOf("LocalModels", "ModelDownloads", "Updates")) {
            assertContains(refusal("Server" to "https://host", name to "nope"), "setting $name ")
        }
        assertContains(refusal("LocalModels" to "0"), "setting LocalModels ")
        assertContains(refusal("Version" to "latest"), "setting Version ")
        assertContains(refusal("Updates" to "0", "Version" to "0.9.0"), "setting Version ", message = "one says never, the other this one")
    }

    @Test
    fun `a name this version does not know is told by its name`() {
        assertEquals(listOf("Glossary", "Sever"), read("Sever" to "x", "Glossary" to "y", "Updates" to "0").unknown)
        assertEquals(emptyList(), read("updates" to "0").unknown, "names are the same in small letters")
    }

    @Test
    fun `the server that is set takes the place of the one the user gives`() {
        val managed = read("Server" to "https://ours")
        assertEquals("https://ours", managed.serverUrl(null, null, emptyMap()))
        assertEquals("https://ours", managed.serverUrl("http://other:1", null, emptyMap()))
        assertEquals("https://ours", managed.serverUrl(null, null, mapOf("LINGOSMASH_SERVER" to "http://other:1")))
        assertTrue(managed.replaces("http://other:1"))
        assertFalse(managed.replaces("https://ours"))
    }

    @Test
    fun `where models may run here one that is named goes before the server that is set, by the option or the variable`() {
        val managed = read("Server" to "https://ours")
        val variable = mapOf("LINGOSMASH_MODEL" to "x.gguf")
        assertNull(managed.serverUrl(null, "hymt3-7b", emptyMap()))
        assertNull(managed.serverUrl(null, null, variable))
        assertNull(managed.serverUrl(null, null, variable + ("LINGOSMASH_SERVER" to "http://other:1")), "whose place the server that is set takes")
        assertEquals("https://ours", managed.serverUrl("http://other:1", null, variable), "who names a server wants one")
        assertEquals("https://ours", managed.serverUrl(null, null, mapOf("LINGOSMASH_MODEL" to "")))
        assertFailsWith<Failure> { managed.serverUrl("http://other:1", "hymt3-7b", emptyMap()) }
    }

    @Test
    fun `settings are the same when they set the same, whatever the licence`() {
        val first = read("Server" to "grpc://ours", "Updates" to "0")
        assertTrue(first.isSameAs(ManagedSettings.read(FakePolicy("updates" to "0", "Server" to "grpc://ours", "Updates" to "0")) { { null } }))
        for (other in listOf(read(), read("Server" to "grpc://ours"), read("Server" to "grpc://ours", "Updates" to "0", "Sever" to "x"))) assertFalse(first.isSameAs(other))
    }

    @Test
    fun `a licence is good through its last day`() {
        assertFalse(TEST_LICENCE.ranOut(LocalDate.of(2027, 12, 31)))
        assertTrue(TEST_LICENCE.ranOut(LocalDate.of(2028, 1, 1)))
    }

    @Test
    fun `where no model may run here one that is named is a usage error`() {
        val managed = read("Server" to "https://ours", "LocalModels" to "0")
        assertEquals("https://ours", managed.serverUrl(null, null, emptyMap()))
        val option = assertFailsWith<Failure> { managed.serverUrl(null, "hymt3-7b", emptyMap()) }
        assertEquals("your organisation has set that this computer translates with its server only (no --model)", option.message)
        assertEquals(2, option.exitCode)
        val variable = assertFailsWith<Failure> { managed.serverUrl(null, null, mapOf("LINGOSMASH_MODEL" to "hymt3-7b")) }
        assertContains(variable.message!!, "(no LINGOSMASH_MODEL)")
        assertFailsWith<Failure> { managed.requireAllowed(ModelChoice(Path.of("any.gguf"), null)) }
    }

    @Test
    fun `without downloads a model that is there may be loaded, and one that is not is refused with its folder`(@TempDir dir: Path) {
        val managed = read("ModelDownloads" to "0")
        val choice = ModelChoice(dir.resolve(KnownModel.DEFAULT.file), KnownModel.DEFAULT)
        assertContains(assertFailsWith<Failure> { managed.requireAllowed(choice) }.message!!, "is not in $dir, and your organisation has set")
        Files.createFile(choice.file)
        managed.requireAllowed(choice)
        managed.requireAllowed(ModelChoice(dir.resolve("own.gguf"), null))
        ManagedSettings.NONE.requireAllowed(ModelChoice(dir.resolve("none").resolve(KnownModel.DEFAULT.file), KnownModel.DEFAULT))
    }
}
