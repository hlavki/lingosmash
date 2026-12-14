package eu.hlavki.lingosmash.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DoubleCopyTest {
    @Test
    fun `the same text twice within a second is a double copy`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 1_000))
        assertTrue(detector.isSecond("Good morning", 1_300))
    }

    @Test
    fun `a single copy, another text, or a slow second copy are not`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("one", 0))
        assertFalse(detector.isSecond("two", 300))
        assertFalse(detector.isSecond("two", 300 + 2_000), "too late")
        assertFalse(detector.isSecond("three", 5_000))
    }

    @Test
    fun `two copies within milliseconds come from a program, not from two key presses`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 1_000))
        assertFalse(detector.isSecond("Good morning", 1_010))
        assertTrue(detector.isSecond("Good morning", 1_310), "but the next one, at a human distance, counts")
    }

    @Test
    fun `three presses are one request`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("Good morning", 0))
        assertTrue(detector.isSecond("Good morning", 250))
        assertFalse(detector.isSecond("Good morning", 500))
        assertTrue(detector.isSecond("Good morning", 750), "the third and a fourth make the next pair")
    }

    @Test
    fun `an empty clipboard is nothing to translate and breaks a pair`() {
        val detector = DoubleCopy()
        assertFalse(detector.isSecond("  ", 0))
        assertFalse(detector.isSecond("  ", 250))
        assertFalse(detector.isSecond("text", 300))
        assertFalse(detector.isSecond("", 400))
        assertFalse(detector.isSecond("text", 500))
    }
}
