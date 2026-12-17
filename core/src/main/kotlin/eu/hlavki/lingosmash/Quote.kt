package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * A quoted paragraph as Markdown and e-mail write it: every line starts with the same [marker] ("> ", ">> ").
 * Left in the text, the marker is the model's to keep, and it does not always ("> Note: ..." came back without
 * it). So the model gets the [text] without the markers, and its answer gets the marker back before every line.
 */
class Quote private constructor(val marker: String, val text: String) {
    /** [out] with the marker before every line written to it; a line with nothing on it gets it without its space. */
    fun marked(out: OutputStream): OutputStream = object : OutputStream() {
        private var atLineStart = true

        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            // one write for one: whoever reads the translation as it comes sees a piece per piece
            val marked = ByteArrayOutputStream(length + marker.length)
            for (i in offset until offset + length) {
                val byte = buffer[i]
                // a line end is one byte in UTF-8, and no part of another character
                val lineEnd = byte == '\n'.code.toByte()
                if (atLineStart) marked.write((if (lineEnd) marker.trimEnd() else marker).toByteArray())
                marked.write(byte.toInt())
                atLineStart = lineEnd
            }
            out.write(marked.toByteArray())
        }
    }

    companion object {
        /** The marker at the start of a quoted line: one or more ">", each with at most one space after it. */
        private val MARKER = Regex("""^ {0,3}>(?: ?>)* ?""")

        /** [paragraph] as a quote, or null when not every line of it is quoted, to the same depth, or nothing is said in it. */
        fun of(paragraph: String): Quote? {
            val lines = paragraph.split('\n')
            val markers = lines.map { MARKER.find(it)?.value ?: return null }
            val depth = markers.first().count { it == '>' }
            if (markers.any { marker -> marker.count { it == '>' } != depth }) return null
            val text = lines.indices.joinToString("\n") { lines[it].substring(markers[it].length) }
            if (text.isBlank()) return null
            // the first line's marker for every line, with the space that sets it off from the text
            return Quote(markers.first().trimEnd() + " ", text.trim())
        }
    }
}
