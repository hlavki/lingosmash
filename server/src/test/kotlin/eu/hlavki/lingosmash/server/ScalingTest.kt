package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Profile
import io.smallrye.mutiny.helpers.test.AssertSubscriber
import java.net.URI
import java.time.Duration
import java.util.Optional
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import eu.hlavki.lingosmash.Piece as TextPiece

/** Several llama-servers and paragraphs at the same time, against fake llama-servers on this computer. */
class ScalingTest {
    private val started = mutableListOf<FakeLlamaServer>()
    private val german = Languages.HYMT3.resolve("de")

    @AfterEach
    fun stop() = started.forEach { it.stop() }

    private fun fake(slots: Int = 1, pause: Long = 0) = FakeLlamaServer(slots, pause).also { it.start(); started += it }

    private fun backend(urls: List<String>, parallel: Int = 0) = backendOf(urls, parallel)

    private val text = (1..4).joinToString("\n\n") { "Paragraph number $it is here." }
    private val expected = (1..4).joinToString("\n\n") { "[German] Paragraph number $it is here." }

    private fun translate(backend: LlamaServerBackend, text: String = this.text): String {
        val pieces = backend.translate(text, null, german, Profile.HYMT3_7B).collect().asList().await().atMost(Duration.ofSeconds(30))
        val done = pieces.last() as Piece.Done
        assertTrue(done.complete)
        return pieces.filterIsInstance<Piece.Text>().joinToString("") { it.text }
    }

    @Test
    fun `paragraphs go to the slots at the same time, up to the limit, and come back in order`() {
        val server = fake(slots = 4, pause = 40)
        assertEquals(expected, translate(backend(listOf(server.url), parallel = 3)))
        assertEquals(4, server.answers.get())
        assertEquals(3, server.mostActive.get(), "three at a time")
        val one = fake(slots = 4, pause = 10)
        assertEquals(expected, translate(backend(listOf(one.url), parallel = 1)))
        assertEquals(1, one.mostActive.get(), "one at a time")
    }

    @Test
    fun `by default a text takes half the slots`() {
        val server = fake(slots = 4, pause = 40)
        val backend = backend(listOf(server.url))
        backend.model() // the first connection tells the slots
        assertEquals(expected, translate(backend))
        assertEquals(2, server.mostActive.get())
    }

    @Test
    fun `two llama-servers share the paragraphs, and one that is down is left out`() {
        val first = fake(slots = 1, pause = 40)
        val second = fake(slots = 1, pause = 40)
        assertEquals(expected, translate(backend(listOf(first.url, second.url), parallel = 2)))
        assertEquals(4, first.answers.get() + second.answers.get())
        assertTrue(first.answers.get() >= 1 && second.answers.get() >= 1, "both got work: ${first.answers} and ${second.answers}")

        val alive = fake(slots = 2)
        val down = fake().also { it.stop() }
        val backend = backend(listOf(down.url, alive.url), parallel = 2)
        assertEquals(expected, translate(backend))
        assertEquals(4, alive.answers.get())
        assertEquals(1, Backends(listOf(URI.create(down.url)), null).all.size)
    }

    @Test
    fun `a client that goes away stops every answer`() {
        val server = fake(slots = 4, pause = 100)
        val subscriber = backend(listOf(server.url), parallel = 4).translate(text, null, german, Profile.HYMT3_7B)
            .subscribe().withSubscriber(AssertSubscriber.create<Piece>(100))
        subscriber.awaitNextItem(Duration.ofSeconds(10))
        subscriber.cancel()
        val deadline = System.nanoTime() + 5_000_000_000
        while (server.active.get() > 0 && System.nanoTime() < deadline) Thread.sleep(20)
        assertEquals(0, server.active.get(), "the answers under way were closed")
    }

    @Test
    fun `more requests than slots wait here, and every one is translated`() {
        val server = fake(slots = 2, pause = 20)
        val backend = backend(listOf(server.url))
        backend.model() // the first connection tells the slots
        val requests = List(12) { i ->
            backend.translate("Text number $i.", null, german, Profile.HYMT3_7B).collect().asList().subscribeAsCompletionStage()
        }
        for ((i, request) in requests.withIndex()) {
            val pieces = request.get(30, TimeUnit.SECONDS)
            assertEquals("[German] Text number $i.", pieces.filterIsInstance<Piece.Text>().joinToString("") { it.text })
        }
        assertEquals(2, server.mostActive.get(), "never more at the llama-server than its slots")
        assertEquals(0, backend.line.length)
    }

