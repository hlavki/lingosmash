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

/** Something the llama-server did not do: unreachable, an error, a model that is not a translation model. */
class BackendException(message: String) : RuntimeException(message)

/** A piece of a translation as it is made; the last one has [done]. */
sealed interface Piece {
    data class Text(val text: String) : Piece

    data class Done(val complete: Boolean, val generatedTokens: Int, val seconds: Double) : Piece
}

/**
 * The llama-server that translates, through the library the app uses (`core/`): its [LlamaServer] client and
 * [Translator], so that a text gets the translation `lingosmash --server` gives it, paragraph by paragraph,
 * with the same prompts and limits. Every call connects anew (the client reads the server's /props), so a
 * llama-server restarted with another model is noticed, and calls do not share the answer being read.
 */
@ApplicationScoped
class LlamaServerBackend(private val config: ServerConfig) {
    /** The model the llama-server runs. */
    class Model(val name: String, val profile: Profile)

    private val health = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build()

    private fun connect(): LlamaServer = try {
        LlamaServer(config.llamaServer().url().toString(), config.llamaServer().apiKey().orElse(null))
    } catch (e: Failure) {
        throw BackendException(e.message.orEmpty())
    }

    private fun LlamaServer.translationProfile(): Profile =
        profile ?: throw BackendException("the llama-server's model $modelName is not one of the known translation models (${Profile.ids})")

    /** The llama-server's model, asked for now. */
    fun model(): Model = connect().use { Model(it.modelName, it.translationProfile()) }

    /** Whether the llama-server answers /health with 200: it is up and has its model loaded. */
    fun healthy(): Boolean = try {
        val request = HttpRequest.newBuilder(URI.create(config.llamaServer().url().toString().trimEnd('/') + "/health"))
            .timeout(Duration.ofSeconds(5)).build()
        health.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200
    } catch (_: IOException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    /**
     * Translates [text] into [target]: the pieces of the translation as the model writes them, then [Piece.Done].
     * Made on a worker thread; cancelling the stream (the client went away) closes the llama-server's answer,
     * and it stops.
     */
    fun translate(text: String, source: Language?, target: Language): Multi<Piece> = Multi.createFrom().emitter<Piece> { emitter ->
        val started = System.nanoTime()
        try {
            connect().use { server ->
                emitter.onTermination { server.abort() }
                val translator = Translator(server, server.translationProfile(), source, target, context = true)
                val decoder = Utf8Decoder()
                // Line breaks wait for the text after them: the translator ends its output with one (for a
                // terminal), which a client does not want; the blank lines between paragraphs go out with
                // the next paragraph.
                var breaks = ""
                fun send(text: String) {
                    val content = text.trimEnd('\n')
                    if (content.isEmpty()) {
                        breaks += text
                        return
                    }
                    emitter.emit(Piece.Text(breaks + content))
                    breaks = text.substring(content.length)
                }
                // the translator writes the answer as UTF-8, a piece at a time
                val pieces = object : OutputStream() {
                    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

                    override fun write(buffer: ByteArray, offset: Int, length: Int) {
                        if (emitter.isCancelled) throw IOException("the client went away")
                        send(decoder.decode(buffer.copyOfRange(offset, offset + length)))
                    }
                }
                val complete = translator.translateParagraphs(text, pieces)
                send(decoder.finish())
                emitter.emit(Piece.Done(complete, translator.generatedTokens, (System.nanoTime() - started) / 1e9))
                emitter.complete()
            }
        } catch (e: Exception) {
            if (!emitter.isCancelled) emitter.fail(if (e is Failure) BackendException(e.message.orEmpty()) else e)
        }
    }.runSubscriptionOn(Infrastructure.getDefaultWorkerPool())
}
