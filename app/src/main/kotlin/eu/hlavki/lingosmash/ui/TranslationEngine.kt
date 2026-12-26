package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import eu.hlavki.lingosmash.Context
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.Glossary
import eu.hlavki.lingosmash.GlossaryFile
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.LingoSmashServer
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.LocalGenerator
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.Model
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.ModelDownload
import eu.hlavki.lingosmash.ModelStore
import eu.hlavki.lingosmash.NativeLibs
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.document.TextDocument
import eu.hlavki.lingosmash.ffi.llama_h
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** The computer as measured, and how each known model would run on it ([SystemCheck]). */
class CheckResult(val machine: Machine, val verdicts: List<Verdict>, val librariesLoaded: Boolean)

/**
 * A finished translation. [complete] is false when the token limit cut it short; [seconds] and [generatedTokens]
 * are those of the translation shown. [language] is the one it is in: the target, or the second language for a
 * text that already was in the target. [textWasIn] is what the text was in where the translation told (the
 * target, for one that went into the second language); null: [Engine.languageOf] may know.
 */
class Translated(
    val text: String,
    val complete: Boolean,
    val generatedTokens: Int,
    val seconds: Double,
    val language: Language,
    val textWasIn: Language? = null,
)

/** What the window needs from the engine; the tests put a fake in its place. */
interface Engine {
    /**
     * Translates [text] into [target], or into [second] when the text already is in the target (core's
     * [eu.hlavki.lingosmash.SecondLanguage]). [onText] gets the translation so far after every token, on the
     * engine's thread; of a copy of the text it gets nothing. Cancelling the calling coroutine stops the work at
     * the next token.
     */
    suspend fun translate(text: String, source: Language?, target: Language, second: Language? = null, onText: (String) -> Unit): Translated

    /**
     * The language of [text] as the model names it when asked, or null: a model that cannot tell, or an answer
     * that is no language. A translation does not say what the model took the text for.
     */
    suspend fun languageOf(text: String): Language? = null

    /**
     * Translates every text of [document] into [target], with the model there is at its start; [onProgress] is told
     * how many are done, on another thread. It takes minutes or hours, so everything else asked of the engine goes
     * first: the document's text under way stops for it and is begun again. Cancelling stops it as it does a text.
     * [withGlossary] is false for one that goes into the second language: the user's glossary is for the target.
     */
    suspend fun translate(
        document: TextDocument, source: Language?, target: Language, withGlossary: Boolean = true, onProgress: (Int) -> Unit,
    ): TextDocument.Outcome
}

sealed interface EngineState {
    data object Loading : EngineState

    /** The model is being downloaded (only on the first start), or checked afterwards. */
    class Downloading(val progress: DownloadProgress) : EngineState

    /**
     * [device] says where the model computes, for the status line; [known] is the known model loaded (null for
     * a file of the user's, and for a server's model); [serverOutdated]: a LingoSmash server older than this program,
     * which ignores some of the settings ([LingoSmashServer.isOutdated]); [noTerms]: why a glossary is not used, or
     * null when it is.
     */
    class Ready(
        val profile: Profile, val modelName: String, val device: String, val known: KnownModel? = null,
        val serverOutdated: Boolean = false, val noTerms: NoTerms? = null,
    ) : EngineState

    class Failed(val message: String) : EngineState

    /**
     * [model] has to be downloaded first, and the window asks: [verdict] says how it would run here (null when
     * not checked), [folder] where it goes, [alternative] a model that is already here to go back to (the one
     * loaded before, else another downloaded one), null when there is none. Another model can also be chosen
     * in the settings; [TranslationEngine.download] says yes.
     */
    class AskDownload(val model: KnownModel, val verdict: Verdict?, val folder: Path, val alternative: ModelChoice?) : EngineState
}

