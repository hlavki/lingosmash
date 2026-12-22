package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality
import eu.hlavki.lingosmash.api.v1.FormattedPiece
import eu.hlavki.lingosmash.api.v1.FormattedText as ApiFormattedText
import io.grpc.Status
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The client of a LingoSmash server, against [FakeLingoSmashServer]. */
class LingoSmashServerTest {
    private val fake = FakeLingoSmashServer()
    private val slovak = Languages.HYMT3.resolve("sk")
    private val english = Languages.HYMT3.resolve("en")

    @AfterTest
    fun stop() = fake.close()

    @Test
    fun `it asks what the server runs, and translates in pieces`() {
        LingoSmashServer(fake.url).use { server ->
            assertEquals("0.9.0", server.version)
            assertEquals("Hy-MT3-7B-IQ2.gguf", server.modelName)
            assertEquals(Profile.HYMT3_7B, server.profile)
            val pieces = CopyOnWriteArrayList<String>()
            val done = server.translate("Good morning", null, slovak) { pieces += it }
            assertEquals(listOf("[Slovak]", " Good", " morning"), pieces)
            assertTrue(done.complete)
            assertEquals(3, done.generatedTokens)
            assertEquals(slovak, done.language)
            assertNull(done.source, "not asked")
        }
    }

    @Test
    fun `a server that does not say what its model can do is out of date`() {
        LingoSmashServer(fake.url).use { assertFalse(it.isOutdated) }
        fake.outdated = true
        LingoSmashServer(fake.url).use { assertTrue(it.isOutdated, "Hy-MT3 takes a form of address; server 0.4.0 does not say so") }
        // TranslateGemma takes no form of address and detects nothing: an old server's silence is its model's
        fake.profile = "translategemma"
        LingoSmashServer(fake.url).use { assertFalse(it.isOutdated) }
    }

    @Test
    fun `every wish reaches its field`() {
        LingoSmashServer(fake.url).use { server ->
            val done = server.translate(
                "Slovak: Dobrý deň", null, slovak, second = english, formality = Formality.INFORMAL, context = false,
                maxTokens = 50, detectSource = true,
            ) {}
            val request = fake.requests.single()
            assertEquals("sk", request.targetLanguage)
            assertEquals("en", request.secondLanguage)
            assertEquals(ApiFormality.FORMALITY_INFORMAL, request.formality)
            assertTrue(request.noContext)
            assertEquals(50, request.maxTokens)
            assertTrue(request.detectSourceLanguage)
            assertEquals("", request.sourceLanguage)
            assertEquals(english, done.language, "the text was in the target: the second language")
            assertEquals(slovak, done.source)
            // a source given: nothing to detect, and the source travels
            server.translate("Gift", Languages.HYMT3.resolve("de"), slovak, detectSource = true) {}
            assertEquals("de", fake.requests.last().sourceLanguage)
            assertFalse(fake.requests.last().detectSourceLanguage)
        }
    }

    @Test
    fun `the key travels as a bearer token, and no message carries it`() {
        FakeLingoSmashServer(apiKey = "s3cret").use { guarded ->
            LingoSmashServer(guarded.url, "s3cret").use { it.translate("Hi", null, slovak) {} }
            assertEquals("Bearer s3cret", guarded.authorizations.last())
            val wrong = assertFailsWith<Failure> { LingoSmashServer(guarded.url, "wrong") }
            assertEquals("the LingoSmash server at ${guarded.url} does not take the API key of \$LINGOSMASH_SERVER_KEY or the window's settings", wrong.message)
            assertFalse("wrong" in wrong.message!!.substringBefore("does not"), wrong.message)
            val none = assertFailsWith<Failure> { LingoSmashServer(guarded.url) }
            assertEquals("the LingoSmash server at ${guarded.url} wants an API key: give it in \$LINGOSMASH_SERVER_KEY or the window's settings", none.message)
        }
    }

    @Test
    fun `a server that is not there is a failure, not an exception`() {
        val failure = assertFailsWith<Failure> { LingoSmashServer("grpc://127.0.0.1:1") }
        assertContains(failure.message!!, "cannot reach the LingoSmash server at grpc://127.0.0.1:1")
        assertEquals(1, failure.exitCode)
    }

