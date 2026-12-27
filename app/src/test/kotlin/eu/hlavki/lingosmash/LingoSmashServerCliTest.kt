package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.api.v1.Formality as ApiFormality
import eu.hlavki.lingosmash.document.DocumentFiles
import io.grpc.Status
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `lingosmash --server grpc://...` against [FakeLingoSmashServer], as [ServerCliTest] is for a llama-server. */
class LingoSmashServerCliTest {
    private val fake = FakeLingoSmashServer()

    @AfterTest
    fun stop() = fake.close()

    private class Run(val status: Int, val out: String, val err: String)

    private fun lingosmash(vararg arguments: String): Run {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(arrayOf(*arguments), "".byteInputStream(), out, PrintStream(err, true, Charsets.UTF_8))
        return Run(status, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    @Test
    fun `the command line translates through a LingoSmash server, and only the translation goes to standard output`() {
        val run = lingosmash("--server", fake.url, "--to", "sk", "Good morning")
        assertEquals(0, run.status, run.err)
        assertEquals("[Slovak] Good morning\n", run.out)
        assertEquals("", run.err)
        val info = lingosmash("--server", fake.url, "--info")
        assertContains(info.out, "LingoSmash server:  ${fake.url}")
        assertContains(info.out, "prompt profile:   hymt3-7b")
        val languages = lingosmash("--server", fake.url, "--list-languages")
        assertTrue(languages.out.lines().any { it.startsWith("sk") && it.endsWith("Slovak") }, languages.out)
    }

    @Test
    fun `an out-of-date server is named when the run asks for what it ignores`() {
        fake.outdated = true
        val plain = lingosmash("--server", fake.url, "--to", "sk", "Good morning")
        assertEquals(0, plain.status, plain.err)
        assertEquals("", plain.err, "nothing asked that it ignores")
        val asked = lingosmash("--server", fake.url, "--to", "sk", "--formal", "--max-tokens", "64", "Good morning")
        assertEquals(0, asked.status, asked.err)
        assertEquals("[Slovak] Good morning\n", asked.out)
        assertContains(asked.err, "is older than this program and ignores --formal, --max-tokens: it needs an update")
        assertContains(lingosmash("--server", fake.url, "--info").out, "0.4.0 (older than this program: it needs an update)")
        fake.outdated = false
        assertEquals("", lingosmash("--server", fake.url, "--to", "sk", "--formal", "Good morning").err)
    }

    @Test
    fun `its wishes travel as the request's fields`() {
        val run = lingosmash("--server", fake.url, "--from", "de", "--to", "sk", "--formal", "--no-context", "--max-tokens", "40", "Gift")
        assertEquals(0, run.status, run.err)
        val request = fake.requests.single()
        assertEquals("de", request.sourceLanguage)
        assertEquals("sk", request.targetLanguage)
        assertEquals(ApiFormality.FORMALITY_FORMAL, request.formality)
        assertTrue(request.noContext)
        assertEquals(40, request.maxTokens)
    }

    @Test
    fun `what cannot be asked is a usage error, what the server refuses a failure in its words, a cut a warning`() {
        assertEquals(2, lingosmash("--server", fake.url, "--profile", "hymt3-7b", "--to", "sk", "Hi").status)
        // known before any call: a server that is not there changes nothing, and neither does what is asked
        for (asked in listOf(listOf("--to", "sk", "Hi"), listOf("--list-languages"), listOf("--info"))) {
            val args = listOf("--server", "grpc://127.0.0.1:1", "--profile", "hymt3-7b") + asked
            assertEquals(2, lingosmash(*args.toTypedArray()).status, asked.joinToString(" "))
        }
        assertEquals(2, lingosmash("--server", "grpc://host/a/path", "--to", "sk", "Hi").status)
        fake.failWith = Status.INVALID_ARGUMENT.withDescription("paragraph 1 makes a prompt of 5012 tokens")
        val refused = lingosmash("--server", fake.url, "--to", "sk", "Hi")
        assertEquals(1, refused.status)
        assertContains(refused.err, "refuses the request: paragraph 1 makes a prompt of 5012 tokens")
        fake.failWith = null
        fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("too many translations are waiting"), retryAfter = 1)
        val waited = lingosmash("--server", fake.url, "--to", "sk", "Hi")
        assertEquals("[Slovak] Hi\n", waited.out)
        assertContains(waited.err, "too many translations are waiting; trying again in 1 s")
        val cut = lingosmash("--server", fake.url, "--to", "sk", "--max-tokens", "2", "one two three")
        assertEquals(0, cut.status, cut.err)
        assertEquals("[Slovak] one\n", cut.out)
        assertContains(cut.err, "the token limit cut the translation short")
    }

    @Test
    fun `--document goes to a LingoSmash server with its wishes, and the translation is next to it`(@TempDir dir: Path) {
        val file = DocumentFiles.docx(dir, """<w:p><w:r><w:t xml:space="preserve">Good morning, my </w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>friend</w:t></w:r></w:p><w:p><w:r><w:t>Long one</w:t></w:r></w:p>""")
        fake.refusals += FakeLingoSmashServer.Refusal(Status.UNAVAILABLE.withDescription("stopping"), pieces = 1)
        val run = lingosmash("--server", fake.url, "--to", "sk", "--formal", "--no-context", "--stats", "--document", file.toString())
        assertEquals(0, run.status, run.err)
        assertEquals("", run.out)
        val translated = dir.resolve("${file.fileName.toString().removeSuffix(".docx")}.sk.docx")
        assertContains(run.err, "the translation is in $translated")
        assertContains(run.err, "stopping; trying again in 1 s")
        assertContains(run.err, "1 of the texts were too long for the model")
        assertContains(run.err, "generated tokens: 2, total: ")
        val xml = DocumentFiles.read(translated, "word/document.xml")
        assertContains(xml, ">Good morning, my</w:t>")
        assertContains(xml, """<w:rPr><w:b/></w:rPr><w:t xml:space="preserve">friend</w:t>""")
        assertContains(xml, "Long one", message = "it stays as it was")
        val request = fake.documentRequests.first()
        assertEquals(ApiFormality.FORMALITY_FORMAL, request.formality)
        assertTrue(request.noContext)
    }

    @Test
    fun `--glossary is refused for a LingoSmash server before anything is sent to it`(@TempDir dir: Path) {
        val glossary = Files.writeString(dir.resolve("lease.tsv"), "deposit\tkaucia\n").toString()
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>The deposit</w:t></w:r></w:p>").toString()
        for (asked in listOf(listOf("The deposit"), listOf("--document", file))) {
            val run = lingosmash("--server", fake.url, "--to", "sk", "--glossary", glossary, *asked.toTypedArray())
            assertEquals(2, run.status)
            assertEquals("lingosmash: --glossary is for a model here or a llama-server: a LingoSmash server takes no terms yet\n", run.err)
        }
        assertEquals(0, fake.requests.size + fake.documentRequests.size)
    }

    @Test
    fun `--bilingual is the program's own, a LingoSmash server gets the texts alone`(@TempDir dir: Path) {
        val file = DocumentFiles.docx(dir, """<w:p><w:r><w:t xml:space="preserve">Good morning, my </w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>friend</w:t></w:r></w:p>""").toString()
        assertEquals(0, lingosmash("--server", fake.url, "--to", "sk", "--document", file).status)
        val run = lingosmash("--server", fake.url, "--to", "sk", "--bilingual", "--document", file)
        assertEquals(0, run.status, run.err)
        val (alone, bilingual) = fake.documentRequests.toList()
        assertEquals(alone, bilingual)
        val friend = """<w:r><w:rPr><w:b/></w:rPr><w:t%s>friend</w:t></w:r>"""
        assertContains(
            DocumentFiles.read(dir.resolve("report.sk.bilingual.docx"), "word/document.xml"),
            """my </w:t></w:r>${friend.format("")}<w:r><w:br/><w:t xml:space="preserve">[Slovak] </w:t><w:t xml:space="preserve">Good morning, my</w:t><w:t xml:space="preserve"> </w:t></w:r>${friend.format(""" xml:space="preserve"""")}</w:p>""",
        )
    }
}
