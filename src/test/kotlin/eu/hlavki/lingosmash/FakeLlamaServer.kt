package eu.hlavki.lingosmash

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

/**
 * A stand-in for llama-server on localhost, with its endpoints as llama-server b12977 answers them (the
 * format was read from the real one): /props, /tokenize and a streamed /completion.
 *
 * Its tokenizer gives every character its code point; add_special puts [BOS] in front, and parse_special
 * turns "<|extra_0|>" into [MARKER]. /completion streams [answer] piece by piece.
 */
class FakeLlamaServer(
    var chatTemplate: String = "{{ messages }}<|extra_0|>",
    var contextSize: Int = 4096,
    var answer: List<String> = listOf("Dobré", " ráno"),
    /** "eos", or "limit" when the answer stops at n_predict */
    var stopType: String = "eos",
    /** a pause before every piece, in milliseconds */
    var pieceDelay: Long = 0,
    /** the API key the server wants, as llama-server --api-key */
    var apiKey: String? = null,
) : AutoCloseable {
    class Call(val path: String, val authorization: String?, val body: JSONObject?)

    val calls = CopyOnWriteArrayList<Call>()

    /** Counted down when a client went away in the middle of an answer. */
    val brokenOff = CountDownLatch(1)

    /** Replaces an endpoint's answer: status and body. */
    val overrides = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, String>>()

    /** Whether /completion ends with an "error:" event in place of its end. */
    @Volatile
    var failInStream = false

    /** Whether /completion just stops after its pieces, without the event that ends an answer. */
    @Volatile
    var endWithoutStop = false

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = Executors.newCachedThreadPool()
        createContext("/") { exchange -> exchange.use(::handle) }
        start()
    }

    val url: String get() = "http://127.0.0.1:${server.address.port}"

    private fun handle(exchange: HttpExchange) {
        val path = exchange.requestURI.path
        val body = exchange.requestBody.readAllBytes().toString(Charsets.UTF_8).takeIf { it.isNotEmpty() }?.let(::JSONObject)
        calls += Call(path, exchange.requestHeaders.getFirst("Authorization"), body)
        if (apiKey != null && exchange.requestHeaders.getFirst("Authorization") != "Bearer $apiKey") {
            return send(exchange, 401, """{"error":{"code":401,"message":"Invalid API Key","type":"authentication_error"}}""")
        }
        overrides[path]?.let { (status, text) -> return send(exchange, status, text) }
        when (path) {
            "/props" -> send(exchange, 200, props().toString())
            "/tokenize" -> send(exchange, 200, JSONObject().put("tokens", JSONArray(tokenize(body!!).toList())).toString())
            "/completion" -> stream(exchange, body!!)
            else -> send(exchange, 404, """{"error":{"code":404,"message":"File Not Found","type":"not_found_error"}}""")
        }
    }

    private fun props() = JSONObject()
        .put("model_path", "/models/Hy-MT3-7B-IQ2.gguf")
        .put("build_info", "b12977-1579b0254")
        .put("chat_template", chatTemplate)
        .put("total_slots", 1)
        .put("default_generation_settings", JSONObject().put("n_ctx", contextSize).put("params", JSONObject()))

    private fun tokenize(request: JSONObject): IntArray {
        var text = request.getString("content")
        val tokens = mutableListOf<Int>()
        if (request.optBoolean("add_special")) tokens += BOS
        while (text.isNotEmpty()) {
            if (request.optBoolean("parse_special", true) && text.startsWith("<|extra_0|>")) {
                tokens += MARKER
                text = text.removePrefix("<|extra_0|>")
            } else {
                tokens += text.codePointAt(0)
                text = text.substring(Character.charCount(text.codePointAt(0)))
            }
        }
        return tokens.toIntArray()
    }

    private fun stream(exchange: HttpExchange, request: JSONObject) {
        exchange.responseHeaders.add("Content-Type", "text/event-stream")
        exchange.sendResponseHeaders(200, 0)
        val out = exchange.responseBody
        try {
            for ((i, piece) in answer.withIndex()) {
                Thread.sleep(pieceDelay)
                val event = JSONObject().put("index", 0).put("content", piece).put("tokens", JSONArray(listOf(1000 + i)))
                    .put("stop", false).put("id_slot", -1).put("tokens_predicted", i + 1)
                out.write("data: $event\n\n".toByteArray())
                out.flush()
            }
            if (endWithoutStop) {
                return
            } else if (failInStream) {
                out.write("error: {\"code\":500,\"message\":\"the slot was lost\",\"type\":\"server_error\"}\n\n".toByteArray())
            } else {
                val end = JSONObject().put("index", 0).put("content", "").put("stop", true).put("stop_type", stopType)
                    .put("tokens_predicted", minOf(answer.size, request.getInt("n_predict")))
                    .put("timings", JSONObject().put("predicted_n", answer.size))
                out.write("data: $end\n\n".toByteArray())
            }
            out.flush()
        } catch (_: IOException) {
            brokenOff.countDown()
        }
    }

    private fun send(exchange: HttpExchange, status: Int, text: String) {
        val bytes = text.toByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.write(bytes)
    }

    override fun close() = server.stop(0)

    companion object {
        const val BOS = 1
        const val MARKER = 2
    }
}
