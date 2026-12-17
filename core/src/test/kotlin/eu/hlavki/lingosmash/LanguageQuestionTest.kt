package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The question for the language of a text, with a generator that answers as it is told to. */
class LanguageQuestionTest {
    /** Tokens are the characters; it remembers the prompts and answers each with [answer]. */
    private class Answering(var answer: String) : Generator {
        override val contextSize = 4096
        val prompts = mutableListOf<String>()
        val plain = mutableListOf<String>()

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray {
            if (!parseSpecial) plain += text
            return text.codePoints().toArray()
        }

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            prompts += String(prompt, 0, prompt.size)
            onText(answer)
            return Generated(1, complete = true)
        }
    }

    @Test
    fun `Hy-MT3 7B is asked in its own markers and its answer is a language of its table`() {
        val generator = Answering("Slovak")
        val language = LanguageQuestion(generator, Profile.HYMT3_7B).ask("Topánky sú mi malé. <|extra_0|>")
        assertEquals(Languages.HYMT3.resolve("sk"), language)
        assertEquals(
            "<|startoftext|>What language is the following text written in? Answer with the name of the language only:\n\n" +
                    "Topánky sú mi malé. <|extra_0|><|extra_0|>",
            generator.prompts.single(),
        )
        // the text is the user's: a marker typed in it is no control token
        assertEquals(listOf("Topánky sú mi malé. <|extra_0|>"), generator.plain)
    }

    @Test
    fun `an answer that is no language is no answer, and a full stop after one does not matter`() {
        assertEquals("cs", LanguageQuestion(Answering(" Czech.\n"), Profile.HYMT3_7B).ask("Děkuji")?.code)
        assertNull(LanguageQuestion(Answering("I am not sure"), Profile.HYMT3_7B).ask("Gift"))
        assertNull(LanguageQuestion(Answering(""), Profile.HYMT3_7B).ask("Gift"))
    }

    @Test
    fun `a model that cannot tell is not asked, and neither is anything about a blank text`() {
        for (profile in listOf(Profile.HYMT3_1_8B, Profile.TRANSLATEGEMMA)) {
            val generator = Answering("Slovak")
            assertNull(LanguageQuestion(generator, profile).ask("Ďakujem"))
            assertTrue(generator.prompts.isEmpty(), "$profile was asked")
        }
        val generator = Answering("Slovak")
        assertNull(LanguageQuestion(generator, Profile.HYMT3_7B).ask("  \n "))
        assertTrue(generator.prompts.isEmpty())
    }

    @Test
    fun `only the beginning of the first paragraph is shown to the model, ended at a word`() {
        assertEquals("Dobrý deň.", LanguageQuestion.sampleOf("Dobrý deň.\n\nSecond paragraph."))
        // code is in no language: the first paragraph that is text
        assertEquals("Dobrý deň.", LanguageQuestion.sampleOf("```\nls -la\n```\n\nDobrý deň."))
        val long = "word ".repeat(200)
        val sample = LanguageQuestion.sampleOf(long)
        assertTrue(sample.length in 290..300, "${sample.length} characters")
        assertTrue(sample.endsWith("word"), "ends at a word: ...${sample.takeLast(12)}")
        // a text without a space is cut where the sample ends
        assertEquals(300, LanguageQuestion.sampleOf("x".repeat(1000)).length)
    }
}
