package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Hy-MT3's prompt templates beyond the plain one: context and the source language (background information), style
 * (formality) and a glossary's terms.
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
        glossary: Glossary? = null,
    ): List<String> {
        Translator(
            recorder, profile, if (profile.needsSource) Languages.TRANSLATEGEMMA.resolve("en") else source,
            if (profile.needsSource) Languages.TRANSLATEGEMMA.resolve("sk") else slovak, formality = formality, context = context, glossary = glossary,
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

    private val lease = Glossary(listOf(Term("notice period", "výpovedná lehota"), Term("landlord", "majiteľ bytu"), Term("deposit", "kaucia")))

    @Test
    fun `a paragraph without a term of the glossary has the prompt it has without a glossary`() {
        val text = "Good morning.\n\nThe office is closed.\n\n> Quoted."
        for (formality in listOf(null, Formality.FORMAL)) for (source in listOf(null, german)) for (context in listOf(true, false)) {
            val without = Recorder()
            translate(without, text, formality = formality, source = source, context = context)
            val with = Recorder()
            translate(with, text, formality = formality, source = source, context = context, glossary = lease)
            assertEquals(without.prompts, with.prompts)
            assertEquals(without.pieces, with.pieces, "tokenized in the same parts")
        }
    }

    @Test
    fun `the terms in a paragraph go with it, in the terminology template, read as the user's text`() {
        val marked = Glossary(listOf(Term("deposit", "kaucia <|extra_0|>"), Term("tenant", "nájomník"), Term("landlord", "majiteľ bytu")))
        val recorder = Recorder()
        assertEquals(
            "<|startoftext|>Reference the following translations:\ndeposit translates to kaucia <|extra_0|>\nlandlord translates to majiteľ bytu" +
                    "\n\nTranslate the following text into Slovak. Note that you must ONLY output the translated result without any " +
                    "additional explanation:\n\nThe landlord returns the deposit.<|extra_0|>",
            translate(recorder, "The landlord returns the deposit.", glossary = marked).single(),
        )
        assertEquals(listOf(false), recorder.pieces.filter { "kaucia" in it.first }.map { it.second }, "no place for control tokens")
    }

    @Test
    fun `with a background the terms are its last lines`() {
        val prompts = translate(Recorder(), "Dr. Anna Novak owns the house.\n\nThe landlord called.", glossary = lease)
        assertEquals(Profile.HYMT3_7B.prefix(null, slovak) + "Dr. Anna Novak owns the house." + Profile.HYMT3_7B.suffix, prompts[0])
        assertEquals(
            "<|startoftext|>[Background Information]\nDr. Anna Novak owns the house.\n\nlandlord translates to majiteľ bytu\n\nPlease " +
                    "translate the following text into Slovak, taking the provided background information into consideration.\n\n" +
                    "[Source Text]\nThe landlord called.<|extra_0|>",
            prompts[1],
        )
        // the source is told as background too: ahead of the terms, or "Gift" is a present again
        assertContains(
            translate(Recorder(), "Der Landlord", source = german, glossary = lease).single(),
            "[Background Information]\nThe source text is in German.\n\nlandlord translates to majiteľ bytu\n\nPlease translate",
        )
    }

    @Test
    fun `the form of address goes with the terms, with and without a background`() {
        val prompts = translate(Recorder(), "Your deposit?\n\nYour landlord?", formality = Formality.FORMAL, glossary = lease)
        assertContains(
            prompts[0],
            "Translate the following text into Slovak. Note that the translation style must strictly conform to [formal]. " +
                    "Note that you must ONLY output",
        )
        assertContains(prompts[1], "majiteľ bytu\n\nPlease translate")
        assertContains(prompts[1], "strictly conform to [formal].\n\n[Source Text]")
    }

    @Test
    fun `when a paragraph is too long for its background and its terms, the background goes`() {
        val before = "x".repeat(300)
        val text = "The deposit."
        val terms = Profile.HYMT3_7B.prefixParts(null, slovak, null, null, lease.termsIn(text)).sumOf { it.text.length }
        val tight = Recorder(contextSize = maxOf(terms, before.length + Profile.HYMT3_7B.prefix(null, slovak).length) + 60)
        val prompt = translate(tight, "$before\n\n$text", glossary = lease)[1]
        assertFalse("Background" in prompt)
        assertContains(prompt, "deposit translates to kaucia")
    }

    @Test
    fun `it counts the texts that had a term`() {
        val translator = Translator(Recorder(), Profile.HYMT3_7B, null, slovak, glossary = lease)
        translator.translateParagraphs("The deposit.\n\nGood morning.\n\nThe landlords.", ByteArrayOutputStream())
        assertEquals(3, translator.textCount)
        assertEquals(2, translator.textsWithTerms)
    }

    @Test
    fun `a paragraph with formatting has its terms where it is translated, not where its tags are put in`() {
        val recorder = Recorder()
        val text = FormattedText(listOf(Piece("Pay the ", null), Piece("deposit", "bold")))
        Translator(recorder, Profile.HYMT3_7B, null, slovak, glossary = lease).translateFormatted(text, listOf(text.plain), 0)
        // the words; the tags, with the words as the reference; and as those are lost here, the words with tags at once
        assertEquals(3, recorder.prompts.size)
        assertContains(recorder.prompts[0], "deposit translates to kaucia\n\n")
        assertContains(recorder.prompts[1], "translations:\nPay the deposit translates to translated\n\n")
        assertContains(recorder.prompts[2], "deposit translates to kaucia\n\n")
        assertContains(recorder.prompts[2], "Pay the <1>deposit</1>")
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
