package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.document.DocumentFiles
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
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

    private fun cli(vararg arguments: String): Triple<Int, String, String> {
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val status = run(arrayOf("--server", fake.url, "--to", "sk", *arguments), "".byteInputStream(), out, java.io.PrintStream(err, true, Charsets.UTF_8))
        return Triple(status, out.toString(Charsets.UTF_8), err.toString(Charsets.UTF_8))
    }

    @Test
    fun `--document writes the translation next to the document, and never over a file`(@TempDir dir: Path) {
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>Good morning</w:t></w:r></w:p>")
        val (status, out, err) = cli("--document", file.toString())
        assertEquals(0, status, err)
        assertEquals("", out, "standard output is for a translated text")
        val translated = dir.resolve("report.sk.docx")
        assertContains(err, "the translation is in $translated")
        assertContains(DocumentFiles.read(translated, "word/document.xml"), ">Dobré ráno</w:t>")
        assertContains(DocumentFiles.read(file, "word/document.xml"), "<w:t>Good morning</w:t>")

        val asked = fake.calls.count { it.path == "/completion" }
        val (again, _, why) = cli("--document", file.toString())
        assertEquals(2, again)
        assertContains(why, "exists already and is not replaced")
        assertEquals(0, cli("--document", file.toString(), "--output", dir.resolve("other.docx").toString()).first)
        assertEquals(2, cli("--document", file.toString(), "--output", dir.resolve("other.docx").toString()).first)
        assertEquals(asked + 1, fake.calls.count { it.path == "/completion" }, "what is refused is not translated first")
    }

    @Test
    fun `--bilingual keeps the original in a file of its own, beside the translation alone`(@TempDir dir: Path) {
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>Good morning</w:t></w:r></w:p>").toString()
        assertEquals(0, cli("--document", file).first)
        val (status, _, err) = cli("--bilingual", "--document", file)
        assertEquals(0, status, err)
        val translated = dir.resolve("report.sk.bilingual.docx")
        assertContains(err, "the translation is in $translated")
        val xml = DocumentFiles.read(translated, "word/document.xml")
        assertContains(xml, """<w:t>Good morning</w:t></w:r><w:r><w:br/><w:t xml:space="preserve">Dobré ráno</w:t>""")
        assertContains(cli("--bilingual", "--document", file).also { assertEquals(2, it.first) }.third, "exists already and is not replaced")
        assertContains(cli("--bilingual").also { assertEquals(2, it.first) }.third, "--bilingual is for --document")
    }

    @Test
    fun `--document says what it cannot do before it asks a model`(@TempDir dir: Path) {
        val empty = DocumentFiles.docx(dir, "<w:p><w:r><w:t>42</w:t></w:r></w:p>").toString()
        assertContains(cli("--document", empty).also { assertEquals(1, it.first) }.third, "has no text to translate")
        assertContains(cli("--document", empty, "and a text").also { assertEquals(2, it.first) }.third, "takes no text besides the file")
        val text = DocumentFiles.docx(dir, "<w:p><w:r><w:t>Good morning</w:t></w:r></w:p>").toString()
        val nowhere = dir.resolve("none").resolve("a.docx").toString()
        assertContains(cli("--document", text, "--output", nowhere).also { assertEquals(2, it.first) }.third, "there is no such folder")
        assertContains(cli("--output", "x.docx", "a text").also { assertEquals(2, it.first) }.third, "--output is for --document")
        assertEquals(0, fake.calls.count { it.path == "/completion" })
    }

    private fun glossary(dir: Path): String = Files.writeString(dir.resolve("lease.tsv"), "deposit\tkaucia\nlandlord\tmajiteľ bytu\n").toString()

    @Test
    fun `--glossary sends the terms that are in a text, and -v tells how many without telling them`(@TempDir dir: Path) {
        val glossary = glossary(dir)
        val sent = tokenized("--to", "sk", "--glossary", glossary, "The deposits")
        assertContains(sent, "deposit translates to kaucia")
        assertFalse("majiteľ bytu" in sent, "it is not in the text")
        assertEquals(tokenized("--to", "sk", "Good morning"), tokenized("--to", "sk", "--glossary", glossary, "Good morning"))

        val (status, out, err) = cli("-v", "--glossary", glossary, "The deposits")
        assertEquals(0, status, err)
        assertEquals("Dobré ráno\n", out)
        assertEquals("glossary: terms: 2, texts with a term: 1 of 1\n", err)
        assertEquals("", cli("--glossary", glossary, "The deposits").third)
    }

    @Test
    fun `--glossary goes with a document too`(@TempDir dir: Path) {
        val file = DocumentFiles.docx(dir, "<w:p><w:r><w:t>Good morning</w:t></w:r></w:p><w:p><w:r><w:t>The deposit</w:t></w:r></w:p>")
        val (status, _, err) = cli("-v", "--glossary", glossary(dir), "--document", file.toString())
        assertEquals(0, status, err)
        assertContains(err, "glossary: terms: 2, texts with a term: 1 of 2\n")
        val sent = fake.calls.filter { it.path == "/tokenize" }.map { it.body!!.getString("content") }
        assertContains(sent, "Good morning\n\ndeposit translates to kaucia")
    }

    @Test
    fun `--glossary is refused before a model is asked, for a file that is none and for TranslateGemma`(@TempDir dir: Path) {
        val bad = Files.writeString(dir.resolve("bad.tsv"), "deposit, kaucia\n").toString()
        val (status, _, err) = cli("--glossary", bad, "The deposit")
        assertEquals(1, status)
        assertEquals("lingosmash: line 1 of $bad has no tab: a line is a term, a tab and its translation\n", err)
        assertEquals(0, fake.calls.size)

        fake.chatTemplate = "{{ source_lang_code }}"
        val (gemma, _, why) = cli("--from", "en", "--glossary", glossary(dir), "The deposit")
        assertEquals(2, gemma)
        assertEquals("lingosmash: this model takes no --glossary: hymt3-7b and hymt3-1.8b do\n", why)
        assertEquals(0, fake.calls.count { it.path == "/completion" })
        // a known model is refused without its file, which would be downloaded first
        val none = ByteArrayOutputStream()
        val args = arrayOf("--model", "translategemma-12b", "--lib-dir", "$dir", "--from", "en", "--to", "sk", "--glossary", glossary(dir), "The deposit")
        assertEquals(2, run(args, "".byteInputStream(), ByteArrayOutputStream(), java.io.PrintStream(none, true, Charsets.UTF_8)))
        assertContains(none.toString(Charsets.UTF_8), "this model takes no --glossary")
    }
}
