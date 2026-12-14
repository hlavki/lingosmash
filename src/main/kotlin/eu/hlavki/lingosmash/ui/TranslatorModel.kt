package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import java.util.Locale

/**
 * What the window shows and what the user can do with it, without any drawing. The text is translated while
 * it is typed: [typingPause] milliseconds after the last change, and a translation that is under way for an
 * older text is given up.
 */
class TranslatorModel(
    private val engine: Engine,
    val languages: Languages,
    /** Whether the model has to be told the source language (TranslateGemma); Hy-MT3 detects it. */
    val needsSource: Boolean,
    private val scope: CoroutineScope,
    private val typingPause: Long = 500,
    /** Told about every finished translation; for --verbose. */
    private val log: (String) -> Unit = {},
) {
    var text by mutableStateOf("")
        private set
    var translation by mutableStateOf("")
        private set
    var target by mutableStateOf(languages.defaultFor(Locale.getDefault()))
        private set
    var source by mutableStateOf(if (needsSource) languages.defaultFor(Locale.ENGLISH) else null)
        private set

    /** A translation is being made. */
    var busy by mutableStateOf(false)
        private set

    /** About the last translation: its speed, or why there is none. */
    var note by mutableStateOf("")
        private set
    var failed by mutableStateOf(false)
        private set

    private var running: Job? = null

    /** The user typed. */
    fun edit(newText: String) {
        if (newText == text) return
        text = newText
        translate(after = typingPause)
    }

    /** A whole text at once (pasted, or from the clipboard): no need to wait for more. */
    fun replace(newText: String) {
        text = newText
        translate(after = 0)
    }

    fun chooseTarget(language: Language) {
        target = language
        translate(after = 0)
    }

    fun chooseSource(language: Language) {
        source = language
        translate(after = 0)
    }

    private fun translate(after: Long) {
        running?.cancel()
        if (text.isBlank()) {
            running = null
            translation = ""
            note = ""
            busy = false
            failed = false
            return
        }
        val request = text
        val from = source
        val to = target
        val job = scope.launch(start = CoroutineStart.LAZY) {
            delay(after)
            busy = true
            try {
                val result = engine.translate(request, from, to) { translation = it }
                translation = result.text
                failed = false
                log("translated ${request.length} characters into ${to.name}: ${result.text.length} characters, ${result.generatedTokens} tokens in ${"%.1f".format(Locale.ROOT, result.seconds)} s")
                note = "%.1f s, %.1f tokens/s".format(Locale.ROOT, result.seconds, result.generatedTokens / result.seconds) +
                    if (result.complete) "" else " (cut short: the text is too long)"
            } catch (e: Failure) {
                failed = true
                note = e.message.orEmpty()
                log("failed: ${e.message}")
            } finally {
                // a newer request has taken over the indicator
                if (running === coroutineContext[Job]) busy = false
            }
        }
        running = job
        job.start()
    }
}