    @Test
    fun `the server's refusals read as sentences, with its own words`() {
        LingoSmashServer(fake.url, patience = Duration.ZERO).use { server ->
            fun refusal(status: Status): String {
                fake.failWith = status
                return assertFailsWith<Failure> { server.translate("Hi", null, slovak) {} }.message!!
            }
            assertEquals(
                "the LingoSmash server at ${fake.url} refuses the request: paragraph 1 makes a prompt of 5012 tokens",
                refusal(Status.INVALID_ARGUMENT.withDescription("paragraph 1 makes a prompt of 5012 tokens")),
            )
            assertEquals(
                "the LingoSmash server at ${fake.url}: no llama-server behind this server can translate now",
                refusal(Status.UNAVAILABLE.withDescription("no llama-server behind this server can translate now")),
            )
            assertEquals(
                "the LingoSmash server at ${fake.url}: too many requests: try again in a minute",
                refusal(Status.RESOURCE_EXHAUSTED.withDescription("too many requests: 60 a minute")),
            )
            assertEquals("the server at ${fake.url} is no LingoSmash server this version can talk to", refusal(Status.UNIMPLEMENTED))
        }
    }

    @Test
    fun `sent away by a busy server, it comes back when it was told to`() {
        fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("too many translations are waiting"), retryAfter = 1)
        fake.refusals += FakeLingoSmashServer.Refusal(Status.RESOURCE_EXHAUSTED.withDescription("too many requests: 60 a minute"), retryAfter = 1)
        // no patience with a server that is gone: this one is there
        LingoSmashServer(fake.url, patience = Duration.ZERO).use { server ->
            val retries = mutableListOf<String>()
            val text = StringBuilder()
            val done = server.translate("Good morning", null, slovak, onRetry = { why, seconds -> retries += "$why, $seconds" }) { text.append(it) }
            assertEquals("[Slovak] Good morning", text.toString())
            assertTrue(done.complete)
            assertEquals(
                listOf(
                    "the LingoSmash server at ${fake.url}: too many translations are waiting, 1",
                    "the LingoSmash server at ${fake.url}: too many requests, 1",
                ),
                retries,
            )
            assertEquals(3, fake.requests.size)
            assertEquals(1, fake.requests.toSet().size, "the same request each time")
        }
    }

    @Test
    fun `a server that stops and starts again gets the text again, for as long as patience lasts`() {
        repeat(2) { fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("stopping")) }
        LingoSmashServer(fake.url).use { server ->
            val waits = mutableListOf<Int>()
            assertTrue(server.translate("Hi", null, slovak, onRetry = { _, seconds -> waits += seconds }) {}.complete)
            assertEquals(listOf(1, 2), waits, "a little later each time")
        }
        fake.failWith = Status.UNAVAILABLE.withDescription("no llama-server behind this server can translate now")
        LingoSmashServer(fake.url, patience = Duration.ofSeconds(2)).use { server ->
            fake.requests.clear()
            val failure = assertFailsWith<Failure> { server.translate("Hi", null, slovak) {} }
            assertContains(failure.message!!, "no llama-server behind this server can translate now")
            assertEquals(2, fake.requests.size)
        }
    }

    @Test
    fun `a translation that broke off is no translation, it starts again where that is wanted`() {
        fun breakOff() { fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("stopping"), pieces = 2) }
        LingoSmashServer(fake.url).use { server ->
            breakOff()
            val text = StringBuilder()
            server.translate("Good morning", null, slovak, onRestart = text::clear) { text.append(it) }
            assertEquals("[Slovak] Good morning", text.toString(), "no word twice")
            breakOff()
            assertFailsWith<Failure>("printed words cannot be taken back") { server.translate("Good morning", null, slovak) {} }
        }
    }

    @Test
    fun `a text that always breaks off is given up`() {
        repeat(6) { fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("stopping"), pieces = 1) }
        LingoSmashServer(fake.url).use { server ->
            var restarts = 0
            val failure = assertFailsWith<Failure> { server.translate("Hi", null, slovak, onRestart = { restarts++ }) {} }
            assertContains(failure.message!!, "stopping")
            assertEquals(3, restarts)
            assertEquals(4, fake.requests.size)
        }
    }

    @Test
    fun `abort ends the wait for a busy server`() {
        fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE, retryAfter = 60)
        LingoSmashServer(fake.url).use { server ->
            val waiting = CountDownLatch(1)
            var outcome: Throwable? = null
            val translating = thread {
                outcome = runCatching { server.translate("Hi", null, slovak, onRetry = { _, _ -> waiting.countDown() }) {} }.exceptionOrNull()
            }
            assertTrue(waiting.await(5, TimeUnit.SECONDS))
            server.abort()
            translating.join(5_000)
            assertFalse(translating.isAlive)
            assertTrue(outcome is Failure, "$outcome")
            assertEquals(1, fake.requests.size, "not sent again")
        }
    }

    @Test
    fun `abort ends the call, and the server sees it go`() {
        fake.pieceDelay = 50
        LingoSmashServer(fake.url).use { server ->
            val pieces = CopyOnWriteArrayList<String>()
            var outcome: Throwable? = null
            val translating = thread {
                outcome = runCatching { server.translate("one two three four five six seven eight nine ten", null, slovak) { pieces += it } }
                    .exceptionOrNull()
            }
            while (pieces.size < 2) Thread.sleep(5)
            server.abort()
            translating.join(5_000)
            assertTrue(outcome is Failure, "$outcome")
            assertTrue(fake.cancelled.await(5, TimeUnit.SECONDS), "the server should see the call go")
            assertTrue(pieces.size < 11, "it stopped: $pieces")
        }
    }

    @Test
    fun `closed before its call begins, it asks the server nothing`() {
        val server = LingoSmashServer(fake.url)
        server.close()
        val asked = System.nanoTime()
        val failure = assertFailsWith<Failure> { server.translate("Hi", null, slovak) {} }
        assertContains(failure.message.orEmpty(), "given up")
        assertTrue(System.nanoTime() - asked < 2_000_000_000, "and does not try again")
        assertEquals(0, fake.requests.size)
    }

    @Test
    fun `a profile this version does not know is refused with the way out`() {
        fake.profile = "hymt9-100b"
        assertContains(assertFailsWith<Failure> { LingoSmashServer(fake.url) }.message!!, "does not know: update it")
    }

    @Test
    fun `an address names a LingoSmash server by its scheme, with its ports, and a path or no port is a usage error`() {
        assertTrue(LingoSmashServer.isNamedBy("grpc://host:8070"))
        assertTrue(LingoSmashServer.isNamedBy(" GRPCS://host"))
        assertFalse(LingoSmashServer.isNamedBy("http://host:8080"))
        assertEquals("grpc://host:8070", LingoSmashServer.parse("grpc://host").toString())
        assertEquals("grpcs://host:443", LingoSmashServer.parse("grpcs://host").toString())
        assertEquals("grpc://host:9000", LingoSmashServer.parse("grpc://host:9000/").toString())
        for (wrong in listOf("grpc://host:8070/lingosmash", "grpc://", "grpc://host?x=1", "grpc://user@host", "grpc://host:99999", "grpc://host:0")) {
            assertEquals(2, assertFailsWith<Failure>(wrong) { LingoSmashServer.parse(wrong) }.exitCode, wrong)
        }
    }

    private fun textOf(vararg pieces: Pair<String?, String?>) = FormattedText(pieces.map { (text, format) -> Piece(text, format) })

    private fun FormattedTranslation<String>.shown() = pieces.joinToString("") { if (it.format == null) it.text!! else "{${it.format}:${it.text.orEmpty()}}" }

    @Test
    fun `a document's texts travel with their formats as numbers, and come back with the formats`() {
        LingoSmashServer(fake.url).use { server ->
            val texts = listOf(textOf("Hello" to null), textOf("Pay the " to null, "full amount" to "bold", null to "picture", " now" to null))
            var tokens = 0
            val answers = server.translateDocument(texts, english, slovak, Formality.FORMAL, context = false, maxTokens = 40) { tokens += it }
            assertEquals(listOf("[Slovak] Hello", "[Slovak] Pay the {bold:full amount}{picture:} now"), answers.map { it!!.shown() })
            assertEquals(4, tokens)
            val request = fake.documentRequests.single()
            assertEquals(listOf("sk", "en"), listOf(request.targetLanguage, request.sourceLanguage))
            assertEquals(ApiFormality.FORMALITY_FORMAL, request.formality)
            assertTrue(request.noContext)
            assertEquals(40, request.maxTokens)
            assertEquals(listOf(0, 1, 2, 0), request.getTexts(1).piecesList.map { it.format })
        }
    }

    @Test
    fun `a long document goes in several requests, each with the texts before it, and a text too long for any is left out`() {
        LingoSmashServer(fake.url).use { server ->
            val texts = listOf(textOf("a".repeat(9_000) to null), textOf("The one before." to null), textOf("b".repeat(12_000) to null), textOf("c".repeat(20_001) to null), textOf("Long one" to null), textOf("End" to null))
            var told = 0
            val answers = server.translateDocument(texts, null, slovak) { told++ }
            assertEquals(listOf(true, true, true, false, false, true), answers.map { it != null })
            assertEquals(6, told, "each of them is done with")
            assertEquals(listOf(2, 1, 2), fake.documentRequests.map { it.textsCount })
            assertEquals(listOf(emptyList(), listOf("The one before.")), fake.documentRequests.take(2).map { it.textsBeforeList.toList() })
            assertTrue(fake.documentRequests.all { request -> request.textsList.sumOf { text -> text.piecesList.sumOf { it.text.length } } <= 20_000 })
        }
    }

    @Test
    fun `a document that breaks off goes on with the first text that has no answer`() {
        val stopping = Status.UNAVAILABLE.withDescription("stopping")
        fake.refusals += FakeLingoSmashServer.Refusal(stopping, pieces = 2)
        fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("too many translations are waiting"), retryAfter = 1)
        LingoSmashServer(fake.url).use { server ->
            val retries = mutableListOf<Int>()
            val texts = listOf("One", "Two", "Three", "Four").map { textOf(it to null) }
            val answers = server.translateDocument(texts, null, slovak, onRetry = { _, seconds -> retries += seconds })
            assertEquals(listOf("[Slovak] One", "[Slovak] Two", "[Slovak] Three", "[Slovak] Four"), answers.map { it!!.shown() })
            assertEquals(listOf(4, 2, 2), fake.documentRequests.map { it.textsCount })
            assertEquals(listOf("One", "Two"), fake.documentRequests.last().textsBeforeList.toList())
            assertEquals(listOf(1, 1), retries)
        }
    }

    @Test
    fun `an answer that does not fit the document's text is a failure, and lost bold words are none`() {
        LingoSmashServer(fake.url).use { server ->
            val text = listOf(textOf("Pay " to null, "now" to "bold", null to "picture"))
            fun answer(vararg pieces: Pair<String, Int>) {
                fake.spoil = { it.setTranslation(ApiFormattedText.newBuilder().addAllPieces(pieces.map { (text, format) -> FormattedPiece.newBuilder().setText(text).setFormat(format).build() })) }
            }
            for (wrong in listOf(arrayOf("x" to 3, "" to 2), arrayOf("x" to 1, "y" to 1, "" to 2), arrayOf("x" to 2), arrayOf("x" to -1, "" to 2), arrayOf("no picture" to 0))) {
                answer(*wrong)
                assertContains(assertFailsWith<Failure> { server.translateDocument(text, null, slovak) }.message!!, "does not fit the document's text", message = wrong.toList().toString())
            }
            answer("Zaplaťte teraz" to 0, "" to 2)
            assertEquals("Zaplaťte teraz{picture:}", server.translateDocument(text, null, slovak).single()!!.shown())
        }
    }

    @Test
    fun `a server from before documents is named as the one that needs an update`() {
        fake.outdated = true
        LingoSmashServer(fake.url).use { server ->
            val failure = assertFailsWith<Failure> { server.translateDocument(listOf(textOf("Hello" to null)), null, slovak) }
            assertContains(failure.message!!, "is older than this program and translates no documents: it needs an update")
        }
    }
}
