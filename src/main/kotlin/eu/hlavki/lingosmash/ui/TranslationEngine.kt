package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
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
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.LocalGenerator
import eu.hlavki.lingosmash.Model
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.ModelDownload
import eu.hlavki.lingosmash.NativeLibs
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.Translator
import eu.hlavki.lingosmash.ffi.llama_h
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** A finished translation. [complete] is false when the token limit cut it short. */
class Translated(val text: String, val complete: Boolean, val generatedTokens: Int, val seconds: Double)

/** What the window needs from the engine; the tests put a fake in its place. */
interface Engine {
    /**
     * Translates [text]. [onText] gets the translation so far after every token, on the engine's thread.
     * Cancelling the calling coroutine stops the work at the next token.
     */
    suspend fun translate(text: String, source: Language?, target: Language, onText: (String) -> Unit): Translated
}

sealed interface EngineState {
    data object Loading : EngineState

    /** The model is being downloaded (only on the first start), or checked afterwards. */
    class Downloading(val progress: DownloadProgress) : EngineState

    /** [device] says where the model computes, for the status line. */
    class Ready(val profile: Profile, val modelName: String, val device: String) : EngineState

    class Failed(val message: String) : EngineState
}

/**
 * llama.cpp with a model that stays loaded, for as long as the window (or its tray icon) lives. The command
 * line loads the model for every run; here it is loaded once, in the background, and every translation
 * reuses it. With [server], a llama-server's URL, the model is the server's, and nothing is loaded here.
 *
 * One thread makes all calls into llama.cpp, as in Main.kt and for the same reasons: its 512 MB stack, and
 * one team of libgomp workers. Requests wait in its queue.
 */
class TranslationEngine(
    libDir: Path,
    choice: ModelChoice,
    cpuOnly: Boolean,
    threads: Int,
    contextSize: Int,
    server: String? = null,
    serverKey: String? = null,
    /** Whether a model that is to be downloaded is checked first: too big or too slow for this computer, it is not. */
    private val checkFirst: Boolean = true,
) : Engine, AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(null, task, "llama", 512L shl 20).apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    private val mutableState = MutableStateFlow<EngineState>(EngineState.Loading)
    val state: StateFlow<EngineState> get() = mutableState

    // Used by the engine thread only; generator also by translate()'s abort from the window's thread.
    private var model: Model? = null
    private var context: Context? = null
    private var llamaServer: LlamaServer? = null

    @Volatile
    private var generator: Generator? = null
    private var profile: Profile? = null

    /** close() was called: the translation under way stops at its next piece, no new one starts. */
    private val closing = AtomicBoolean(false)

    init {
        executor.execute {
            mutableState.value = try {
                if (server != null) connect(server, serverKey) else load(libDir, choice, cpuOnly, threads, contextSize)
            } catch (e: Failure) {
                EngineState.Failed(e.message.orEmpty())
            } catch (e: Exception) {
                // Anything else would leave the window on "Loading" for good, with the error on a standard error
                // nobody sees (the Windows window has none).
                e.printStackTrace()
                EngineState.Failed("unexpected error: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun connect(server: String, serverKey: String?): EngineState {
        val connected = LlamaServer(server, serverKey).also { llamaServer = it }
        profile = connected.profile ?: throw Failure(
            "unsupported model ${connected.modelName} on the llama-server at ${connected.url}: " +
                "its chat template is not that of a known profile (${Profile.ids})",
        )
        generator = connected
        return EngineState.Ready(profile!!, connected.modelName, "llama-server ${connected.url.authority}")
    }

    private fun load(libDir: Path, choice: ModelChoice, cpuOnly: Boolean, threads: Int, contextSize: Int): EngineState {
        NativeLibs.load(libDir)
        val known = choice.known
        if (known != null && checkFirst && !Files.isRegularFile(choice.file)) {
            val machine = SystemCheck.machine(choice.file.parent, threads, cpuOnly, librariesLoaded = true)
            SystemCheck.requireUsable(machine, known, "lingosmash-ui --no-check")
        }
        val modelFile = known?.let { ModelDownload.ensure(it, choice.file) { progress -> mutableState.value = EngineState.Downloading(progress) } }
            ?: choice.file
        mutableState.value = EngineState.Loading
        val model = Model.load(modelFile, cpuOnly).also { this.model = it }
        val profile = Profile.detect(model.chatTemplate)
            ?: throw Failure("unsupported model $modelFile: its chat template is not that of a known profile (${Profile.ids})")
        this.profile = profile
        context = model.newContext(contextSize, threads).also { generator = LocalGenerator(model, it) }
        return EngineState.Ready(profile, modelFile.fileName.toString(), device(cpuOnly))
    }

    override suspend fun translate(text: String, source: Language?, target: Language, onText: (String) -> Unit): Translated =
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
                translateOnEngine(text, source, target, onText)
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

    private suspend fun translateOnEngine(text: String, source: Language?, target: Language, onText: (String) -> Unit): Translated =
        withContext(dispatcher) {
            val generator = generator ?: throw Failure("the model is not loaded")
            val job = coroutineContext.job
            val started = System.nanoTime()
            val translator = Translator(generator, profile!!, source, target)
            // The translator writes the answer token by token, each time whole characters.
            val answer = object : OutputStream() {
                val bytes = ByteArrayOutputStream()

                override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

                override fun write(buffer: ByteArray, offset: Int, length: Int) {
                    // The place to notice that nobody waits for this translation any more: the text has changed,
                    // or the window closes.
                    job.ensureActive()
                    if (closing.get()) throw CancellationException("the window closes")
                    bytes.write(buffer, offset, length)
                    onText(text())
                }

                fun text(): String = bytes.toString(Charsets.UTF_8).trimEnd()
            }
            val complete = translator.translateParagraphs(text, answer)
            Translated(answer.text(), complete, translator.generatedTokens, (System.nanoTime() - started) / 1e9)
        }

    /** Frees the model, after the translation under way stops at its next piece. The engine cannot be used afterwards. */
    override fun close() {
        if (!closing.compareAndSet(false, true)) return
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
