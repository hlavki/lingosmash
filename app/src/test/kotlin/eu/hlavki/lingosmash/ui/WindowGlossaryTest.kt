package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.FakeLingoSmashServer
import eu.hlavki.lingosmash.FakeLlamaServer
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.document.DocumentFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * The user's glossary from the window to the model's prompt, with a llama-server ([FakeLlamaServer]) and the engine as
 * it is: for the text in the pane, the popup and a document, and what happens where it cannot be used.
 */
class WindowGlossaryTest {
    private val fake = FakeLlamaServer()

    // one thread, as the window's
    private val scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1) + SupervisorJob())
    private val slovak = Languages.HYMT3.resolve("sk")

    @TempDir
    lateinit var dir: Path

    @AfterTest
    fun stop() {
        scope.cancel()
        fake.close()
    }

    private val lease: Path by lazy { Files.writeString(dir.resolve("lease.tsv"), "landlord\tprenajímateľ\nnotice period\tvýpovedná lehota\n") }

    // A library directory and a model that do not exist: with a server, neither is touched.
    private fun engine(server: String = fake.url) = TranslationEngine(
        Path.of("no-such-dir"), ModelChoice(Locations.home.resolve("models/no-such-model.gguf"), null),
        managed = ManagedSettings.NONE, cpuOnly = false, threads = 4, contextSize = 4096, server = server,
    )

    private fun ready(engine: TranslationEngine): EngineState.Ready =
        runBlocking { assertIs<EngineState.Ready>(engine.state.first { it != EngineState.Loading }) }

    private fun model(engine: TranslationEngine) =
        TranslatorModel(engine, Languages.HYMT3, needsSource = false, scope, typingPause = 0).also { it.chooseTarget(slovak) }

    private fun document(vararg texts: String): Path =
        DocumentFiles.docx(dir, texts.joinToString("") { "<w:p><w:r><w:t>$it</w:t></w:r></w:p>" })

    /** The prompts that asked for a translation: not those that asked which language a text is in. */
    private fun prompts(): List<String> = fake.calls.filter { it.path == "/completion" }.map { call ->
        call.body!!.getJSONArray("prompt").joinToString("") { Character.toString(it as Int) }
    }.filterNot { "What language" in it }

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("timed out waiting for: $what")
            Thread.sleep(5)
        }
    }

    @Test
    fun `the text in the pane and in the popup goes with the terms that are in it, and only those`() {
        engine().use { engine ->
            ready(engine)
            engine.glossary = lease
            val model = model(engine)
            model.edit("The landlord called.")
            await("the pane's translation") { model.canSwap }
            // before it, the first words without the terms: they tell whether the text is in the target already
            assertEquals(listOf(false, true), prompts().map { "landlord translates to prenajímateľ" in it })
            assertFalse("výpovedná" in prompts().last(), "a term that is not in the text")

            val windows = TranslatorWindows(startHidden = true, { model }, PopupFrame(), scope) {}
            windows.translateInPopup("The notice period is over.")
            await("the popup's translation") { prompts().size == 4 && model.canSwap }
            assertContains(prompts().last(), "notice period translates to výpovedná lehota")

            model.replace("Good morning")
            await("a text without a term") { prompts().size == 5 && model.canSwap }
            assertFalse("translates to" in prompts().last())
        }
    }

    @Test
    fun `a document's paragraphs go with their terms`() {
        engine().use { engine ->
            ready(engine)
            engine.glossary = lease
            val model = model(engine)
            val documents = Documents(engine, scope, model = { model })
            documents.add(listOf(document("The landlord called about the flat.", "The notice period is over.", "Good morning")))
            await("the document") { documents.all.single().state is DocumentState.Translated }
            // first the start of the longest text, without its terms and with them: it tells whether the document is
            // in the target already
            val terms = prompts().map { prompt -> listOf("prenajímateľ", "výpovedná lehota").filter { it in prompt } }
            assertEquals(listOf(emptyList(), listOf("prenajímateľ"), listOf("prenajímateľ"), listOf("výpovedná lehota"), emptyList()), terms)
        }
    }

    @Test
    fun `a document that goes into the second language gets no terms, which are for the target`() {
        engine().use { engine ->
            ready(engine)
            engine.glossary = lease
            val model = model(engine)
            val text = "Dobré ráno, landlord"
            fake.answer = listOf(text)
            val documents = Documents(engine, scope, model = { model })
            documents.add(listOf(document(text)))
            await("the document") { documents.all.single().state is DocumentState.Translated }
            assertEquals("en", documents.all.single().into.code)
            assertEquals(2, prompts().count { "into English" in it }, "the start of its text, and the document")
            assertTrue(prompts().none { "translates to" in it })
        }
    }

    @Test
    fun `what is changed in the file counts from the next translation on`() = runBlocking {
        engine().use { engine ->
            ready(engine)
            engine.glossary = lease
            engine.translate("The landlord called.", null, slovak) {}
            Files.writeString(lease, "landlord\tmajiteľ bytu\n")
            engine.translate("The landlord called.", null, slovak) {}
            assertEquals(listOf(false, true), prompts().map { "landlord translates to majiteľ bytu" in it })
        }
    }

    @Test
    fun `a glossary that cannot be read fails the text and the document, and nothing goes to the model without it`() {
        engine().use { engine ->
            ready(engine)
            engine.glossary = dir.resolve("gone.tsv")
            val model = model(engine)
            model.edit("The landlord called.")
            await("the failure") { model.failed }
            assertEquals("the glossary chosen in the settings cannot be used: no such file: ${dir.resolve("gone.tsv")}", model.note)
            assertEquals("", model.translation)

            val documents = Documents(engine, scope, model = { model })
            documents.add(listOf(document("The landlord called.")))
            await("the document's failure") { documents.all.single().state is DocumentState.Failed }
            val failed = assertIs<DocumentState.Failed>(documents.all.single().state)
            assertContains(failed.message, "the glossary chosen in the settings cannot be used")
            assertFalse(failed.unexpected)
            assertEquals(emptyList(), prompts())

            // the file is back: Try again
            Files.move(lease, dir.resolve("gone.tsv"))
            documents.retry(documents.all.single())
            await("the document") { documents.all.single().state is DocumentState.Translated }
        }
    }

    @Test
    fun `a document that is under way keeps the terms it began with`() = runBlocking {
        engine().use { engine ->
            ready(engine)
            engine.glossary = lease
            val document = eu.hlavki.lingosmash.document.TextDocument.open(document("The landlord called.", "The landlord left."))
            engine.translate(document, null, slovak) { engine.glossary = null }
            assertEquals(listOf(true, true), prompts().map { "landlord translates to prenajímateľ" in it })
        }
    }

    @Test
    fun `a model that takes no terms translates without them, and the state says why`() = runBlocking {
        fake.chatTemplate = "{{ source_lang_code }}"
        engine().use { engine ->
            assertEquals(NoTerms.MODEL, ready(engine).noTerms)
            // not even read: a file that is gone fails nothing that would not use it
            engine.glossary = dir.resolve("gone.tsv")
            val gemma = Languages.TRANSLATEGEMMA
            assertEquals("Dobré ráno", engine.translate("The landlord called.", gemma.resolve("en"), gemma.resolve("sk")) {}.text)
            assertFalse("translates to" in prompts().single())
        }
    }

    @Test
    fun `a LingoSmash server translates without them, and the state says why`() = runBlocking {
        FakeLingoSmashServer().use { server ->
            engine(server.url).use { engine ->
                assertEquals(NoTerms.SERVER, ready(engine).noTerms)
                engine.glossary = dir.resolve("gone.tsv")
                assertEquals("[Slovak] The landlord called.", engine.translate("The landlord called.", null, slovak) {}.text)
            }
        }
        engine().use { assertEquals(null, ready(it).noTerms, "Hy-MT3 on a llama-server takes them") }
    }

    @Test
    fun `a choice in the settings is remembered, and the text is translated again with it`() {
        val store = MemoryPreferences()
        val logged = CopyOnWriteArrayList<String>()
        engine().use { engine ->
            ready(engine)
            val model = model(engine)
            model.edit("The landlord called.")
            await("the translation") { model.canSwap }
            val settings = glossarySettings(scope, engine, WindowSettings { store }, { model }, logged::add) { lease }
            settings.choose()
            await("the translation with the terms") { prompts().size == 3 && model.canSwap }
            assertEquals("$lease", store.values["glossary"])
            settings.remove()
            await("the translation without them") { prompts().size == 4 && model.canSwap }
            assertEquals(listOf(false, false, true, false), prompts().map { "translates to" in it })
            assertEquals(null, store.values["glossary"])
        }
        assertEquals(listOf("glossary chosen in the settings, terms: 2", "no glossary any more"), logged.toList())
    }
}
