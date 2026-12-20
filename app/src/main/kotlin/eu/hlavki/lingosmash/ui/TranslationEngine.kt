package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import eu.hlavki.lingosmash.Context
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Generator
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.LanguageQuestion
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.LocalGenerator
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.Model
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.ModelDownload
import eu.hlavki.lingosmash.ModelStore
import eu.hlavki.lingosmash.NativeLibs
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.RoutedTranslator
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.ffi.llama_h
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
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
}

sealed interface EngineState {
    data object Loading : EngineState

    /** The model is being downloaded (only on the first start), or checked afterwards. */
    class Downloading(val progress: DownloadProgress) : EngineState

    /**
     * [device] says where the model computes, for the status line; [known] is the known model loaded (null for
     * a file of the user's, and for a llama-server's model).
     */
    class Ready(val profile: Profile, val modelName: String, val device: String, val known: KnownModel? = null) : EngineState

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
 * reuses it. With [server], a llama-server's URL, the model is the server's, and nothing is loaded here.
 *
 * One thread makes all calls into llama.cpp, as in Main.kt and for the same reasons: its 512 MB stack, and
 * one team of libgomp workers. Requests wait in its queue.
 *
 * Once a known model is loaded, the engine checks how it fits this computer ([fit]); [use] loads another model
 * in its place.
 */
class TranslationEngine(
    private val libDir: Path,
    choice: ModelChoice,
    private val cpuOnly: Boolean,
    private val threads: Int,
    private val contextSize: Int,
    private val server: String? = null,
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

    /** Whether the model is loaded here, and [use] can change it; false with a llama-server. */
    val local: Boolean get() = server == null

    /** The computer as measured last, on the engine thread; measuring takes about half a second. */
    @Volatile
    private var machine: Machine? = null
    private var librariesLoaded = false

    // Used by the engine thread only; generator also by translate()'s abort from the window's thread.
    private var model: Model? = null
    private var context: Context? = null
    private var llamaServer: LlamaServer? = null

    @Volatile
    private var generator: Generator? = null
    private var profile: Profile? = null

    /** close() was called: the translation under way stops at its next piece, no new one starts. */
    private val closing = AtomicBoolean(false)

    /** Models [use] has queued: a download under way for the model before them stops (its part is kept). */
    private val switches = AtomicInteger()

    /** Ends the loading of a model that another one replaces, or that the closing window no longer needs. */
    private class Superseded : RuntimeException(null, null, false, false)

    init {
        executor.execute {
            start { if (server != null) connect(server, serverKey) else load(choice) }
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
     * loading (or the first download) and then the new model. Only for a model loaded here ([local]).
     */
    fun use(choice: ModelChoice, approved: Boolean = false) {
        check(local) { "the model is the llama-server's" }
        if (closing.get()) return
        generator?.abort()
        switches.incrementAndGet()
        // a question about downloading the model it replaces is over
        asking = null
        executor.execute {
            switches.decrementAndGet()
            if (closing.get()) return@execute
            generator = null
            profile = null
            context?.close()
            context = null
            model?.close()
            model = null
            mutableFit.value = null
            mutableState.value = EngineState.Loading
            start { load(choice, approved) }
        }
    }

    /**
     * Measures the computer again (memory, disk, the memory's speed) and judges every known model on it:
     * the window's "Check this computer". On the engine thread, after the translation under way. With a
     * llama-server the libraries are loaded for it when they are there, for the GPUs.
     */
    suspend fun check(): CheckResult = withContext(dispatcher) {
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

    private fun connect(server: String, serverKey: String?): EngineState {
        val connected = LlamaServer(server, serverKey).also { llamaServer = it }
        profile = connected.profile ?: throw Failure(
            "unsupported model ${connected.modelName} on the llama-server at ${connected.url}: " +
                    "its chat template is not that of a known profile (${Profile.ids})",
        )
        generator = connected
        return EngineState.Ready(profile!!, connected.modelName, "llama-server ${connected.url.authority}")
    }

    /** Loads [choice], downloading it first; [approved]: the user said yes to the download already. */
    private fun load(choice: ModelChoice, approved: Boolean = false): EngineState {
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
        this.profile = profile
        context = model.newContext(contextSize, threads).also { generator = LocalGenerator(model, it) }
        loaded = choice
        return EngineState.Ready(profile, modelFile.fileName.toString(), device(cpuOnly), known)
    }

    override suspend fun translate(text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit): Translated =
        coroutineScope {
            // A llama-server's answer can stall where llama.cpp here would reach its next token: when this
            // translation is cancelled, the answer is closed at once (Generator.abort), from the caller's thread.
            var finished = false
            val abortWhenCancelled = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    if (!finished) generator?.abort()
                }
            }
            try {
                translateOnEngine(text, source, target, second, onText)
            } catch (e: Exception) {
                // A cancelled translation ends as cancelled, not with the error its aborted answer threw
                // (an exception otherwise wins over the cancellation).
                ensureActive()
                throw e
            } finally {
                finished = true
                abortWhenCancelled.cancel()
            }
        }

    private suspend fun translateOnEngine(
        text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
    ): Translated = withContext(dispatcher) {
        val generator = generator ?: throw Failure("the model is not loaded")
        val translator = RoutedTranslator(
            cancellable(generator, coroutineContext.job), profile!!, source, target, second, formality = formality, context = true,
        )
        // The translator writes the answer token by token, each time whole characters.
        val answer = object : OutputStream() {
            val bytes = ByteArrayOutputStream()

            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                bytes.write(buffer, offset, length)
                onText(text())
            }

            fun text(): String = bytes.toString(Charsets.UTF_8).trimEnd()
        }
        val routed = translator.translateParagraphs(text, answer)
        Translated(
            answer.text(), routed.complete, routed.translator.generatedTokens, (System.nanoTime() - routed.started) / 1e9,
            routed.language, routed.textWasIn,
        )
    }

    override suspend fun languageOf(text: String): Language? = withContext(dispatcher) {
        val generator = generator ?: return@withContext null
        // a few tokens; nobody waits for them once the text has changed
        LanguageQuestion(cancellable(generator, coroutineContext.job), profile!!).ask(text)
    }

    /**
     * [generator], noticing at every token that nobody waits for [job]'s work any more: the text has changed, or
     * the window closes. At every token, and not where the answer is written: the first words of a translation
     * that may copy the text are held back ([RoutedTranslator]).
     */
    private fun cancellable(generator: Generator, job: Job): Generator = object : Generator by generator {
        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit) =
            generator.generate(prompt, maxNewTokens) {
                job.ensureActive()
                if (closing.get()) throw CancellationException("the window closes")
                onText(it)
            }
    }

    /** Frees the model, after the translation under way stops at its next piece. The engine cannot be used afterwards. */
    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        asking = null
        generator?.abort()
        executor.execute {
            context?.close()
            model?.close()
            llamaServer?.close()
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
