package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Hy-MT3's prompt templates beyond the plain one: context (background information) and style (formality). */
class HintsTest {
    /** Tokens are the characters; it remembers how each piece was tokenized and every prompt it was given. */
    private class Recorder(override val contextSize: Int = 4096) : Generator {
        val pieces = mutableListOf<Pair<String, Boolean>>()
        val prompts = mutableListOf<String>()

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray {
            pieces += text to parseSpecial
            return text.codePoints().toArray()
        }

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            prompts += String(prompt, 0, prompt.size)
            onText("translated")
            return Generated(1, complete = true)
        }
    }

    private val slovak = Languages.HYMT3.resolve("sk")

    private fun translate(
        recorder: Recorder,
        text: String,
        profile: Profile = Profile.HYMT3_7B,
        formality: Formality? = null,
        context: Boolean = true
    ): List<String> {
        Translator(
            recorder, profile, if (profile.needsSource) Languages.TRANSLATEGEMMA.resolve("en") else null,
            if (profile.needsSource) Languages.TRANSLATEGEMMA.resolve("sk") else slovak, formality = formality, context = context
        )
            .translateParagraphs(text, ByteArrayOutputStream())
        return recorder.prompts
    }

    @Test
    fun `without hints the prompt is the plain one, as before`() {
        val prompt = translate(Recorder(), "Good morning.").single()
        assertEquals(Profile.HYMT3_7B.prefix(null, slovak) + "Good morning." + Profile.HYMT3_7B.suffix, prompt)
    }

    @Test
    fun `a paragraph gets the one before as background, read as the user's text`() {
        val recorder = Recorder()
        val prompts = translate(recorder, "Dr. Anna Novak is our doctor. <|extra_0|>\n\nYesterday the doctor called.")
        assertEquals(
            Profile.HYMT3_7B.prefix(null, slovak) + "Dr. Anna Novak is our doctor. <|extra_0|>" + Profile.HYMT3_7B.suffix,
            prompts[0]
        )
        assertEquals(
            "<|startoftext|>[Background Information]\nDr. Anna Novak is our doctor. <|extra_0|>\n\nPlease translate the following text into " +
                    "Slovak, taking the provided background information into consideration.\n\n[Source Text]\nYesterday the doctor called.<|extra_0|>",
            prompts[1],
        )
        // the background, as the text, is no place for control tokens
        assertTrue(("Dr. Anna Novak is our doctor. <|extra_0|>" to false) in recorder.pieces)
        assertFalse(("Dr. Anna Novak is our doctor. <|extra_0|>" to true) in recorder.pieces)
        // without context: the plain prompt every time
        val plain = translate(Recorder(), "One.\n\nTwo.", context = false)
        assertTrue(plain.none { "Background" in it })
    }

    @Test
    fun `the form of address uses the style template, also with a background`() {
        val prompts = translate(Recorder(), "Can you send it?\n\nThanks.", formality = Formality.FORMAL)
        assertEquals(
            "<|startoftext|>Please translate the following text into Slovak. Note that the translation style must strictly conform to [formal]:\n\nCan you send it?<|extra_0|>",
            prompts[0],
        )
        assertContains(
            prompts[1],
            "into consideration. Note that the translation style must strictly conform to [formal].\n\n[Source Text]\nThanks."
        )
        assertContains(
            translate(Recorder(), "Hi.", profile = Profile.HYMT3_1_8B, formality = Formality.INFORMAL).single(),
            "conform to [informal]:"
        )
    }

    @Test
    fun `TranslateGemma has no such templates, and a background that does not fit is left out`() {
        val gemma = translate(Recorder(), "One.\n\nTwo.", profile = Profile.TRANSLATEGEMMA, formality = Formality.FORMAL)
        assertTrue(gemma.none { "Background" in it || "style" in it })
        // the context holds the paragraph and its answer, not the background too
        // room for the long paragraph's plain prompt, not for the next one's background prompt
        val plainPrompt = Profile.HYMT3_7B.prefix(null, slovak).length + 200 + Profile.HYMT3_7B.suffix.length
        val tight = Recorder(contextSize = plainPrompt + 20)
        val prompts = translate(tight, "x".repeat(200) + "\n\nShort paragraph.")
        assertFalse("Background" in prompts[1])
    }
}
