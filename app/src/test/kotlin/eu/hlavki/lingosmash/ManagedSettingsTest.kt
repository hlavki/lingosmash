package eu.hlavki.lingosmash

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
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

/** The settings of an organisation: read, not understood, and put before what the user gives. */
class ManagedSettingsTest {
    private fun read(vararg settings: Pair<String, String>) = ManagedSettings.read(FakePolicy(*settings))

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
        assertEquals("https://ours", managed.serverUrl(null, null, mapOf("LINGOSMASH_SERVER" to "http://other:1", "LINGOSMASH_MODEL" to "x.gguf")))
        assertTrue(managed.replaces("http://other:1"))
        assertFalse(managed.replaces("https://ours"))
        assertNull(managed.serverUrl(null, "hymt3-7b", emptyMap()), "models here are not forbidden")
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

/** The managed preferences of macOS, made up: what CoreFoundation itself answers is tried on GitHub's runner. */
class MacPreferencesTest {
    /** Keys with their values, null for one of another type; [own] are the user's, and [unlisted] forced ones that are not among the keys. */
    private class Fake(
        private val forced: Map<String, String?>, private val own: Map<String, String> = emptyMap(), private val unlisted: Set<String> = emptySet(),
    ) : MacPreferences.Preferences {
        override fun keys() = (own.keys + forced.keys).toList() - unlisted
        override fun isForced(key: String) = key in forced
        override fun text(key: String) = forced[key] ?: own[key]
    }

    private fun read(fake: Fake) = ManagedSettings.read(MacPreferences(fake))

    @Test
    fun `a forced name counts in every case, and one the program does not know is told`() {
        val managed = read(Fake(mapOf("server" to "https://ours", "LOCALMODELS" to "0", "Sever" to "x")))
        assertEquals("the server https://ours, no model on this computer", managed.summary)
        assertEquals(listOf("Sever"), managed.unknown)
        assertContains(assertFailsWith<Failure> { read(Fake(mapOf("Updates" to "0", "updates" to "1"))) }.message!!, "more than once")
    }

    @Test
    fun `the user's own preferences do not count and are not told`() {
        val managed = read(Fake(forced = mapOf("updates" to "0"), own = mapOf("Updates" to "1", "Server" to "https://mine", "window" to "x")))
        assertEquals("no updates", managed.summary)
        assertEquals(emptyList(), managed.unknown)
    }

    @Test
    fun `a forced name that is not listed counts as the documents spell it`() {
        assertEquals("no updates", read(Fake(mapOf("Updates" to "0"), unlisted = setOf("Updates"))).summary)
    }

    @Test
    fun `a forced value of another type stops the program`() {
        assertContains(assertFailsWith<Failure> { read(Fake(mapOf("updates" to null))) }.message!!, "neither a string nor a whole number")
    }
}

/** `/etc/lingosmash/policy.json`, tried with a file of the user who runs the tests in root's place. */
class PolicyFileTest {
    @TempDir
    lateinit var dir: Path

    private val user: Int get() = Files.getAttribute(dir, "unix:uid") as Int

    private fun policy(json: String, mode: String = "rw-r--r--", folderMode: String = "rwxr-xr-x"): Path {
        val folder = Files.createDirectories(dir.resolve("lingosmash"))
        val file = Files.writeString(folder.resolve("policy.json"), json)
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString(mode))
        Files.setPosixFilePermissions(folder, PosixFilePermissions.fromString(folderMode))
        return file
    }

    private fun read(file: Path, administrator: Int = user) = ManagedSettings.read(PolicyFile(file, administrator))

    @Test
    fun `it is read with its strings, numbers and booleans`() {
        val managed = read(policy("""{"Server": "grpc://host:8070", "LocalModels": 0, "ModelDownloads": false, "updates": "0", "Colour": null}"""))
        assertEquals("the server grpc://host:8070, no model on this computer, no model downloads, no updates", managed.summary)
        assertEquals(listOf("Colour"), managed.unknown)
    }

    @Test
    fun `without the file, or its folder, nothing is set`() {
        assertNull(read(dir.resolve("lingosmash/policy.json")).summary)
        assertNull(read(Files.createDirectories(dir.resolve("empty")).resolve("policy.json")).summary)
    }

    @Test
    fun `a file or a folder that somebody else can write stops the program`() {
        val json = """{"Updates": 0}"""
        assertContains(assertFailsWith<Failure> { read(policy(json), administrator = user + 1) }.message!!, "it must be root's")
        for (mode in listOf("rw-rw-r--", "rw-r--rw-")) {
            assertContains(assertFailsWith<Failure> { read(policy(json, mode)) }.message!!, "policy.json has the settings")
        }
        for (mode in listOf("rwxrwxr-x", "rwxr-xrwx")) {
            assertContains(assertFailsWith<Failure> { read(policy(json, folderMode = mode)) }.message!!, "lingosmash has the settings")
        }
    }

    @Test
    fun `a file that cannot be read or understood stops the program`() {
        assertContains(assertFailsWith<Failure> { read(policy("Updates = 0")) }.message!!, "cannot understand the settings")
        assertContains(assertFailsWith<Failure> { read(policy("""{"Updates": [0]}""")) }.message!!, "setting Updates ")
        assertContains(assertFailsWith<Failure> { read(policy("""{"Updates": 0, "updates": 1}""")) }.message!!, "more than once")
        assumeTrue(user != 0, "root reads every file")
        assertContains(assertFailsWith<Failure> { read(policy("{}", mode = "-w-------")) }.message!!, "permission denied")
        // a folder nobody can look into is not the same as none
        val file = policy("{}")
        Files.setPosixFilePermissions(file.parent, PosixFilePermissions.fromString("---------"))
        try {
            assertContains(assertFailsWith<Failure> { read(file) }.message!!, "permission denied")
        } finally {
            Files.setPosixFilePermissions(file.parent, PosixFilePermissions.fromString("rwxr-xr-x"))
        }
    }
}
