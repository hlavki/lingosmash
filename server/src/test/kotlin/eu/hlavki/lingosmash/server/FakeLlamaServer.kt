package eu.hlavki.lingosmash.server

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager
import java.net.InetSocketAddress

/**
 * A llama-server for the tests, with a "model" of Hy-MT3 7B's chat template. Its tokens are code points:
 * positive for text tokenized as plain text, negative for text tokenized with special tokens, so that its
 * answer can tell the two apart. It "translates" by naming the target language of the instruction (from
 * the special part) before the plain text: "[German] Good morning"; a style it is asked for and the language
 * of the text that its background tells are named too: "[German formal from Slovak] Dobré ráno". A text that
 * says which language it is in ("German: Guten Morgen") is given back unchanged when that is the target, as the
 * real models give back text that already is in the target. Asked which language a text is in, it names the
 * one the text says, else English. A text with "fail" in it gets an error in the middle of the answer. A paragraph
 * that asks "What came before?" is answered with the background it was given, "before: nothing" without one. An
 * answer longer than the request's n_predict, a word a token, stops there, as llama-server's does.
 *
 * Its JSON is its own few lines: it runs beside Quarkus, where Vert.x's JSON cannot load.
 */
open class FakeLlamaServer(
    /** Its slots, as its /props tells them. */
    private val slots: Int = 1,
    /** A pause before each word of an answer, so that answers overlap. */
    private val pausePerWord: Long = 0,
) : QuarkusTestResourceLifecycleManager {
    private lateinit var server: HttpServer

    /** Answers being written now, the most there were at once, and all there were. */
    val active = java.util.concurrent.atomic.AtomicInteger()
    val mostActive = java.util.concurrent.atomic.AtomicInteger()
    val answers = java.util.concurrent.atomic.AtomicInteger()

    /** So many of the next answers fail before their first word. */
    val failures = java.util.concurrent.atomic.AtomicInteger()

    /** Where it listens, once started. */
    val url: String get() = "http://127.0.0.1:${server.address.port}"

    override fun start(): Map<String, String> {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        // answers at the same time, as llama-server's slots do
        server.executor = java.util.concurrent.Executors.newCachedThreadPool()
        context("/health") { it.reply("""{"status":"ok"}""") }
        context("/props") {
            it.reply(
                """{"model_path":"/models/Hy-MT3-7B-IQ2.gguf",""" +
                        """"chat_template":${quote("{{ bos_token }}{% for m in messages %}{{ m.content }}<|extra_0|>{% endfor %}")},""" +
                        """"total_slots":$slots,"default_generation_settings":{"n_ctx":4096}}""",
            )
        }
        context("/tokenize") { exchange ->
            val request = exchange.requestBody.readAllBytes().toString(Charsets.UTF_8)
            val sign = if (Regex("\"parse_special\"\\s*:\\s*true").containsMatchIn(request)) -1 else 1
            val tokens = stringField(request, "content").codePoints().toArray().map { sign * it }
            exchange.reply("""{"tokens":[${tokens.joinToString(",")}]}""")
        }
        context("/completion") { exchange ->
            val request = exchange.requestBody.readAllBytes().toString(Charsets.UTF_8)
            val prompt = Regex("\"prompt\"\\s*:\\s*\\[([^\\]]*)]").find(request)!!.groupValues[1]
                .split(',').filter { it.isNotBlank() }.map { it.trim().toInt() }
            val special = String(prompt.filter { it < 0 }.map { -it }.toIntArray(), 0, prompt.count { it < 0 })
            // the text is the last run of the user's tokens: a background (the paragraph before) comes earlier
            val runs = mutableListOf(mutableListOf<Int>())
            for (id in prompt) if (id > 0) runs.last().add(id) else if (runs.last().isNotEmpty()) runs.add(mutableListOf())
            val last = runs.lastOrNull { it.isNotEmpty() }.orEmpty().toIntArray()
            val text = String(last, 0, last.size)
            val language = Regex("into ([A-Za-z ]+?)[.,] ").find(special)?.groupValues?.get(1) ?: "?"
            val background = runs.filter { it.isNotEmpty() }.dropLast(1).joinToString("\n") { String(it.toIntArray(), 0, it.size) }
            val from = Regex("The source text is in ([A-Za-z ]+)\\.").find(background)?.groupValues?.get(1)
            val style = Regex("conform to \\[([a-z]+)]").find(special)?.groupValues?.get(1)
            val translated = "[$language${style?.let { " $it" }.orEmpty()}${from?.let { " from $it" }.orEmpty()}] $text"
            val named = Regex("^([A-Z][a-z]+): ").find(text)?.groupValues?.get(1) ?: "English"
            val before = background.replace(Regex("\\s*The source text is in [A-Za-z ]+\\."), "").trim().ifEmpty { "nothing" }
            val answer = when {
                "What language is" in special -> listOf(named)
                text == "What came before?" -> "before: $before".split(" ")
                text.startsWith("$language: ") -> text.split(" ")
                else -> translated.split(" ")
            }
            val limit = Regex("\"n_predict\"\\s*:\\s*(\\d+)").find(request)?.groupValues?.get(1)?.toInt() ?: Int.MAX_VALUE
            val words = answer.take(limit)
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            answers.incrementAndGet()
            mostActive.accumulateAndGet(active.incrementAndGet(), ::maxOf)
            try {
                exchange.responseBody.bufferedWriter().use { out ->
                    if (failures.getAndUpdate { (it - 1).coerceAtLeast(0) } > 0) {
                        out.write("error: {\"code\":500,\"message\":\"the model fell over\"}\n\n")
                        return@use
                    }
                    words.forEachIndexed { i, word ->
                        if (pausePerWord > 0) Thread.sleep(pausePerWord)
                        if (i == 2 && "fail" in text) {
                            out.write("error: {\"code\":500,\"message\":\"the model fell over\"}\n\n")
                            return@use
                        }
                        out.write("data: {\"content\":${quote(if (i == 0) word else " $word")},\"stop\":false}\n\n")
                        out.flush()
                    }
                    val stop = if (words.size < answer.size) "limit" else "eos"
                    out.write("data: {\"content\":\"\",\"stop\":true,\"stop_type\":\"$stop\",\"tokens_predicted\":${words.size}}\n\n")
                }
            } catch (_: java.io.IOException) {
                // the client went away: as llama-server, stop the answer
            } finally {
                active.decrementAndGet()
            }
        }
        server.start()
        return mapOf("lingosmash.llama-server.url" to "http://127.0.0.1:${server.address.port}")
    }

    override fun stop() {
        server.stop(0)
    }

    /** A handler whose failure is printed: HttpServer would only drop the connection. */
    private fun context(path: String, handler: (HttpExchange) -> Unit) {
        server.createContext(path) { exchange ->
            try {
                handler(exchange)
            } catch (e: Throwable) {
                System.err.println("fake llama-server: $path failed: $e")
                e.printStackTrace()
                throw e
            }
        }
    }

    private fun HttpExchange.reply(json: String) {
        val bytes = json.toByteArray()
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private companion object {
        fun quote(s: String): String = buildString {
            append('"')
            for (c in s) {
                when {
                    c == '"' -> append("\\\"")
                    c == '\\' -> append("\\\\")
                    c == '\n' -> append("\\n")
                    c < ' ' -> append("\\u%04x".format(c.code))
                    else -> append(c)
                }
            }
            append('"')
        }

        /** The string value of [name] in a JSON object, with its escapes undone. */
        fun stringField(json: String, name: String): String {
            var i = Regex("\"$name\"\\s*:\\s*\"").find(json)!!.range.last + 1
            val out = StringBuilder()
            while (json[i] != '"') {
                if (json[i] == '\\') {
                    when (val e = json[i + 1]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000c')
                        'u' -> {
                            out.append(json.substring(i + 2, i + 6).toInt(16).toChar())
                            i += 4
                        }

                        else -> out.append(e)
                    }
                    i += 2
                } else {
                    out.append(json[i++])
                }
            }
            return out.toString()
        }
    }
}
