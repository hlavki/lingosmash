package eu.hlavki.lingosmash.ui

import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.FormattedText
import eu.hlavki.lingosmash.FormattedTranslation
import eu.hlavki.lingosmash.Generator
import eu.hlavki.lingosmash.Glossary
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.LanguageQuestion
import eu.hlavki.lingosmash.LingoSmashServer
import eu.hlavki.lingosmash.Profile
import eu.hlavki.lingosmash.RoutedTranslator
import eu.hlavki.lingosmash.Translator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

/** Ends a document's text at a token, because something else waits for the engine. */
internal class GaveWay : RuntimeException(null, null, false, false)

/**
 * Whose doing it is that the user's glossary is not used: the model was not trained for terms, or a LingoSmash
 * server's requests have no place for them.
 */
enum class NoTerms { MODEL, SERVER }

/**
 * How the window's engine translates once it is ready: over a [Generator] (a model here, a llama-server), where
 * the window follows core's rules itself, or by a LingoSmash server, which follows them on its side. Called on the
 * engine's thread; [abort] from any. Both notice at every piece that nobody waits for [job]'s work any more (the
 * text has changed, or the window closes: [closing]).
 */
internal sealed interface TranslationSide {
    /** Why it takes no terms of a glossary; null: it takes them. */
    val noTerms: NoTerms?

    /** [glossary] is for the way into [target], and null where the side has [noTerms]. */
    fun translate(
        text: String, source: Language?, target: Language, second: Language?, formality: Formality?, glossary: Glossary?, job: Job,
        onText: (String) -> Unit,
    ): Translated

    /** What the model names as the language of [text]; null where it cannot tell, or has told already. */
    fun languageOf(text: String, job: Job): Language?

    /** Ends the translation under way as soon as it can, from another thread. */
    fun abort()
}

/** A model here or a llama-server: core's [RoutedTranslator] over [generator], and [LanguageQuestion]. */
internal class OverGenerator(
    private val generator: Generator,
    private val profile: Profile,
    private val closing: AtomicBoolean,
) : TranslationSide {
    override val noTerms: NoTerms? get() = if (profile.takesHints) null else NoTerms.MODEL

    override fun translate(
        text: String, source: Language?, target: Language, second: Language?, formality: Formality?, glossary: Glossary?, job: Job,
        onText: (String) -> Unit,
    ): Translated {
        val translator = RoutedTranslator(
            cancellable(job), profile, source, target, second, formality = formality, context = true, glossary = glossary,
        )
        // The translator writes the answer token by token, each time whole characters.
        val answer = object : OutputStream() {
            val bytes = ByteArrayOutputStream()

            override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

            override fun write(buffer: ByteArray, offset: Int, length: Int) {
                bytes.write(buffer, offset, length)
                onText(text())
            }

            fun text(): String = bytes.toString(Charsets.UTF_8).trimEnd()
        }
        val routed = translator.translateParagraphs(text, answer)
        return Translated(
            answer.text(), routed.complete, routed.translator.generatedTokens, (System.nanoTime() - routed.started) / 1e9,
            routed.language, routed.textWasIn,
        )
    }

    /** Text [i] of a document's [texts] with its formatting ([Translator.translateFormatted]); [GaveWay] once [giveWay] says so. */
    fun <F : Any> translateFormatted(
        text: FormattedText<F>, texts: List<String>, i: Int, source: Language?, target: Language, formality: Formality?,
        glossary: Glossary?, job: Job, giveWay: () -> Boolean,
    ): FormattedTranslation<F> =
        Translator(cancellable(job, giveWay), profile, source, target, formality = formality, context = true, glossary = glossary)
            .translateFormatted(text, texts, i)

    // a few tokens; nobody waits for them once the text has changed
    override fun languageOf(text: String, job: Job): Language? = LanguageQuestion(cancellable(job), profile).ask(text)

    override fun abort() = generator.abort()

    /**
     * [generator], noticing at every token that nobody waits for [job]'s work any more. At every token, and not
     * where the answer is written: the first words of a translation that may copy the text are held back.
     * [giveWay]: nor that something else goes first.
     */
    private fun cancellable(job: Job, giveWay: () -> Boolean = { false }): Generator = object : Generator by generator {
        override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit) =
            generator.generate(prompt, maxNewTokens) {
                job.ensureActive()
                if (closing.get()) throw CancellationException("the window closes")
                if (giveWay()) throw GaveWay()
                onText(it)
            }
    }
}

/**
 * A LingoSmash server: one call with the text and its wishes. The server prompts its model, sends a text already
 * in the target into the second language and, when no source is given, names the one its model took the text for.
 */
internal class ByLingoSmashServer(private val server: LingoSmashServer, private val closing: AtomicBoolean) : TranslationSide {
    override val noTerms: NoTerms get() = NoTerms.SERVER

    override fun translate(
        text: String, source: Language?, target: Language, second: Language?, formality: Formality?, glossary: Glossary?, job: Job,
        onText: (String) -> Unit,
    ): Translated {
        val asked = System.nanoTime()
        val soFar = StringBuilder()
        val done = server.translate(
            text, source, target, second, formality, context = true, detectSource = source == null,
            // a translation that broke off is written anew, over the words the window shows of it
            onRestart = soFar::clear,
        ) { piece ->
            job.ensureActive()
            if (closing.get()) throw CancellationException("the window closes")
            soFar.append(piece)
            onText(soFar.toString().trimEnd())
        }
        // the window's own clock, from the request to the last piece: what the reader waited for
        return Translated(
            soFar.toString().trimEnd(), done.complete, done.generatedTokens, (System.nanoTime() - asked) / 1e9, done.language, done.source,
        )
    }

    /** A connection of its own for a document: the server translates it beside the texts typed meanwhile. */
    fun connectAgain(): LingoSmashServer = server.connectAgain()

    // the server named it with the translation, when its model can tell
    override fun languageOf(text: String, job: Job): Language? = null

    override fun abort() = server.abort()
}
