package eu.hlavki.lingosmash

import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PrintStream
import java.nio.channels.Channels
import java.nio.channels.Pipe
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The program as a whole, through [run]: arguments and standard input go in, standard output, standard
 * error and the exit code come out. Tests that need the libraries or a model are skipped without them.
 */
class CliTest {
    private class Result(val status: Int, val out: String, val err: String)

    /** [stdout] takes the place of the buffer that collects the output for [Result.out]. */
    private fun cli(vararg args: String, stdin: InputStream = InputStream.nullInputStream(), stdout: OutputStream? = null): Result {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(arrayOf(*args), stdin, stdout ?: out, PrintStream(err, true, Charsets.UTF_8))
        return Result(status, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    /** The options that select the libraries and a model of the test environment. */
    private fun with(modelFile: String): Array<String> {
        TestEnv.requireNativeLibs()
        return arrayOf("--lib-dir", "${TestEnv.libDir}", "--model", "${TestEnv.requireModel(modelFile)}", "--cpu", "--threads", "4")
    }

    private fun small() = with("Hy-MT3-1.8B-Q4_K_M.gguf")

    @Test
    fun `help and the list of languages need neither libraries nor a model`() {
        val help = cli("--help")
        assertEquals(0, help.status)
        assertContains(help.out, "Usage: lingosmash")
        assertEquals("", help.err)

        val languages = cli("--list-languages", "--profile", "hymt3-7b")
        assertEquals(0, languages.status)
        assertEquals(102, languages.out.trimEnd().lines().size)
        assertContains(languages.out, "sk          Slovak\n")
    }

    @Test
    fun `a usage error is one line on standard error and exit code 2`() {
        val unknown = cli("--bogus", "text")
        assertEquals(2, unknown.status)
        assertEquals("lingosmash: Unknown option: '--bogus' (see --help)\n", unknown.err)
        assertEquals("", unknown.out)

        val nothing = cli("--to", "de", stdin = " \n\n".byteInputStream())
        assertEquals(2, nothing.status)
        assertContains(nothing.err, "nothing to translate")
    }

    @Test
    fun `standard input that cannot be read is a failure with a message`() {
        val directory = object : InputStream() {
            override fun read(): Int = throw IOException("Is a directory")
        }
        val result = cli("--to", "de", stdin = directory)
        assertEquals(1, result.status)
        assertEquals("lingosmash: cannot read standard input: Is a directory\n", result.err)
    }

    @Test
    fun `text from the arguments is translated into the target language`() {
        val result = cli(*small(), "--to", "de", "Good", "morning")
        assertEquals(0, result.status, result.err)
        assertEquals("", result.err)
        assertContains(result.out, "Morgen")
        assertEquals(result.out.trim() + "\n", result.out, "one line end after the text, nothing else around it")
    }

    @Test
    fun `standard input is translated paragraph by paragraph and the blank lines are kept`() {
        val result = cli(*small(), "--to", "de", stdin = "Good morning.\r\n\r\n\r\nThank you very much.\n\n".byteInputStream())
        assertEquals(0, result.status, result.err)
        assertTrue(Regex("""[^\n]*Morgen[^\n]*\n\n\n[^\n]*(?i:dank)[^\n]*\n""").matches(result.out), "<${result.out}>")
    }

    @Test
    fun `a term of the glossary is in the translation`(@TempDir dir: Path) {
        val glossary = Files.writeString(dir.resolve("lease.tsv"), "deposit\tSicherheitsleistung\n").toString()
        val result = cli(*small(), "--to", "de", "--glossary", glossary, "The tenant pays the deposit before moving in.")
        assertEquals(0, result.status, result.err)
        assertContains(result.out, "Sicherheitsleistung")
    }

    @Test
    fun `the prompt of TranslateGemma needs the source language`() {
        val result = cli(*small(), "--profile", "translategemma", "--to", "de", "Good morning")
        assertEquals(2, result.status)
        assertContains(result.err, "--from")
    }

    /** Without the large stack of the thread that [run] starts, llama.cpp's tokenizer kills the JVM here. */
    @Test
    fun `a word of 5000 letters is refused, not a crash`() {
        val result = cli(*small(), "--ctx", "256", "--to", "de", "x".repeat(5000))
        assertEquals(1, result.status)
        assertContains(result.err, "too long for the context of 256 tokens")
        assertEquals("", result.out)
    }

    /** At 1,600,000 letters the large stack overflowed as well, so there is a limit below that: Translator.kt. */
    @Test
    fun `a paragraph of more than a million characters is refused, one of a million is tokenized`() {
        val over = cli(*small(), "--to", "de", stdin = "x".repeat(1_000_001).byteInputStream())
        assertEquals(1, over.status)
        assertContains(over.err, "has 1000001 characters, more than the limit of 1000000")
        assertEquals("", over.out)

        val atLimit = cli(*small(), "--to", "de", stdin = "x".repeat(1_000_000).byteInputStream())
        assertEquals(1, atLimit.status)
        assertContains(atLimit.err, "too long for the context of 4096 tokens")
    }

    @Test
    fun `a translation cut by the token limit is kept and gets a warning`() {
        val result = cli(*small(), "--to", "de", "--max-tokens", "2", "The meeting has been moved to next Tuesday.")
        assertEquals(0, result.status)
        assertTrue(result.out.isNotBlank() && result.out.endsWith("\n"))
        assertContains(result.err, "warning: the token limit cut the translation short")
    }

    @Test
    fun `text that the locale could not decode gets a warning`() {
        val result = cli(*small(), "--to", "de", "--max-tokens", "2", "Dobr\uFFFD r\uFFFDno")
        assertEquals(0, result.status)
        assertContains(result.err, "warning: the text has characters that could not be decoded")
    }

    @Test
    fun `a reader that has gone ends the run quietly`() {
        val pipe = Pipe.open()
        pipe.source().close()
        val result = Channels.newOutputStream(pipe.sink()).use { cli(*small(), "--to", "de", "Good morning", stdout = it) }
        assertEquals(0, result.status)
        assertEquals("", result.err)
    }

    @Test
    fun `info shows the default model with its prompt profile`() = assertProfile(KnownModel.DEFAULT.file, "hymt3-7b")

    @Test
    fun `info shows the small Hy-MT3 model with its prompt profile`() = assertProfile("Hy-MT3-1.8B-Q4_K_M.gguf", "hymt3-1.8b")

    @Test
    fun `info shows TranslateGemma with its prompt profile`() = assertProfile("translategemma-4b-it.Q4_K_M.gguf", "translategemma")

    private fun assertProfile(modelFile: String, profile: String) {
        val result = cli(*with(modelFile), "--info")
        assertEquals(0, result.status, result.err)
        assertContains(result.out, Regex("""llama\.cpp: +\S+"""))
        assertContains(result.out, Regex("""backends: +.*CPU"""))
        assertContains(result.out, Regex("""prompt profile: +${Regex.escape(profile)}\n"""))
        assertContains(result.out, Regex("""trained context: +\d{4,} tokens"""))
    }

    @Test
    fun `info without the model shows the library and fails`() {
        TestEnv.requireNativeLibs()
        val missing = TestEnv.modelsDir.resolve("no-such-model.gguf")
        val result = cli("--lib-dir", "${TestEnv.libDir}", "--model", "$missing", "--info")
        assertEquals(1, result.status)
        assertContains(result.out, Regex("""backends: +.*CPU"""))
        assertContains(result.err, "model file not found")
    }

    @Test
    fun `models can be listed, and an unknown one is not removed`() {
        val out = java.io.ByteArrayOutputStream()
        val err = java.io.ByteArrayOutputStream()
        assertEquals(0, run(arrayOf("--models"), "".byteInputStream(), out, java.io.PrintStream(err, true, Charsets.UTF_8)), err.toString())
        val report = out.toString(Charsets.UTF_8)
        assertTrue(report.startsWith("models folder:"), report)
        KnownModel.entries.forEach { assertTrue("${it.id}:" in report, it.id) }

        val err2 = java.io.ByteArrayOutputStream()
        assertEquals(
            2,
            run(
                arrayOf("--remove-model", "nonsense"),
                "".byteInputStream(),
                java.io.ByteArrayOutputStream(),
                java.io.PrintStream(err2, true, Charsets.UTF_8)
            )
        )
        assertTrue(
            "unknown model \"nonsense\": hymt3-7b, hymt3-1.8b, translategemma-4b, translategemma-12b, or old" in err2.toString(
                Charsets.UTF_8
            ), err2.toString()
        )
    }
}
