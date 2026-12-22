package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A paragraph's formatting as tags in the text for the model, and back; the formats here are their names. */
class FormattedTextTest {
    /** `Pay the [bold:full amount] within 14 days[note].` */
    private val payment = FormattedText(
        listOf(Piece("Pay the ", null), Piece("full amount", "bold"), Piece(" within 14 days", null), Piece(null, "note"), Piece(".", null)),
    )

    private fun List<Piece<String>>?.shown() = this?.joinToString("") { piece ->
        when {
            piece.format == null -> piece.text!!
            piece.text == null -> "[${piece.format}]"
            else -> "[${piece.format}:${piece.text}]"
        }
    }

    @Test
    fun `formatting is numbered tags for the model, and the words are without them`() {
        assertEquals("Pay the <1>full amount</1> within 14 days<2/>.", payment.tagged)
        assertEquals("Pay the full amount within 14 days.", payment.plain)
        assertTrue(payment.isFormatted)
        assertFalse(FormattedText(listOf(Piece<String>("Hello", null))).isFormatted)
    }

    @Test
    fun `the tags of an answer are the formats again, wherever the translation has them`() {
        assertEquals(
            "Do 14 dní[note] zaplaťte [bold:celú sumu].",
            payment.read("Do 14 dní<2/> zaplaťte <1>celú sumu</1>.", "Do 14 dní zaplaťte celú sumu.").shown(),
        )
    }

    @Test
    fun `an answer without every tag, once and in one piece, is none`() {
        val translation = "Zaplaťte celú sumu do 14 dní."
        for (answer in listOf(
            "Zaplaťte celú sumu do 14 dní<2/>.", // one lost
            "Zaplaťte <1>celú sumu</1> do 14 dní.", // the note lost
            "Zaplaťte <1>celú sumu do 14 dní<2/>.", // not closed
            "Zaplaťte <1>celú</1> <1>sumu</1> do 14 dní<2/>.", // twice
            "Zaplaťte <1>celú sumu do 14 dní<2/></1>.", // one in another
            "Zaplaťte celú sumu<1></1> do 14 dní<2/>.", // around nothing
            "Zaplaťte celú sumu</1> do 14 dní<2/>.", // closed, never opened
            "Zaplaťte <1/>celú sumu do 14 dní<2/>.", // a format as a thing
        )) assertNull(payment.read(answer, translation), answer)
    }

    @Test
    fun `the words get the spaces of the translation without tags`() {
        // as Hy-MT3 7B wrote it: a space before the comma, and one inside a tag
        assertEquals(
            "Zaplaťte do 14 dní[note], a to [bold:celú sumu].",
            payment.read("Zaplaťte do 14 dní<2/> , a to<1> celú sumu</1>.", "Zaplaťte do 14 dní, a to celú sumu.").shown(),
        )
        // other words than the translation's stay as they were answered
        assertEquals("[bold:Všetko] do 14 dní [note].", payment.read("<1>Všetko</1> do 14 dní <2/>.", "Celú sumu do 14 dní.").shown())
    }

    @Test
    fun `a text that has such tags of its own keeps them`() {
        val text = FormattedText(listOf(Piece("Write <1>name</1> in ", null), Piece("bold", "bold"), Piece(".", null)))
        assertEquals("Write <1>name</1> in <2>bold</2>.", text.tagged)
        assertEquals("Píšte <1>meno</1> [bold:tučne].", text.read("Píšte <1>meno</1> <2>tučne</2>.", "Píšte <1>meno</1> tučne.").shown())
    }

    @Test
    fun `without its formatting a translation keeps the things between the words, after them`() {
        assertEquals("Zaplaťte všetko.[note]", payment.unformatted("Zaplaťte všetko.").shown())
    }

