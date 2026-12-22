package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.Generated
import eu.hlavki.lingosmash.Generator
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.LanguageQuestion
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.ParagraphTooLong
import eu.hlavki.lingosmash.Paragraphs
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.SameLanguage
import eu.hlavki.lingosmash.SecondLanguage
import eu.hlavki.lingosmash.Translator
import eu.hlavki.lingosmash.Utf8Decoder
import io.smallrye.mutiny.Multi
import io.smallrye.mutiny.subscription.MultiEmitter
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException
import java.io.OutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.Semaphore
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import eu.hlavki.lingosmash.splitParagraphs
import org.jboss.logging.Logger

/**
 * Something the llama-servers did not do: unreachable, an error, a model that is not a translation model. Its
 * message is the client's, in the server's own words: no llama-server's address, nothing a llama-server said, no
 * name of the server's configuration. [detail] says all of it, for the server's log.
 */
class BackendException(message: String, val detail: String? = null) : RuntimeException(message)

/**
 * What a request asked that the model cannot do, whatever the llama-servers' state: a paragraph too long for its
 * context. The client's to change, not to try again; told without the text, which is the user's.
 */
class RequestException(message: String) : RuntimeException(message)

/** A piece of a translation as it is made; the last one is [Done]. */
sealed interface Piece {
    data class Text(val text: String) : Piece

    /** Nothing new: a paragraph waits for its turn. Now and then, so that a client knows it is not forgotten. */
    data object Waiting : Piece

    /**
     * [language] is the one the translation is in: the target, or the second language for text already in the
     * target. [source] is what the model took the text for, when that was asked for and it could tell.
     */
    data class Done(
        val complete: Boolean,
        val generatedTokens: Int,
        val seconds: Double,
        val language: Language,
        val source: Language? = null,
    ) : Piece
}

/** What a document's translation sends: an answer for each of its texts, in their order. */
sealed interface DocumentPiece {
    /** [translation] has the client's numbers for its formats; null: the text was too long for the model. */
    class Text(val translation: FormattedTranslation<Int>?, val generatedTokens: Int) : DocumentPiece

    /** Nothing new. Now and then, so that a client knows it is not forgotten. */
    data object Waiting : DocumentPiece
}

/**
 * The llama-servers that translate ([Backends]), through the library the app uses (`core/`): its [LlamaServer]
 * client and [Translator], so that a text gets the translation `lingosmash --server` gives it, with the same
 * prompts and limits. Every request connects anew (the client reads the server's /props), so a llama-server
 * restarted with another model is noticed.
 *
 * A text's paragraphs are translated at the same time, each over a connection of its own to the least busy
 * backend, up to `lingosmash.llama-server.parallel-paragraphs` of them (by default half the slots of the
 * backends, so that one long text leaves room for others); each paragraph has the source of the ones before
 * as its background, so none waits for another's translation. The client gets them in order: the first as
 * it is written, the others when their turn comes.
 *
 * What the llama-servers have no slot for waits in line ([WaitingLine]). A paragraph whose llama-server fails before
 * the client had any of it is translated once more, by another one where there is one.
 *
 * A text that already is in the target language goes into a second language when the caller names one, as in
 * the app's window and by the same rule ([SecondLanguage]): the models give such text back word for word, so the
 * first words of a watched translation are held back until they tell ([SameLanguage]); on a copy the translation
 * stops and starts again into the second language.
 *
 * A document's texts ([translateDocument]) go the same way as a text's paragraphs, each answered when it is whole.
 */
@ApplicationScoped
class LlamaServerBackend(private val config: ServerConfig) {
    /** The model the llama-servers run. */
    class Model(val name: String, val profile: Profile)

    private val backends = Backends(config.llamaServer().url(), config.llamaServer().apiKey().orElse(null))

    /** What waits for the llama-servers' slots. */
    val line = WaitingLine({ backends.slots }, Duration.ofSeconds(config.queue().maxWaitSeconds().toLong()))

    private val requests = Executors.newVirtualThreadPerTaskExecutor()
    private val clock = Executors.newSingleThreadScheduledExecutor { Thread(it, "waiting").apply { isDaemon = true } }

    private val health = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()

    private fun LlamaServer.translationProfile(): Profile =
        profile ?: throw BackendException(
            "the server's model is not one of the translation models it knows (${Profile.ids})", detail = "the model $modelName",
        )

    /** The model of the llama-servers, asked for now (of the least busy one; the others must run the same). */
    fun model(): Model = backends.connect().use { Model(it.server.modelName, it.server.translationProfile()) }

