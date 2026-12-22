package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Lets the translation of [text] through to [out] unless the model translates the background it was given with
 * the text: Hy-MT3 1.8B does so now and then, mostly for a heading or a name. Such an answer begins with the
 * template's own heading ("[Background Information]", translated); to a short text it may also be far too long,
 * or have more lines. It ends with [BackgroundTranslated] before any of it is written. So the first character is
 * waited for, and all of the answer to a short text. Measured in docs/research/background-answered.md.
 */
internal class BackgroundWatch(private val text: String, private val out: OutputStream) : OutputStream() {
    private val held = ByteArrayOutputStream()
    private var decided = false

    override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

    // the translator writes whole characters at a time: what is held decodes as it is
    override fun write(buffer: ByteArray, offset: Int, length: Int) {
        if (decided) return out.write(buffer, offset, length)
        held.write(buffer, offset, length)
        val answer = held.toString(Charsets.UTF_8)
        if (answer.startsWithBracket() && !text.startsWithBracket()) throw BackgroundTranslated()
        if (text.length > SHORT) release()
        else if (answer.length > 4 * text.length + 40 || answer.lines().size > text.lines().size) throw BackgroundTranslated()
    }

    /** At the end of the answer: what is held is the translation. */
    fun release() {
        if (decided) return
        decided = true
        held.writeTo(out)
    }

    override fun flush() = out.flush()

    private fun String.startsWithBracket() = firstOrNull()?.let { it in BRACKETS } == true

    private companion object {
        /** What the template's heading begins with, also in Chinese and Japanese. */
        const val BRACKETS = "[【［"

        /** Up to so many characters a text is translated in a moment, and its translation can wait for its end. */
        const val SHORT = 60
    }
}

/** Ends an answer that translates the background: an exception from the stream ends it ([Generator.generate]). */
internal class BackgroundTranslated : RuntimeException(null, null, false, false)
