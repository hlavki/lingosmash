package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.FakeLlamaServer
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.Profile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The window's engine with a llama-server ([FakeLlamaServer]): no libraries, no model here. */
class ServerEngineTest {
    private val fake = FakeLlamaServer()

    @AfterTest
    fun stop() = fake.close()

    // A library directory and a model that do not exist: with a server, neither is touched.
    private fun engine(server: String = fake.url) = TranslationEngine(
        Path.of("no-such-dir"), ModelChoice(Locations.home.resolve("models/no-such-model.gguf"), null),
        cpuOnly = false, threads = 4, contextSize = 2048, server = server,
    )

    @Test
    fun `it connects and translates with the server's model`() = runBlocking {
        engine().use { engine ->
            val ready = assertIs<EngineState.Ready>(engine.state.first { it != EngineState.Loading })
            assertEquals(Profile.HYMT3_7B, ready.profile)
            assertEquals("Hy-MT3-7B-IQ2.gguf", ready.modelName)
            assertEquals("llama-server ${fake.url.removePrefix("http://")}", ready.device)
            val pieces = CopyOnWriteArrayList<String>()
            val result = engine.translate("Good morning", null, Languages.HYMT3.resolve("sk")) { pieces += it }
            assertEquals("Dobré ráno", result.text)
            assertTrue(result.complete)
            // the translation so far, after every piece
            assertEquals("Dobré", pieces.first())
            assertEquals("Dobré ráno", pieces.last())
        }
    }

    @Test
    fun `a new text cancels the translation under way, and the server stops it`() = runBlocking {
        fake.answer = List(300) { " slovo" }
        fake.pieceDelay = 10
        engine().use { engine ->
            engine.state.first { it is EngineState.Ready }
            val partial = CopyOnWriteArrayList<String>()
            var outcome: Any? = null
            val job = launch(Dispatchers.Default) {
                outcome = try {
                    engine.translate("a long text", null, Languages.HYMT3.resolve("sk")) { partial += it }
                } catch (e: CancellationException) {
                    e
                }
            }
            while (partial.size < 3) delay(10)
            job.cancelAndJoin()
            assertIs<CancellationException>(outcome)
            assertTrue(fake.brokenOff.await(5, TimeUnit.SECONDS), "the connection should be dropped")
            fake.answer = listOf("Ahoj")
            fake.pieceDelay = 0
            assertEquals("Ahoj", engine.translate("Hello", null, Languages.HYMT3.resolve("sk")) {}.text)
        }
    }

    @Test
    fun `a server that is not there is a state with a message`() = runBlocking {
        val url = fake.url
        fake.close()
        engine(url).use { engine ->
            val failed = assertIs<EngineState.Failed>(engine.state.first { it != EngineState.Loading })
            assertContains(failed.message, "cannot reach the llama-server")
        }
    }

    @Test
    fun `the settings put another server in its place, and one that does not answer changes nothing`() = runBlocking {
        FakeLlamaServer().use { other ->
            other.answer = listOf("Iné")
            engine().use { engine ->
                val first = engine.state.first { it is EngineState.Ready }
                assertFailsWith<Failure> { engine.useServer("http://127.0.0.1:1", null) }
                assertSame(first, engine.state.value)
                assertEquals("Dobré ráno", engine.translate("Good morning", null, Languages.HYMT3.resolve("sk")) {}.text)

                engine.useServer(other.url, null)
                val device = "llama-server ${other.url.removePrefix("http://")}"
                engine.state.first { it is EngineState.Ready && it.device == device }
                assertEquals("Iné", engine.translate("Other", null, Languages.HYMT3.resolve("sk")) {}.text)
            }
        }
    }

    @Test
    fun `a model of this computer takes a server's place`() = runBlocking {
        engine().use { engine ->
            engine.state.first { it is EngineState.Ready }
            engine.use(ModelChoice(Locations.home.resolve("models/no-such-model.gguf"), null))
            // there is no library here to load it with: what it says is no longer the server's
            val failed = assertIs<EngineState.Failed>(engine.state.first { it is EngineState.Failed })
            assertFalse("llama-server" in failed.message, failed.message)
            assertFailsWith<Failure> { engine.translate("Good morning", null, Languages.HYMT3.resolve("sk")) {} }
        }
        Unit
    }

    @Test
    fun `a source that is the target goes into the second language, and the translation says so`() = runBlocking {
        engine().use { engine ->
            engine.state.first { it is EngineState.Ready }
            val slovak = Languages.HYMT3.resolve("sk")
            val english = Languages.HYMT3.resolve("en")
            val result = engine.translate("Dobré ráno", slovak, slovak, second = english) {}
            assertEquals(english, result.language)
            assertEquals(slovak, result.textWasIn, "it was in the target, as its source said")
            val prompts = fake.calls.filter { it.path == "/tokenize" }.mapNotNull { it.body?.optString("content") }
            assertTrue(prompts.any { "into English" in it } && prompts.none { "into Slovak" in it }, prompts.toString())
        }
    }
}
