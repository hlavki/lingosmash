package eu.hlavki.lingosmash.server

import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.Profile
import java.time.Duration
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Text that already is in the target language, against a fake llama-server that gives such text back unchanged
 * ("German: ..." asked into German), as the real models do.
 */
class SecondLanguageTest {
    private val server = FakeLlamaServer(slots = 4, pausePerWord = 5).also { it.start() }
    private val backend = backendOf(listOf(server.url), parallel = 2)
    private val german = Languages.HYMT3.resolve("de")
    private val english = Languages.HYMT3.resolve("en")
    private val slovak = Languages.HYMT3.resolve("sk")

    @AfterEach
    fun stop() = server.stop()

    private val morning = "German: Guten Morgen, wie geht es Ihnen heute am Montag?"

    /** The pieces a client got, joined, and the language the summary names. */
    private fun translate(text: String, source: Language? = null, second: Language? = english): Pair<String, String> {
        val pieces = backend.translate(text, source, german, Profile.HYMT3_7B, second = second)
            .collect().asList().await().atMost(Duration.ofSeconds(30))
        return pieces.filterIsInstance<Piece.Text>().joinToString("") { it.text } to (pieces.last() as Piece.Done).language.code
    }

    @Test
    fun `text already in the target goes into the second language, and nothing of the copy is sent`() {
        assertEquals("[English] $morning" to "en", translate(morning))
        assertEquals(2, server.answers.get(), "the copy, stopped, then the translation")
    }

    @Test
    fun `without a second language, or with the target as the second, the model's copy is the answer`() {
        assertEquals(morning to "de", translate(morning, second = null))
        assertEquals(morning to "de", translate(morning, second = german))
    }

    @Test
    fun `text in another language goes into the target as ever, held back only until its first words tell`() {
        assertEquals("[German] Good morning, how are you today my friend?" to "de", translate("Good morning, how are you today my friend?"))
        assertEquals(1, server.answers.get())
    }

    @Test
    fun `a short text decides when it ends`() {
        assertEquals("[English] German: Danke." to "en", translate("German: Danke."))
        assertEquals("[German] Thanks." to "de", translate("Thanks."))
    }

    @Test
    fun `every paragraph goes into the second language once the first words are a copy`() {
        val (text, language) = translate("$morning\n\nGerman: Vielen Dank für Ihre Antwort.")
        assertEquals("[English] $morning\n\n[English] German: Vielen Dank für Ihre Antwort.", text)
        assertEquals("en", language)
    }

    @Test
    fun `a source said to be the target goes into the second language at once`() {
        assertEquals("[English from German] $morning" to "en", translate(morning, source = german))
        assertEquals(1, server.answers.get(), "no pass that only finds the copy")
    }

    @Test
    fun `a source given to a model that detects it says the text is not in the target, so a copy is its answer`() {
        assertEquals(morning to "de", translate(morning, source = slovak))
        assertEquals(1, server.answers.get())
    }
}
