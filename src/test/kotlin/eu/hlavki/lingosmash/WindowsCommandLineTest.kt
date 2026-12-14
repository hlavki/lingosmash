package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertContentEquals

/** Which arguments are used on Windows: the rule, without Windows. */
class WindowsCommandLineTest {
    private val java = "C:\\lingosmash\\runtime\\bin\\java.exe"
    private val launcher = listOf(java, "-Dlingosmash.home=C:\\lingosmash\\.", "-jar", "C:\\lingosmash\\lib\\lingosmash.jar")

    @Test
    fun `letters lost by the code page are taken from the wide command line`() {
        val wide = launcher + listOf("--to", "de", "Dobrý deň, ťava")
        val java = arrayOf("--to", "de", "Dobrý de?, ?ava")
        assertContentEquals(arrayOf("--to", "de", "Dobrý deň, ťava"), WindowsCommandLine.choose(wide, java))
    }

    @Test
    fun `a letter mapped to its nearest ASCII one counts as the same`() {
        assertContentEquals(arrayOf("deň"), WindowsCommandLine.choose(launcher + "deň", arrayOf("den")))
    }

    @Test
    fun `arguments that do not match are left alone`() {
        // the launcher expanded *.txt into two file names
        val java = arrayOf("a.txt", "b.txt")
        assertContentEquals(java, WindowsCommandLine.choose(launcher + "*.txt", java))
        // the same count, but other arguments
        assertContentEquals(arrayOf("x"), WindowsCommandLine.choose(launcher + "y", arrayOf("x")))
        // an emoji is two UTF-16 units where the code page has one question mark
        assertContentEquals(arrayOf("hi ?"), WindowsCommandLine.choose(launcher + "hi \uD83D\uDE00", arrayOf("hi ?")))
        // fewer wide arguments than Java's
        assertContentEquals(arrayOf("a", "b"), WindowsCommandLine.choose(listOf("b"), arrayOf("a", "b")))
    }

    @Test
    fun `off Windows nothing changes`() {
        val args = arrayOf("--to", "sk", "Grüße")
        assertContentEquals(args, WindowsCommandLine.arguments(args))
    }
}
