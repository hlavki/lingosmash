package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.ManagedSettings
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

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

    private fun read(file: Path, administrator: Int = user) = ManagedSettings.read(PolicyFile(file, administrator)) { LICENSED }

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
