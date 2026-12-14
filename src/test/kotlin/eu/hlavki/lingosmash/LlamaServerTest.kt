package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The llama-server client against [FakeLlamaServer]: what it sends, what it makes of the answers. */
class LlamaServerTest {
    private val fake = FakeLlamaServer()

    @AfterTest
    fun stop() = fake.close()

    @Test
    fun `it reads the model, the context and the profile from props`() {
        LlamaServer(fake.url).use { server ->
            assertEquals("Hy-MT3-7B-IQ2.gguf", server.modelName)
            assertEquals("b12977-1579b0254", server.build)
            assertEquals(4096, server.contextSize)
            assertEquals(Profile.HYMT3_7B, server.profile)
        }
        fake.chatTemplate = "{{ something else }}"
        LlamaServer(fake.url).use { assertNull(it.profile) }
    }

    @Test
    fun `the translator sends the three parts of the prompt as llama-cpp gets them here`() {
        LlamaServer(fake.url).use { server ->
            val translator = Translator(server, Profile.HYMT3_7B, null, Languages.HYMT3.resolve("sk"))
            val out = ByteArrayOutputStream()
            assertTrue(translator.translate("Good <|extra_0|> morning", out))
            assertEquals("Dobré ráno", out.toString(Charsets.UTF_8))
            assertEquals(2, translator.generatedTokens)
        }
        val tokenize = fake.calls.filter { it.path == "/tokenize" }.map { it.body!! }
        // prefix: with the begin-of-text token and markers; suffix: markers; the text: neither
        val prefix = tokenize.single { it.getString("content").startsWith("<|startoftext|>") }
        assertTrue(prefix.getBoolean("add_special") && prefix.getBoolean("parse_special"))
        val suffix = tokenize.single { it.getString("content") == "<|extra_0|>" }
        assertTrue(!suffix.getBoolean("add_special") && suffix.getBoolean("parse_special"))
        val text = tokenize.single { it.getString("content") == "Good <|extra_0|> morning" }
        assertTrue(!text.getBoolean("add_special") && !text.getBoolean("parse_special"))

        val completion = fake.calls.single { it.path == "/completion" }.body!!
        val prompt = completion.getJSONArray("prompt").map { it as Int }
        assertEquals(FakeLlamaServer.BOS, prompt.first())
        assertEquals(FakeLlamaServer.MARKER, prompt.last()) // the suffix
        // the marker the user typed stays characters
        val typed = "Good <|extra_0|> morning".codePoints().toArray().toList()
        assertEquals(typed, prompt.subList(prompt.size - 1 - typed.size, prompt.size - 1))
        // greedy, streamed, with the limit the translator chose
        assertEquals(0, completion.getInt("temperature"))
        assertEquals(1, completion.getInt("top_k"))
        assertEquals(1.0, completion.getDouble("repeat_penalty"))
        assertTrue(completion.getBoolean("stream"))
        assertEquals(maxOf(128, 8 * typed.size), completion.getInt("n_predict"))
    }

    @Test
    fun `an answer stopped by the limit is not complete`() {
        fake.stopType = "limit"
        LlamaServer(fake.url).use { server ->
            val pieces = mutableListOf<String>()
            val generated = server.generate(intArrayOf(1, 2, 3), 2) { pieces += it }
            assertFalse(generated.complete)
            assertEquals(2, generated.tokens)
            assertEquals(listOf("Dobré", " ráno"), pieces)
        }
    }

    @Test
    fun `the API key goes along as a bearer token, and without it the message says where it belongs`() {
        fake.apiKey = "secret"
        val refused = assertFailsWith<Failure> { LlamaServer(fake.url) }
        assertContains(refused.message!!, "401")
        assertContains(refused.message!!, "LINGOSMASH_SERVER_KEY")
        LlamaServer(fake.url, "secret").use { server ->
            server.tokenize("a", addSpecial = false, parseSpecial = false)
        }
        assertEquals("Bearer secret", fake.calls.last().authorization)
    }

    @Test
    fun `a context too small for the text is reported with the server's options`() {
        fake.contextSize = 40
        LlamaServer(fake.url).use { server ->
            val translator = Translator(server, Profile.HYMT3_7B, null, Languages.HYMT3.resolve("sk"))
            val failure = assertFailsWith<Failure> { translator.translate("a".repeat(100), ByteArrayOutputStream()) }
            assertContains(failure.message!!, "too long for the context of 40 tokens")
            assertContains(failure.message!!, "-np")
        }
    }

    @Test
    fun `what is not a llama-server is reported as such`() {
        fake.overrides["/props"] = 404 to "not here"
        assertContains(assertFailsWith<Failure> { LlamaServer(fake.url) }.message!!, "is it a llama-server")
        fake.overrides["/props"] = 200 to "<html>a web page</html>"
        assertContains(assertFailsWith<Failure> { LlamaServer(fake.url) }.message!!, "something else than JSON")
        fake.overrides["/props"] = 200 to "{}"
        assertContains(assertFailsWith<Failure> { LlamaServer(fake.url) }.message!!, "context size")
    }

    @Test
    fun `errors of the server come with its own message`() {
        LlamaServer(fake.url).use { server ->
            fake.overrides["/tokenize"] = 500 to """{"error":{"code":500,"message":"tokenizer exploded","type":"server_error"}}"""
            val failure = assertFailsWith<Failure> { server.tokenize("a", addSpecial = false, parseSpecial = false) }
            assertContains(failure.message!!, "500: tokenizer exploded")

            fake.failInStream = true
            val inStream = assertFailsWith<Failure> { server.generate(intArrayOf(1), 10) {} }
            assertContains(inStream.message!!, "the slot was lost")
        }
    }

