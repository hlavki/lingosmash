package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A text where [SecondLanguage] sends it, over one generator: what is written, and how many times it is asked. */
class RoutedTranslatorTest {
    /**
     * "Translates" by naming the language its prompt asks for before the text, a word at a time; asked for
     * [already], the text's own language, it gives the text back word for word, as the models do, but for the terms
     * it is told.
     */
    private class Echo(private val source: String, private val already: String) : Generator {
        override val contextSize = 4096

        /** The prompts, as text. */
        val prompts = mutableListOf<String>()

        /** The language each generation was asked for, and how many of them the stream ended early. */
        val asked = mutableListOf<String>()
        var ended = 0

        override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = text.codePoints().toArray()

        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
            prompts += String(prompt, 0, prompt.size)
            val into = Regex("into ([A-Za-z]+)").find(prompts.last())!!.groupValues[1]
            asked += into
            val terms = Regex("(.+) translates to (.+)").findAll(prompts.last()).map { it.groupValues }
            val text = terms.fold(source) { text, (_, term, translation) -> text.replace(term, translation) }
            val words = (if (into == already) text else "[$into] $text").split(" ")
            try {
                words.forEachIndexed { i, word -> onText(if (i == 0) word else " $word") }
            } catch (e: RuntimeException) {
                ended++
                throw e
            }
            return Generated(words.size, complete = true)
        }
    }

    private val slovak = Languages.HYMT3.resolve("sk")
    private val english = Languages.HYMT3.resolve("en")
    private val german = Languages.HYMT3.resolve("de")
    private val text = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť."

    private val glossary = Glossary(listOf(Term("Schôdza", "Porada")))

    @Test
    fun `a text in the target goes into the second language also when it has a term, and gets no terms there`() {
        val echo = Echo(text, already = "Slovak")
        val (written, routed) = translate(echo, source = null, second = english, glossary = glossary)
        assertEquals("[English] $text\n", written)
        assertEquals(english, routed.language)
        assertEquals(listOf("Slovak", "English"), echo.asked)
        assertEquals(1, echo.ended, "the copy was ended at its first words")
        assertTrue(echo.prompts.none { "translates to" in it })
    }

    @Test
    fun `a text with a term is asked for without the terms until its first words tell, and then translated with them`() {
        for (text in listOf(text, "Schôdza")) {
            val echo = Echo(text, already = "German")
            val (written, routed) = translate(echo, source = null, second = english, text = text, glossary = glossary)
            assertEquals("[Slovak] ${text.replace("Schôdza", "Porada")}\n", written)
            assertEquals(slovak, routed.language)
            assertEquals(listOf(false, true), echo.prompts.map { "Schôdza translates to Porada" in it })
        }
        // nothing to tell: its source is given, or no term is in it
        val echo = Echo(text, already = "German")
        translate(echo, source = german, second = english, glossary = glossary)
        translate(echo, source = null, second = english, glossary = Glossary(listOf(Term("Nájomca", "Podnájomník"))))
        assertEquals(listOf(true, false), echo.prompts.map { "translates to" in it })
    }

    private fun translate(
        echo: Echo, source: Language?, second: Language?, text: String = this.text, profile: Profile = Profile.HYMT3_7B,
        glossary: Glossary? = null,
    ): Pair<String, RoutedTranslator.Routed> {
        val out = ByteArrayOutputStream()
        val routed = RoutedTranslator(echo, profile, source, slovak, second, glossary = glossary).translateParagraphs(text, out)
        return out.toString(Charsets.UTF_8) to routed
    }

    @Test
    fun `a text already in the target is translated once more into the second language, and nothing of the copy is written`() {
        val echo = Echo(text, already = "Slovak")
        val (written, routed) = translate(echo, source = null, second = english)
        assertEquals("[English] $text\n", written)
        assertEquals(listOf("Slovak", "English"), echo.asked)
        assertEquals(1, echo.ended, "the copy was ended at its first words")
        assertEquals(english, routed.language)
        assertEquals(slovak, routed.textWasIn)
    }

    @Test
    fun `a text in another language goes into the target, let through once its first words tell`() {
        val echo = Echo(text, already = "Czech")
        val (written, routed) = translate(echo, source = null, second = english)
        assertEquals("[Slovak] $text\n", written)
        assertEquals(listOf("Slovak"), echo.asked)
        assertEquals(slovak, routed.language)
        assertNull(routed.textWasIn, "only the model can say what it was in")
    }

    @Test
    fun `a short text decides when it ends`() {
        val copy = Echo("Ďakujem.", already = "Slovak")
        assertEquals("[English] Ďakujem.\n", translate(copy, source = null, second = english, text = "Ďakujem.").first)
        val other = Echo("Danke.", already = "German")
        assertEquals("[Slovak] Danke.\n", translate(other, source = null, second = english, text = "Danke.").first)
    }

    @Test
    fun `a source that is the target goes into the second language at once`() {
        val echo = Echo(text, already = "Slovak")
        val (written, routed) = translate(echo, source = slovak, second = english)
        assertEquals("[English] $text\n", written)
        assertEquals(listOf("English"), echo.asked)
        assertEquals(slovak, routed.textWasIn)
    }

    @Test
    fun `a source given to a model that detects it makes a copy the answer, one that needs it is watched all the same`() {
        val detecting = Echo(text, already = "Slovak")
        assertEquals("$text\n", translate(detecting, source = german, second = english).first)
        assertEquals(listOf("Slovak"), detecting.asked)
        val gemma = Languages.TRANSLATEGEMMA
        val needing = Echo(text, already = "Slovak")
        val out = ByteArrayOutputStream()
        RoutedTranslator(needing, Profile.TRANSLATEGEMMA, gemma.resolve("en"), gemma.resolve("sk"), gemma.resolve("de"))
            .translateParagraphs(text, out)
        assertEquals("[German] $text\n", out.toString(Charsets.UTF_8))
    }

    @Test
    fun `without a second language what is written is the translator's`() {
        val echo = Echo(text, already = "Slovak")
        val (written, routed) = translate(echo, source = null, second = null)
        val plain = ByteArrayOutputStream().also { Translator(Echo(text, "Slovak"), Profile.HYMT3_7B, null, slovak).translateParagraphs(text, it) }
        assertEquals(plain.toString(Charsets.UTF_8), written)
        assertEquals(0, echo.ended)
        assertEquals(slovak, routed.language)
    }
}
