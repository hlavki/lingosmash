package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.FormattedTranslation
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.test.assertNotNull

/** Documents for the tests: made here, entry by entry, with only what a test is about. */
object DocumentFiles {
    private const val W = """xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main""""
    private const val TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml"
    const val ODT = "application/vnd.oasis.opendocument.text"

    /** A .docx whose body is [body]; [parts] are further parts by name (`footnotes`), each with its content. */
    fun docx(dir: Path, body: String, parts: Map<String, String> = emptyMap(), others: Map<String, ByteArray> = emptyMap()): Path {
        val types = parts.keys.joinToString("") { """<Override PartName="/word/$it.xml" ContentType="$TYPE.${it.substringAfterLast('/').trimEnd { c -> c.isDigit() }}+xml"/>""" }
        val entries = mapOf(
            "[Content_Types].xml" to """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Override PartName="/word/document.xml" ContentType="$TYPE.document.main+xml"/>$types</Types>""".toByteArray(),
            "word/document.xml" to """<w:document $W><w:body>$body</w:body></w:document>""".toByteArray(),
        ) + parts.map { (name, xml) -> "word/$name.xml" to (if (name.endsWith("settings")) "settings" else "part").let { """<w:$it $W>$xml</w:$it>""" }.toByteArray() } + others
        return zip(dir.resolve("report.docx"), entries)
    }

    /** An .odt whose text is [body], with [styles] for its headers. */
    fun odt(dir: Path, body: String, styles: String = "", others: Map<String, ByteArray> = emptyMap()): Path {
        val names = listOf("office", "text", "draw", "style").joinToString(" ") { """xmlns:$it="urn:oasis:names:tc:opendocument:xmlns:$it:1.0"""" } +
                """ xmlns:xlink="http://www.w3.org/1999/xlink""""
        val entries = mapOf(
            "mimetype" to ODT.toByteArray(),
            "content.xml" to """<office:document-content $names><office:body><office:text>$body</office:text></office:body></office:document-content>""".toByteArray(),
            "styles.xml" to """<office:document-styles $names>$styles</office:document-styles>""".toByteArray(),
        ) + others
        return zip(dir.resolve("report.odt"), entries)
    }

    fun zip(file: Path, entries: Map<String, ByteArray>): Path {
        ZipOutputStream(Files.newOutputStream(file)).use { out ->
            for ((name, bytes) in entries) {
                val entry = ZipEntry(name)
                if (name == "mimetype") {
                    entry.method = ZipEntry.STORED
                    entry.size = bytes.size.toLong()
                    entry.crc = CRC32().apply { update(bytes) }.value
                }
                out.putNextEntry(entry)
                out.write(bytes)
                out.closeEntry()
            }
        }
        return file
    }

    fun read(file: Path, entry: String): String = ZipFile(file.toFile()).use { it.getInputStream(it.getEntry(entry)).readBytes().toString(Charsets.UTF_8) }

    /** What is in the element [name] of [xml], the first and outermost one. */
    fun inside(xml: String, name: String): String = xml.substringAfter("<$name").substringAfter('>').substringBeforeLast("</$name>")

    /** What a document's texts, with tags, were translated to: those not in [answers] become `«...»`. Also what was asked. */
    class Answers(private val answers: Map<String, String> = emptyMap()) {
        val asked = mutableListOf<String>()

        fun translate(document: TextDocument): TextDocument.Outcome = document.translate({ text, texts, i ->
            check(texts[i] == text.plain)
            asked += text.tagged
            val answer = answers[text.tagged] ?: "«${text.tagged}»"
            FormattedTranslation(assertNotNull(text.read(answer, ""), "tags of $answer"), formatKept = true, complete = true)
        })
    }
}
