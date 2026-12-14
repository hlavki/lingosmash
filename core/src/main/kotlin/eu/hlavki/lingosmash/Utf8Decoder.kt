package eu.hlavki.lingosmash

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction

/**
 * Turns the bytes of tokens into text, piece by piece. A token often ends in the middle of a UTF-8
 * sequence (an accented letter is two bytes, an emoji four, and they need not come in one token), so the
 * unfinished end of a piece waits for the next one. `String(bytes)` per token would print U+FFFD instead.
 */
class Utf8Decoder {
    private val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)

    /** The start of a character whose remaining bytes have not arrived yet: at most 3 bytes. */
    private var unfinished = ByteArray(0)

    /** The characters that are complete with [piece]. */
    fun decode(piece: ByteArray): String = decode(piece, endOfInput = false)

    /** What is left when no more bytes will come: U+FFFD if the text stopped inside a character, else nothing. */
    fun finish(): String = decode(ByteArray(0), endOfInput = true)

    private fun decode(piece: ByteArray, endOfInput: Boolean): String {
        val bytes = ByteBuffer.wrap(unfinished + piece)
        val chars = CharBuffer.allocate(bytes.remaining() + 1) // UTF-8 never gives more chars than bytes
        decoder.decode(bytes, chars, endOfInput)
        if (endOfInput) decoder.flush(chars)
        unfinished = ByteArray(bytes.remaining()).also { bytes.get(it) }
        return chars.flip().toString()
    }
}