    /** Whether a llama-server answers /health with 200: it is up and has its model loaded. */
    fun healthy(): Boolean = backends.all.any { backend ->
        try {
            val request = HttpRequest.newBuilder(URI.create(backend.url.toString().trimEnd('/') + "/health"))
                .timeout(Duration.ofSeconds(5)).build()
            health.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200
        } catch (_: IOException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    /** How many paragraphs of one text are translated at the same time, now. */
    private fun parallelParagraphs(): Int =
        config.llamaServer().parallelParagraphs().takeIf { it > 0 } ?: (backends.slots / 2).coerceAtLeast(1)

    /**
     * Translates [text] into [target]: the pieces of the translation in order as the models write them, then
     * [Piece.Done]. Cancelling the stream (the client went away) closes the llama-servers' answers, and they stop.
     *
     * [formality] is how the reader is addressed (for a model that takes it), [second] where the text goes when it
     * already is in [target]: at once when [source] says so, else when the translation's first words are the text's.
     * With [detect] and no [source], [Piece.Done] names the language the model took the text for. With [context], a
     * model that takes background reads a paragraph with the text before it; [maxTokens] limits each paragraph's
     * translation, null: from its length.
     */
    fun translate(
        text: String,
        source: Language?,
        target: Language,
        profile: Profile,
        formality: Formality? = null,
        second: Language? = null,
        detect: Boolean = false,
        context: Boolean = true,
        maxTokens: Int? = null,
    ): Multi<Piece> = stream(Piece.Waiting, isDue = line::isWaiting) { request, emitter ->
        val started = System.nanoTime()
        val paragraphs = splitParagraphs(text)
        // where a text already in the target goes: core's rule, which the window follows too
        val route = SecondLanguage(source, target, second, profile.needsSource)
        var into = route.first
        var watched = text.takeIf { route.watched }
        while (true) {
            val translated = into
            val delivered = request.pass(paragraphs.texts.size, profile, { generator, i, output: Output<String> ->
                val translator = Translator(generator, profile, source, translated, maxTokens = maxTokens, formality = formality, context = context)
                translateParagraph(translator, paragraphs.texts, i, output)
            }) { pass -> deliver(pass, paragraphs, watched, emitter) }
            when (delivered) {
                Delivered.Gone -> return@stream
                Delivered.Copied -> {
                    // the text already is in the target: once more, into the second language
                    into = route.afterCopy
                    watched = null
                }

                is Delivered.All -> {
                    // A text that came back as a copy was in the target; else the model is asked, now that
                    // the client has its translation.
                    val found = if (!detect || source != null) null else route.textWasIn(into) ?: languageOf(text, profile, request, emitter::isCancelled)
                    val seconds = (System.nanoTime() - started) / 1e9
                    emitter.emit(Piece.Done(delivered.complete, delivered.generatedTokens, seconds, into, found))
                    return@stream
                }
            }
        }
    }

    /**
     * Translates the [texts] of a document into [target], each with its formatting: an answer for each, in their
     * order. [before] are the texts before them, their background. The other wishes are those of [translate].
     */
    fun translateDocument(
        texts: List<FormattedText<Int>>,
        before: List<String>,
        source: Language?,
        target: Language,
        profile: Profile,
        formality: Formality? = null,
        context: Boolean = true,
        maxTokens: Int? = null,
    ): Multi<DocumentPiece> = stream(DocumentPiece.Waiting, isDue = { true }) { request, emitter ->
        val plain = before + texts.map { it.plain }
        request.pass(texts.size, profile, { generator, i, output: Output<FormattedTranslation<Int>> ->
            val translator = Translator(generator, profile, source, target, maxTokens = maxTokens, formality = formality, context = context)
            val translation = translator.translateFormatted(texts[i], plain, before.size + i)
            output.finish(translation.complete, translator.generatedTokens, translation)
        }) { pass ->
            for (output in pass.outputs) {
                val (translation, _) = output.await(0)
                if (emitter.isCancelled) return@pass
                output.failure?.let { if (it !is ParagraphTooLong) throw it }
                emitter.emit(DocumentPiece.Text(translation.singleOrNull(), output.generatedTokens))
            }
        }
    }

    /** A client's request while it is answered. */
    private inner class Request {
        private val running = AtomicReference<Pass<*>?>()

        /** The client went away. */
        @Volatile
        private var gone = false

        /** The thread that asks for the text's language, after the translation. */
        val asking = AtomicReference<Thread?>()

        /** Has [count] paragraphs translated ([Pass]) and gives them to [deliver]; what is left after it stops. */
        fun <T, R> pass(
            count: Int, profile: Profile, translate: (Generator, Int, Output<T>) -> Unit, deliver: (Pass<T>) -> R,
        ): R {
            val pass = Pass(this, count, profile, translate)
            running.set(pass)
            try {
                // set first, then looked at: a client that goes away in between is seen by one of the two
                if (gone) throw BackendException("cancelled")
                pass.start()
                return deliver(pass)
            } finally {
                pass.stop()
            }
        }

        fun stop() {
            gone = true
            running.get()?.stop()
            // a client that went away while its text's language is asked for gives that place in line up as well
            asking.get()?.interrupt()
        }
    }

    /**
     * The answer to one request, which [work] makes and emits: let into the line first, stopped when the client goes
     * away, and with a [sign] every few seconds while one [isDue].
     */
    private fun <T : Any> stream(sign: T, isDue: (Any) -> Boolean, work: (Request, MultiEmitter<in T>) -> Unit): Multi<T> =
        Multi.createFrom().emitter<T> { emitter ->
            val request = Request()
            val signs = clock.scheduleWithFixedDelay({ if (isDue(request)) emitter.emit(sign) }, 1, SIGN_SECONDS, TimeUnit.SECONDS)
            emitter.onTermination {
                signs.cancel(false)
                request.stop()
            }
            try {
                line.enter(request)
                work(request, emitter)
                emitter.complete()
            } catch (e: Exception) {
                val failure = if (e is Failure) BackendException("the llama-server failed during the translation", e.message) else e
                if (!emitter.isCancelled) emitter.fail(failure)
            } finally {
                signs.cancel(false)
                line.leave(request)
            }
        }.runSubscriptionOn(requests) // a thread for each that waits: Quarkus's workers would run out

    /**
     * What the model names as the language of [text], or null: a model that cannot tell, an answer that is no
     * language, or a llama-server that failed. The translation is out by then, and stays a translation.
     */
    private fun languageOf(
        text: String,
        profile: Profile,
        request: Request,
        gone: () -> Boolean,
    ): Language? {
        if (profile.languageQuestion() == null) return null
        request.asking.set(Thread.currentThread())
        return try {
            // set first, then looked at: a client that goes away in between is seen by one of the two
            if (gone()) return null
            line.turn(request, paragraph = false) { backends.connect(profile).use { LanguageQuestion(it.server, profile).ask(text) } }
        } catch (_: Exception) {
            null
        } finally {
            request.asking.set(null)
        }
    }

    /** How a [Pass] ended for the client. */
    private sealed interface Delivered {
        /** All of it was sent. */
        class All(val complete: Boolean, val generatedTokens: Int) : Delivered

        /** Nothing was sent: the translation began as a copy of the text. */
        data object Copied : Delivered

        /** The client went away. */
        data object Gone : Delivered
    }

    /**
     * Sends the pieces of [pass] to the client in order, each paragraph's as they come, the blank lines before a
     * paragraph with its first piece. With [watched], the text, the pieces are held back until the first words tell
     * whether the translation copies it; a copy is not sent.
     */
    private fun deliver(pass: Pass<String>, paragraphs: Paragraphs, watched: String?, emitter: MultiEmitter<in Piece>): Delivered {
        var undecided = watched != null
        val held = mutableListOf<String>()
        val soFar = StringBuilder()
        var generated = 0
        var complete = true
        for ((i, output) in pass.outputs.withIndex()) {
            var separator = if (i > 0) paragraphs.separators[i - 1] else ""
            var next = 0
            while (true) {
                val (pieces, done) = output.await(next)
                next += pieces.size
                for (piece in pieces) {
                    if (emitter.isCancelled) return Delivered.Gone
                    val part = separator + piece
                    separator = ""
                    if (!undecided) {
                        emitter.emit(Piece.Text(part))
                        continue
                    }
                    held += part
                    soFar.append(part)
                    when (SameLanguage.copies(watched!!, soFar.toString())) {
                        true -> return Delivered.Copied
                        false -> {
                            undecided = false
                            held.forEach { emitter.emit(Piece.Text(it)) }
                        }

                        null -> {} // too early to tell
                    }
                }
                if (done) break
            }
            output.failure?.let { throw if (it is ParagraphTooLong) tooLong(i, it) else it }
            generated += output.generatedTokens
            complete = complete && output.complete
        }
        if (undecided) {
            // a short text ended before its first words told
            if (SameLanguage.copies(watched!!, soFar.toString(), finished = true) == true) return Delivered.Copied
            held.forEach { emitter.emit(Piece.Text(it)) }
        }
        return Delivered.All(complete, generated)
    }

    /** Paragraph [i] (from 0) was too long: its number as a reader counts, and the numbers, none of its words. */
    private fun tooLong(i: Int, e: ParagraphTooLong) = RequestException(
        "paragraph ${i + 1} makes a prompt of ${e.promptTokens} tokens, too long for the model's context of " +
                "${e.contextSize}: shorten it",
    )

    /** Translates paragraph [i] of [texts] into [output], as the model writes it. */
    private fun translateParagraph(translator: Translator, texts: List<String>, i: Int, output: Output<String>) {
        val decoder = Utf8Decoder()
        fun add(piece: String) {
            if (piece.isNotEmpty()) output.add(piece)
        }
        // the translator writes the answer as UTF-8, a piece at a time, without the whitespace around it
        val pieces = object : OutputStream() {
            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(buffer: ByteArray, offset: Int, length: Int) = add(decoder.decode(buffer.copyOfRange(offset, offset + length)))
        }
        val complete = translator.translateParagraph(texts, i, pieces)
        add(decoder.finish())
        output.finish(complete, translator.generatedTokens)
    }

    /**
     * One translation of [count] paragraphs on the backends: [start] puts every paragraph to work, each with
     * [translate], which gets the model, the paragraph's number and its output; [outputs] has what each wrote so
     * far, [stop] ends it early.
     */
    private inner class Pass<T>(
        private val request: Request,
        private val count: Int,
        private val profile: Profile,
        private val translate: (Generator, Int, Output<T>) -> Unit,
    ) {
        val outputs = List(count) { Output<T>() }
        private val workers = Executors.newVirtualThreadPerTaskExecutor()
        private val leases = ConcurrentHashMap.newKeySet<Backends.Lease>()
        private val cancelled = AtomicBoolean(false)

        fun start() {
            // fair: the paragraphs get their turns in order
            val permits = Semaphore(parallelParagraphs().coerceAtMost(count), true)
            for ((i, output) in outputs.withIndex()) {
                workers.execute {
                    try {
                        permits.acquire()
                    } catch (_: InterruptedException) {
                        output.fail(BackendException("cancelled"))
                        return@execute
                    }
                    try {
                        line.turn(request) {
                            try {
                                translateParagraph(i, output)
                            } catch (e: Failure) {
                                if (e is ParagraphTooLong || cancelled.get() || !output.restart()) throw e
                                log.warnf("a paragraph is translated once more: %s", e.message)
                                translateParagraph(i, output)
                            }
                        }
                    } catch (e: Exception) {
                        output.fail(e)
                    } finally {
                        permits.release()
                    }
                }
            }
        }

        /** Closes the llama-servers' answers, which stops them, and ends what waits. */
        fun stop() {
            cancelled.set(true)
            leases.forEach { it.server.abort() }
            workers.shutdownNow()
            // paragraphs whose work never started end too, so that nothing waits for them
            outputs.forEach { it.fail(BackendException("cancelled")) }
        }

        /** Translates paragraph [i] on the least busy llama-server into [output]. */
        private fun translateParagraph(i: Int, output: Output<T>) {
            if (cancelled.get()) throw BackendException("cancelled")
            backends.connect(profile).use { lease ->
                leases += lease
                try {
                    translate(untilCancelled(lease.server), i, output)
                } finally {
                    leases -= lease
                }
            }
        }

        /** [server], where a paragraph that takes more than one answer has no next one after [stop]. */
        private fun untilCancelled(server: LlamaServer): Generator = object : Generator by server {
            override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated =
                server.generate(prompt, maxNewTokens) {
                    if (cancelled.get()) throw BackendException("cancelled")
                    onText(it)
                }
        }
    }

    private companion object {
        /** Seconds between two signs that a request still waits; clients give a silent call up after 120. */
        const val SIGN_SECONDS = 5L

        val log: Logger = Logger.getLogger(LlamaServerBackend::class.java)
    }

    /** A paragraph's translation as it comes: its pieces, then done, or a failure. */
    private class Output<T> {
        private val pieces = mutableListOf<T>()
        private var done = false

        /** Whether [await] has given pieces away: the client may have them. */
        private var read = false
        var failure: Exception? = null
            private set
        var complete = true
            private set
        var generatedTokens = 0
            private set

        private val lock = Object()

        fun add(piece: T) = synchronized(lock) {
            pieces += piece
            lock.notifyAll()
        }

        /** Forgets what was written, to write it again; false when it is too late for that. */
        fun restart(): Boolean = synchronized(lock) {
            if (read || done) return@synchronized false
            pieces.clear()
            true
        }

        /** It is done, with the [last] piece when there is one more. */
        fun finish(complete: Boolean, tokens: Int, last: T? = null) = synchronized(lock) {
            last?.let(pieces::add)
            this.complete = complete
            generatedTokens = tokens
            done = true
            lock.notifyAll()
        }

        fun fail(e: Exception) = synchronized(lock) {
            if (done) return@synchronized
            failure = e
            done = true
            lock.notifyAll()
        }

        /** The pieces from [from] on, waiting until there is one or the paragraph is done; and whether it is. */
        fun await(from: Int): Pair<List<T>, Boolean> = synchronized(lock) {
            while (pieces.size <= from && !done) lock.wait()
            if (pieces.size > from) read = true
            pieces.subList(from, pieces.size).toList() to (done && pieces.size >= from)
        }
    }
}
