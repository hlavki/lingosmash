package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.document.TextDocument
import eu.hlavki.lingosmash.ui.i18n.Texts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path

/**
 * The documents given to the window, without any drawing ([DocumentRows] draws them). They are translated one after
 * the other, beside the text that is typed meanwhile, each into a new file next to it. For the UI thread only.
 */
class Documents(
    private val engine: Engine,
    private val scope: CoroutineScope,
    /** The model of now: a document goes between its languages. Null while none is ready; the documents wait for it. */
    private val model: () -> TranslatorModel?,
    /** Asks the user for files; none when they change their mind. */
    private val askForFiles: suspend () -> List<Path> = { emptyList() },
    /** Whether the translation of a document given now keeps the original, each paragraph with its translation. */
    private val bilingual: () -> Boolean = { false },
    private val openFile: (Path) -> Unit = {},
    private val openFolderOf: (Path) -> Unit = {},
    /** Told of each document that is translated or has failed; not of one that is stopped. */
    private val ended: (GivenDocument) -> Unit = {},
    /** Told how each document ended, without its name; for --verbose. */
    private val log: (String) -> Unit = {},
) {
    private val given = mutableStateListOf<GivenDocument>()
    val all: List<GivenDocument> get() = given

    /** Whether one is being translated, or waits for it. */
    val isBusy: Boolean get() = given.any { it.state is DocumentState.Translating || it.state == DocumentState.Waiting }

    private var worker: Job? = null

    /** The document being translated, and its work. */
    private var current: Pair<GivenDocument, Job>? = null

    fun choose() {
        scope.launch { add(askForFiles()) }
    }

    /** Translates [files] into the target language and in the way that are chosen now, after the documents that are here already. */
    fun add(files: List<Path>) {
        val from = model() ?: return
        given += files.map { GivenDocument(it, from.source, from.target, bilingual()) }
        work()
    }

    /** Translates [document] once more, after a failure. */
    fun retry(document: GivenDocument) {
        document.into = document.target
        document.state = DocumentState.Waiting
        work()
    }

    /** Takes [document] off the list. One that is being translated is stopped, and no file is written. */
    fun remove(document: GivenDocument) {
        given -= document
        current?.let { (translating, job) -> if (translating === document) job.cancel() }
    }

    fun open(translated: DocumentState.Translated) = openFile(translated.file)

    fun showInFolder(translated: DocumentState.Translated) = openFolderOf(translated.file)

    private fun work() {
        if (worker?.isActive == true) return
        worker = scope.launch {
            while (true) {
                val next = given.firstOrNull { it.state == DocumentState.Waiting } ?: break
                val job = launch { translate(next) }
                current = next to job
                job.join()
                current = null
            }
        }
    }

    private suspend fun translate(document: GivenDocument) {
        val now = snapshotFlow { model() }.filterNotNull().first()
        document.state = DocumentState.Translating(0, 0)
        val started = System.nanoTime()
        document.state = try {
            val text = withContext(Dispatchers.IO) { open(document) }
            val source = document.source?.let { now.languages.find(it.code) } ?: now.source.takeIf { now.needsSource }
            document.into = languageFor(text, source, document.target, now)
            document.state = DocumentState.Translating(0, text.passageCount)
            val outcome = engine.translate(text, source, document.into, withGlossary = document.into.code == document.target.code) { done ->
                document.state = DocumentState.Translating(done, text.passageCount)
            }
            val file = write(text, document.into)
            log(
                "translated a document of ${text.passageCount} texts into ${document.into.name} in " +
                        "${(System.nanoTime() - started) / 1_000_000_000} s, ${outcome.unformatted} without their formatting"
            )
            DocumentState.Translated(file, outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("a document failed: ${e.javaClass.simpleName}")
            DocumentState.Failed(e.message ?: e.javaClass.simpleName, unexpected = e !is Failure)
        }
        ended(document)
    }

    /** Writes the translation of [document]. Stopped meanwhile, the file is written to its end, and then taken away. */
    private suspend fun write(document: TextDocument, into: Language): Path {
        var written: Path? = null
        try {
            return withContext(Dispatchers.IO) { freeName(document, into).also(document::write).also { written = it } }
        } catch (e: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) { written?.let(Files::deleteIfExists) }
            throw e
        }
    }

    /** Reads the file of [given], once it is sure that its translation can be written: that shows only at the end otherwise. */
    private fun open(given: GivenDocument): TextDocument {
        val file = given.file
        val document = TextDocument.open(file, given.bilingual)
        if (!Files.isWritable(file.toAbsolutePath().parent)) {
            throw Failure("the translation goes next to $file, and there is no permission to write in that folder")
        }
        return document
    }

    /**
     * The [target], or for a document that already is in it the second language. The start of its longest text goes
     * the way of a typed text and tells: the engine notices a copy. Else a long document would be copied, word for word.
     */
    private suspend fun languageFor(document: TextDocument, source: Language?, target: Language, now: TranslatorModel): Language {
        val known = now.languages.find(target.code) ?: throw Failure("this model does not translate into ${target.name}")
        val longest = document.longestText
        val sample = if (longest.length <= SAMPLE) longest else longest.take(SAMPLE).let { it.substringBeforeLast(' ', it) }
        return engine.translate(sample, source, known, now.secondFor(known)) {}.language
    }

    /** `report.sk.docx`, or with a number when there is such a file: none is replaced. */
    private fun freeName(document: TextDocument, into: Language): Path =
        generateSequence(1) { it + 1 }.map { document.nameFor(into.code, it) }.first { Files.notExists(it) }

    private companion object {
        /** As many characters of a text as tell whether its translation copies it. */
        const val SAMPLE = 300
    }
}

/** A document given to the window, to go from [source] (null: the model finds out) into [target], [bilingual] with the original in it. */
class GivenDocument internal constructor(val file: Path, internal val source: Language?, internal val target: Language, internal val bilingual: Boolean = false) {
    val name: String = file.fileName.toString()

    /** The language it goes into: the second language, once it turned out to be in the target. */
    var into by mutableStateOf(target)
        internal set

    var state by mutableStateOf<DocumentState>(DocumentState.Waiting)
        internal set
}

/**
 * What the tray says of a [document] that has ended; null while the window is visible, whose rows say it. Why it
 * failed stays in the window: the desktop keeps its messages, and an error's words may quote the document.
 */
internal fun messageAbout(document: GivenDocument, windowVisible: Boolean, texts: Texts): TrayMessage? {
    if (windowVisible) return null
    return when (val state = document.state) {
        is DocumentState.Translated -> TrayMessage(document.name, texts.savedAs(state.file.fileName.toString()))
        is DocumentState.Failed -> TrayMessage(document.name, texts.notTranslated)
        is DocumentState.Waiting, is DocumentState.Translating -> null
    }
}

sealed interface DocumentState {
    data object Waiting : DocumentState

    /** [done] of its [total] texts are translated; [total] is 0 until the file has been read. */
    class Translating(val done: Int, val total: Int) : DocumentState

    /** The translation is in [file]. */
    class Translated(val file: Path, val outcome: TextDocument.Outcome) : DocumentState

    /** [message] is a [Failure]'s, or an [unexpected] error's. */
    class Failed(val message: String, val unexpected: Boolean) : DocumentState
}