    @Test
    fun `a request that waits is told so`() {
        val server = fake(slots = 1, pause = 700)
        val backend = backend(listOf(server.url))
        val first = backend.translate("One two three.", null, german, Profile.HYMT3_7B).collect().asList().subscribeAsCompletionStage()
        while (server.active.get() == 0) Thread.sleep(5)
        val pieces = backend.translate("Hello.", null, german, Profile.HYMT3_7B).collect().asList().await().atMost(Duration.ofSeconds(30))
        assertEquals(Piece.Waiting, pieces.first())
        assertTrue(pieces.last() is Piece.Done)
        assertFalse(Piece.Waiting in first.get(30, TimeUnit.SECONDS), "the first one did not wait")
    }

    @Test
    fun `a client that goes away while its language waits to be asked for asks nothing`() {
        val server = fake(slots = 1, pause = 300)
        val backend = backend(listOf(server.url))
        // its translation takes the slot, and another text waits: the language question comes after that one
        val subscriber = backend.translate("Hello.", null, german, Profile.HYMT3_7B, detect = true)
            .subscribe().withSubscriber(AssertSubscriber.create<Piece>(100))
        while (server.active.get() == 0) Thread.sleep(5)
        val long = backend.translate("One two three four five six.", null, german, Profile.HYMT3_7B).collect().asList().subscribeAsCompletionStage()
        while (server.answers.get() < 2) Thread.sleep(5)
        val deadline = System.nanoTime() + 5_000_000_000
        while (backend.line.length == 0 && System.nanoTime() < deadline) Thread.sleep(5)
        assertEquals(1, backend.line.length, "the question waits")
        subscriber.cancel()
        while (backend.line.length > 0 && System.nanoTime() < deadline) Thread.sleep(5)
        assertEquals(0, backend.line.length, "its place is free at once")
        assertEquals(1, server.active.get(), "at once: the other text is still being translated")
        assertTrue(long.get(30, TimeUnit.SECONDS).last() is Piece.Done)
        assertEquals(2, server.answers.get(), "the question was never sent")
    }

    @Test
    fun `a llama-server that falls over before the client has a word costs nothing`() {
        val server = fake()
        server.failures.set(1)
        assertEquals("[German] Hello there.", translate(backend(listOf(server.url)), "Hello there."))
        assertEquals(2, server.answers.get())
        server.failures.set(2)
        val failure = runCatching { translate(backend(listOf(server.url)), "Hello there.") }.exceptionOrNull()
        assertTrue(failure is BackendException, "once more, not for ever: $failure")
    }

    @Test
    fun `no llama-server at all is a clear failure`() {
        val down = fake().also { it.stop() }
        val failure = backend(listOf(down.url)).translate("Hello.", null, german, Profile.HYMT3_7B)
            .collect().asList().onFailure().recoverWithItem { e -> listOf(Piece.Text("failed: ${e.message}")) }
            .await().atMost(Duration.ofSeconds(30))
        assertTrue((failure.single() as Piece.Text).text.startsWith("failed: "))
    }

    @Test
    fun `no llama-server at all is told the client without its address, and the log with it`() {
        val down = fake().also { it.stop() }
        val failure = backend(listOf(down.url)).translate("Hello.", null, german, Profile.HYMT3_7B)
            .collect().asList().await().let { runCatching { it.atMost(Duration.ofSeconds(30)) }.exceptionOrNull() }
        val unavailable = failure as? BackendException ?: error("not a BackendException: $failure")
        assertEquals("no llama-server behind this server can translate now", unavailable.message)
        val address = down.url.removePrefix("http://")
        assertTrue(address in unavailable.detail.orEmpty(), "the operator learns which one: ${unavailable.detail}")
    }

    private fun documentOf(backend: LlamaServerBackend, vararg texts: String) =
        backend.translateDocument(texts.map { FormattedText(listOf(TextPiece(it, null))) }, emptyList(), null, german, Profile.HYMT3_7B)

