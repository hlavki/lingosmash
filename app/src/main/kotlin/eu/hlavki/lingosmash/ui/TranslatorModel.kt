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
import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.Texts
import java.util.Locale

/**
 * What the window shows and what the user can do with it, without any drawing. The text is translated while
 * it is typed: [typingPause] milliseconds after the last change, and a translation that is under way for an
 * older text is given up.
 *
 * Every translation starts from nothing: another text (pasted, copied twice, swapped) or another language
 * empties what the one before left, its translation, its note and its failure, at once and not when the first
 * new words come, which takes a second or more. Only typing keeps the translation shown until then, so that
 * the pane does not empty at every key.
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
    /** The language of [note]. */
    private val texts: () -> Texts = { English },
) {
    var text by mutableStateOf("")
        private set
    var translation by mutableStateOf("")
        private set
    var target by mutableStateOf(remembered?.let(languages::find) ?: languages.defaultFor(Locale.getDefault()))
        private set
    /**
     * The language of the text. A model that has to be told always has one (English at the start). One that
     * detects it has null until the user chooses a language, which lasts until they choose again and is not
     * kept between starts: the same written word means other things in other languages ("Gift" is poison in
     * German), and only the user knows which it is.
     */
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

    /**
     * The language the model took the translated text for, while it detects the source: what its picker shows
     * as detected. The model is asked once the translation stands, so it follows a moment later; null until
     * then, with a chosen [source], and for a model that cannot tell.
     */
    var detected by mutableStateOf<Language?>(null)
        private set

    /** The second language for [target]: the chosen one, else English, else the system's language; null when none differs. */
    fun secondFor(target: Language): Language? =
        listOfNotNull(second, languages.find("en"), languages.defaultFor(Locale.getDefault()), languages.find("de"))
            .firstOrNull { it.code != target.code }

    /**
     * Another second language. The text is translated again when it went there, and also while it is still
     * being translated: whether it goes there is known only once that translation has finished.
     */
    fun chooseSecond(language: Language) {
        second = language
        onSecondChosen(language)
        if (redirected != null || !finished) retranslate()
    }

    /**
     * Whether [swap] can be done: with no text, which exchanges the languages alone, or once the translation of
     * the text as it is has finished; not during the typing pause, while a translation is under way, or after a
     * failure, when what the right pane shows is not a translation of the left one.
     */
    val canSwap: Boolean get() = (text.isBlank() || finished) && textLanguage() != null

    /**
     * The two sides exchanged: the translation becomes the text and goes into the language the text was in,
     * and the language of the translation becomes the second language, so that a second swap goes back. A
     * source that is known (told to the model, or chosen) is exchanged with the target. A model that detects
     * the source (Hy-MT3) does not say what it found: the text's language is known when the translation went
     * into the second language, because the text was in the target, and is taken to be the second language
     * otherwise, which is right for someone who moves between two languages.
     */
    fun swap() {
        if (!canSwap) return
        val wasIn = textLanguage() ?: return
        val translatedInto = redirected ?: target
        if (source != null) source = translatedInto
        if (second?.code != translatedInto.code) {
            second = translatedInto
            onSecondChosen(translatedInto)
        }
        target = wasIn
        onTargetChosen(wasIn)
        replace(translation)
    }

    /**
     * The language of the text, as far as [swap] can tell; null when no language differs from the target. What
     * the model named counts unless it is the language of the translation: a swap into that would change nothing.
     */
    private fun textLanguage(): Language? = source
        ?: detected?.takeIf { it.code != (redirected ?: target).code }
        ?: if (redirected != null) target else secondFor(target)

    /** The text translated again: after a change of how translations are made (the form of address). */
    fun retranslate() {
        if (text.isNotBlank()) translate(after = 0)
    }

    /** A translation is being made. */
    var busy by mutableStateOf(false)
        private set

    /** How the last translation ended, for [note]; null while there is none. */
    private var ending by mutableStateOf<Ending?>(null)

    /** About the last translation: its speed, or why there is none. */
    val note: String get() = ending?.wordedIn(texts()).orEmpty()

    var failed by mutableStateOf(false)
        private set

    /** Whether [translation] is the finished translation of [text], into the languages as they are. */
    private var finished by mutableStateOf(false)

    private var running: Job? = null

    /**
     * Held where a request replaces the one before and where a translation writes what is shown: the engine's
     * thread may be between its check for a cancellation and its write when the next request empties the pane,
     * and the words of the text before would then stand there as the translation of the new one.
     */
    private val handover = Any()

    /** Runs [change] unless a newer request has replaced this one: what is shown is no longer its to write. */
    private inline fun Job.whileCurrent(change: () -> Unit) = synchronized(handover) { if (running === this) change() }

    /** The user typed. */
    fun edit(newText: String) {
        if (newText == text) return
        text = newText
        translate(after = typingPause, keepShown = true)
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

    /** The language of the text; null lets the model detect it, where the model can ([needsSource] is false). */
    fun chooseSource(language: Language?) {
        if (language == null && needsSource) return
        source = language
        translate(after = 0)
    }

    /**
     * Continues where [old], the window's model before another one was loaded, stopped: its languages (when
     * this model knows them) and its text, translated again.
     */
    fun takeOver(old: TranslatorModel) {
        languages.find(old.target.code)?.let { target = it }
        when {
            needsSource -> old.source?.let { languages.find(it.code) }?.let { source = it }
            // what a model that had to be told was told may be no more than its start: this one detects
            !old.needsSource -> source = old.source?.let { languages.find(it.code) }
        }
        if (old.text.isNotEmpty()) replace(old.text)
    }

    /**
     * Translates [text] as it is, [after] milliseconds from now, in place of the translation under way.
     * [keepShown] leaves what is shown until the first new words replace it (typing); else it goes at once.
     */
    private fun translate(after: Long, keepShown: Boolean = false) {
        val request = text
        val from = source
        val to = target
        val job = if (request.isBlank()) null else scope.launch(start = CoroutineStart.LAZY) {
            perform(request, from, to, after)
        }
        synchronized(handover) {
            running?.cancel()
            running = job
            finished = false
            // with a request the indicator stays as it is: the new one takes it over after its pause
            if (job == null) busy = false
            if (job == null || !keepShown) {
                translation = ""
                redirected = null
                detected = null
                ending = null
                failed = false
            }
        }
        job?.start()
    }

    /** The work of one request, in its job: [request] from [from] into [to], [after] milliseconds from now. */
    private suspend fun perform(request: String, from: Language?, to: Language, after: Long) {
        val job = currentCoroutineContext().job
        val show = { partial: String -> job.whileCurrent { translation = partial } }
        delay(after)
        job.whileCurrent { busy = true }
        try {
            val second = secondFor(to)
            var into = to
            var result = if (from != null && from.code == to.code && second != null) {
                // the source is known: the same language as the target goes to the second at once
                into = second
                engine.translate(request, from, second, show)
            } else {
                // A source the user chose for a model that would detect it says the text is not in the target:
                // a copy is then the model's mistake, and no reason to translate into the second language.
                // What TranslateGemma is told may be no more than its start, so its copies still count.
                translateNoticingCopies(request, from, to, watch = second != null && (from == null || needsSource), show)
            }
            if (result == null && second != null) {
                // the model copied the text back: it already is in the target language
                into = second
                result = engine.translate(request, from, second, show)
            }
            result!!
            job.whileCurrent {
                redirected = into.takeIf { it != to }
                translation = result.text
                failed = false
                ending = Ending.Translated(
                    result.seconds, result.generatedTokens / result.seconds, result.complete,
                    alreadyIn = to.takeIf { into != to }, into = into,
                )
                finished = true
                busy = false
            }
            log(
                "translated ${request.length} characters into ${to.name}: ${result.text.length} characters, " +
                        "${result.generatedTokens} tokens in ${"%.1f".format(Locale.ROOT, result.seconds)} s"
            )
            if (from == null) {
                // A text that came back as a copy was in the target. Else the model is asked: the translation
                // stands already, and its language follows.
                val named = if (into != to) to else languageOf(request)
                job.whileCurrent { detected = named }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The error of a translation nobody waits for any more (an exception wins over its cancellation)
            // is not shown: the window has moved on.
            currentCoroutineContext().ensureActive()
            val why = if (e is Failure) Ending.Failed(e.message.orEmpty()) else Ending.Unexpected(e.message ?: e.javaClass.simpleName)
            job.whileCurrent {
                failed = true
                ending = why
            }
            log("failed: ${why.wordedIn(English)}")
        } finally {
            job.whileCurrent { busy = false }
        }
    }

    /** What the model names as the language of [request]; a question that fails is no answer, not a failed translation. */
    private suspend fun languageOf(request: String): Language? = try {
        engine.languageOf(request)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log("the language was not told: ${e.message ?: e.javaClass.simpleName}")
        null
    }

    /**
     * Translates [request] into [to] and gives [show] the translation as it comes; with [watch] the stream is
     * watched for a copy of the text, and on one the translation stops and null is returned. Until the first
     * words tell, nothing new is shown.
     */
    private suspend fun translateNoticingCopies(
        request: String, from: Language?, to: Language, watch: Boolean, show: (String) -> Unit,
    ): Translated? {
        if (!watch) return engine.translate(request, from, to, show)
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

                        false -> show(partial)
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

/** How a translation ended: what [TranslatorModel.note] says of it, worded in the window's language when it is read. */
private sealed interface Ending {
    fun wordedIn(texts: Texts): String

    /** [alreadyIn] is the target the text already was in, when the translation went [into] the second language instead. */
    class Translated(
        val seconds: Double, val tokensPerSecond: Double, val complete: Boolean, val alreadyIn: Language?, val into: Language,
    ) : Ending {
        override fun wordedIn(texts: Texts): String {
            val speed = "${texts.seconds(seconds)}, ${texts.tokensPerSecond(tokensPerSecond, digits = 1)}" +
                    if (complete) "" else " (${texts.cutShort})"
            val redirected = alreadyIn?.let { texts.alreadyIn(texts.languageName(it), texts.languageName(into)) }
            return listOfNotNull(redirected, speed).joinToString(" · ")
        }
    }

    /** A [Failure]'s message: the code below the window words it, in English. */
    class Failed(val message: String) : Ending {
        override fun wordedIn(texts: Texts) = message
    }

    class Unexpected(val message: String) : Ending {
        override fun wordedIn(texts: Texts) = texts.unexpectedError(message)
    }
}