    @Test
    fun `an answer that stops without its end is a failure, also for the command line`() {
        fake.endWithoutStop = true
        LlamaServer(fake.url).use { server ->
            val failure = assertFailsWith<Failure> { server.generate(intArrayOf(1), 10) {} }
            assertContains(failure.message!!, "ended its answer without finishing it")
        }
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, "--to", "sk", "Good morning"),
            "".byteInputStream(), ByteArrayOutputStream(), java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(1, status)
        assertContains(err.toString(Charsets.UTF_8), "lingosmash: the llama-server at ${fake.url}/ ended its answer")
    }

    @Test
    fun `abort ends an answer under way at once`() {
        fake.answer = List(100) { " slovo" }
        fake.pieceDelay = 1_000 // a piece a second: a stalled answer, for the test
        LlamaServer(fake.url).use { server ->
            var failure: Throwable? = null
            val reader = Thread { failure = runCatching { server.generate(intArrayOf(1), 1000) {} }.exceptionOrNull() }
            reader.start()
            Thread.sleep(1_500) // the answer has started
            val aborted = System.nanoTime()
            server.abort()
            reader.join(5_000)
            assertFalse(reader.isAlive, "generate() should have ended")
            assertTrue(System.nanoTime() - aborted < 2_000_000_000, "at once, not at the next piece")
            assertIs<Failure>(failure)
        }
    }

    @Test
    fun `messages from the server are cut short`() {
        fake.overrides["/tokenize"] = 500 to """{"error":{"code":500,"message":"${"x".repeat(1000)}"}}"""
        LlamaServer(fake.url).use { server ->
            val failure = assertFailsWith<Failure> { server.tokenize("a", addSpecial = false, parseSpecial = false) }
            assertTrue(failure.message!!.length < 400, "${failure.message!!.length} characters")
        }
    }

    @Test
    fun `no cached prompt is reused`() {
        LlamaServer(fake.url).use { it.generate(intArrayOf(1, 2), 10) {} }
        assertFalse(fake.calls.single { it.path == "/completion" }.body!!.getBoolean("cache_prompt"))
    }

    @Test
    fun `a server that cannot be reached is a failure, not an exception`() {
        val port = fake.url.substringAfterLast(':')
        fake.close()
        val failure = assertFailsWith<Failure> { LlamaServer("http://127.0.0.1:$port") }
        assertContains(failure.message!!, "cannot reach the llama-server at http://127.0.0.1:$port/")
    }

    @Test
    fun `an answer that is no longer wanted drops the connection, and so stops the server`() {
        fake.answer = List(200) { " word" }
        fake.pieceDelay = 10
        LlamaServer(fake.url).use { server ->
            var pieces = 0
            assertFailsWith<IllegalStateException> {
                server.generate(intArrayOf(1), 1000) { if (++pieces == 3) throw IllegalStateException("the text has changed") }
            }
            assertEquals(3, pieces)
        }
        assertTrue(fake.brokenOff.await(5, TimeUnit.SECONDS), "the server should notice that the client is gone")
    }

    @Test
    fun `server URLs`() {
        fun parsed(url: String) = LlamaServer.parse(url).toString()
        assertEquals("http://host:8080/", parsed("http://host:8080"))
        assertEquals("http://host:8080/", parsed(" http://host:8080/ "))
        assertEquals("http://host:8080/", parsed("http://host:8080/v1/"))
        assertEquals("https://example.org/llama/", parsed("https://example.org/llama"))
        for (bad in listOf("host:8080", "ftp://host", "http://", "not a url")) {
            assertEquals(2, assertFailsWith<Failure>(bad) { LlamaServer.parse(bad) }.exitCode)
        }

        val env = mapOf("LINGOSMASH_SERVER" to "http://env:1")
        assertEquals("http://option:2", LlamaServer.urlOf("http://option:2", null, env))
        assertEquals("http://env:1", LlamaServer.urlOf(null, null, env))
        assertNull(LlamaServer.urlOf(null, "hymt3-1.8b", env), "an explicit model is used here, not the server of the environment")
        assertNull(LlamaServer.urlOf(null, null, emptyMap()))
        assertEquals(2, assertFailsWith<Failure> { LlamaServer.urlOf("http://option:2", "hymt3-1.8b", env) }.exitCode)

        assertEquals("k", LlamaServer.keyOf(mapOf("LINGOSMASH_SERVER_KEY" to "k")))
        assertNull(LlamaServer.keyOf(mapOf("LINGOSMASH_SERVER_KEY" to " ")))
    }

    @Test
    fun `the command line translates with a server`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, "--to", "sk", "Good morning"),
            "".byteInputStream(), out, java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(0, status, err.toString(Charsets.UTF_8))
        assertEquals("Dobré ráno\n", out.toString(Charsets.UTF_8))

        val info = ByteArrayOutputStream()
        assertEquals(0, run(arrayOf("--server", fake.url, "--info"), "".byteInputStream(), info, java.io.PrintStream(err)))
        assertContains(info.toString(Charsets.UTF_8), "prompt profile:   hymt3-7b")
        assertContentEquals(listOf<String>(), err.toString(Charsets.UTF_8).lines().filter { it.isNotBlank() })
    }
}
