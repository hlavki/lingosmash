package eu.hlavki.lingosmash

import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.file.Files
import java.nio.file.Path

/** The most bytes a glossary may have: a hundred thousand terms fit, and a film chosen by mistake is not read whole. */
private const val MAX_BYTES = 10_000_000

/**
 * The file of `--glossary`, or of the window's settings: a term, a tab and its translation on every line, as a
 * spreadsheet saves two columns. An empty line and one that starts with `#` are skipped. What is wrong is told by the
 * number of its line, without a word of it: the terms are the user's.
 */
object GlossaryFile {
    /** Reads [file]; a [Failure] says why it is no glossary. */
    fun read(file: Path): Glossary {
        if (Files.notExists(file)) throw Failure("no such file: $file")
        val text = try {
            // no more than that is read, whatever size the file says it has: a device has none
            val bytes = Files.newInputStream(file).use { it.readNBytes(MAX_BYTES + 1) }
            if (bytes.size > MAX_BYTES) throw Failure("$file is no glossary: it has more than ${MAX_BYTES / 1_000_000} MB")
            // refuses what is not UTF-8; without the byte order mark that Windows programs put at the start
            Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            throw Failure("$file is not UTF-8 text: save it as text with tabs, in UTF-8")
        } catch (e: IOException) {
            throw Failure("cannot read $file: ${describe(e)}")
        }
        val terms = mutableListOf<Term>()
        val lineOf = mutableMapOf<String, Int>()
        for ((i, line) in text.lines().withIndex()) {
            if (line.isBlank() || line.startsWith("#")) continue
            fun refuse(why: String): Nothing = throw Failure("line ${i + 1} of $file $why")
            val columns = line.split('\t').map(String::trim).dropLastWhile(String::isEmpty)
            when {
                '\t' !in line -> refuse("has no tab: a line is a term, a tab and its translation")
                columns.size > 2 -> refuse("has more than two columns: a line is a term, a tab and its translation")
                columns.size < 2 -> refuse("has no translation after the tab")
                !Glossary.hasWords(columns[0]) -> refuse("has no word before the tab")
            }
            val earlier = lineOf.putIfAbsent(columns[0].lowercase(), i + 1)
            if (earlier != null) refuse("has the term of line $earlier again: a term has one translation")
            terms += Term(columns[0], columns[1])
        }
        if (terms.isEmpty()) throw Failure("$file has no terms: a line is a term, a tab and its translation")
        return Glossary(terms)
    }
}
