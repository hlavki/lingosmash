package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.FakeLingoSmashServer
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality
import eu.hlavki.lingosmash.document.DocumentFiles
import eu.hlavki.lingosmash.document.TextDocument
import io.grpc.Status
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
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
import kotlin.test.assertTrue

/** The window's engine with a LingoSmash server ([FakeLingoSmashServer]), as [ServerEngineTest] is with a llama-server. */
class LingoSmashEngineTest {
    private val fake = FakeLingoSmashServer()
    private val slovak = Languages.HYMT3.resolve("sk")
    private val english = Languages.HYMT3.resolve("en")

    @AfterTest
    fun stop() = fake.close()

    // A library directory and a model that do not exist: with a server, neither is touched.
    private fun engine(server: String = fake.url) = TranslationEngine(
        Path.of("no-such-dir"), ModelChoice(Locations.home.resolve("models/no-such-model.gguf"), null),
        cpuOnly = false, threads = 4, contextSize = 2048, server = server,
    )

    /** The engine once it has connected; one that could not fails the test here instead of keeping it waiting. */
    private suspend fun connected(engine: TranslationEngine): EngineState.Ready =
        assertIs<EngineState.Ready>(engine.state.first { it != EngineState.Loading })

    @Test
    fun `it connects and is ready with the server's model, and the device says which server`() = runBlocking {
        engine().use { engine ->
            val ready = connected(engine)
            assertEquals(Profile.HYMT3_7B, ready.profile)
            assertEquals("Hy-MT3-7B-IQ2.gguf", ready.modelName)
            assertEquals("LingoSmash server ${fake.url.removePrefix("grpc://")}", ready.device)
            val pieces = CopyOnWriteArrayList<String>()
            val result = engine.translate("Good morning", null, slovak) { pieces += it }
            assertEquals("[Slovak] Good morning", result.text)
            assertEquals("[Slovak]", pieces.first(), "the translation so far, after every piece")
            assertEquals(slovak, result.language)
        }
    }

    @Test
    fun `the second language and the detected language are the server's, in one call`() = runBlocking {
        engine().use { engine ->
            connected(engine)
            val result = engine.translate("Slovak: Dobrý deň", null, slovak, second = english) {}
            assertEquals(english, result.language)
            assertEquals(slovak, result.textWasIn, "the server named what the text was in")
            assertEquals(null, engine.languageOf("Slovak: Dobrý deň"), "nothing to ask again")
            val request = fake.requests.single()
            assertEquals("en", request.secondLanguage)
            assertTrue(request.detectSourceLanguage)
        }
    }

    @Test
    fun `a translation that breaks off is made anew in the window, with no word twice`() = runBlocking {
        engine().use { engine ->
            connected(engine)
            fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("stopping"), pieces = 2)
            val result = engine.translate("Good morning", null, slovak) {}
            assertEquals("[Slovak] Good morning", result.text)
            assertEquals(2, fake.requests.size)
        }
    }

    @Test
    fun `an out-of-date server is ready, and says so`() = runBlocking {
        engine().use { assertFalse(connected(it).serverOutdated) }
        fake.outdated = true
        engine().use { assertTrue(connected(it).serverOutdated) }
    }

    @Test
    fun `the form of address travels with every request`() = runBlocking {
        engine().use { engine ->
            connected(engine)
            engine.formality = Formality.FORMAL
            engine.translate("Can you send it?", null, slovak) {}
            assertEquals(ApiFormality.FORMALITY_FORMAL, fake.requests.single().formality)
        }
    }

    @Test
    fun `a new text cancels the translation under way, and the server sees the call go`() = runBlocking {
        fake.pieceDelay = 30
        engine().use { engine ->
            connected(engine)
            val partial = CopyOnWriteArrayList<String>()
            var outcome: Any? = null
            val job = launch(Dispatchers.Default) {
                outcome = try {
                    engine.translate("one two three four five six seven eight nine ten", null, slovak) { partial += it }
                } catch (e: CancellationException) {
                    e
                }
            }
            while (partial.size < 3) delay(10)
            job.cancelAndJoin()
            assertIs<CancellationException>(outcome)
            assertTrue(fake.cancelled.await(5, TimeUnit.SECONDS), "the server should see the call go")
        }
    }

    @Test
    fun `a server that is not there is a state with a message`() = runBlocking {
        engine("grpc://127.0.0.1:1").use { engine ->
            val failed = assertIs<EngineState.Failed>(engine.state.first { it != EngineState.Loading })
            assertContains(failed.message, "cannot reach the LingoSmash server at grpc://127.0.0.1:1")
        }
    }

    @Test
    fun `a document is refused, and none of it is sent`(@TempDir dir: Path) = runBlocking {
        engine().use { engine ->
            connected(engine)
            val document = TextDocument.open(DocumentFiles.docx(dir, "<w:p><w:r><w:t>One</w:t></w:r></w:p>"))
            assertContains(assertFailsWith<Failure> { engine.translate(document, null, slovak) {} }.message!!, "not on a LingoSmash server yet")
            assertTrue(fake.requests.isEmpty())
        }
    }
}
