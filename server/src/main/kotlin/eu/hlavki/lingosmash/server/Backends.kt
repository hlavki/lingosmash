package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.Profile
import org.jboss.logging.Logger
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The llama-servers that translate. Each computes as many answers at the same time as it has slots (`-np`), in
 * one batch: llama.cpp's continuous batching, done by llama-server. A request goes to the one that is least
 * busy, its requests under way per slot; one that cannot be reached is left out for [pause] nanoseconds.
 */
class Backends(
    urls: List<URI>,
    private val apiKey: String?,
    private val pause: Long = TimeUnit.SECONDS.toNanos(10),
    private val now: () -> Long = System::nanoTime,
) {
    class Backend(val url: URI) {
        /** Requests sent to it and not done. */
        val inFlight = AtomicInteger()

        /** Its slots, as its /props told them last; 1 until then. */
        @Volatile
        var slots = 1
            internal set

        /** Until when (System.nanoTime) it is left out after it could not be reached; null: it is not. */
        @Volatile
        var downUntil: Long? = null
            internal set

        val load: Double get() = inFlight.get().toDouble() / slots
    }

    init {
        require(urls.isNotEmpty()) { "no llama-server: lingosmash.llama-server.url is empty" }
    }

    val all: List<Backend> = urls.map(::Backend)

    /** Turns among backends that are equally busy, so that idle ones share the first requests. */
    private val turn = AtomicInteger()

    // nanoTime values are compared by their difference: they may be anything, also negative
    private fun up(backend: Backend) = backend.downUntil?.let { now() - it >= 0 } ?: true

    /** The slots of the backends that are up: how many answers they compute at the same time, all together. */
    val slots: Int get() = all.filter(::up).sumOf { it.slots }.coerceAtLeast(1)

    /**
     * A connection to the least busy backend that is up (all of them, when none is) and runs a model of
     * [profile] (any, when null); the next one when it cannot be reached. Closing the lease ends the request.
     */
    fun connect(profile: Profile? = null): Lease {
        val start = turn.getAndIncrement()
        val candidates = all.indices.map { all[(start + it) % all.size] }
            .let { rotated -> rotated.filter(::up).ifEmpty { rotated } }
            .sortedBy { it.load } // stable: equally busy ones keep their turn
        val failures = mutableListOf<String>()
        for (backend in candidates) {
            backend.inFlight.incrementAndGet()
            val server = try {
                LlamaServer(backend.url.toString(), apiKey)
            } catch (e: Failure) {
                backend.inFlight.decrementAndGet()
                backend.downUntil = now() + pause
                log.warnf("llama-server %s left out for now: %s", backend.url, e.message)
                failures += e.message.orEmpty()
                continue
            }
            backend.slots = server.slots
            if (profile != null && server.profile != profile) {
                backend.inFlight.decrementAndGet()
                server.close()
                failures += "${backend.url} runs ${server.modelName}, not a ${profile.id} model"
                continue
            }
            return Lease(backend, server)
        }
        throw BackendException("no llama-server behind this server can translate now", failures.joinToString("; ").ifEmpty { null })
    }

    /** A request to [backend] over [server]; closing it ends the request. */
    class Lease(val backend: Backend, val server: LlamaServer) : AutoCloseable {
        private var closed = false

        override fun close() {
            if (closed) return
            closed = true
            server.close()
            backend.inFlight.decrementAndGet()
        }
    }

    private companion object {
        val log: Logger = Logger.getLogger(Backends::class.java)
    }
}