    /** Tokens are the characters; it answers the prompts in turn. */
    private class Answers(vararg val answers: String, override val contextSize: Int = 4096) : Generator {
        val prompts = mutableListOf<String>()

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = text.codePoints().toArray()

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            onText(answers[prompts.size])
            prompts += String(prompt, 0, prompt.size)
            return Generated(1, complete = true)
        }
    }

    private fun translate(generator: Generator, text: FormattedText<String>, profile: Profile = Profile.HYMT3_7B): FormattedTranslation<String> {
        val languages = profile.languages
        return Translator(generator, profile, languages.resolve("en").takeIf { profile.needsSource }, languages.resolve("sk"))
            .translateFormatted(text, listOf(text.plain), 0)
    }

    @Test
    fun `the model translates the words first, then puts the tags into its own translation`() {
        val generator = Answers("Zaplaťte celú sumu do 14 dní.", "Zaplaťte <1>celú sumu</1> do 14 dní<2/>.")
        val translated = translate(generator, payment)
        assertEquals("Zaplaťte [bold:celú sumu] do 14 dní[note].", translated.pieces.shown())
        assertTrue(translated.formatKept)
        assertTrue(generator.prompts[0].endsWith("Pay the full amount within 14 days.<|extra_0|>"), generator.prompts[0])
        assertEquals(
            "<|startoftext|>Reference the following translations:\nPay the full amount within 14 days. translates to Zaplaťte celú sumu do 14 dní.\n\n" +
                    "Translate the following text into Slovak. Note that you must ONLY output the translated result without any additional " +
                    "explanation:\n\nPay the <1>full amount</1> within 14 days<2/>.<|extra_0|>",
            generator.prompts[1],
        )
    }

    @Test
    fun `when the tags are lost that way, the text with tags is translated by itself`() {
        val generator = Answers("Zaplaťte celú sumu do 14 dní.", "Zaplaťte celú sumu do 14 dní.", "Uhraďte <1>celú sumu</1> do 14 dní<2/>.")
        val translated = translate(generator, payment)
        assertEquals("Uhraďte [bold:celú sumu] do 14 dní[note].", translated.pieces.shown())
        assertTrue(translated.formatKept)
        assertEquals(Profile.HYMT3_7B.prefix(null, Languages.HYMT3.resolve("sk")) + payment.tagged + "<|extra_0|>", generator.prompts[2])
    }

    @Test
    fun `when they are lost again, the translation is there without formatting, and says so`() {
        val lost = "Zaplaťte celú sumu do 14 dní."
        val translated = translate(Answers(lost, lost, lost), payment)
        assertEquals("$lost[note]", translated.pieces.shown())
        assertFalse(translated.formatKept)
        assertTrue(translated.complete)
    }

    @Test
    fun `a paragraph without formatting is asked for once`() {
        val generator = Answers("Dobré ráno")
        val translated = translate(generator, FormattedText(listOf(Piece("Good morning", null))))
        assertEquals("Dobré ráno", translated.pieces.shown())
        assertTrue(translated.formatKept)
        assertEquals(1, generator.prompts.size)
    }

    @Test
    fun `TranslateGemma, which has no such prompt, gets the text with tags straight away`() {
        val generator = Answers("Zaplaťte celú sumu do 14 dní.", "Zaplaťte <1>celú sumu</1> do 14 dní<2/>.")
        assertTrue(translate(generator, payment, Profile.TRANSLATEGEMMA).formatKept)
        assertContains(generator.prompts[1], "Please translate the following English text into Slovak:\n\n\nPay the <1>full amount</1>")
    }

    @Test
    fun `without room for the text a second time, the translation stays without formatting`() {
        // the prompt with the text and its translation in it does not fit, nor does the one with tags
        val text = FormattedText(listOf(Piece("word ".repeat(20), null), Piece("bold", "bold")))
        val generator = Answers("slovo", contextSize = 340)
        val translated = translate(generator, text)
        assertEquals("slovo", translated.pieces.shown())
        assertFalse(translated.formatKept)
        assertEquals(1, generator.prompts.size)
    }
}
