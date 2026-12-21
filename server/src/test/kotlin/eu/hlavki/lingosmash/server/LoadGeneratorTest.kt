package eu.hlavki.lingosmash.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.atomic.AtomicInteger

/** The load test's counting, without a server: what it reports is believed when a decision is made. */
class LoadGeneratorTest {
    private val texts = List(10) { LoadText("text $it", "de") }

    @Test
    fun `every text counts once, under the load of all clients to the last`() {
        val now = AtomicInteger()
        val most = AtomicInteger()
        val load = LoadGenerator(texts) { text, onPiece ->
            most.accumulateAndGet(now.incrementAndGet(), ::maxOf)
            repeat(4) { Thread.sleep(5); onPiece(text.text) }
            now.decrementAndGet()
            4
        }.run(clients = 3)
        assertEquals((0..9).toList(), load.outcomes.map { it.index }.sorted())
        assertEquals(3, most.get())
        assertEquals(0, load.errors)
        // no lower bound: a busy computer sleeps longer
        assertTrue(load.tokensPerSecond > 0 && load.tokensPerSecond <= 600, "3 clients at up to 200 tokens/s: ${load.tokensPerSecond}")
        assertTrue(load.toFirst(50) < load.toLast(50))
    }

    @Test
    fun `an error is counted and left out of the times`() {
        val load = LoadGenerator(texts) { text, onPiece ->
            if (text.text == "text 3") throw IllegalStateException("busy")
            onPiece("x")
            1
        }.run(clients = 2)
        assertEquals(1, load.errors)
        assertEquals("busy", load.outcomes.single { it.error != null }.error)
        assertEquals(10, load.outcomes.size)
    }

    @Test
    fun `a translation that differs from the one made alone is counted`() {
        val alone = LoadGenerator(texts) { text, onPiece -> onPiece(text.text); 1 }.run(clients = 1)
        val other = LoadGenerator(texts) { text, onPiece -> onPiece(text.text.replace("text 7", "other")); 1 }.run(clients = 2)
        assertEquals(0, alone.changedFrom(alone))
        assertEquals(1, other.changedFrom(alone))
    }

    @Test
    fun `a percentile is a value that was measured`() {
        val values = (1..20).map { it.toDouble() }.shuffled()
        assertEquals(10.0, Load.percentile(values, 50))
        assertEquals(19.0, Load.percentile(values, 95))
        assertTrue(Load.percentile(emptyList(), 50).isNaN())
    }
}
