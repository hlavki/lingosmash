package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.delay
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import java.util.concurrent.CopyOnWriteArrayList

/** An engine that "translates" by putting the text in brackets of the target language, word by word. */
class FakeEngine(
    private val pausePerWord: Long = 0,
    private val failure: String? = null,
    /** Target languages (codes) the texts already are in: the answer is the text itself, as the models give it. */
    private val already: Set<String> = emptySet(),
    /** What it names as the language of every text it is asked about; null: it cannot tell. */
    private val named: Language? = null,
) : Engine {
    /** Every text that was asked for, with its target. */
    val requests = CopyOnWriteArrayList<String>()

    /** The source each of [requests] was given, as its code; "detect" for none. */
    val sources = CopyOnWriteArrayList<String>()

    /** Every text whose language it was asked for. */
    val asked = CopyOnWriteArrayList<String>()

    override suspend fun languageOf(text: String): Language? {
        asked += text
        return named
    }

    fun answerFor(text: String, target: Language) = if (target.code in already) text else "[${target.code}] $text"

    override suspend fun translate(text: String, source: Language?, target: Language, onText: (String) -> Unit): Translated {
        requests += "${target.code}:$text"
        sources += source?.code ?: "detect"
        failure?.let { throw Failure(it) }
        val soFar = StringBuilder()
        val words = answerFor(text, target).split(" ")
        for (word in words) {
            delay(pausePerWord) // a real engine notices here that it was cancelled
            if (soFar.isNotEmpty()) soFar.append(' ')
            soFar.append(word)
            onText(soFar.toString())
        }
        return Translated(soFar.toString(), complete = true, generatedTokens = words.size, seconds = 0.5)
    }
}
