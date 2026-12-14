package eu.hlavki.lingosmash.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

class RateLimiterTest {
    @Test
    fun `a burst of the limit passes, then one request per share of the minute`() {
        var now = 0L
        val limiter = RateLimiter(perMinute = 3) { now }
        repeat(3) { assertTrue(limiter.allow("a")) }
        assertFalse(limiter.allow("a"))
        assertTrue(limiter.allow("b"), "every caller has a bucket of its own")
        now += 20_000_000_000 // 20 s: a third of the minute, one request back
        assertTrue(limiter.allow("a"))
        assertFalse(limiter.allow("a"))
    }

    @Test
    fun `no limit at 0`() {
        val limiter = RateLimiter(perMinute = 0) { 0 }
        repeat(1000) { assertTrue(limiter.allow("a")) }
    }
}

class PromptsTest {
    private val german = Languages.HYMT3.find("de")!!
    private val slovak = Languages.TRANSLATEGEMMA.find("sk")!!

    @Test
    fun `the model is told from its chat template`() {
        assertEquals(Prompts.HYMT3_7B, Prompts.detect("...<|extra_0|>..."))
        assertEquals(Prompts.HYMT3_1_8B, Prompts.detect("...<\uFF5Chy_User\uFF5C>..."))
        assertEquals(Prompts.TRANSLATEGEMMA, Prompts.detect("... source_lang_code ..."))
        assertNull(Prompts.detect("{{ messages }}"))
        assertNull(Prompts.detect(null))
    }

    @Test
    fun `the prompts are the app's, word for word`() {
        // the app's Profile.kt, in this repository: the server must ask the models as the app does
        val app = Files.readString(Path.of("../app/src/main/kotlin/eu/hlavki/lingosmash/Profile.kt"))
        fun literal(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n").replace("\"", "\\\"")
            .replace("\uFF5C", "\\uFF5C").replace("\u2581", "\\u2581")
        for (piece in listOf(
            "Translate the following text into ", "Note that you should only output the translated result without any additional explanation:\n\n",
            "<|startoftext|>", "<\uFF5Chy_begin\u2581of\u2581sentence\uFF5C><\uFF5Chy_User\uFF5C>", "<|extra_0|>", "<\uFF5Chy_Assistant\uFF5C>",
            "<end_of_turn>\n<start_of_turn>model\n", "Please translate the following ",
        )) {
            assertTrue(literal(piece) in app || piece in app, "the app's Profile.kt has no \"${literal(piece)}\"")
        }
        assertTrue(Prompts.HYMT3_7B.prefix(null, german).endsWith("Translate the following text into German. Note that you should only output the translated result without any additional explanation:\n\n"))
        assertTrue(Prompts.TRANSLATEGEMMA.prefix(german, slovak).contains("professional German (de) to Slovak (sk) translator"))
    }

    @Test
    fun `languages by code, region code or English name`() {
        assertEquals("Slovak", Languages.HYMT3.find("sk-SK")?.name)
        assertEquals("German", Languages.HYMT3.find("german")?.code?.let { Languages.HYMT3.find(it)?.name })
        assertNull(Languages.HYMT3.find("Klingon"))
        assertNull(Languages.TRANSLATEGEMMA.find("sk-XX"), "TranslateGemma takes its own codes only")
    }
}
