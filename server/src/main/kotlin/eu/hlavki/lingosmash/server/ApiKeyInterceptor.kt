package eu.hlavki.lingosmash.server

import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import io.quarkus.grpc.GlobalInterceptor
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.spi.Prioritized
import java.security.MessageDigest

/**
 * Authentication: with `lingosmash.auth.api-keys` set, every call must carry `authorization: Bearer <key>`
 * with one of them; else it ends with UNAUTHENTICATED. Without keys every call passes, for a server that only
 * one's own network reaches. gRPC's health service always passes. Keys are compared as SHA-256 digests in
 * constant time.
 */
@ApplicationScoped
@GlobalInterceptor
class ApiKeyInterceptor(config: ServerConfig) : ServerInterceptor, Prioritized {
    private val keys: List<ByteArray> =
        config.auth().apiKeys().orElse(emptyList()).map { it.trim() }.filter { it.isNotEmpty() }.map(::digest)

    /** Before the rate limit: a caller is counted by its key only once the key is known to be good. */
    override fun getPriority() = 20

    override fun <Q, R> interceptCall(call: ServerCall<Q, R>, headers: Metadata, next: ServerCallHandler<Q, R>): ServerCall.Listener<Q> {
        if (keys.isEmpty() || call.methodDescriptor.serviceName == HEALTH) return next.startCall(call, headers)
        val presented = bearer(headers)
        if (presented == null || keys.none { MessageDigest.isEqual(it, digest(presented)) }) {
            call.close(Status.UNAUTHENTICATED.withDescription("an API key is needed: authorization: Bearer <key>"), Metadata())
            return object : ServerCall.Listener<Q>() {}
        }
        return next.startCall(call, headers)
    }

    companion object {
        private const val HEALTH = "grpc.health.v1.Health"
        private val AUTHORIZATION: Metadata.Key<String> = Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER)

        /** The key of `authorization: Bearer <key>`, or null. */
        fun bearer(headers: Metadata): String? =
            headers.get(AUTHORIZATION)?.trim()?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)?.trim()
                ?.ifEmpty { null }

        fun digest(key: String): ByteArray = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    }
}
