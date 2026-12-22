package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Hy-MT3's prompt templates beyond the plain one: context and the source language (background information) and
 * style (formality).
 */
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
    private val german = Languages.HYMT3.resolve("de")

    /** The prompts for [text]; [source] is the language Hy-MT3 is told (TranslateGemma is told English). */
    private fun translate(
        recorder: Recorder,
        text: String,
        profile: Profile = Profile.HYMT3_7B,
        formality: Formality? = null,
        context: Boolean = true,
        source: Language? = null,
    ): List<String> {
        Translator(
            recorder, profile, if (profile.needsSource) Languages.TRANSLATEGEMMA.resolve("en") else source,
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
    fun `a source that is not English is told as background information, after the paragraph before`() {
        val prompts = translate(Recorder(), "Gift\n\nRat", source = german)
        assertEquals(
            "<|startoftext|>[Background Information]\nThe source text is in German.\n\nPlease translate the following text into " +
                    "Slovak, taking the provided background information into consideration.\n\n[Source Text]\nGift<|extra_0|>",
            prompts[0],
        )
        // the paragraph before comes first: the other way round the model no longer read the text by it
        assertContains(prompts[1], "[Background Information]\nGift\n\nThe source text is in German.\n\nPlease translate")
        // it is no context: told also when every paragraph is translated on its own
        val alone = translate(Recorder(), "Gift\n\nRat", context = false, source = german)
        assertContains(alone[1], "[Background Information]\nThe source text is in German.\n\nPlease translate")
        // with a form of address: the style's sentence as with any background
        assertContains(
            translate(Recorder(), "Gift", formality = Formality.FORMAL, source = german).single(),
            "The source text is in German.\n\nPlease translate the following text into Slovak, taking the provided background " +
                    "information into consideration. Note that the translation style must strictly conform to [formal].",
        )
    }

    @Test
    fun `English as the source adds nothing, the model takes a text for English anyway`() {
        val english = Languages.HYMT3.resolve("en")
        val prompts = translate(Recorder(), "Gift\n\nRat", source = english)
        assertEquals(Profile.HYMT3_7B.prefix(null, slovak) + "Gift" + Profile.HYMT3_7B.suffix, prompts[0])
        assertFalse("source text is in" in prompts[1])
        assertEquals(null, Profile.HYMT3_7B.sourceNote(english))
        assertEquals(null, Profile.HYMT3_7B.sourceNote(null))
        assertEquals("The source text is in German.", Profile.HYMT3_1_8B.sourceNote(german))
        // TranslateGemma's own prompt names the source
        assertEquals(null, Profile.TRANSLATEGEMMA.sourceNote(Languages.TRANSLATEGEMMA.resolve("de")))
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

    @Test
    fun `a text translated in two goes has the background it has in one`() {
        val texts = listOf(700, 200, 90, 400, 2_500, 30, 980, 10, 10).mapIndexed { i, length -> "$i".repeat(length) }
        for (from in 1..texts.lastIndex) {
            val before = Translator.textsBefore(texts, from)
            val second = before + texts.drop(from)
            for (i in from..texts.lastIndex) {
                assertEquals(Translator.backgroundOf(texts, i), Translator.backgroundOf(second, i - from + before.size), "$i in a second go from $from")
            }
        }
    }
}
