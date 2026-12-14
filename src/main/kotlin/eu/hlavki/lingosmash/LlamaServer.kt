package eu.hlavki.lingosmash

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.URI
import java.net.URISyntaxException
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.time.Duration

/**
 * A llama-server of llama.cpp (`llama-server -m MODEL --port 8080`) that holds the model in place of this
 * process: on a bigger computer, for one too small for the model. lingosmash sends it the prompts it would
 * give llama.cpp here, as tokens (POST /tokenize, then POST /completion, streamed and greedy), so the
 * server's chat formatting plays no part and the translation is the one the model gives here.
 *
 * Connecting reads the server's /props: its model's chat template tells the [profile]. [apiKey] is the
 * server's `--api-key`, sent as a bearer token.
 */
class LlamaServer(url: String, private val apiKey: String? = null) : Generator, AutoCloseable {
    /** The server's address, ending with "/"; a path in it (behind a reverse proxy) is kept. */
    val url: URI = parse(url)

    // HTTP/1.1: llama-server speaks nothing else, and the client's attempt to upgrade would only cost time.
    private val client = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    private val props: JSONObject = json(send(request("props").GET().timeout(Duration.ofSeconds(30)).build()))

    /** The model file on the server, e.g. /models/Hy-MT3-7B-IQ2.gguf. */
    val modelPath: String = props.optString("model_path").ifEmpty { props.optString("model_alias") }

    /** The model's file name, for messages and the window's status line. */
    val modelName: String = modelPath.substringAfterLast('/').substringAfterLast('\\').ifEmpty { "(unnamed model)" }

    /** llama.cpp's build of the server, e.g. "b12977-1579b0254". */
    val build: String = props.optString("build_info").ifEmpty { "unknown" }

    val chatTemplate: String? = props.optString("chat_template").ifEmpty { null }

    /** The prompt profile of the server's model, or null when it is not a supported model. */
    val profile: Profile? = Profile.detect(chatTemplate)

    /** The context of one request: the server's -c divided among its slots (-np). */
    override val contextSize: Int = props.optJSONObject("default_generation_settings")?.optInt("n_ctx", 0)
        ?.takeIf { it > 0 } ?: throw Failure("the llama-server at $url does not tell its context size (/props has no n_ctx)")

    override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray {
        val body = JSONObject().put("content", text).put("add_special", addSpecial).put("parse_special", parseSpecial)
        val tokens = try {
            json(send(post("tokenize", body).timeout(Duration.ofMinutes(2)).build())).getJSONArray("tokens")
        } catch (e: JSONException) {
            throw Failure("the llama-server at $url answered /tokenize with something else than tokens: ${e.message}")
        }
        return IntArray(tokens.length()) { tokens.getInt(it) }
    }

