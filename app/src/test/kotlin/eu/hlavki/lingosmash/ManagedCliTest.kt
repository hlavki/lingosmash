package eu.hlavki.lingosmash

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The command line on a computer an organisation has set up, its server core's fake llama-server. */
class ManagedCliTest {
    private val fake = FakeLlamaServer()

    @AfterTest
    fun stop() = fake.close()

    private class Run(val status: Int, val out: String, val err: String)

    private fun lingosmash(vararg arguments: String, managed: () -> ManagedSettings): Run {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(arrayOf(*arguments), "".byteInputStream(), out, PrintStream(err, true, Charsets.UTF_8), managed)
        return Run(status, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    private val serverOnly get() = ManagedSettings(server = fake.url, localModels = false, updates = false)

    @Test
    fun `it translates with the server that is set, also when --server names another`() {
        val plain = lingosmash("--to", "sk", "Good morning") { serverOnly }
        assertEquals("Dobré ráno\n", plain.out, plain.err)
        assertEquals("", plain.err)
        val other = lingosmash("--server", "http://127.0.0.1:1", "--to", "sk", "Good morning") { serverOnly }
        assertEquals("Dobré ráno\n", other.out, other.err)
        assertEquals("lingosmash: warning: your organisation has set the server; --server is ignored\n", other.err)
    }

    @Test
    fun `a model is refused wherever one can be named`() {
        for (asked in listOf(listOf("--to", "sk", "Hi"), listOf("--info"), listOf("--list-languages"), listOf("--document", "none.docx"))) {
            val run = lingosmash("-m", "hymt3-7b", *asked.toTypedArray()) { serverOnly }
            assertEquals(2, run.status, asked.joinToString(" "))
            assertEquals("lingosmash: your organisation has set that this computer translates with its server only (no --model)\n", run.err)
        }
        assertEquals(emptyList(), fake.calls.toList())
    }

    @Test
    fun `info begins with what is set, and says so before a server that does not answer`() {
        val run = lingosmash("--info") { serverOnly }
        assertEquals(0, run.status, run.err)
        assertEquals("Set by your organisation: the server ${fake.url}, no model on this computer, no updates", run.out.lines().first())
        assertContains(run.out, "llama-server:")
        val away = lingosmash("--info") { ManagedSettings(server = "http://127.0.0.1:1", unknown = listOf("Sever")) }
        assertEquals(1, away.status)
        assertEquals("Set by your organisation: the server http://127.0.0.1:1\nSet by your organisation and not known to this version: Sever\n", away.out)
    }

    @Test
    fun `info names whom the licence is for and until when, and says when it ran out`() {
        fun info(ranOut: Boolean) = lingosmash("--info") {
            ManagedSettings(server = fake.url, unknown = listOf("Sever"), licence = LicensedTo("Example s.r.o.", LocalDate.of(2027, 12, 31), ranOut))
        }.out.lines()
        assertEquals("Set by your organisation (Example s.r.o., licence until 2027-12-31): the server ${fake.url}", info(ranOut = false)[0])
        assertEquals("Set by your organisation (Example s.r.o., the licence ran out on 2027-12-31): the server ${fake.url}", info(ranOut = true)[0])
        assertEquals("Set by your organisation (Example s.r.o., the licence ran out on 2027-12-31) and not known to this version: Sever", info(ranOut = true)[1])
    }

    @Test
    fun `where models are not downloaded one that is not here is refused before anything is loaded`(@TempDir dir: Path) {
        val missing = KnownModel.entries.firstOrNull { !Files.exists(Locations.model(it.id).file) }
        assumeTrue(missing != null, "every known model is here")
        // without the libraries: a run that is not refused ends there, and never at a download
        val run = lingosmash("-m", missing!!.id, "--lib-dir", dir.toString(), "--to", "sk", "Hi") { ManagedSettings(modelDownloads = false) }
        assertEquals(1, run.status)
        assertContains(run.err, "${missing.title} is not in ${Locations.modelsDir()}, and your organisation has set that models are not downloaded")
    }

    @Test
    fun `--check-update asks nobody where updates are off`() {
        val run = lingosmash("--check-update") { serverOnly }
        assertEquals(1, run.status)
        assertEquals("lingosmash: your organisation has set that LingoSmash is not updated from here\n", run.err)
    }

    @Test
    fun `settings that cannot be understood stop everything but the help and the version`() {
        val broken = { throw Failure("cannot understand the setting Server of your organisation") }
        for (asked in listOf(listOf("Hi"), listOf("--info"), listOf("--models"), listOf("--check-update"))) {
            val run = lingosmash(*asked.toTypedArray(), managed = broken)
            assertEquals(1, run.status)
            assertEquals("", run.out)
            assertContains(run.err, "setting Server")
        }
        assertEquals(0, lingosmash("--version", managed = broken).status)
        assertFalse(lingosmash("--help", managed = broken).out.isEmpty())
    }
}
