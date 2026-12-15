package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.SameLanguage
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
    /** The target language chosen last (its code), kept between starts; null or unknown: the system's language. */
    remembered: String? = null,
    /** Told when the user chooses another target language, to remember it. */
    private val onTargetChosen: (Language) -> Unit = {},
    /** The second language chosen last (its code): for text that already is in the target language. */
    rememberedSecond: String? = null,
    /** Told when the user chooses another second language, to remember it. */
    private val onSecondChosen: (Language) -> Unit = {},
) {
    var text by mutableStateOf("")
        private set
    var translation by mutableStateOf("")
        private set
    var target by mutableStateOf(remembered?.let(languages::find) ?: languages.defaultFor(Locale.getDefault()))
        private set
    var source by mutableStateOf(if (needsSource) languages.defaultFor(Locale.ENGLISH) else null)
        private set

    /**
     * Where text goes that already is in the [target] language, as Easydict and Pot do it: English, or for a
     * target of English the system's language. The models give such text back word for word; that is noticed
     * after a few words of the stream ([SameLanguage]), and the text is translated into this language instead.
     */
    var second by mutableStateOf(rememberedSecond?.let(languages::find))
        private set

    /** The language the shown translation went into instead of the target; null when it went into the target. */
    var redirected by mutableStateOf<Language?>(null)
        private set

    /** The second language for [target]: the chosen one, else English, else the system's language; null when none differs. */
    fun secondFor(target: Language): Language? =
        listOfNotNull(second, languages.find("en"), languages.defaultFor(Locale.getDefault()), languages.find("de"))
            .firstOrNull { it.code != target.code }

    fun chooseSecond(language: Language) {
        second = language
        onSecondChosen(language)
        if (redirected != null) translate(after = 0)
    }

    /** The text translated again: after a change of how translations are made (the form of address). */
    fun retranslate() {
        if (text.isNotBlank()) translate(after = 0)
    }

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
        onTargetChosen(language)
        translate(after = 0)
    }

    fun chooseSource(language: Language) {
        source = language
        translate(after = 0)
    }

    /**
     * Continues where [old], the window's model before another one was loaded, stopped: its languages (when
     * this model knows them) and its text, translated again.
     */
    fun takeOver(old: TranslatorModel) {
        languages.find(old.target.code)?.let { target = it }
        if (needsSource) old.source?.let { languages.find(it.code) }?.let { source = it }
        if (old.text.isNotEmpty()) replace(old.text)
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
                val second = secondFor(to)
                var into = to
                var result = if (from != null && from.code == to.code && second != null) {
                    // TranslateGemma is told the source: the same language as the target goes to the second at once
                    into = second
                    engine.translate(request, from, second) { translation = it }
                } else {
                    translateNoticingCopies(request, from, to, watch = second != null)
                }
                if (result == null && second != null) {
                    // the model copied the text back: it already is in the target language
                    into = second
                    result = engine.translate(request, from, second) { translation = it }
                }
                result!!
                redirected = into.takeIf { it != to }
                translation = result.text
                failed = false
                log(
                    "translated ${request.length} characters into ${to.name}: ${result.text.length} characters, ${result.generatedTokens} tokens in ${
                        "%.1f".format(
                            Locale.ROOT,
                            result.seconds
                        )
                    } s"
                )
                note = (redirected?.let { "Already ${to.name}, so ${it.name} · " } ?: "") +
                        "%.1f s, %.1f tokens/s".format(Locale.ROOT, result.seconds, result.generatedTokens / result.seconds) +
                        if (result.complete) "" else " (cut short at the token limit)"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The error of a translation nobody waits for any more (an exception wins over its cancellation)
                // is not shown: the window has moved on.
                ensureActive()
                failed = true
                note = if (e is Failure) e.message.orEmpty() else "unexpected error: ${e.message ?: e.javaClass.simpleName}"
                log("failed: $note")
            } finally {
                // a newer request has taken over the indicator
                if (running === coroutineContext[Job]) busy = false
            }
        }
        running = job
        job.start()
    }

    /**
     * Translates [request] into [to], showing the translation as it comes; with [watch] the stream is watched
     * for a copy of the text, and on one the translation stops and null is returned. Until the first words
     * tell, nothing new is shown.
     */
    private suspend fun translateNoticingCopies(request: String, from: Language?, to: Language, watch: Boolean): Translated? {
        if (!watch) return engine.translate(request, from, to) { translation = it }
        var copying = false
        return try {
            coroutineScope {
                val attempt = coroutineContext.job
                val result = engine.translate(request, from, to) { partial ->
                    when (SameLanguage.copies(request, partial)) {
                        true -> {
                            copying = true
                            attempt.cancel()
                        }

                        false -> translation = partial
                        null -> {} // too early to tell
                    }
                }
                // a short text can end before its first words told
                if (SameLanguage.copies(request, result.text, finished = true) == true) null else result
            }
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive() // the user moved on: that cancellation wins
            if (!copying) throw e
            null
        }
    }
}
