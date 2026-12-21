package eu.hlavki.lingosmash.server

import java.time.Duration
import java.util.concurrent.CountDownLatch
import kotlin.math.ceil

/** The line is too long for one more request now; [retryAfter] seconds later it may not be. */
class BusyException(val retryAfter: Int) : RuntimeException("too many translations are waiting")

/**
 * The line in front of the llama-servers. As many paragraphs are at work as the llama-servers have slots
 * ([capacity]), the others wait here and not in a llama-server's queue, which tells nobody how long it is.
 *
 * The requests take turns, a paragraph each, so a long text does not hold up a sentence that came after it. A
 * request that would wait longer than [maxWait] for its first turn is told so at once ([enter]); one that was let in
 * is never sent away. How long a wait will be is told from how long the last paragraphs took.
 */
class WaitingLine(
    private val capacity: () -> Int,
    private val maxWait: Duration,
    private val now: () -> Long = System::nanoTime,
) {
    /** A paragraph's place: open once it may begin. */
    private class Place {
        val open = CountDownLatch(1)
    }

    private val lock = Any()

    /** Requests let in that have not come for a turn yet: a burst of them is counted, not only those at work. */
    private val arriving = mutableSetOf<Any>()

    /** The paragraphs that wait, by request, the next request first. */
    private val waiting = LinkedHashMap<Any, ArrayDeque<Place>>()
    private var working = 0

    /** Seconds a paragraph takes, the last ones counting most; a guess until one is done. */
    private var average = FIRST_GUESS

    /** How many paragraphs wait for a slot. */
    val length: Int get() = synchronized(lock) { waiting.values.sumOf { it.size } }

    /** The seconds a request that comes now waits for its first turn. */
    val expectedWait: Double
        get() = synchronized(lock) {
            val slots = slots()
            val ahead = working + waiting.size + arriving.size - slots + 1
            if (ahead <= 0) 0.0 else ahead * average / slots
        }

    /** Lets [request] in, or throws [BusyException]. [leave] when it is over, however it ends. */
    fun enter(request: Any) = synchronized(lock) {
        val tooLong = expectedWait - maxWait.toMillis() / 1000.0
        if (!maxWait.isZero && tooLong > 0) throw BusyException(ceil(tooLong).toInt().coerceIn(1, LONGEST_RETRY))
        arriving += request
    }

    /** [request] is over: it takes no more turns. */
    fun leave(request: Any) {
        synchronized(lock) { arriving -= request }
    }

    /** Whether a paragraph of [request] waits for its turn. */
    fun isWaiting(request: Any): Boolean = synchronized(lock) { request in waiting }

    /**
     * Does [work] for [request] when its turn comes, on this thread; interrupting the thread gives the place up.
     * [paragraph]: its time tells how long a paragraph takes; other work takes a slot and tells nothing.
     */
    fun <T> turn(request: Any, paragraph: Boolean = true, work: () -> T): T {
        val place = Place()
        synchronized(lock) {
            arriving -= request
            waiting.getOrPut(request) { ArrayDeque() } += place
            next()
        }
        try {
            place.open.await()
        } catch (e: InterruptedException) {
            giveUp(request, place)
            throw e
        }
        val started = now()
        var done = false
        try {
            return work().also { done = true }
        } finally {
            synchronized(lock) {
                // one that was cancelled or failed says nothing about how long a paragraph takes
                if (done && paragraph) average += ((now() - started) / 1e9 - average) * WEIGHT
                working--
                next()
            }
        }
    }

    private fun giveUp(request: Any, place: Place) = synchronized(lock) {
        val places = waiting[request]
        if (places != null && places.remove(place)) {
            if (places.isEmpty()) waiting -= request
        } else {
            // its turn had come in the same moment
            working--
            next()
        }
    }

    /** Opens places while there are free slots; a request with more paragraphs goes to the end of the line. */
    private fun next() {
        while (working < slots() && waiting.isNotEmpty()) {
            val (request, places) = waiting.entries.first().toPair()
            waiting -= request
            places.removeFirst().open.countDown()
            working++
            if (places.isNotEmpty()) waiting[request] = places
        }
    }

    private fun slots() = capacity().coerceAtLeast(1)

    private companion object {
        const val FIRST_GUESS = 5.0
        const val WEIGHT = 0.2
        const val LONGEST_RETRY = 60
    }
}
