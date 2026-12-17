package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** `lingosmash --server` against the fake llama-server of core's tests. */
class ServerCliTest {
    private val fake = FakeLlamaServer()

    @AfterTest
    fun stop() = fake.close()

    @Test
    fun `the command line translates with a server`() {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, "--to", "sk", "Good morning"),
            "".byteInputStream(), out, java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(0, status, err.toString(Charsets.UTF_8))
        assertEquals("Dobré ráno\n", out.toString(Charsets.UTF_8))

        val info = ByteArrayOutputStream()
        assertEquals(0, run(arrayOf("--server", fake.url, "--info"), "".byteInputStream(), info, java.io.PrintStream(err)))
        assertContains(info.toString(Charsets.UTF_8), "prompt profile:   hymt3-7b")
        assertContentEquals(listOf<String>(), err.toString(Charsets.UTF_8).lines().filter { it.isNotBlank() })
    }

    /** Everything the command line had tokenized for its prompts, with [arguments]. */
    private fun tokenized(vararg arguments: String): String {
        fake.calls.clear()
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, *arguments), "".byteInputStream(), ByteArrayOutputStream(),
            java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(0, status, err.toString(Charsets.UTF_8))
        return fake.calls.filter { it.path == "/tokenize" }.joinToString("\n") { it.body!!.getString("content") }
    }

    @Test
    fun `--from tells Hy-MT3 a source that is not English, and nothing without it`() {
        assertContains(tokenized("--from", "de", "--to", "sk", "Gift"), "The source text is in German.")
        assertFalse("source text" in tokenized("--to", "sk", "Gift"))
        assertFalse("source text" in tokenized("--from", "en", "--to", "sk", "Gift"), "English is what the model takes a text for")
    }

    @Test
    fun `--from with a language the model does not know is a usage error`() {
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, "--from", "klingon", "--to", "sk", "Gift"), "".byteInputStream(),
            ByteArrayOutputStream(), java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(2, status)
        assertContains(err.toString(Charsets.UTF_8), "unknown language \"klingon\"")
    }

    @Test
    fun `an answer that stops without its end fails the command line with the server's words`() {
        fake.endWithoutStop = true
        val err = ByteArrayOutputStream()
        val status = run(
            arrayOf("--server", fake.url, "--to", "sk", "Good morning"),
            "".byteInputStream(), ByteArrayOutputStream(), java.io.PrintStream(err, true, Charsets.UTF_8),
        )
        assertEquals(1, status)
        assertContains(err.toString(Charsets.UTF_8), "lingosmash: the llama-server at ${fake.url}/ ended its answer")
    }
}
