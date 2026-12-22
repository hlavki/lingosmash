package eu.hlavki.lingosmash.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Whose turn it is, and who is told to come back later. A paragraph is a thread that holds its turn until told. */
class WaitingLineTest {
    private val clock = AtomicLong()
    private fun line(slots: Int, maxWait: Long = 0) = WaitingLine({ slots }, Duration.ofSeconds(maxWait), clock::get)

    /** Work of [request] in [line] that says when it [began] and lasts until [end]. */
    private inner class Work(line: WaitingLine, request: Any, name: String = "", order: MutableList<String>? = null) {
        val began = CountDownLatch(1)
        val end = CountDownLatch(1)
        val thread: Thread = Thread.ofVirtual().start {
            try {
                line.turn(request) {
                    order?.add(name)
                    began.countDown()
                    end.await()
                }
            } catch (_: InterruptedException) {
            }
        }

        fun finish() {
            assertTrue(began.await(5, TimeUnit.SECONDS), "its turn came")
            end.countDown()
            thread.join()
        }
    }

    private fun waitFor(what: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!what()) {
            assertTrue(System.nanoTime() < deadline, "in time")
            Thread.sleep(2)
        }
    }

    @Test
    fun `the requests take turns, so a long text does not hold up a sentence`() {
        val line = line(slots = 1)
        val first = Work(line, "first")
        assertTrue(first.began.await(5, TimeUnit.SECONDS))
        val order = CopyOnWriteArrayList<String>()
        val works = mutableListOf<Work>()
        for ((request, name) in listOf("long" to "long 1", "long" to "long 2", "long" to "long 3", "short" to "short")) {
            works += Work(line, request, name, order)
            waitFor { line.length == works.size }
        }
        first.finish()
        works.forEach { it.end.countDown() }
        works.forEach { it.thread.join() }
        assertEquals(listOf("long 1", "short", "long 2", "long 3"), order.toList())
        assertEquals(0, line.length)
    }

    @Test
    fun `a request that would wait too long is told when to come back, one that was let in is not sent away`() {
        val line = line(slots = 2, maxWait = 30)
        // a paragraph takes 20 s here, as the first ones tell
        repeat(40) { line.turn("before") { clock.addAndGet(20_000_000_000) } }
        // two at work, and three that wait: 10, 20 and 30 s
        repeat(5) { line.enter("request $it") }
        val busy = assertThrows<BusyException> { line.enter("one more") }
        assertEquals(10, busy.retryAfter, "40 s would be 10 too many")
        // one after the other: threads started at once come to the line in any order
        val works = List(5) { i ->
            Work(line, "request $i").also { work ->
                if (i < 2) assertTrue(work.began.await(5, TimeUnit.SECONDS)) else waitFor { line.length == i - 1 }
            }
        }
        assertEquals(listOf(false, false, true, true, true), List(5) { line.isWaiting("request $it") })
        assertThrows<BusyException> { line.enter("one more") }
        // the ones inside take every turn they need, however long the line is
        val again = Work(line, "request 0")
        waitFor { line.length == 4 }
        works.forEach { it.end.countDown() }
        again.finish()
        works.forEach { it.thread.join() }
        line.enter("one more")
    }

    @Test
    fun `only paragraphs tell how long a paragraph takes`() {
        val line = line(slots = 1)
        repeat(40) { line.turn("text") { clock.addAndGet(20_000_000_000) } }
        repeat(40) { line.turn("text", paragraph = false) { clock.addAndGet(1_000_000) } }
        line.enter("first")
        assertEquals(20.0, line.expectedWait, 0.1)
    }

    @Test
    fun `without a limit everybody is let in`() {
        val line = line(slots = 1)
        repeat(1000) { line.enter(it) }
        assertTrue(line.expectedWait > 1000)
    }

    @Test
    fun `who goes away leaves the line, and no slot is lost`() {
        val line = line(slots = 1)
        val first = Work(line, "first")
        assertTrue(first.began.await(5, TimeUnit.SECONDS))
        val gone = Work(line, "gone")
        waitFor { line.isWaiting("gone") }
        val last = Work(line, "last")
        waitFor { line.length == 2 }
        gone.thread.interrupt()
        gone.thread.join()
        assertFalse(line.isWaiting("gone"))
        first.finish()
        last.finish()
        assertThrows<IllegalStateException> { line.turn("fails") { error("the llama-server fell over") } }
        line.enter("let in, and gone before its first turn")
        line.leave("let in, and gone before its first turn")
        Work(line, "after").finish()
        assertEquals(0.0, line.expectedWait)
    }
}
