package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.TestEnv
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The engine of the window with the real libraries and a real model; skipped without them. */
class TranslationEngineTest {
    private val german = Languages.HYMT3.resolve("de")

    private fun engine(modelFile: String = "Hy-MT3-1.8B-Q4_K_M.gguf"): TranslationEngine {
        TestEnv.requireNativeLibs()
        return TranslationEngine(
            TestEnv.libDir,
            ModelChoice(TestEnv.requireModel(modelFile), null),
            managed = ManagedSettings.NONE,
            cpuOnly = true,
            threads = 4,
            contextSize = 2048
        )
    }

    @Test
    fun `it loads the model in the background and translates, text by text`() = runBlocking {
        engine().use { engine ->
            val ready = assertIs<EngineState.Ready>(engine.state.first { it != EngineState.Loading })
            assertEquals(Profile.HYMT3_1_8B, ready.profile)
            assertEquals("Hy-MT3-1.8B-Q4_K_M.gguf", ready.modelName)
            assertTrue(ready.device.startsWith("CPU: "), ready.device)

            val partial = CopyOnWriteArrayList<String>()
            val first = engine.translate("Good morning.\n\nThank you very much.", null, german) { partial += it }
            assertContains(first.text, "Morgen")
            assertContains(first.text, "\n\n", message = "the blank line between the paragraphs is kept")
            assertTrue(first.complete && first.generatedTokens > 3 && first.seconds > 0)
            assertEquals(first.text, partial.last())
            assertTrue(
                partial.size > 3 && partial.zipWithNext().all { (earlier, later) -> later.startsWith(earlier.trimEnd()) },
                "the text grows"
            )

            // the model stays loaded: a second text needs no second load
            assertContains(engine.translate("Thank you.", null, german) {}.text, "ank")
        }
    }

    @Test
    fun `a cancelled translation stops and the next one works`() = runBlocking {
        engine().use { engine ->
            val long = "The meeting has been moved to next Tuesday because the conference room is being renovated. ".repeat(6)
            val partial = CopyOnWriteArrayList<String>()
            var outcome: Any? = null
            // not on this thread: it waits below
            val job = launch(Dispatchers.Default) {
                outcome = try {
                    engine.translate(long, null, german) { partial += it }
                } catch (e: CancellationException) {
                    e
                }
            }
            while (partial.isEmpty()) delay(10)
            job.cancelAndJoin()
            assertIs<CancellationException>(outcome)
            val wordsWhenCancelled = partial.size
            assertContains(engine.translate("Good morning.", null, german) {}.text, "Morgen")
            assertEquals(wordsWhenCancelled, partial.size, "nothing more came from the cancelled one")
        }
    }

    @Test
    fun `a model that is not there is a state with a message, not an exception`() = runBlocking {
        TestEnv.requireNativeLibs()
        TranslationEngine(
            TestEnv.libDir,
            ModelChoice(Locations.home.resolve("models/no-such-model.gguf"), null),
            managed = ManagedSettings.NONE,
            cpuOnly = true,
            threads = 4,
            contextSize = 2048
        ).use { engine ->
            val failed = assertIs<EngineState.Failed>(engine.state.first { it != EngineState.Loading })
            assertContains(failed.message, "model file not found")
        }
    }

    @Test
    fun `another model takes the place of the loaded one`() = runBlocking {
        TestEnv.requireNativeLibs()
        val file = TestEnv.requireModel("Hy-MT3-1.8B-Q4_K_M.gguf")
        engine().use { engine ->
            val first = assertIs<EngineState.Ready>(engine.state.first { it is EngineState.Ready || it is EngineState.Failed })
            assertEquals(null, engine.fit.value, "a model file of the user's is not judged")
            engine.use(ModelChoice(file, KnownModel.HYMT3_1_8B))
            // the state goes through Loading to a Ready of its own
            val second =
                assertIs<EngineState.Ready>(engine.state.first { it is EngineState.Ready && it !== first || it is EngineState.Failed })
            assertEquals(Profile.HYMT3_1_8B, second.profile)
            assertEquals(KnownModel.HYMT3_1_8B, second.known)
            assertContains(engine.translate("Thank you.", null, german) {}.text, "ank")
            // a known model is judged on this computer once it is loaded
            val fit = withTimeout(30_000) { engine.fit.first { it != null } }!!
            assertEquals(KnownModel.HYMT3_1_8B, fit.model)
            assertTrue(fit.fit.usable, "the small model on the CPU here: ${fit.fit}")
        }
    }
}

