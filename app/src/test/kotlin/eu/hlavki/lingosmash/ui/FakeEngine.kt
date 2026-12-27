package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.SameLanguage
import eu.hlavki.lingosmash.SecondLanguage
import eu.hlavki.lingosmash.document.TextDocument
import java.util.concurrent.CopyOnWriteArrayList

/**
 * An engine that "translates" by putting the text in brackets of the target language, word by word. A text
 * already in the target goes into the second language as a real engine's does, by core's [SecondLanguage]: a
 * watched pass is held back until its first words tell, and a copy is stopped and translated once more.
 */
class FakeEngine(
    private val pausePerWord: Long = 0,
    private val failure: String? = null,
    /** Target languages (codes) the texts already are in: the answer is the text itself, as the models give it. */
    private val already: Set<String> = emptySet(),
    /** What it names as the language of every text it is asked about; null: it cannot tell. */
    private val named: Language? = null,
    /** Whether its model needs the source (TranslateGemma): a source given to it does not end the watch for a copy. */
    private val needsSource: Boolean = false,
) : Engine {
    /** Every pass it made, with its target: a copy that goes into the second language is two. */
    val requests = CopyOnWriteArrayList<String>()

    /** The source each of [requests] was given, as its code; "detect" for none. */
    val sources = CopyOnWriteArrayList<String>()

    /** Every text whose language it was asked for. */
    val asked = CopyOnWriteArrayList<String>()

    override suspend fun languageOf(text: String): Language? {
        asked += text
        return named
    }

    /** Every text of a document it was given, with the document's target. */
    val documentTexts = CopyOnWriteArrayList<String>()

    /** Where it stops in a document until the test goes on: before the text with this number, counted over all documents. */
    var holdAt: Pair<Int, CompletableDeferred<Unit>>? = null

    /** Why documents fail; null: they do not. */
    var documentFailure: String? = null

    override suspend fun translate(
        document: TextDocument, source: Language?, target: Language, withGlossary: Boolean, onProgress: (Int) -> Unit,
    ): TextDocument.Outcome =
        withContext(Dispatchers.IO) {
            val job = coroutineContext.job
            document.translate({ text, _, _ ->
                runBlocking(job) { holdAt?.let { (number, goOn) -> if (documentTexts.size == number) goOn.await() } }
                documentFailure?.let { throw Failure(it) }
                documentTexts += "${target.code}:${text.plain}"
                FormattedTranslation(text.unformatted("[${target.code}] ${text.plain}"), formatKept = !text.isFormatted, complete = true)
            }, onProgress)
        }

    fun answerFor(text: String, target: Language) = if (target.code in already) text else "[${target.code}] $text"

    override suspend fun translate(
        text: String, source: Language?, target: Language, second: Language?, onText: (String) -> Unit,
    ): Translated {
        val route = SecondLanguage(source, target, second, needsSource)
        val result = pass(text, source, route.first, watched = route.watched, onText)
            ?: pass(text, source, route.afterCopy, watched = false, onText)!!
        return Translated(result.text, result.complete, result.generatedTokens, result.seconds, result.language, route.textWasIn(result.language))
    }

    /** One pass into [into], word by word; [watched], it is held back until it tells, and a copy is null. */
    private suspend fun pass(text: String, source: Language?, into: Language, watched: Boolean, onText: (String) -> Unit): Translated? {
        requests += "${into.code}:$text"
        sources += source?.code ?: "detect"
        failure?.let { throw Failure(it) }
        val soFar = StringBuilder()
        var undecided = watched
        val words = answerFor(text, into).split(" ")
        for (word in words) {
            delay(pausePerWord) // a real engine notices here that it was cancelled
            if (soFar.isNotEmpty()) soFar.append(' ')
            soFar.append(word)
            if (undecided) {
                when (SameLanguage.copies(text, soFar.toString())) {
                    true -> return null
                    false -> undecided = false
                    null -> continue // too early to tell
                }
            }
            onText(soFar.toString())
        }
        if (undecided) {
            // a short text ended before its first words told
            if (SameLanguage.copies(text, soFar.toString(), finished = true) == true) return null
            onText(soFar.toString())
        }
        return Translated(soFar.toString(), complete = true, generatedTokens = words.size, seconds = 0.5, language = into)
    }
}
