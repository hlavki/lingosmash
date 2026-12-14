package eu.hlavki.lingosmash

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class Utf8DecoderTest {
    // 1, 2, 3 and 4 byte sequences; the emoji is a surrogate pair in a Java string
    private val text = "Nebuď nervózny: 日本語, 😀 and 👍🏽."
    private val bytes = text.toByteArray(Charsets.UTF_8)

    private fun decode(chunks: List<ByteArray>): String {
        val decoder = Utf8Decoder()
        return chunks.joinToString("") { decoder.decode(it) } + decoder.finish()
    }

    @Test
    fun `whole text in one piece`() {
        assertEquals(text, decode(listOf(bytes)))
    }

    @Test
    fun `split in two at every byte`() {
        for (cut in 0..bytes.size) {
            assertEquals(text, decode(listOf(bytes.copyOfRange(0, cut), bytes.copyOfRange(cut, bytes.size))), "cut at $cut")
        }
    }

    @Test
    fun `one byte at a time`() {
        assertEquals(text, decode(bytes.map { byteArrayOf(it) }))
    }

    @Test
    fun `random pieces, some of them empty`() {
        val random = Random(42)
        repeat(200) {
            val chunks = mutableListOf<ByteArray>()
            var start = 0
            while (start < bytes.size) {
                val end = minOf(bytes.size, start + random.nextInt(0, 6))
                chunks += bytes.copyOfRange(start, end)
                start = end
            }
            assertEquals(text, decode(chunks))
        }
    }

    @Test
    fun `nothing is written before a character is complete`() {
        val decoder = Utf8Decoder()
        val emoji = "😀".toByteArray(Charsets.UTF_8)
        assertEquals(4, emoji.size)
        assertEquals("", decoder.decode(emoji.copyOfRange(0, 1)))
        assertEquals("", decoder.decode(emoji.copyOfRange(1, 3)))
        assertEquals("😀", decoder.decode(emoji.copyOfRange(3, 4)))
        assertEquals("", decoder.finish())
    }

    @Test
    fun `a long piece`() {
        val long = "ž".repeat(256) // 512 bytes, the size of the longest piece of Hy-MT3-1.8B
        assertEquals(long, decode(listOf(long.toByteArray(Charsets.UTF_8))))
    }

    @Test
    fun `text that stops inside a character ends with the replacement character`() {
        val cut = "ok 😀".toByteArray(Charsets.UTF_8).let { it.copyOfRange(0, it.size - 1) }
        assertEquals("ok \uFFFD", decode(listOf(cut)))
    }

    @Test
    fun `bytes that are not UTF-8 are replaced, the text around them is kept`() {
        val broken = "a".toByteArray() + byteArrayOf(0xFF.toByte()) + "b".toByteArray()
        assertEquals("a\uFFFDb", decode(listOf(broken)))
    }
}
