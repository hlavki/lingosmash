package eu.hlavki.lingosmash

import java.io.OutputStream

/**
 * Writes a text that arrives in pieces, as UTF-8 and without the whitespace around it. Whitespace waits
 * until a visible character follows it, so the line end that some models put after their answer is never
 * written. Everything else goes out at once, unbuffered.
 */
class TrimmedOutput(private val out: OutputStream) {
    private var started = false

    /** The whitespace since the last visible character. */
    private var held = ""

    /** Throws an IOException when the text cannot be written. */
    fun write(piece: String) {
        val text = held + piece
        val visible = text.trimEnd()
        held = text.substring(visible.length)
        if (visible.isEmpty()) return
        out.write((if (started) visible else visible.trimStart()).toByteArray())
        started = true
    }
}