    override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
        val body = JSONObject()
            .put("prompt", JSONArray().also { array -> prompt.forEach { array.put(it) } })
            .put("n_predict", maxNewTokens)
            .put("stream", true)
            // greedy, as here: the most likely token every time, nothing that changes it
            .put("temperature", 0)
            .put("top_k", 1)
            .put("repeat_penalty", 1.0)
            .put("cache_prompt", true)
        // The time to the first piece: a long prompt on a slow server takes a while.
        val response = send(post("completion", body).timeout(Duration.ofMinutes(10)).build())
        // Closing the stream early (onText throws: the window's text has changed) drops the connection,
        // and the server stops this answer.
        response.body().use { stream ->
            val lines = stream.bufferedReader(Charsets.UTF_8)
            while (true) {
                val line = try {
                    lines.readLine()
                } catch (e: IOException) {
                    throw Failure("the connection to the llama-server at $url broke: ${e.message ?: e}")
                } ?: throw Failure("the llama-server at $url ended its answer without finishing it")
                // Server-sent events: "data: {json}" lines; an error after the start comes as "error: {json}".
                if (line.startsWith("error:")) throw Failure("the llama-server at $url: ${errorMessage(line.removePrefix("error:"))}")
                if (!line.startsWith("data:")) continue
                val event = try {
                    JSONObject(line.removePrefix("data:").trim())
                } catch (e: JSONException) {
                    throw Failure("the llama-server at $url sent something else than an answer: ${line.take(100)}")
                }
                event.optJSONObject("error")?.let { throw Failure("the llama-server at $url: ${it.optString("message", it.toString())}") }
                val text = event.optString("content")
                if (text.isNotEmpty()) onText(text)
                if (event.optBoolean("stop")) {
                    // "eos" when the model ended the answer, "limit" at n_predict, "word" at a stop word
                    return Generated(event.optInt("tokens_predicted", 0), event.optString("stop_type") != "limit")
                }
            }
        }
    }

    override fun close() = client.shutdownNow()

    private fun request(path: String): HttpRequest.Builder =
        HttpRequest.newBuilder(url.resolve(path)).apply { apiKey?.let { header("Authorization", "Bearer $it") } }

    private fun post(path: String, body: JSONObject): HttpRequest.Builder =
        request(path).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()))

    /** Sends [request]; an answer other than 200 is a [Failure] with the server's own message. */
    private fun send(request: HttpRequest): HttpResponse<InputStream> {
        val response = try {
            client.send(request, HttpResponse.BodyHandlers.ofInputStream())
        } catch (e: ConnectException) {
            throw Failure("cannot reach the llama-server at $url: ${e.message ?: "connection refused"}")
        } catch (_: HttpTimeoutException) {
            throw Failure("the llama-server at $url did not answer in time")
        } catch (e: IOException) {
            throw Failure("the llama-server at $url: ${e.message ?: e}")
        }
        val status = response.statusCode()
        if (status == 200) return response
        val body = response.body().use { it.readNBytes(4096).toString(Charsets.UTF_8) }
        throw Failure(
            when (status) {
                401, 403 -> "the llama-server at $url refuses the request ($status): give its API key in \$LINGOSMASH_SERVER_KEY"
                404 -> "the server at $url has no ${request.uri().path}: is it a llama-server of llama.cpp?"
                else -> "the llama-server at $url answered $status: ${errorMessage(body)}"
            },
        )
    }

    private fun json(response: HttpResponse<InputStream>): JSONObject {
        val text = response.body().use { it.readAllBytes().toString(Charsets.UTF_8) }
        return try {
            JSONObject(text)
        } catch (_: JSONException) {
            throw Failure("the server at $url answered ${response.uri().path} with something else than JSON: is it a llama-server?")
        }
    }

    companion object {
        /** The URL of `--server`, else `$LINGOSMASH_SERVER` when no model is given; null: no server. */
        fun urlOf(server: String?, model: String?, env: Map<String, String> = System.getenv()): String? {
            if (server != null && model != null) throw usageError("--server and --model exclude each other: the server has its model")
            return server ?: env["LINGOSMASH_SERVER"]?.takeIf { model == null && it.isNotBlank() }
        }

        /** The server's API key: `$LINGOSMASH_SERVER_KEY`, not an option, so that it is not in the process list. */
        fun keyOf(env: Map<String, String> = System.getenv()): String? = env["LINGOSMASH_SERVER_KEY"]?.takeIf { it.isNotBlank() }

        internal fun parse(url: String): URI {
            val uri = try {
                URI(url.trim())
            } catch (_: URISyntaxException) {
                null
            }
            if (uri == null || uri.scheme !in setOf("http", "https") || uri.host == null) {
                throw usageError("--server needs a URL such as http://host:8080, not \"$url\"")
            }
            // A URL of the server's OpenAI-compatible API ends in /v1; the endpoints used here are one level up.
            val path = uri.path.orEmpty().trimEnd('/').removeSuffix("/v1")
            return URI(uri.scheme, null, uri.host, uri.port, "$path/", null, null)
        }

        private fun errorMessage(body: String): String = try {
            JSONObject(body.trim()).let { it.optJSONObject("error")?.optString("message") ?: it.toString() }
        } catch (_: JSONException) {
            body.trim().take(200)
        }
    }
}
