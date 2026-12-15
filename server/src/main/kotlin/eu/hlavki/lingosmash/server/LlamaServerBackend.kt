package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.Translator
import eu.hlavki.lingosmash.Utf8Decoder
import io.smallrye.mutiny.Multi
import io.smallrye.mutiny.infrastructure.Infrastructure
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException
import java.io.OutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.Semaphore
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import eu.hlavki.lingosmash.splitParagraphs

/** Something the llama-server did not do: unreachable, an error, a model that is not a translation model. */
class BackendException(message: String) : RuntimeException(message)

/** A piece of a translation as it is made; the last one has [done]. */
sealed interface Piece {
    data class Text(val text: String) : Piece

    data class Done(val complete: Boolean, val generatedTokens: Int, val seconds: Double) : Piece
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
 */
@ApplicationScoped
class LlamaServerBackend(private val config: ServerConfig) {
    /** The model the llama-servers run. */
    class Model(val name: String, val profile: Profile)

    private val backends = Backends(config.llamaServer().url(), config.llamaServer().apiKey().orElse(null))

    private val health = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()

    private fun LlamaServer.translationProfile(): Profile =
        profile ?: throw BackendException("the llama-server's model $modelName is not one of the known translation models (${Profile.ids})")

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
     */
    fun translate(text: String, source: Language?, target: Language, profile: Profile): Multi<Piece> =
        Multi.createFrom().emitter<Piece> { emitter ->
            val started = System.nanoTime()
            val paragraphs = splitParagraphs(text)
            val outputs = List(paragraphs.texts.size) { Output() }
            val workers = Executors.newVirtualThreadPerTaskExecutor()
            val leases = ConcurrentHashMap.newKeySet<Backends.Lease>()
            val cancelled = AtomicBoolean(false)
            fun stop() {
                cancelled.set(true)
                leases.forEach { it.server.abort() }
                workers.shutdownNow()
                // paragraphs whose work never started end too, so that nothing waits for them
                outputs.forEach { it.fail(BackendException("cancelled")) }
            }
            emitter.onTermination(::stop)
            try {
                // fair: the paragraphs get their turns in order
                val permits = Semaphore(parallelParagraphs().coerceAtMost(paragraphs.texts.size), true)
                for ((i, output) in outputs.withIndex()) {
                    workers.execute {
                        try {
                            permits.acquire()
                        } catch (_: InterruptedException) {
                            output.fail(BackendException("cancelled"))
                            return@execute
                        }
                        try {
                            if (cancelled.get()) throw BackendException("cancelled")
                            backends.connect(profile).use { lease ->
                                leases += lease
                                try {
                                    translateParagraph(lease.server, profile, source, target, paragraphs.texts, i, output, cancelled)
                                } finally {
                                    leases -= lease
                                }
                            }
                        } catch (e: Exception) {
                            output.fail(e)
                        } finally {
                            permits.release()
                        }
                    }
                }
                // in order: each paragraph's pieces as they come, the blank lines before it with its first piece
                var generated = 0
                var complete = true
                for ((i, output) in outputs.withIndex()) {
                    var separator = if (i > 0) paragraphs.separators[i - 1] else ""
                    var next = 0
                    while (true) {
                        val (pieces, done) = output.await(next)
                        next += pieces.size
                        for (piece in pieces) {
                            if (emitter.isCancelled) return@emitter
                            emitter.emit(Piece.Text(separator + piece))
                            separator = ""
                        }
                        if (done) break
                    }
                    output.failure?.let { throw it }
                    generated += output.generatedTokens
                    complete = complete && output.complete
                }
                emitter.emit(Piece.Done(complete, generated, (System.nanoTime() - started) / 1e9))
                emitter.complete()
            } catch (e: Exception) {
                stop()
                if (!emitter.isCancelled) emitter.fail(if (e is Failure) BackendException(e.message.orEmpty()) else e)
            } finally {
                workers.shutdown()
            }
        }.runSubscriptionOn(Infrastructure.getDefaultWorkerPool())

    /** Translates paragraph [i] of [texts] over [server] into [output]. */
    private fun translateParagraph(
        server: LlamaServer,
        profile: Profile,
        source: Language?,
        target: Language,
        texts: List<String>,
        i: Int,
        output: Output,
        cancelled: AtomicBoolean,
    ) {
        val translator = Translator(server, profile, source, target, context = true)
        val decoder = Utf8Decoder()
        // the translator writes the answer as UTF-8, a piece at a time, without the whitespace around it
        val pieces = object : OutputStream() {
            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                if (cancelled.get()) throw IOException("the client went away")
                output.add(decoder.decode(buffer.copyOfRange(offset, offset + length)))
            }
        }
        val complete = translator.translateParagraph(texts, i, pieces)
        output.add(decoder.finish())
        output.finish(complete, translator.generatedTokens)
    }

    /** A paragraph's translation as it comes: its pieces, then done, or a failure. */
    private class Output {
        private val pieces = mutableListOf<String>()
        private var done = false
        var failure: Exception? = null
            private set
        var complete = true
            private set
        var generatedTokens = 0
            private set

        private val lock = Object()

        fun add(piece: String) {
            if (piece.isEmpty()) return
            synchronized(lock) {
                pieces += piece
                lock.notifyAll()
            }
        }

        fun finish(complete: Boolean, tokens: Int) = synchronized(lock) {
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
        fun await(from: Int): Pair<List<String>, Boolean> = synchronized(lock) {
            while (pieces.size <= from && !done) lock.wait()
            pieces.subList(from, pieces.size).toList() to (done && pieces.size >= from)
        }
    }
}
