package eu.hlavki.lingosmash

import picocli.CommandLine
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The command line as picocli parses it into [Options]. */
class OptionsTest {
    private fun parse(vararg args: String): Options = Options().also { Options.commandLine(it).parseArgs(*args) }

    /** The message of the error picocli reports for [args]. */
    private fun usageError(vararg args: String): String =
        assertFailsWith<CommandLine.ParameterException>(args.joinToString(" ")) { parse(*args) }.message!!

    @Test
    fun `defaults without arguments`() {
        val options = parse()
        assertNull(options.text, "the text comes from standard input")
        assertNull(options.to)
        assertNull(options.from)
        assertNull(options.model)
        assertNull(options.libDir)
        assertNull(options.profile)
        assertEquals(minOf(8, Runtime.getRuntime().availableProcessors()), options.threads)
        assertEquals(4096, options.contextSize)
        assertNull(options.maxTokens)
        assertFalse(options.cpuOnly || options.stats || options.verbose)
        assertFalse(options.help || options.version || options.info || options.listLanguages)
    }

    @Test
    fun `every option, long form`() {
        val options = parse(
            "--to", "sk", "--from", "en", "--model", "m.gguf", "--lib-dir", "lib", "--profile", "translategemma",
            "--threads", "4", "--ctx", "2048", "--max-tokens", "100", "--cpu", "--stats", "--verbose",
            "--glossary", "lease.tsv", "Hello",
        )
        assertEquals("sk", options.to)
        assertEquals("en", options.from)
        assertEquals("m.gguf", options.model)
        assertEquals("lib", options.libDir)
        assertEquals(Profile.TRANSLATEGEMMA, options.profile)
        assertEquals(4, options.threads)
        assertEquals(2048, options.contextSize)
        assertEquals(100, options.maxTokens)
        assertEquals("lease.tsv", options.glossary.toString())
        assertTrue(options.cpuOnly && options.stats && options.verbose)
        assertEquals("Hello", options.text)
    }

    @Test
    fun `short forms, and a value attached with an equals sign`() {
        val options = parse("-t", "German", "-f", "sk", "-m", "x.gguf", "-v")
        assertEquals("German", options.to)
        assertEquals("sk", options.from)
        assertEquals("x.gguf", options.model)
        assertTrue(options.verbose)
        assertEquals("sk", parse("--to=sk").to)
        assertEquals(2048, parse("--ctx=2048").contextSize)
    }

    @Test
    fun `the options that ask for something other than a translation`() {
        assertTrue(parse("--help").help)
        assertTrue(parse("-h").help)
        assertTrue(parse("--version").version)
        assertTrue(parse("-V").version)
        assertTrue(parse("--info", "-m", "x.gguf").info)
        assertTrue(parse("--list-languages", "--profile", "hymt3-1.8b").listLanguages)
    }

    @Test
    fun `text arguments are joined with one space, wherever the options are`() {
        assertEquals("Good morning", parse("Good", "morning").text)
        assertEquals("Good morning", parse("Good", "--to", "sk", "morning", "--stats").text)
        assertEquals("one  two three", parse("one  two", "three").text)
    }

    @Test
    fun `after a double dash everything is text`() {
        val options = parse("--to", "sk", "--", "-5", "degrees", "--stats")
        assertEquals("-5 degrees --stats", options.text)
        assertEquals("sk", options.to)
        assertFalse(options.stats)
    }

    @Test
    fun `text that starts with an at sign is text, not a file with arguments`() {
        assertEquals("@anna see you at 5", parse("@anna", "see", "you", "at", "5").text)
    }

    @Test
    fun `an unknown option is a usage error`() {
        assertContains(usageError("--bogus"), "Unknown option: '--bogus'")
        assertContains(usageError("-x", "text"), "Unknown option: '-x'")
        assertContains(usageError("--thr", "4"), "Unknown option: '--thr'")
    }

    @Test
    fun `a negative number and a lone dash are text`() {
        assertEquals("-5 degrees", parse("-5", "degrees").text)
        assertEquals("-", parse("-").text)
    }

    @Test
    fun `a missing value is a usage error`() {
        for (option in listOf("--to", "--from", "--model", "--lib-dir", "--profile", "--threads", "--ctx", "--max-tokens", "--glossary")) {
            assertContains(usageError(option), "Missing required parameter for option '$option'")
        }
        // picocli names the option by its long form
        assertContains(usageError("-t"), "Missing required parameter for option '--to'")
        assertContains(usageError("--to", "--cpu"), "Expected parameter for option '--to' but found '--cpu'")
    }

    @Test
    fun `an option given twice is a usage error`() {
        assertContains(usageError("--to", "sk", "--to", "de"), "option '--to' (LANG) should be specified only once")
    }

    @Test
    fun `numbers must be positive numbers`() {
        for (option in listOf("--threads", "--ctx", "--max-tokens")) {
            for (value in listOf("many", "0", "1.5", "", "99999999999")) {
                assertContains(usageError(option, value), "Invalid value for option '$option': needs a positive number, not \"$value\"")
            }
            assertContains(usageError("$option=-1"), "needs a positive number, not \"-1\"")
        }
    }

    @Test
    fun `an unknown profile is a usage error that names the profiles`() {
        val message = usageError("--profile", "gpt")
        assertContains(message, "unknown profile \"gpt\"")
        for (profile in Profile.entries) assertContains(message, profile.id)
    }

    @Test
    fun `the help text describes every option`() {
        val help = Options.commandLine(Options()).usageMessage
        assertContains(help, "Usage: lingosmash")
        for (option in listOf(
            "--to", "--from", "--model", "--lib-dir", "--profile", "--threads", "--ctx", "--max-tokens", "--cpu",
            "--stats", "--verbose", "--list-languages", "--info", "--help", "--version", "--glossary",
        )) {
            assertContains(help, option)
        }
        assertContains(help, "standard input")
    }
}
