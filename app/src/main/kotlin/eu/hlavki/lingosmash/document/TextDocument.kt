package eu.hlavki.lingosmash.document

import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.ParagraphTooLong
import eu.hlavki.lingosmash.describe
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.SAXException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * A document of a word processor, .docx or .odt: a zip archive with XML in it. Its text is translated where it
 * stands, paragraph by paragraph, and everything else in the file stays as it is: styles, pictures, tables.
 *
 * A .pdf holds letters on pages and no paragraphs to put a translation into. Its text becomes a .docx ([PdfLines],
 * [PdfParagraphs], [WordFile]), which is then translated like any other.
 */
class TextDocument private constructor(
    private val file: Path, val format: DocumentFormat, private val parts: Map<String, Document>,
    /** The archive's files, by name, where [file] is none: a PDF, whose text has become a document of Word's. */
    private val made: Map<String, ByteArray>? = null,
    /** Whether the translation has the original as well: each paragraph with its translation after it. */
    private val bilingual: Boolean = false,
) {
    /** A paragraph and what it is made of: passages to translate, and what is between and around them. */
    private class Paragraph(val element: Element, val inlines: List<List<Inline>>, val passages: List<Passage?>)

    private val paragraphs: List<List<Paragraph>> = parts.values.map { part ->
        format.acceptChanges(part)
        format.paragraphs(part).mapNotNull { element ->
            val pieces = splitAtTabs(format.read(element))
            val passages = pieces.map { if (it.singleOrNull() is Tab) null else Passage.of(it) }
            if (passages.all { it == null }) null else Paragraph(element, pieces, passages)
        }
    }

    /** How many texts there are to translate. */
    val passageCount: Int = paragraphs.sumOf { part -> part.sumOf { it.passages.filterNotNull().size } }

    /**
     * What became of the texts: how many lost their formatting, were cut short, or were too long and stay as they were.
     * [textOnly]: the translation has none of the document's pictures and layout, as one of a PDF.
     */
    class Outcome(val unformatted: Int, val cutShort: Int, val tooLong: Int, val textOnly: Boolean = false) {
        /** How many are not translated to their end, or not at all. */
        val unfinished: Int get() = cutShort + tooLong

        /** What the user should know, in sentences; none when all went well. */
        fun warnings(): List<String> = listOfNotNull(
            "it is a document with the text of the PDF: its pictures and its layout are not in it".takeIf { textOnly },
            "$unformatted of the texts lost bold, links or the like inside them: the model did not keep them".takeIf { unformatted > 0 },
            "the token limit cut $cutShort of the texts short (raise --max-tokens or --ctx)".takeIf { cutShort > 0 },
            "$tooLong of the texts were too long for the model and are not translated (raise --ctx)".takeIf { tooLong > 0 },
        )
    }

    /**
     * The name of the translation into [language], next to the document: `report.sk.docx`, or `report.sk.bilingual.docx`
     * with the original in it; the [number]th is `report.sk-2.docx`.
     */
    fun nameFor(language: String, number: Int = 1): Path {
        val name = file.fileName.toString()
        val extension = name.substringAfterLast('.', format.extension)
        val kind = if (bilingual) "$language.bilingual" else language
        val numbered = if (number == 1) kind else "$kind-$number"
        return file.resolveSibling("${name.removeSuffix(".$extension")}.$numbered.${if (made != null) format.extension else extension}")
    }

    /** The longest text: the one that tells the document's language best. */
    val longestText: String
        get() = paragraphs.flatten().flatMap { it.passages.filterNotNull() }.map { it.text.plain }.maxBy(String::length)

    /**
     * Translates every text with [translate], which gets it, all the texts of its part of the file without their
     * formatting, and which of them it is. [onProgress] is told how many are done.
     */
    fun translate(
        translate: (FormattedText<Inline>, List<String>, Int) -> FormattedTranslation<Inline>,
        onProgress: (Int) -> Unit = {},
    ): Outcome = translateParts({ texts, onText ->
        val plain = texts.map { it.plain }
        texts.mapIndexed { i, text ->
            try {
                translate(text, plain, i)
            } catch (_: ParagraphTooLong) {
                null
            } finally {
                onText()
            }
        }
    }, onProgress)

    /**
     * Translates every text with [translate], which gets all the texts of a part of the file at once, tells when
     * one is done, and gives their translations back, null for one too long for the model.
     */
    fun translateParts(
        translate: (List<FormattedText<Inline>>, onText: () -> Unit) -> List<FormattedTranslation<Inline>?>,
        onProgress: (Int) -> Unit = {},
    ): Outcome {
        var done = 0
        var unformatted = 0
        var cutShort = 0
        var tooLong = 0
        for (part in paragraphs) {
            val texts = part.flatMap { paragraph -> paragraph.passages.filterNotNull().map { it.text } }
            if (texts.isEmpty()) continue
            val translations = translate(texts) { onProgress(++done) }.iterator()
            for (paragraph in part) {
                var isTranslated = false
                val translated = paragraph.inlines.zip(paragraph.passages).flatMap { (inlines, passage) ->
                    if (passage == null) return@flatMap inlines
                    val translation = translations.next() ?: return@flatMap inlines.also { tooLong++ }
                    if (!translation.formatKept) unformatted++
                    if (!translation.complete) cutShort++
                    if (!translation.says(passage.text.plain)) isTranslated = true
                    passage.inlines(translation)
                }
                // not translated, or an answer that is the text itself (a name): nothing to put beside the original
                if (!bilingual) format.write(paragraph.element, translated) else if (isTranslated) format.append(paragraph.element, translated)
            }
        }
        // the settings are among the parts only when the original is kept
        parts.values.forEach(format::leaveBrokenLinesNarrow)
        return Outcome(unformatted, cutShort, tooLong, textOnly = made != null)
    }

    private fun FormattedTranslation<Inline>.says(text: String) = pieces.joinToString("") { it.text.orEmpty() }.trim() == text.trim()

    /** Writes the document as it is now to [target], which must not exist; every other entry of the file is copied. */
    fun write(target: Path) {
        // next to it first: a file with the name asked for is a whole document. A file that is there already is not ours
        val unfinished = generateSequence(1) { it + 1 }.map { target.resolveSibling("${target.fileName}.part${if (it == 1) "" else "$it"}") }
            .first { Files.notExists(it, LinkOption.NOFOLLOW_LINKS) }
        fun archive() = ZipOutputStream(Files.newOutputStream(unfinished, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE))
        try {
            if (made != null) {
                archive().use { out ->
                    for ((name, content) in made) {
                        out.putNextEntry(ZipEntry(name))
                        out.write(parts[name]?.let(Xml::write) ?: content)
                        out.closeEntry()
                    }
                    out.addPartsBeside(made.keys)
                }
            } else ZipFile(file.toFile()).use { zip ->
                archive().use { out ->
                    // a file can list a name twice; the last one counts, as it does for whoever reads it
                    for (entry in zip.names.map(zip::getEntry)) {
                        val part = parts[entry.name]
                        val copy = ZipEntry(entry.name).apply { time = entry.time }
                        // an .odt begins with its type, stored as it is, so that the file can be told by its first bytes
                        if (part == null && entry.method == ZipEntry.STORED) {
                            copy.method = ZipEntry.STORED
                            copy.size = entry.size
                            copy.crc = entry.crc
                        }
                        out.putNextEntry(copy)
                        if (part != null) out.write(Xml.write(part)) else zip.getInputStream(entry).use { it.copyTo(out) }
                        out.closeEntry()
                    }
                    out.addPartsBeside(zip.names)
                }
            }
            Files.move(unfinished, target)
        } catch (e: IOException) {
            throw Failure("cannot write $target: ${describe(e)}")
        } finally {
            Files.deleteIfExists(unfinished)
        }
    }

    /** Writes the parts that the file did not have ([MissingSettings]): their names are not among [names]. */
    private fun ZipOutputStream.addPartsBeside(names: Set<String>) {
        for ((name, part) in parts) if (name !in names) {
            putNextEntry(ZipEntry(name))
            write(Xml.write(part))
            closeEntry()
        }
    }

    companion object {
        /** The most bytes the texts of the file may have unpacked, together: thousands of pages. A small file can hold any size. */
        private const val MAX_TEXT = 128 shl 20

        private val WORD_PARTS = Regex(""".*wordprocessingml\.(?:document\.main|template\.main|header|footer|footnotes|endnotes)\+xml|application/vnd\.ms-word\.(?:document|template)\.macroEnabled\.main\+xml""")

        private val WORD_MAIN = Regex(""".*\.main\+xml""")

        /** Changed only where a translation follows its original ([DocumentFormat.leaveBrokenLinesNarrow]). */
        private val WORD_SETTINGS = Regex(""".*wordprocessingml\.settings\+xml""")

        /**
         * Reads [file], which has at least one text; a [Failure] says why it is no document this program can translate.
         * [bilingual]: its translation keeps the original, each paragraph with its translation on a new line.
         */
        fun open(file: Path, bilingual: Boolean = false): TextDocument =
            read(file, bilingual).also { if (it.passageCount == 0) throw Failure("$file has no text to translate") }

        private fun read(file: Path, bilingual: Boolean): TextDocument {
            if (!Files.isRegularFile(file)) throw Failure("no such file: $file")
            try {
                if (PdfLines.isPdf(file)) {
                    val made = WordFile.of(PdfParagraphs.of(PdfLines.read(file)))
                    val text = Xml.parse(made.getValue(WordFile.TEXT))
                    val settings = if (bilingual) MissingSettings.ofWord(WordFile.TEXT, text, made.keys) { Xml.parse(made.getValue(it)) } else emptyMap()
                    return TextDocument(file, WordFormat, mapOf(WordFile.TEXT to text) + settings, made, bilingual)
                }
                ZipFile(file.toFile()).use { zip ->
                    val type = zip.getEntry("mimetype")?.let { zip.read(it).toString(Charsets.US_ASCII).trim() }
                    if (type != null && type.startsWith("application/vnd.oasis.opendocument.text")) {
                        val manifest = zip.getEntry("META-INF/manifest.xml")?.let { zip.read(it).toString(Charsets.UTF_8) }.orEmpty()
                        if ("encryption-data" in manifest) throw protected(file)
                        // the text, and the headers and footers, which are part of the page styles
                        val parts = zip.parse(listOfNotNull("content.xml", "styles.xml", "settings.xml".takeIf { bilingual }), file)
                        val settings = if (bilingual && "settings.xml" !in parts) MissingSettings.ofOpenDocument(parts.values.first(), manifest) else emptyMap()
                        return TextDocument(file, OpenDocumentFormat, parts + settings, bilingual = bilingual)
                    }
                    val types = zip.getEntry(MissingSettings.TYPES)?.let { Xml.parse(zip.read(it)) }
                    fun named(type: Regex) = types?.documentElement?.elements.orEmpty()
                        .filter { it.localName == "Override" && type.matches(it.getAttribute("ContentType")) }
                        .map { it.getAttribute("PartName").removePrefix("/") }
                    val texts = named(WORD_PARTS)
                    if (texts.isEmpty()) throw notADocument(file)
                    val names = if (bilingual) texts + named(WORD_SETTINGS) else texts
                    val parts = zip.parse(names, file)
                    val main = named(WORD_MAIN).firstOrNull(parts::containsKey)
                    val settings = if (bilingual && names == texts && main != null) {
                        MissingSettings.ofWord(main, parts.getValue(main), zip.names) { Xml.parse(zip.read(zip.getEntry(it))) }
                    } else emptyMap()
                    return TextDocument(file, WordFormat, parts + settings, bilingual = bilingual)
                }
            } catch (_: ZipException) {
                // a .docx with a password is no zip archive but, as a .doc, the container of the old formats
                val start = Files.newInputStream(file).use { it.readNBytes(4) }
                if (start.contentEquals(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte()))) {
                    throw Failure("$file is a document of the old Word format or protected with a password: save it as .docx without one")
                }
                throw notADocument(file)
            } catch (e: SAXException) {
                throw Failure("$file is damaged: ${e.message}")
            } catch (e: IOException) {
                throw Failure("cannot read $file: ${describe(e)}")
            } catch (_: OutOfMemoryError) {
                // what was read of it is let go: the program goes on
                throw Failure("$file needs more memory than this program may take")
            }
        }

        private fun notADocument(file: Path) = Failure("$file is no document this program can translate: it takes .docx, .odt and .pdf")

        private fun protected(file: Path) = Failure("$file is protected with a password: save it without one")

        private fun ZipFile.parse(names: List<String>, file: Path): Map<String, Document> {
            var left = MAX_TEXT
            val parts = names.distinct().mapNotNull(::getEntry).associate { entry ->
                val bytes = read(entry, left)
                left -= bytes.size
                entry.name to Xml.parse(bytes)
            }
            if (parts.isEmpty()) throw Failure("$file is damaged: it has no text part")
            return parts
        }

        /** The names of what is in the file, in their order, each once. */
        private val ZipFile.names: Set<String> get() = entries().asSequence().map { it.name }.toCollection(LinkedHashSet())

        private fun ZipFile.read(entry: ZipEntry, most: Int = MAX_TEXT): ByteArray {
            val bytes = getInputStream(entry).use { it.readNBytes(most) }
            if (bytes.size == most) throw IOException("${entry.name} in it is too big")
            return bytes
        }

        /** [inlines] in lists of those between the tabs, and each tab in a list of its own. */
        private fun splitAtTabs(inlines: List<Inline>): List<List<Inline>> {
            val pieces = mutableListOf<MutableList<Inline>>()
            for (inline in inlines) {
                if (inline is Tab || pieces.isEmpty() || pieces.last().last() is Tab) pieces += mutableListOf(inline) else pieces.last() += inline
            }
            return pieces
        }
    }
}
