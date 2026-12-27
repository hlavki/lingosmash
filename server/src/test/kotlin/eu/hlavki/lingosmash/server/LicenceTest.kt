package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.api.v1.GetServerInfoRequest
import eu.hlavki.lingosmash.api.v1.TranslationService
import io.quarkus.grpc.GrpcClient
import io.quarkus.test.common.WithTestResource
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.junit.QuarkusTestProfile
import io.quarkus.test.junit.TestProfile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Duration

/** A server that was given a licence of LingoSmash Enterprise, one that nobody signed. */
class Licensed : QuarkusTestProfile {
    override fun getConfigOverrides() = mapOf("lingosmash.licence" to "not-checked.here")
}

@QuarkusTest
@TestProfile(Licensed::class)
@WithTestResource(FakeLlamaServer::class)
class LicenceTest {
    @GrpcClient("translation")
    lateinit var client: TranslationService

    @Test
    fun `the licence it was given goes to the clients as it is, unchecked`() {
        val info = client.getServerInfo(GetServerInfoRequest.getDefaultInstance()).await().atMost(Duration.ofSeconds(10))
        assertEquals("not-checked.here", info.licence)
    }
}