/** The question before a model's first download: nothing is downloaded until the user says yes. */
class AskDownloadTest {
    private fun asking(dir: java.nio.file.Path) = TranslationEngine(
        TestEnv.libDir, ModelChoice(dir.resolve(KnownModel.HYMT3_1_8B.file), KnownModel.HYMT3_1_8B),
        managed = ManagedSettings.NONE, cpuOnly = true, threads = 2, contextSize = 2048, checkFirst = false, askBeforeDownload = true,
    )

    @Test
    fun `it asks, downloads nothing meanwhile, and has nothing to go back to at the first start`() = runBlocking {
        TestEnv.requireNativeLibs()
        val dir = kotlin.io.path.createTempDirectory("lingosmash-ask")
        asking(dir).use { engine ->
            val ask = assertIs<EngineState.AskDownload>(withTimeout(30_000) { engine.state.first { it is EngineState.AskDownload } })
            assertEquals(KnownModel.HYMT3_1_8B, ask.model)
            assertEquals(dir, ask.folder)
            kotlinx.coroutines.delay(500)
            assertEquals(
                emptyList(),
                java.nio.file.Files.list(dir).use { it.toList() }
                    .filter { it.fileName.toString().endsWith(".gguf") || it.fileName.toString().endsWith(".part") })
        }
        Unit
    }

    @Test
    fun `switching to a model that is not here - the menu still lists the models, and the one before is the way back`() = runBlocking {
        TestEnv.requireNativeLibs()
        val dir = kotlin.io.path.createTempDirectory("lingosmash-ask")
        val downloaded = ModelChoice(TestEnv.requireModel("Hy-MT3-1.8B-Q4_K_M.gguf"), null)
        TranslationEngine(
            TestEnv.libDir,
            downloaded,
            managed = ManagedSettings.NONE,
            cpuOnly = true,
            threads = 2,
            contextSize = 2048,
            checkFirst = false,
            askBeforeDownload = true
        ).use { engine ->
            assertIs<EngineState.Ready>(withTimeout(120_000) { engine.state.first { it is EngineState.Ready || it is EngineState.Failed } })
            engine.use(ModelChoice(dir.resolve(KnownModel.TRANSLATEGEMMA_12B.file), KnownModel.TRANSLATEGEMMA_12B))
            val ask = assertIs<EngineState.AskDownload>(withTimeout(30_000) { engine.state.first { it is EngineState.AskDownload } })
            assertEquals(downloaded.file, ask.alternative?.file, "the model loaded before")
            // the engine's thread is not waiting for the answer: the menu's list comes (it hung in 0.3.0)
            assertEquals(KnownModel.entries.size, withTimeout(30_000) { engine.models() }.size)
            engine.use(ask.alternative!!)
            assertIs<EngineState.Ready>(withTimeout(120_000) { engine.state.first { it is EngineState.Ready || it is EngineState.Failed } })
        }
        Unit
    }

    @Test
    fun `choosing another model while it asks takes the question back`() = runBlocking {
        TestEnv.requireNativeLibs()
        val dir = kotlin.io.path.createTempDirectory("lingosmash-ask")
        asking(dir).use { engine ->
            withTimeout(30_000) { engine.state.first { it is EngineState.AskDownload } }
            engine.use(ModelChoice(dir.resolve("no-such-model.gguf"), null))
            val failed = assertIs<EngineState.Failed>(withTimeout(30_000) { engine.state.first { it is EngineState.Failed } })
            assertContains(failed.message, "no-such-model.gguf")
            // and download() asks about nothing any more
            engine.download()
            kotlinx.coroutines.delay(300)
            assertIs<EngineState.Failed>(engine.state.value)
        }
        Unit
    }
}
