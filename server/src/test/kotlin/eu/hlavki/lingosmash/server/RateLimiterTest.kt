package eu.hlavki.lingosmash.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RateLimiterTest {
    @Test
    fun `a burst of the limit passes, then one request per share of the minute`() {
        var now = 0L
        val limiter = RateLimiter(perMinute = 3) { now }
        repeat(3) { assertTrue(limiter.allow("a")) }
        assertFalse(limiter.allow("a"))
        assertTrue(limiter.allow("b"), "every caller has a bucket of its own")
        now += 20_000_000_000 // 20 s: a third of the minute, one request back
        assertTrue(limiter.allow("a"))
        assertFalse(limiter.allow("a"))
    }

    @Test
    fun `no limit at 0`() {
        val limiter = RateLimiter(perMinute = 0) { 0 }
        repeat(1000) { assertTrue(limiter.allow("a")) }
    }
}
