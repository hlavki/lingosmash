package eu.hlavki.lingosmash.server

import io.grpc.Grpc
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import io.quarkus.grpc.GlobalInterceptor
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.spi.Prioritized
import java.net.InetSocketAddress
import java.util.HexFormat
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/** Tells a client that was sent away when to come back (`proto/`, TranslationService). */
internal fun retryAfter(seconds: Int) = Metadata().apply {
    put(Metadata.Key.of("lingosmash-retry-after", Metadata.ASCII_STRING_MARSHALLER), seconds.toString())
}

/**
 * At most [perMinute] requests a minute for each caller, as a token bucket: full at the start, refilled
 * evenly, so a short burst of [perMinute] passes and then one request every 60/[perMinute] seconds. 0: no limit.
 * In this process's memory only: one server, one limit.
 */
class RateLimiter(private val perMinute: Int, private val now: () -> Long = System::nanoTime) {
    private class Bucket(var tokens: Double, var updated: Long)

    private val buckets = ConcurrentHashMap<String, Bucket>()

    /** How long a caller at its limit waits for one request more. */
    val secondsPerRequest: Int get() = ceil(60.0 / perMinute.coerceAtLeast(1)).toInt()

    /** Whether [caller] may make a request now; if so, it is counted. */
    fun allow(caller: String): Boolean {
        if (perMinute <= 0) return true
        val time = now()
        if (buckets.size > MAX_CALLERS) forgetIdle(time)
        val bucket = buckets.computeIfAbsent(caller) { Bucket(perMinute.toDouble(), time) }
        synchronized(bucket) {
            bucket.tokens = minOf(perMinute.toDouble(), bucket.tokens + (time - bucket.updated) / 60e9 * perMinute)
            bucket.updated = time
            if (bucket.tokens < 1) return false
            bucket.tokens -= 1
            return true
        }
    }

    /** Callers whose bucket is full again: they start full anyway when they come back. */
    private fun forgetIdle(time: Long) {
        buckets.entries.removeIf { (_, bucket) -> synchronized(bucket) { bucket.tokens + (time - bucket.updated) / 60e9 * perMinute >= perMinute } }
    }

    private companion object {
        const val MAX_CALLERS = 10_000
    }
}

/**
 * Rate limiting: [RateLimiter] for every call, by `lingosmash.rate-limit.per-minute`. A caller is its API key
 * (a digest of it) when it sends one, else its address; RESOURCE_EXHAUSTED beyond the limit.
 */
@ApplicationScoped
@GlobalInterceptor
class RateLimitInterceptor(config: ServerConfig) : ServerInterceptor, Prioritized {
    private val limiter = RateLimiter(config.rateLimit().perMinute())

    /** After the API key's check. */
    override fun getPriority() = 10

    override fun <Q, R> interceptCall(call: ServerCall<Q, R>, headers: Metadata, next: ServerCallHandler<Q, R>): ServerCall.Listener<Q> {
        val caller = ApiKeyInterceptor.bearer(headers)?.let { "key:" + HexFormat.of().formatHex(ApiKeyInterceptor.digest(it)) }
            ?: "address:" + ((call.attributes.get(Grpc.TRANSPORT_ATTR_REMOTE_ADDR) as? InetSocketAddress)?.address?.hostAddress
                ?: "unknown")
        if (!limiter.allow(caller)) {
            call.close(Status.RESOURCE_EXHAUSTED.withDescription("too many requests: try again in a minute"), retryAfter(limiter.secondsPerRequest))
            return object : ServerCall.Listener<Q>() {}
        }
        return next.startCall(call, headers)
    }
}
