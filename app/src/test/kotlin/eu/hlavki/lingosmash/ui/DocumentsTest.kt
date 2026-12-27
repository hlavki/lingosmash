package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.document.DocumentFiles
import eu.hlavki.lingosmash.document.TextDocument
import eu.hlavki.lingosmash.ui.i18n.English
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The documents given to the window, without the window and with an engine that only pretends. */
class DocumentsTest {
    @TempDir
    lateinit var dir: Path

    // one thread, as the window's
    private val scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1) + SupervisorJob())
    private val languages = Languages.HYMT3

    @AfterTest
    fun stop() = scope.cancel()

    private fun model(engine: Engine, target: String = "sk") =
        TranslatorModel(engine, languages, needsSource = false, scope).also { it.chooseTarget(languages.resolve(target)) }

    private fun documents(engine: Engine, model: TranslatorModel = model(engine)) = Documents(engine, scope, model = { model })

    /** A document `[name]/report.docx` with [texts], a paragraph each. */
    private fun file(name: String, vararg texts: String): Path =
        DocumentFiles.docx(Files.createDirectories(dir.resolve(name)), texts.joinToString("") { "<w:p><w:r><w:t>$it</w:t></w:r></w:p>" })

    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("timed out waiting for: $what")
            Thread.sleep(5)
        }
    }

    private fun names(folder: Path): List<String> = Files.list(folder).use { files -> files.map { it.fileName.toString() }.sorted().toList() }

    private fun textIn(file: Path) = DocumentFiles.read(file, "word/document.xml").replace(Regex("<[^>]+>"), "").trim()

    @Test
    fun `documents are translated one after the other, each into a new file next to it`() {
        val engine = FakeEngine()
        val documents = documents(engine)
        val files = listOf(file("a", "One", "Two"), file("b", "Three"))
        documents.add(files)
        await("both") { documents.all.all { it.state is DocumentState.Translated } }
        assertEquals(listOf("sk:One", "sk:Two", "sk:Three"), engine.documentTexts.toList())
        assertEquals("[sk] One[sk] Two", textIn(dir.resolve("a/report.sk.docx")))
        assertEquals("[sk] Three", textIn(dir.resolve("b/report.sk.docx")))
        assertEquals("OneTwo", textIn(files.first()), "the document itself is as it was")
    }

    @Test
    fun `a translation that is there already is not replaced, the new one gets a number`() {
        val documents = documents(FakeEngine())
        val file = file("a", "One")
        Files.writeString(file.resolveSibling("report.sk.docx"), "mine")
        repeat(2) { documents.add(listOf(file)) }
        await("both") { documents.all.all { it.state is DocumentState.Translated } }
        assertEquals(listOf("report.docx", "report.sk-2.docx", "report.sk-3.docx", "report.sk.docx"), names(file.parent))
        assertEquals("mine", Files.readString(file.resolveSibling("report.sk.docx")))
    }

    @Test
    fun `a document in the target language goes into the second one, by its longest text`() {
        val engine = FakeEngine(already = setOf("sk"))
        val documents = documents(engine)
        documents.add(listOf(file("a", "Obsah", "Zmluva sa predlžuje o jeden rok")))
        await("the translation") { documents.all.single().state is DocumentState.Translated }
        assertEquals(listOf("sk:Zmluva sa predlžuje o jeden rok", "en:Zmluva sa predlžuje o jeden rok"), engine.requests.toList())
        assertEquals("en:Obsah", engine.documentTexts.first(), "and none of the document was copied before")
        assertEquals("en", documents.all.single().into.code)
        assertEquals("report.en.docx", assertIs<DocumentState.Translated>(documents.all.single().state).file.fileName.toString())
    }

    @Test
    fun `the language is the one at the drop, whatever is chosen for the text after it`() {
        val goOn = CompletableDeferred<Unit>()
        val engine = FakeEngine().apply { holdAt = 0 to goOn }
        val model = model(engine)
        val documents = documents(engine, model)
        documents.add(listOf(file("a", "One"), file("b", "Two")))
        model.chooseTarget(languages.resolve("de"))
        goOn.complete(Unit)
        await("both") { documents.all.all { it.state is DocumentState.Translated } }
        assertEquals(listOf("sk:One", "sk:Two"), engine.documentTexts.toList())
    }

    @Test
    fun `documents given from then on keep the original, also when tried again, and are named so`() {
        var bilingual = false
        val engine = FakeEngine().apply { documentFailure = "the model is not loaded" }
        val model = model(engine)
        val documents = Documents(engine, scope, model = { model }, bilingual = { bilingual })
        val file = file("a", "One")
        documents.add(listOf(file))
        bilingual = true
        documents.add(listOf(file))
        bilingual = false
        await("both") { documents.all.all { it.state is DocumentState.Failed } }
        engine.documentFailure = null
        documents.all.forEach(documents::retry)
        await("both") { documents.all.all { it.state is DocumentState.Translated } }
        val written = documents.all.map { (it.state as DocumentState.Translated).file }
        assertEquals(listOf("report.sk.docx", "report.sk.bilingual.docx"), written.map { it.fileName.toString() })
        assertEquals(listOf("[sk] One", "One[sk] One"), written.map(::textIn))
    }

    @Test
    fun `one that is stopped leaves no file, and the next one goes on`() {
        val engine = FakeEngine().apply { holdAt = 1 to CompletableDeferred() }
        val documents = documents(engine)
        val files = listOf(file("a", "One", "Two"), file("b", "Three"))
        documents.add(files)
        await("the first text") { (documents.all.first().state as? DocumentState.Translating)?.done == 1 }
        engine.holdAt = null
        documents.remove(documents.all.first())
        await("the other document") { documents.all.singleOrNull()?.state is DocumentState.Translated }
        assertEquals(listOf("report.docx"), names(files.first().parent))
        assertEquals(listOf("sk:One", "sk:Three"), engine.documentTexts.toList())
    }

    @Test
    fun `one that is stopped while its translation is written leaves no file either`() {
        val documents = documents(FakeEngine())
        // a picture that takes a while to pack
        val picture = Random(1).nextBytes(20 shl 20)
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>One</w:t></w:r></w:p>", others = mapOf("word/media/1.png" to picture))
        documents.add(listOf(file))
        await("the file is being written") { names(dir).any { it.endsWith(".part") } }
        documents.remove(documents.all.single())
        await("the unfinished file is gone") { names(dir).none { it.endsWith(".part") } }
        await("and so is the finished one") { names(dir) == listOf("report.docx") }
        Thread.sleep(200)
        assertEquals(listOf("report.docx"), names(dir))
    }

    @Test
    fun `each that ends is told of once, translated or failed, and one that is stopped is not`() {
        val engine = FakeEngine().apply { holdAt = 0 to CompletableDeferred() }
        val model = model(engine)
        val told = CopyOnWriteArrayList<String>()
        val documents = Documents(
            engine, scope, model = { model },
            ended = { told += "${it.file.parent.fileName}: ${it.state::class.simpleName}" },
        )
        documents.add(listOf(file("stopped", "One"), dir.resolve("missing/report.docx"), file("done", "Two")))
        await("the first") { (documents.all.first().state as? DocumentState.Translating)?.total == 1 }
        engine.holdAt = null
        documents.remove(documents.all.first())
        await("the others") { told.size == 2 }
        assertEquals(listOf("missing: Failed", "done: Translated"), told.toList())
    }

    @Test
    fun `the tray says where a translation is and that one failed, only while the window is hidden`() {
        val document = GivenDocument(Path.of("/home/me/report.docx"), source = null, target = languages.resolve("sk"))
        assertNull(messageAbout(document, windowVisible = false, English), "it has not ended")

        document.state = DocumentState.Translated(Path.of("/home/me/report.sk.docx"), TextDocument.Outcome(0, 0, 0))
        val translated = assertNotNull(messageAbout(document, windowVisible = false, English))
        assertEquals("report.docx" to "Saved as report.sk.docx, next to the original", translated.title to translated.text)
        assertNull(messageAbout(document, windowVisible = true, English))

        document.state = DocumentState.Failed("unexpected <w:t>My salary</w:t>", unexpected = true)
        val failed = assertNotNull(messageAbout(document, windowVisible = false, English))
        assertEquals("report.docx" to "Could not be translated. The window says why.", failed.title to failed.text, "no word of the error")
    }

    @Test
    fun `one that fails says why, lets the next one go on, and can be tried again`() {
        val engine = FakeEngine().apply { documentFailure = "the model is not loaded" }
        val documents = documents(engine)
        documents.add(listOf(file("a", "One"), Files.writeString(dir.resolve("notes.txt"), "no document")))
        await("both") { documents.all.all { it.state is DocumentState.Failed } }
        val (first, second) = documents.all.map { it.state as DocumentState.Failed }
        assertEquals("the model is not loaded" to false, first.message to first.unexpected)
        assertContains(second.message, "it takes .docx, .odt and .pdf")
        engine.documentFailure = null
        documents.retry(documents.all.first())
        await("the second try") { documents.all.first().state is DocumentState.Translated }
        assertEquals(listOf("report.docx", "report.sk.docx"), names(dir.resolve("a")))
    }

    @Test
    fun `a folder it cannot write in is said before the work, not after`() {
        val engine = FakeEngine()
        val documents = documents(engine)
        val file = file("a", "One")
        file.parent.toFile().setWritable(false)
        try {
            assumeFalse(Files.isWritable(file.parent), "this user or this system writes everywhere")
            documents.add(listOf(file))
            await("the refusal") { documents.all.single().state is DocumentState.Failed }
            assertContains((documents.all.single().state as DocumentState.Failed).message, "no permission to write")
            assertTrue(engine.documentTexts.isEmpty())
        } finally {
            file.parent.toFile().setWritable(true)
        }
    }

    @Test
    fun `between two models a document waits`() {
        val engine = FakeEngine()
        val ready = model(engine)
        var model by mutableStateOf<TranslatorModel?>(ready)
        val documents = Documents(engine, scope, model = { model })
        engine.documentFailure = "another model was chosen"
        documents.add(listOf(file("a", "One")))
        await("the failure") { documents.all.single().state is DocumentState.Failed }
        engine.documentFailure = null
        model = null
        Snapshot.sendApplyNotifications()
        documents.retry(documents.all.single())
        Thread.sleep(100)
        assertEquals(DocumentState.Waiting, documents.all.single().state)
        model = ready
        Snapshot.sendApplyNotifications()
        await("the translation") { documents.all.single().state is DocumentState.Translated }
    }

    @Test
    fun `a dropped file is found by its address, with spaces and accents, and what is no file is none`() {
        val file = dir.resolve("výročná správa 100 %.docx")
        assertEquals(file, fileOf(file.toUri().toString()))
        assertNull(fileOf("https://example.com/report.docx"))
        assertNull(fileOf("not an address"))
    }
}
