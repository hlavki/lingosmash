package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.TranslationService
import io.grpc.Metadata
import io.grpc.Status
import io.grpc.StatusRuntimeException
import io.quarkus.grpc.GrpcClient
import io.quarkus.grpc.GrpcClientUtils
import io.quarkus.test.common.WithTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.junit.QuarkusTestProfile
import io.quarkus.test.junit.TestProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration

/** API keys and the rate limit switched on: two keys, two requests a minute. */
class Guarded : QuarkusTestProfile {
    override fun getConfigOverrides() =
        mapOf("lingosmash.auth.api-keys" to "first-key, second-key, third-key", "lingosmash.rate-limit.per-minute" to "2")
}

@QuarkusTest
@TestProfile(Guarded::class)
@WithTestResource(FakeLlamaServer::class)
class GuardedServiceTest {
    @GrpcClient("translation")
    lateinit var client: TranslationService

    private fun info(key: String?): Status.Code {
        val headers =
            Metadata().apply { if (key != null) put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER), "Bearer $key") }
        return try {
            GrpcClientUtils.attachHeaders(client, headers).getServerInfo(GetServerInfoRequest.getDefaultInstance()).await()
                .atMost(Duration.ofSeconds(10))
            Status.Code.OK
        } catch (e: StatusRuntimeException) {
            e.status.code
        }
    }

    @Test
    fun `a caller that is sent away learns when to come back`() {
        val headers = Metadata().apply { put(Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER), "Bearer second-key") }
        val refused = assertThrows<StatusRuntimeException> {
            repeat(4) { GrpcClientUtils.attachHeaders(client, headers).getServerInfo(GetServerInfoRequest.getDefaultInstance()).await().atMost(Duration.ofSeconds(10)) }
        }
        assertEquals("30", refused.trailers?.get(RETRY_AFTER), "two a minute")
    }

    @Test
    fun `a call needs a good key, and a key gets two calls a minute`() {
        assertEquals(Status.Code.UNAUTHENTICATED, info(null))
        assertEquals(Status.Code.UNAUTHENTICATED, info("a-guess"))
        // calls without a good key were not counted
        assertEquals(Status.Code.OK, info("first-key"))
        assertEquals(Status.Code.OK, info("first-key"))
        assertEquals(Status.Code.RESOURCE_EXHAUSTED, info("first-key"))
        // another key, another caller
        assertEquals(Status.Code.OK, info("third-key"))
        assertThrows<StatusRuntimeException> {
            client.getServerInfo(GetServerInfoRequest.getDefaultInstance()).await().atMost(Duration.ofSeconds(10))
        }
    }
}

internal val RETRY_AFTER: Metadata.Key<String> = Metadata.Key.of("lingosmash-retry-after", Metadata.ASCII_STRING_MARSHALLER)
