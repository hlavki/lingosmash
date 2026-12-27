package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * A text translated over one [generator] where [SecondLanguage] sends it: into the target, or into the second
 * language when the text already is in the target. A watched translation is held back until its first words tell
 * whether it copies the text ([SameLanguage]); a copy is ended, nothing of it is written, and the text is
 * translated once more, into the second language. No thread and no coroutine of its own: the window's engine calls
 * it on its thread. The server follows the same rule in its own way, its paragraphs at the same time.
 */
class RoutedTranslator(
    private val generator: Generator,
    private val profile: Profile,
    private val source: Language?,
    private val target: Language,
    second: Language?,
    private val maxTokens: Int? = null,
    private val formality: Formality? = null,
    private val context: Boolean = false,
    /** The user's terms, for the way into the target: a translation into the second language gets none of them. */
    private val glossary: Glossary? = null,
) {
    private val route = SecondLanguage(source, target, second, profile.needsSource)

    /**
     * How a translation went. [complete] is false when the token limit cut it; [language] is the one it is in;
     * [textWasIn] what the text was in, when its copy told (null: only the model can say); [translator] made the
     * translation that was written, and has its totals; [started] is System.nanoTime() when that one began.
     */
    class Routed(val complete: Boolean, val language: Language, val textWasIn: Language?, val translator: Translator, val started: Long)

    /** Translates [text] into [out] where the route sends it, paragraph by paragraph ([Translator.translateParagraphs]). */
    fun translateParagraphs(text: String, out: OutputStream): Routed {
        val started = System.nanoTime()
        val first = translator(route.first)
        if (!route.watched) {
            return Routed(first.translateParagraphs(text, out), route.first, route.textWasIn(route.first), first, started)
        }
        val watch = Watch(text, out)
        val complete = try {
            first.translateParagraphs(text, watch)
        } catch (_: Copied) {
            null
        }
        if (complete != null && !watch.copiedWhenFinished()) return Routed(complete, route.first, null, first, started)
        val again = System.nanoTime()
        val second = translator(route.afterCopy)
        return Routed(second.translateParagraphs(text, out), route.afterCopy, route.textWasIn(route.afterCopy), second, again)
    }

    private fun translator(into: Language) = Translator(
        generator, profile, source, into, maxTokens, formality, context, glossary.takeIf { into.code == target.code },
    )

    /**
     * Holds back what is written until the first words tell whether it copies [text], then lets it through to
     * [out]; a copy ends the generation ([Copied]).
     */
    private class Watch(private val text: String, private val out: OutputStream) : OutputStream() {
        private val held = ByteArrayOutputStream()
        private var decided = false

        override fun write(byte: Int) = write(byteArrayOf(byte.toByte()), 0, 1)

        // the translator writes whole characters at a time: what is held decodes as it is
        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            if (decided) return out.write(buffer, offset, length)
            held.write(buffer, offset, length)
            when (SameLanguage.copies(text, held.toString(Charsets.UTF_8).trim())) {
                true -> throw Copied()
                false -> release()
                null -> {} // too early to tell
            }
        }

        /** At the end of a translation whose words never told: whether all of it was a copy; else it goes out now. */
        fun copiedWhenFinished(): Boolean {
            if (decided) return false
            if (SameLanguage.copies(text, held.toString(Charsets.UTF_8).trim(), finished = true) == true) return true
            release()
            return false
        }

        private fun release() {
            decided = true
            held.writeTo(out)
        }

        override fun flush() = out.flush()
    }

    /** Ends the generation of a copy: an exception from the stream ends it ([Generator.generate]). */
    private class Copied : RuntimeException(null, null, false, false)
}
