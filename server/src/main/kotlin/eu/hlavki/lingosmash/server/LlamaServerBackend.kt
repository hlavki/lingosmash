package eu.hlavki.lingosmash.server

import io.smallrye.mutiny.Multi
import io.smallrye.mutiny.infrastructure.Infrastructure
import io.vertx.core.json.DecodeException
import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/** Something the llama-server did not do: unreachable, an error, a model the server does not know. */
class BackendException(message: String) : RuntimeException(message)

/** A piece of a translation as it is made; the last one has [done]. */
sealed interface Piece {
    data class Text(val text: String) : Piece

    data class Done(val complete: Boolean, val generatedTokens: Int, val seconds: Double) : Piece
}

/**
 * The llama-server that translates. It is asked as the app asks it: the prompt as tokens, the text tokenized
 * without special tokens (a text cannot pose as the model's own markers), then a greedy completion, streamed.
 */
@ApplicationScoped
class LlamaServerBackend(private val config: ServerConfig) {
    /** The model the server runs, read from /props once. */
    class Model(val name: String, val prompts: Prompts, val contextSize: Int)

    // HTTP/1.1: llama-server speaks nothing else
    private val client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10)).build()

    @Volatile
    private var model: Model? = null

    private val base: URI get() = config.llamaServer().url().let { if (it.path.endsWith("/")) it else URI.create("$it/") }

    /** The server's model: asked for once, then kept (a llama-server serves one model for its lifetime). */
    fun model(): Model = model ?: synchronized(this) {
        model ?: readModel().also { model = it }
    }

    private fun readModel(): Model {
        val props = json(send(request("props").GET().timeout(Duration.ofSeconds(30)).build()).body().readAllBytes())
        val template = props.getString("chat_template")
        val prompts = Prompts.detect(template) ?: throw BackendException("the llama-server's model is not one of the known translation models")
        val name = (props.getString("model_path") ?: props.getString("model_alias") ?: "").substringAfterLast('/').ifEmpty { "(unnamed model)" }
        val contextSize = props.getJsonObject("default_generation_settings")?.getInteger("n_ctx") ?: 0
        if (contextSize <= 0) throw BackendException("the llama-server does not tell its context size")
        return Model(name, prompts, contextSize)
    }

    /** Whether the llama-server answers /health with 200: it is up and has its model loaded. */
    fun healthy(): Boolean = try {
        client.send(request("health").GET().timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 200
    } catch (_: IOException) {
        false
    }

    /**
     * Translates [text] into [target]: the pieces of the translation as the model writes them, then [Piece.Done].
     * Read on a worker thread; cancelling the stream (the client went away) closes the connection, and the
     * llama-server stops the answer.
     */
    fun translate(text: String, source: Language?, target: Language): Multi<Piece> = Multi.createFrom().emitter<Piece> { emitter ->
        val started = System.nanoTime()
        var answer: InputStream? = null
        emitter.onTermination { answer?.close() }
        try {
            val model = model()
            val textTokens = tokenize(text, parseSpecial = false)
            val prompt = tokenize(model.prompts.prefix(source, target), parseSpecial = true) + textTokens +
                tokenize(model.prompts.suffix, parseSpecial = true)
            if (prompt.size + 16 > model.contextSize) {
                throw BackendException("the text makes a prompt of ${prompt.size} tokens, too long for the context of ${model.contextSize}")
            }
            // a translation can take several times its source's tokens: 8 times, as the app allows
            val limit = minOf(config.llamaServer().maxTokens(), maxOf(128, 8 * textTokens.size), model.contextSize - prompt.size)
            val body = JsonObject()
                .put("prompt", JsonArray(prompt))
                .put("n_predict", limit)
                .put("stream", true)
                // greedy, as the app: the same text gives the same translation
                .put("temperature", 0)
                .put("top_k", 1)
                .put("repeat_penalty", 1.0)
                .put("cache_prompt", false)
            val stream = send(post("completion", body).timeout(Duration.ofMinutes(10)).build()).body()
            answer = stream
            stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    if (emitter.isCancelled) return@useLines
                    if (line.startsWith("error:")) throw BackendException("the llama-server: ${line.removePrefix("error:").trim().take(200)}")
                    if (!line.startsWith("data:")) continue
                    val event = json(line.removePrefix("data:").trim().toByteArray())
                    event.getJsonObject("error")?.let { throw BackendException("the llama-server: ${it.getString("message", it.encode()).take(200)}") }
                    val piece = event.getString("content", "")
                    if (piece.isNotEmpty()) emitter.emit(Piece.Text(piece))
                    if (event.getBoolean("stop", false)) {
                        emitter.emit(Piece.Done(event.getString("stop_type") != "limit", event.getInteger("tokens_predicted", 0), (System.nanoTime() - started) / 1e9))
                        emitter.complete()
                        return@useLines
                    }
                }
                if (!emitter.isCancelled) throw BackendException("the llama-server ended its answer without finishing it")
            }
        } catch (e: IOException) {
            if (!emitter.isCancelled) emitter.fail(BackendException("the connection to the llama-server broke: ${e.message}"))
        } catch (e: Exception) {
            if (!emitter.isCancelled) emitter.fail(e)
        }
    }.runSubscriptionOn(Infrastructure.getDefaultWorkerPool())

    private fun tokenize(text: String, parseSpecial: Boolean): List<Int> {
        val body = JsonObject().put("content", text).put("add_special", false).put("parse_special", parseSpecial)
        val answer = json(send(post("tokenize", body).timeout(Duration.ofMinutes(2)).build()).body().readAllBytes())
        val tokens = answer.getJsonArray("tokens") ?: throw BackendException("the llama-server answered /tokenize without tokens")
        return List(tokens.size()) { tokens.getInteger(it) }
    }

    private fun request(path: String): HttpRequest.Builder = HttpRequest.newBuilder(base.resolve(path)).apply {
        config.llamaServer().apiKey().ifPresent { header("Authorization", "Bearer $it") }
    }

    private fun post(path: String, body: JsonObject) =
        request(path).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.encode()))

    private fun send(request: HttpRequest): HttpResponse<InputStream> {
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        } catch (e: IOException) {
            throw BackendException("cannot reach the llama-server at ${config.llamaServer().url()}: ${e.message ?: e.javaClass.simpleName}")
        }
        if (response.statusCode() != 200) {
            val message = response.body().use { it.readNBytes(300).toString(Charsets.UTF_8) }
            throw BackendException("the llama-server answered ${request.uri().path} with HTTP ${response.statusCode()}: $message")
        }
        return response
    }

    private fun json(bytes: ByteArray): JsonObject = try {
        JsonObject(String(bytes, Charsets.UTF_8))
    } catch (e: DecodeException) {
        throw BackendException("the llama-server sent something else than JSON: ${e.message?.take(100)}")
    }
}
