package eu.hlavki.lingosmash.ee

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.FakeLingoSmashServer
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.PolicySource
import eu.hlavki.lingosmash.run
import eu.hlavki.lingosmash.ui.OrganisationWatch
import eu.hlavki.lingosmash.ui.i18n.English
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val NEEDED = "the settings of your organisation need a LingoSmash server with a licence of LingoSmash Enterprise"

/**
 * What the program does with the settings of an organisation, by what its server says of a licence: every row of the table
 * in `docs/design/enterprise.md`, on the command line and in the window.
 */
class OrganisationPolicyTest {
    private val owner = keyPair()
    private val fake = FakeLingoSmashServer()

    @AfterTest
    fun stop() = fake.close()

    private fun read(vararg settings: Pair<String, String>): ManagedSettings {
        val source = object : PolicySource {
            override val place = "the test's settings"
            override fun value(name: String): String? = mapOf(*settings)[name]
            override fun names(): List<String> = settings.map { it.first }
        }
        return OrganisationPolicy.read(source, listOf(owner.pinned))
    }

    private val serverOnly get() = read("Server" to fake.url, "LocalModels" to "0", "Updates" to "0")

    private class Run(val status: Int, val out: String, val err: String)

    private fun lingosmash(vararg arguments: String, managed: () -> ManagedSettings): Run {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(arrayOf(*arguments), "".byteInputStream(), out, PrintStream(err, true, Charsets.UTF_8), managed)
        return Run(status, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    /** A window with [managed], which has asked its server once; what it ended with, if it did. */
    private inner class Window(managed: ManagedSettings, key: String? = null) {
        val ended = mutableListOf<Pair<String, Boolean>>()
        val watch = OrganisationWatch(managed, key = { key }, end = { message, isFailure -> ended += message to isFailure }, texts = { English })

        fun ask() = runBlocking { watch.askAgain() }

        init {
            ask()
        }
    }

    @Test
    fun `where nothing is set nobody is asked for a licence`() {
        assertEquals(0, lingosmash("--models") { read() }.status)
        assertFalse(Window(read()).watch.hasSettings)
        assertEquals(0, fake.asked.get())
    }

    @Test
    fun `settings without a LingoSmash server stop the program`() {
        val without = listOf(
            arrayOf("Updates" to "0"), arrayOf("LocalModels" to "0"), arrayOf("Sever" to "x"), arrayOf("Licence" to owner.licence(PAYLOAD)),
            arrayOf("Server" to "https://ours", "LocalModels" to "0"),
        )
        for (settings in without) {
            val run = lingosmash("--models") { read(*settings) }
            assertEquals(1, run.status, settings.joinToString())
            assertEquals("", run.out)
            assertContains(run.err, NEEDED)
            assertContains(run.err, "https://lingosmash.app")
            assertEquals(0, lingosmash("--version") { read(*settings) }.status)
            assertEquals(0, lingosmash("--help") { read(*settings) }.status)
        }
        assertContains(lingosmash("--info") { read("Updates" to "0") }.err, "Server is not set")
        assertContains(lingosmash("--info") { read("Server" to "https://ours") }.err, "Server names none")
    }

    @Test
    fun `a server without a valid licence stops the program, before it does anything`() {
        for ((licence, why) in listOf("" to "has no licence", "damaged" to "is damaged", keyPair().licence(PAYLOAD) to "not one of LingoSmash's")) {
            fake.licence = licence
            for (arguments in listOf(arrayOf("--to", "sk", "Good morning"), arrayOf("--info"), arrayOf("--models"), arrayOf("-m", "hymt3-7b", "Hi"))) {
                val run = lingosmash(*arguments) { serverOnly }
                assertEquals(1, run.status, arguments.joinToString(" "))
                assertEquals("", run.out)
                assertContains(run.err, NEEDED)
                assertContains(run.err, why)
            }
            val window = Window(serverOnly)
            val (message, isFailure) = window.ended.single()
            assertTrue(isFailure)
            assertContains(message, NEEDED)
        }
        assertEquals(emptyList(), fake.requests.toList(), "no text went there")
    }

    @Test
    fun `with a licence the settings are in force, and the program names whom it is for`() {
        fake.licence = owner.licence(PAYLOAD)
        val info = lingosmash("--info") { serverOnly }
        assertEquals(0, info.status, info.err)
        assertEquals("Set by your organisation (Škola & syn s.r.o., licence until 2099-12-31): the server ${fake.url}, no model on this computer, no updates", info.out.lines().first())
        assertEquals("[Slovak] Good morning\n", lingosmash("--to", "sk", "Good morning") { serverOnly }.out)
        assertEquals(2, lingosmash("-m", "hymt3-7b", "Hi") { serverOnly }.status)
        val window = Window(serverOnly)
        assertEquals("Škola & syn s.r.o.", window.watch.licence?.organisation)
        assertEquals(emptyList(), window.ended)
        val asked = fake.asked.get()
        window.ask()
        assertEquals(asked, fake.asked.get(), "what was answered is not asked again")
    }

    @Test
    fun `with a licence that ran out they are in force, and the program says when it did`() {
        fake.licence = owner.licence(PAYLOAD.replace("2099", "2020"))
        val info = lingosmash("--info") { serverOnly }
        assertEquals("Set by your organisation (Škola & syn s.r.o., the licence ran out on 2020-12-31): the server ${fake.url}, no model on this computer, no updates", info.out.lines().first())
        assertEquals(2, lingosmash("-m", "hymt3-7b", "Hi") { serverOnly }.status)
        assertTrue(Window(serverOnly).watch.licence!!.ranOut())
    }

    @Test
    fun `with a server that does not answer they are in force, and the window asks again`() {
        fake.isAway = true
        fake.licence = owner.licence(PAYLOAD)
        val info = lingosmash("--info") { serverOnly }
        assertEquals("Set by your organisation (the licence could not be checked): the server ${fake.url}, no model on this computer, no updates", info.out.lines().first())
        assertEquals(2, lingosmash("-m", "hymt3-7b", "Hi") { serverOnly }.status)
        val window = Window(serverOnly)
        assertNull(window.watch.licence)
        assertEquals(emptyList(), window.ended)
        fake.isAway = false
        window.ask()
        assertEquals("Škola & syn s.r.o.", window.watch.licence?.organisation)

        fake.isAway = true
        val unlicensed = Window(serverOnly)
        fake.isAway = false
        fake.licence = ""
        unlicensed.ask()
        assertContains(unlicensed.ended.single().first, NEEDED)
    }

    @Test
    fun `a server that wants an API key is asked with the user's, and without it could not be checked`() {
        FakeLingoSmashServer(apiKey = "secret").use { guarded ->
            guarded.licence = owner.licence(PAYLOAD)
            val managed = read("Server" to guarded.url)
            assertNull(managed.askForLicence(null))
            assertNull(managed.askForLicence("wrong"))
            assertEquals("Škola & syn s.r.o.", managed.askForLicence("secret")?.organisation)
            assertEquals("Škola & syn s.r.o.", Window(managed, key = "secret").watch.licence?.organisation)
        }
    }

    @Test
    fun `a server nobody is at is given up`() {
        val started = System.nanoTime()
        assertNull(read("Server" to "grpc://127.0.0.1:1").askForLicence(null))
        assertTrue(System.nanoTime() - started < 20_000_000_000, "it waits 5 s at most")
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