/**
 * llama.cpp with a model that stays loaded, for as long as the window (or its tray icon) lives. The command
 * line loads the model for every run; here it is loaded once, in the background, and every translation
 * reuses it. With [server], the model is a server's, and nothing is loaded here: a llama-server's (`http://`),
 * which gets the prompts this engine makes, or a LingoSmash server's (`grpc://`), which gets the text and its
 * wishes ([TranslationSide]).
 *
 * One thread makes all calls into llama.cpp, as in Main.kt and for the same reasons: its 512 MB stack, and
 * one team of libgomp workers. Requests wait in its queue; a document goes through it text by text, and gives way
 * to the others.
 *
 * Once a known model is loaded, the engine checks how it fits this computer ([fit]); [use] loads another model
 * in its place, and [useServer] puts a server there.
 */
class TranslationEngine(
    private val libDir: Path,
    choice: ModelChoice,
    /** What the organisation has set: where it forbids it, no model is loaded, or none is downloaded. */
    private val managed: ManagedSettings,
    private val cpuOnly: Boolean,
    private val threads: Int,
    private val contextSize: Int,
    server: String? = null,
    serverKey: String? = null,
    /** Whether a model that is to be downloaded is checked first: too big or too slow for this computer, it is not. */
    private val checkFirst: Boolean = true,
    /** Whether a model is downloaded only after the user said yes ([EngineState.AskDownload]); not in a smoke test. */
    private val askBeforeDownload: Boolean = false,
) : Engine, AutoCloseable {
    /**
     * The model the engine asks about ([EngineState.AskDownload]), else null. The question is a state, not a
     * wait: the engine's thread stays free for the menu's list of models and for the next choice.
     */
    @Volatile
    private var asking: ModelChoice? = null

    /** The yes to [EngineState.AskDownload]: the model asked about is downloaded and loaded. */
    fun download() {
        asking?.let { use(it, approved = true) }
    }

    /** How translations address the reader (the menu's choice); null: as the model chooses. */
    @Volatile
    var formality: Formality? = null

    /**
     * The file with the user's terms (the settings' choice), or null. Read anew for every text and at the start of
     * every document, so that what was changed in it counts from the next one on. One that cannot be read by then is a
     * [Failure]: nothing is translated as if there were no glossary.
     */
    @Volatile
    var glossary: Path? = null

    /** The terms that go with a translation by [side]; null without a glossary, and where the side takes none ([NoTerms]). */
    private fun termsFor(side: TranslationSide): Glossary? {
        val file = glossary?.takeIf { side.noTerms == null } ?: return null
        return try {
            GlossaryFile.read(file)
        } catch (e: Failure) {
            throw Failure("the glossary chosen in the settings cannot be used: ${e.message}")
        }
    }

    /** The model loaded last, to go back to when the user does not want the next one downloaded. */
    @Volatile
    private var loaded: ModelChoice? = null

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(null, task, "llama", 512L shl 20).apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    private val mutableState = MutableStateFlow<EngineState>(EngineState.Loading)
    val state: StateFlow<EngineState> get() = mutableState

    private val mutableFit = MutableStateFlow<Verdict?>(null)

    /**
     * How the loaded model runs on this computer, by [SystemCheck]: null until it is checked, and for a model
     * that is not a known one or not on this computer (a llama-server's).
     */
    val fit: StateFlow<Verdict?> get() = mutableFit

    /** The computer as measured last, on the engine thread; measuring takes about half a second. */
    @Volatile
    private var machine: Machine? = null
    private var librariesLoaded = false

    // Used by the engine thread only; side also by translate()'s abort from the window's thread.
    private var model: Model? = null
    private var context: Context? = null
    private var server: AutoCloseable? = null

    @Volatile
    private var side: TranslationSide? = null

    /** close() was called: the translation under way stops at its next piece, no new one starts. */
    private val closing = AtomicBoolean(false)

    /** Models [use] has queued: a download under way for the model before them stops (its part is kept). */
    private val switches = AtomicInteger()

    /** What waits for the engine's thread besides a document: the document's text under way gives way to it. */
    private val waiting = AtomicInteger()

    /** The connections that translate a document on a LingoSmash server, not on the engine's thread. */
    private val documentServers = ConcurrentHashMap.newKeySet<LingoSmashServer>()

    /** Held where work begins and ends on the engine's thread, and where it is aborted: never another's. */
    private val turns = Any()

    /** Ends the loading of a model that another one replaces, or that the closing window no longer needs. */
    private class Superseded : RuntimeException(null, null, false, false)

    init {
        executor.execute {
            start { if (server != null) install(connect(server, serverKey)) else load(choice) }
        }
    }

    /** Runs [step] on the engine thread and makes its outcome the state; then checks the fit of a known model. */
    private fun start(step: () -> EngineState) {
        val state = try {
            step()
        } catch (_: Superseded) {
            return // the next model's start, queued behind this one, sets the state
        } catch (e: Failure) {
            EngineState.Failed(e.message.orEmpty())
        } catch (e: Exception) {
            // Anything else would leave the window on "Loading" for good, with the error on a standard error
            // nobody sees (the Windows window has none).
            e.printStackTrace()
            EngineState.Failed("unexpected error: ${e.message ?: e.javaClass.simpleName}")
        }
        mutableState.value = state
        val known = (state as? EngineState.Ready)?.known ?: return
        // after the state, so that the window is ready while the check measures; a translation asked for
        // meanwhile waits for it, half a second at most
        try {
            executor.execute {
                if (closing.get() || mutableState.value !== state) return@execute
                mutableFit.value = try {
                    SystemCheck.verdict(measure(), known, downloaded = true)
                } catch (e: Exception) {
                    null // the check is advice: without it the window works the same
                }
            }
        } catch (_: RejectedExecutionException) {
            // the window is closing
        }
    }

    /**
     * Loads [choice] in place of the current model: the translation under way stops, the window shows the
     * loading (or the first download) and then the new model. In place of a server as well.
     */
    fun use(choice: ModelChoice, approved: Boolean = false) {
        replace { load(choice, approved) }
    }

    /**
     * Translates with the server at [address] in place of what translates now. The server is asked first, on a
     * thread of its own: one that does not answer is a [Failure] here and changes nothing. Cancelled, it changes
     * nothing either.
     */
    suspend fun useServer(address: String, key: String?) {
        var connection: Connection? = null
        try {
            withContext(Dispatchers.IO) { connection = connect(address, key) }
        } catch (e: CancellationException) {
            connection?.client?.close()
            throw e
        }
        val connected = connection!!
        if (!replace(otherwise = connected.client::close) { install(connected) }) connected.client.close()
    }

    /**
     * Frees the current model or server and makes [next] on the engine thread; the translation under way stops.
     * False when the window is closing already, and [otherwise] is called when it closes before [next]'s turn.
     */
    private fun replace(otherwise: () -> Unit = {}, next: () -> EngineState): Boolean {
        if (closing.get()) return false
        // counted first: a document whose text is aborted here can tell why
        switches.incrementAndGet()
        side?.abort()
        documentServers.forEach(LingoSmashServer::close)
        // a question about downloading the model it replaces is over
        asking = null
        try {
            executor.execute {
                val closed = closing.get()
                // taken away before the switch counts as done: at any time one of the two tells a document of it
                if (!closed) side = null
                switches.decrementAndGet()
                if (closed) return@execute otherwise()
                free()
                mutableFit.value = null
                mutableState.value = EngineState.Loading
                start(next)
            }
        } catch (_: RejectedExecutionException) {
            return false // the window is closing
        }
        return true
    }

    /** Frees the model, or gives up the connection to the server. On the engine thread. */
    private fun free() {
        context?.close()
        context = null
        model?.close()
        model = null
        server?.close()
        server = null
    }

    /**
     * Measures the computer again (memory, disk, the memory's speed) and judges every known model on it:
     * the window's "Check this computer". On the engine thread, after the translation under way. With a
     * llama-server the libraries are loaded for it when they are there, for the GPUs.
     */
    suspend fun check(): CheckResult = ahead {
        if (!librariesLoaded) {
            librariesLoaded = try {
                NativeLibs.load(libDir)
                true
            } catch (_: Failure) {
                false
            } catch (_: Exception) {
                false
            } catch (_: LinkageError) {
                false
            }
        }
        val machine = measure()
        CheckResult(machine, SystemCheck.verdicts(machine, ::downloaded), librariesLoaded)
    }

    /** The known models for the window's menu: how each would run here, from the last measurement (none yet: measured now). */
    suspend fun models(): List<ModelOption> {
        // Once the computer was measured, the list needs only the files: not the engine's thread, which may be
        // downloading a model for minutes
        val measured = machine
        val verdicts = if (measured != null) {
            withContext(Dispatchers.IO) { SystemCheck.verdicts(measured, ::downloaded) }
        } else {
            check().verdicts
        }
        return withContext(Dispatchers.IO) {
            val stored = ModelStore.stored(Locations.modelsDir()).associateBy { it.model }
            verdicts.map { ModelOption(it, downloaded(it.model), stored[it.model]?.bytes ?: 0L) }
        }
    }

    /**
     * Removes [model] from the models folder (not the one loaded: the menu does not offer it) and returns the
     * bytes freed. Not on the engine thread: a translation under way need not wait for it.
     */
    suspend fun removeModel(model: KnownModel): Long = withContext(kotlinx.coroutines.Dispatchers.IO) {
        ModelStore.remove(model, Locations.modelsDir())
    }

    private fun downloaded(model: KnownModel) = Files.isRegularFile(Locations.model(model.id).file)

    private fun measure(): Machine =
        SystemCheck.machine(Locations.modelsDir(), threads, cpuOnly, librariesLoaded).also { machine = it }

    /** A server that has answered: its [client], and what translates over it. */
    private class Connection(val client: AutoCloseable, val side: TranslationSide, val state: EngineState.Ready)

    /** Asks the server at [address] what it runs. Changes nothing here, so any thread may call it. */
    private fun connect(address: String, key: String?): Connection {
        if (LingoSmashServer.isNamedBy(address)) {
            val server = LingoSmashServer(address, key)
            val side = ByLingoSmashServer(server, closing)
            return Connection(
                server, side,
                EngineState.Ready(
                    server.profile, server.modelName, "LingoSmash server ${server.url.authority}",
                    serverOutdated = server.isOutdated, noTerms = side.noTerms,
                ),
            )
        }
        val server = LlamaServer(address, key)
        val profile = server.profile
        if (profile == null) {
            server.close()
            throw Failure(
                "unsupported model ${server.modelName} on the llama-server at ${server.url}: " +
                        "its chat template is not that of a known profile (${Profile.ids})",
            )
        }
        val side = OverGenerator(server, profile, closing)
        return Connection(
            server, side, EngineState.Ready(profile, server.modelName, "llama-server ${server.url.authority}", noTerms = side.noTerms),
        )
    }

    /** Makes [connection] what translates. On the engine thread. */
    private fun install(connection: Connection): EngineState {
        server = connection.client
        side = connection.side
        return connection.state
    }

    /** Loads [choice], downloading it first; [approved]: the user said yes to the download already. */
    private fun load(choice: ModelChoice, approved: Boolean = false): EngineState {
        managed.requireAllowed(choice)
        NativeLibs.load(libDir)
        librariesLoaded = true
        val known = choice.known
        var verdict: Verdict? = null
        if (known != null && checkFirst && !Files.isRegularFile(choice.file)) {
            val machine = SystemCheck.machine(choice.file.parent, threads, cpuOnly, librariesLoaded = true).also { this.machine = it }
            verdict = SystemCheck.requireUsable(machine, known, "lingosmash-ui --no-check")
        }
        // A download asks first, unless one was begun before (its part is there: the user said yes then).
        val partial = choice.file.resolveSibling(choice.file.fileName.toString() + ".part")
        if (known != null && askBeforeDownload && !approved && !Files.isRegularFile(choice.file) && !Files.exists(partial)) {
            // the answer: download() (this model again, approved), or another model (use: the alternative, the menu)
            if (switches.get() > 0 || closing.get()) throw Superseded()
            asking = choice
            val alternative = loaded?.takeIf { it.file != choice.file && Files.isRegularFile(it.file) }
                ?: KnownModel.entries.map { Locations.model(it.id) }.firstOrNull { it.file != choice.file && Files.isRegularFile(it.file) }
            return EngineState.AskDownload(known, verdict, choice.file.parent, alternative)
        }
        val modelFile = known?.let {
            ModelDownload.ensure(it, choice.file) { progress ->
                if (switches.get() > 0 || closing.get()) throw Superseded()
                mutableState.value = EngineState.Downloading(progress)
            }
        } ?: choice.file
        mutableState.value = EngineState.Loading
        val model = Model.load(modelFile, cpuOnly).also { this.model = it }
        val profile = Profile.detect(model.chatTemplate)
            ?: throw Failure("unsupported model $modelFile: its chat template is not that of a known profile (${Profile.ids})")
        val context = model.newContext(contextSize, threads).also { this.context = it }
        val side = OverGenerator(LocalGenerator(model, context), profile, closing).also { this.side = it }
        loaded = choice
        return EngineState.Ready(profile, modelFile.fileName.toString(), device(cpuOnly), known, noTerms = side.noTerms)
    }

    override suspend fun translate(text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit): Translated =
        ahead {
            val side = side ?: throw notLoaded()
            side.translate(text, source, target, second, formality, termsFor(side), coroutineContext.job, onText)
        }

    override suspend fun languageOf(text: String): Language? = ahead { side?.languageOf(text, coroutineContext.job) }

    override suspend fun translate(
        document: TextDocument, source: Language?, target: Language, withGlossary: Boolean, onProgress: (Int) -> Unit,
    ): TextDocument.Outcome = withContext(Dispatchers.IO) {
        // as they are now, this and the glossary: half a document in "Sie" and half in "du" would be no help
        val formality = formality
        val job = coroutineContext.job
        when (val side = side ?: throw notLoaded()) {
            is OverGenerator -> {
                val glossary = if (withGlossary) termsFor(side) else null
                document.translate(
                    { text, texts, i -> runBlocking(job) { translate(text, texts, i, side, source, target, formality, glossary) } },
                    onProgress,
                )
            }

            is ByLingoSmashServer -> translate(document, side, source, target, formality, onProgress)
        }
    }

    /**
     * A document on a LingoSmash server, which has a line of its own for all that is asked of it: on a connection
     * besides [side]'s, so that nothing here waits for it. It ends when another model or server takes [side]'s place.
     */
    private suspend fun translate(
        document: TextDocument, side: ByLingoSmashServer, source: Language?, target: Language, formality: Formality?,
        onProgress: (Int) -> Unit,
    ): TextDocument.Outcome = coroutineScope {
        // in this order: a switch that is over by now has changed the side
        fun isReplaced() = switches.get() > 0 || this@TranslationEngine.side !== side || closing.get()
        side.connectAgain().use { server ->
            documentServers += server
            // closed, not aborted: an abort would find nothing to end between two calls
            val closeWhenCancelled = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    server.close()
                }
            }
            try {
                document.translateParts({ texts, onText ->
                    fun goOn() {
                        ensureActive()
                        if (isReplaced()) throw modelChanged()
                    }
                    goOn()
                    server.translateDocument(texts, source, target, formality) {
                        goOn()
                        onText()
                    }
                }, onProgress)
            } catch (e: Failure) {
                // closed, its call ends as one that was given up
                ensureActive()
                throw if (isReplaced()) modelChanged() else e
            } finally {
                closeWhenCancelled.cancel()
                documentServers -= server
            }
        }
    }

    /** One text of a document, with [side]; begun again as often as it gave way. */
    private suspend fun <F : Any> translate(
        text: FormattedText<F>, texts: List<String>, i: Int, side: OverGenerator, source: Language?, target: Language,
        formality: Formality?, glossary: Glossary?,
    ): FormattedTranslation<F> {
        while (true) {
            try {
                return onEngine {
                    if (this@TranslationEngine.side !== side) throw modelChanged()
                    side.translateFormatted(text, texts, i, source, target, formality, glossary, coroutineContext.job) {
                        waiting.get() > 0 || switches.get() > 0
                    }
                }
            } catch (_: GaveWay) {
                // what came first is in the engine's queue already
            } catch (e: Failure) {
                // Aborted by a switch, a server's answer ends as a broken connection: the next turn, after the
                // switch, says what happened. When it is over by now, the side has changed: looked at in this order.
                val noSwitch = switches.get() == 0
                if (this@TranslationEngine.side !== side) throw modelChanged()
                if (noSwitch) throw e
            }
        }
    }

    private fun notLoaded() = Failure("the model is not loaded")

    private fun modelChanged() = Failure("another model was chosen before the document was finished")

    /** Runs [work] on the engine's thread, before what is left of a document. */
    private suspend fun <T> ahead(work: suspend CoroutineScope.() -> T): T {
        val counted = AtomicBoolean(true)
        fun noLongerWaiting() {
            if (counted.compareAndSet(true, false)) waiting.decrementAndGet()
        }
        waiting.incrementAndGet()
        return try {
            onEngine {
                noLongerWaiting()
                work()
            }
        } finally {
            noLongerWaiting()
        }
    }

    /**
     * Runs [work] on the engine's thread. A llama-server's answer can stall where llama.cpp here would reach its
     * next token: when the work is cancelled there, the answer is closed at once (TranslationSide.abort), from the
     * caller's thread. Work that still waits for its turn aborts nothing: what runs is somebody else's.
     */
    private suspend fun <T> onEngine(work: suspend CoroutineScope.() -> T): T = coroutineScope {
        var running = false
        val abortWhenCancelled = launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                synchronized(turns) { if (running) side?.abort() }
            }
        }
        try {
            withContext(dispatcher) {
                synchronized(turns) { running = true }
                try {
                    work()
                } finally {
                    synchronized(turns) { running = false }
                }
            }
        } catch (e: Exception) {
            // Cancelled work ends as cancelled, not with the error its aborted answer threw
            // (an exception otherwise wins over the cancellation).
            ensureActive()
            throw e
        } finally {
            abortWhenCancelled.cancel()
        }
    }

    /** Frees the model, after the translation under way stops at its next piece. The engine cannot be used afterwards. */
    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        asking = null
        side?.abort()
        documentServers.forEach(LingoSmashServer::close)
        executor.execute {
            free()
        }
        executor.shutdown()
    }

    /**
     * Waits up to [seconds] for [close] to have freed the model. Before the process exits: llama.cpp's libraries
     * must not be unloaded while the engine thread is still inside them.
     */
    fun awaitClosed(seconds: Long) {
        executor.awaitTermination(seconds, TimeUnit.SECONDS)
    }

    /** The device llama.cpp chooses by default: a discrete GPU, else an integrated one, else the CPU. */
    private fun device(cpuOnly: Boolean): String {
        val devices = (0 until llama_h.ggml_backend_dev_count()).map { llama_h.ggml_backend_dev_get(it) }
        fun ofType(type: Int) = devices.firstOrNull { llama_h.ggml_backend_dev_type(it) == type }
        val gpu = ofType(llama_h.GGML_BACKEND_DEVICE_TYPE_GPU()) ?: ofType(llama_h.GGML_BACKEND_DEVICE_TYPE_IGPU())
        val chosen = gpu?.takeUnless { cpuOnly } ?: ofType(llama_h.GGML_BACKEND_DEVICE_TYPE_CPU()) ?: return "unknown device"
        return (if (chosen === gpu) "GPU: " else "CPU: ") + llama_h.ggml_backend_dev_description(chosen).getString(0)
    }
}
