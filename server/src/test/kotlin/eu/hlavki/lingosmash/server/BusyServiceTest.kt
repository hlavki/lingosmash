package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.TranslateRequest
import eu.hlavki.lingosmash.api.v1.TranslationService
import io.grpc.Status
import io.grpc.StatusRuntimeException
import io.quarkus.grpc.GrpcClient
import io.quarkus.test.common.WithTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.junit.QuarkusTestProfile
import io.quarkus.test.junit.TestProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/** Eight seconds of waiting are too many: with one slot and 5 s a paragraph as the first guess, for the third request. */
class Busy : QuarkusTestProfile {
    override fun getConfigOverrides() = mapOf("lingosmash.queue.max-wait-seconds" to "8")
}

/** One slot, and a second for a translation of the test: a burst of requests overlaps. */
class SlowLlamaServer : FakeLlamaServer(slots = 1, pausePerWord = 50)

/** What a client of a busy server gets over gRPC: a translation, or when to come back; never nothing. */
@QuarkusTest
@TestProfile(Busy::class)
@WithTestResource(SlowLlamaServer::class)
class BusyServiceTest {
    @GrpcClient("translation")
    lateinit var client: TranslationService

    @Test
    fun `a burst is translated or told when to come back, every request of it`() {
        val request = TranslateRequest.newBuilder().setText("word ".repeat(20).trim()).setTargetLanguage("de").build()
        val answers = List(20) { client.translate(request).collect().asList().subscribeAsCompletionStage() }
        var translated = 0
        var refused = 0
        for (answer in answers) {
            try {
                assertTrue(answer.get(60, TimeUnit.SECONDS).last().done.complete)
                translated++
            } catch (e: ExecutionException) {
                val status = e.cause as StatusRuntimeException
                assertEquals(Status.Code.UNAVAILABLE, status.status.code)
                assertEquals("too many translations are waiting", status.status.description)
                assertTrue(status.trailers!!.get(RETRY_AFTER)!!.toInt() in 1..60)
                refused++
            }
        }
        assertEquals(20, translated + refused)
        assertTrue(translated >= 2 && refused >= 1, "$translated translated, $refused refused")
        // the line is empty again: the next one is let in
        assertTrue(client.translate(request).collect().asList().await().atMost(Duration.ofSeconds(60)).last().done.complete)
    }
}