    @Test
    fun `a document's texts go to half the slots at the same time, and come back in order`() {
        val server = fake(slots = 4, pause = 40)
        val backend = backend(listOf(server.url))
        backend.model() // the first connection tells the slots
        // the first takes longest: the others are done before it, and wait for it
        val answers = documentOf(backend, "One two three four five six seven.", "Two.", "Three.", "Four.").collect().asList().await().atMost(Duration.ofSeconds(30))
        val texts = answers.filterIsInstance<DocumentPiece.Text>().map { answer -> answer.translation!!.pieces.joinToString("") { it.text!! } }
        assertEquals(listOf("[German] One two three four five six seven.", "[German] Two.", "[German] Three.", "[German] Four."), texts)
        assertEquals(2, server.mostActive.get())
    }

    @Test
    fun `a document whose client goes away stops, and one that takes long says that it is there`() {
        val server = fake(slots = 4, pause = 400)
        val backend = backend(listOf(server.url), parallel = 2)
        backend.model() // the first connection tells the slots
        val subscriber = documentOf(backend, "One two three four.", "Two two three four.", "Three two three four.")
            .subscribe().withSubscriber(AssertSubscriber.create<DocumentPiece>(100))
        subscriber.awaitNextItem(Duration.ofSeconds(10))
        assertEquals(DocumentPiece.Waiting, subscriber.items.first(), "a sign before the first text is whole")
        subscriber.cancel()
        val deadline = System.nanoTime() + 5_000_000_000
        while (server.active.get() > 0 && System.nanoTime() < deadline) Thread.sleep(20)
        assertEquals(0, server.active.get(), "the answers under way were closed")
        Thread.sleep(300)
        assertEquals(2, server.answers.get(), "and no other was begun")
    }

    @Test
    fun `a client that is gone before the first text is begun costs the llama-server nothing`() {
        val server = fake(pause = 100)
        val subscriber = AssertSubscriber.create<DocumentPiece>(100)
        // it goes away while the texts are read, which is between its turn in the line and the first of them
        val texts = object : AbstractList<FormattedText<Int>>() {
            override val size = 1
            override fun get(index: Int): FormattedText<Int> {
                subscriber.cancel()
                return FormattedText(listOf(TextPiece("Hello there.", null)))
            }
        }
        val backend = backend(listOf(server.url))
        backend.translateDocument(texts, emptyList(), null, german, Profile.HYMT3_7B).subscribe().withSubscriber(subscriber)
        Thread.sleep(700)
        assertEquals(0, server.answers.get())
    }

    @Test
    fun `a document's text is translated once more after a failure, and the texts before one that always fails are kept`() {
        val server = fake()
        server.failures.set(1)
        val once = documentOf(backend(listOf(server.url)), "Hello there.").collect().asList().await().atMost(Duration.ofSeconds(30))
        assertTrue((once.last() as DocumentPiece.Text).translation!!.complete)
        assertEquals(2, server.answers.get())
        val subscriber = documentOf(backend(listOf(server.url)), "Hello there.", "this will fail midway")
            .subscribe().withSubscriber(AssertSubscriber.create<DocumentPiece>(100))
        subscriber.awaitFailure(Duration.ofSeconds(20))
        assertTrue(subscriber.failure is BackendException, "${subscriber.failure}")
        assertEquals(1, subscriber.items.filterIsInstance<DocumentPiece.Text>().size)
    }
}

/** A backend over the llama-servers at [urls], translating [parallel] paragraphs at a time (0: half their slots); a wait of [maxWait] s is too long (0: none). */
internal fun backendOf(urls: List<String>, parallel: Int = 0, maxWait: Int = 0) = LlamaServerBackend(
    object : ServerConfig {
        override fun llamaServer() = object : ServerConfig.LlamaServer {
            override fun url() = urls.map(URI::create)
            override fun apiKey() = Optional.empty<String>()
            override fun parallelParagraphs() = parallel
        }

        override fun auth() = object : ServerConfig.Auth {
            override fun apiKeys() = Optional.empty<List<String>>()
        }

        override fun rateLimit() = object : ServerConfig.RateLimit {
            override fun perMinute() = 0
        }

        override fun licence() = Optional.empty<String>()

        override fun queue() = object : ServerConfig.Queue {
            override fun maxWaitSeconds() = maxWait
        }
    },
)
