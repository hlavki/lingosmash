package eu.hlavki.lingosmash

import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * The longest paragraph that is given to llama.cpp, in characters. Its tokenizer for Hy-MT3-1.8B calls
 * itself once for every character of a word (std::regex). On the 512 MB stack of the app's thread (Main.kt)
 * 1,500,000 letters without a space went through; 1,600,000 overflowed it, and that kills the JVM.
 * The limit is no loss: English text of a million characters makes about 190,000 tokens, and the default
 * context has room for 4096.
 */
private const val MAX_PARAGRAPH_LENGTH = 1_000_000

/** How much of the text before a paragraph is its background, in characters: the paragraph before, or more. */
private const val BACKGROUND = 1_000

/**
 * A paragraph whose prompt, [promptTokens] long, leaves no room for an answer in the context of [contextSize]
 * tokens: the text's fault, which no second try mends. The command line and the window tell it as any [Failure];
 * the server tells its client so, by the numbers and without the text.
 */
class ParagraphTooLong(message: String, val promptTokens: Int, val contextSize: Int) : Failure(message)

/**
 * Translates with a model, loaded here or in a llama-server ([generator]): builds the prompt, lets the model
 * continue it token by token and writes the answer while it is being generated.
 */
class Translator(
    private val generator: Generator,
    private val profile: Profile,
    /**
     * The language of the text. TranslateGemma's prompt names it; Hy-MT3 detects it when it is null, and is
     * told one that is not English as background information ([Profile.sourceNote]).
     */
    private val source: Language?,
    private val target: Language,
    /** The most tokens an answer may have; null derives the limit from the length of the text. */
    private val maxTokens: Int? = null,
    /** How the translation addresses the reader; null: as the model chooses. Hy-MT3 only ([Profile.takesHints]). */
    private val formality: Formality? = null,
    /**
     * Whether a paragraph is translated with the one before as background information, so that it is read in
     * context ("the doctor" after "Dr. Anna Novak..." is a woman). Hy-MT3 only.
     */
    private val context: Boolean = false,
    /** The user's terms: those in a paragraph go to the model with it. Hy-MT3 only. */
    private val glossary: Glossary? = null,
) {
    // The prompt is tokenized in parts and the ids are joined. Marker strings ("<|extra_0|>", "<end_of_turn>")
    // become control tokens in the program's own parts only; in the user's text (the text to translate, the
    // background) they stay ordinary characters, whatever the user typed. Only the first part may get a
    // begin-of-text token.
    private val prefix = prefixTokens(background = null)
    private val suffix = generator.tokenize(profile.suffix, addSpecial = false, parseSpecial = true)

    private fun prefixTokens(background: String?, terms: List<Term> = emptyList()): IntArray =
        tokensOf(profile.prefixParts(source, target, background, formality, terms))

    /** The prompt before a text that has [terms] and no background: the usual one when it has none. */
    private fun prefixWith(terms: List<Term>): IntArray = if (terms.isEmpty()) prefix else prefixTokens(background = null, terms)

    private fun termsIn(text: String): List<Term> = if (profile.takesHints) glossary?.termsIn(text).orEmpty() else emptyList()

    private fun tokensOf(parts: List<PromptPart>): IntArray = parts.withIndex().fold(IntArray(0)) { tokens, (i, part) ->
        tokens + generator.tokenize(part.text, addSpecial = i == 0, parseSpecial = part.own)
    }

    // Totals for --stats.
    var promptTokens = 0
        private set
    var generatedTokens = 0
        private set
    var generationNanos = 0L
        private set

    /** How many texts got a prompt, and how many of them had a term of the glossary: for -v, which tells no term. */
    var textCount = 0
        private set
    var textsWithTerms = 0
        private set

    /** System.nanoTime() when the first token of the first answer was there. */
    var firstTokenAt: Long? = null
        private set

    /**
     * A prompt as [tokens], the most tokens its answer may have, and how many [lines] the text in it has.
     * [alone] is the prompt without the background, for one that has it.
     */
    class Prompt(val tokens: IntArray, val maxNewTokens: Int, val lines: Int, val alone: Prompt? = null)

    /**
     * The whole prompt for [text] as tokens, with [background] (the text before it) when there is one and it
     * fits. The glossary's terms in it stay when the background does not fit: they are what the user asked for.
     * Fails when the text is too long or leaves no room for an answer.
     */
    fun prompt(text: String, background: String? = null): Prompt {
        val trimmed = text.trim()
        fun tooLong(why: String) = "the paragraph starting with \"${trimmed.lineSequence().first().take(40)}\" $why"

        if (trimmed.length > MAX_PARAGRAPH_LENGTH) {
            throw Failure(tooLong("has ${trimmed.length} characters, more than the limit of $MAX_PARAGRAPH_LENGTH: shorten it"))
        }
        val textTokens = generator.tokenize(trimmed, addSpecial = false, parseSpecial = false)
        val contextSize = generator.contextSize
        val terms = termsIn(trimmed)
        // the background when it leaves room for the paragraph and its answer, else the prompt without it
        val withBackground = background?.takeIf { context && profile.takesHints && it.isNotBlank() }
            ?.let { prefixTokens(it, terms) + textTokens + suffix }
            ?.takeIf { it.size + 2 * textTokens.size + 16 <= contextSize }
        val alone = prefixWith(terms) + textTokens + suffix
        val tokens = withBackground ?: alone
        // Checked here, not left to llama.cpp: the context must have room for the prompt and some answer.
        if (tokens.size + 16 > contextSize) {
            throw ParagraphTooLong(
                tooLong(
                    "makes a prompt of ${tokens.size} tokens, too long for the context of $contextSize tokens: " +
                            "shorten it or raise --ctx (of the llama-server: its -c divided by its -np)",
                ),
                promptTokens = tokens.size,
                contextSize = contextSize,
            )
        }
        textCount++
        if (terms.isNotEmpty()) textsWithTerms++
        // The limit is there to stop a model that has started to repeat itself. A translation can need
        // several times the tokens of its source (Chinese to Slovak was seen to take 5.3 times), so: 8 times.
        val limit = maxTokens ?: maxOf(128, 8 * textTokens.size)
        fun of(tokens: IntArray, alone: Prompt?) = Prompt(tokens, minOf(limit, contextSize - tokens.size), trimmed.lines().size, alone)
        return of(tokens, alone = if (withBackground == null) null else of(alone, alone = null))
    }

    /**
     * Translates [text] with a single prompt and writes the answer to [out] as UTF-8, without the whitespace
     * around it and without a line end. Returns false when the token limit ended the answer before the model
     * was done. A failed write is an IOException.
     */
    fun translate(text: String, out: OutputStream): Boolean = generate(prompt(text), out)

    /**
     * Translates [input] paragraph by paragraph, each with a prompt of its own, copies the blank lines
     * between the paragraphs unchanged and ends the output with one line end. A code block is copied as it is,
     * and a quoted paragraph keeps its marker ([Part]).
     * Returns false when the token limit cut a paragraph short.
     */
    fun translateParagraphs(input: String, out: OutputStream): Boolean {
        val paragraphs = splitParagraphs(input)
        // All prompts first: a paragraph that does not fit is reported before anything is written. Each has
        // the paragraph before as background (with context).
        val parts = paragraphs.texts.indices.map { part(paragraphs.texts, it) }
        var complete = true
        for ((i, part) in parts.withIndex()) {
            if (i > 0) out.write(paragraphs.separators[i - 1].toByteArray())
            if (!write(part, out)) complete = false
        }
        out.write('\n'.code)
        return complete
    }

    /**
     * Translates paragraph [i] of [texts] on its own, with the paragraphs before it as background when this
     * translator has context: what [translateParagraphs] does for each, for a caller that translates several
     * paragraphs of a text at the same time (the server, on several slots). Writes as [translate] does.
     */
    fun translateParagraph(texts: List<String>, i: Int, out: OutputStream): Boolean = write(part(texts, i), out)

    /**
     * Translates paragraph [i] of [texts], which is [text] without its formatting, and keeps the formatting.
     *
     * A model asked for a text with tags in it follows them more than the sentence ("is <2>not</2> renewed" lost
     * its verb). So the words come from a translation without tags, and the model then writes them once more
     * with the tags in. When it loses some, it is asked for the text with tags straight away; when that fails as
     * well, the translation has no formatting. A paragraph without formatting is asked for once. The glossary's
     * terms go with the first and the last of the three: the second has them in the translation it is given.
     */
    fun <F : Any> translateFormatted(text: FormattedText<F>, texts: List<String>, i: Int): FormattedTranslation<F> {
        val plain = ByteArrayOutputStream()
        val complete = translateParagraph(texts, i, plain)
        val translation = plain.toString(Charsets.UTF_8)
        if (complete && text.isFormatted) {
            val asked = sequenceOf(
                { profile.referenceParts(target, text.plain, translation)?.let(::tokensOf) },
                { prefixWith(termsIn(text.plain)) },
            )
            for (before in asked) {
                val prompt = before()?.let { promptThatFits(it, text.tagged) } ?: continue
                val answer = ByteArrayOutputStream()
                if (!generate(prompt, answer)) continue
                val pieces = text.read(answer.toString(Charsets.UTF_8), translation) ?: continue
                return FormattedTranslation(pieces, formatKept = true, complete = true)
            }
        }
        return FormattedTranslation(text.unformatted(translation), formatKept = !text.isFormatted, complete)
    }

    /** The prompt for [text] after the tokens [before], or null when it leaves no room for an answer as long as the text. */
    private fun promptThatFits(before: IntArray, text: String): Prompt? {
        val textTokens = generator.tokenize(text, addSpecial = false, parseSpecial = false)
        val tokens = before + textTokens + suffix
        val left = generator.contextSize - tokens.size
        if (left < 2 * textTokens.size + 16) return null
        return Prompt(tokens, minOf(maxTokens ?: maxOf(128, 8 * textTokens.size), left), lines = text.lines().size)
    }

    /**
     * What becomes of a paragraph: a code block is [copied] as it stands ([CodeBlocks]); anything else goes to
     * the model as [prompt], a quoted paragraph without its markers, which its translation gets back ([quote]).
     */
    private class Part(val copied: String?, val text: String, val prompt: Prompt?, val quote: Quote?)

    private fun part(texts: List<String>, i: Int): Part {
        val text = texts[i]
        if (CodeBlocks.isBlock(text)) return Part(copied = text, text, prompt = null, quote = null)
        val quote = Quote.of(text)
        val asked = (quote?.text ?: text).trim()
        return Part(copied = null, asked, prompt(asked, background(texts, i)), quote)
    }

    private fun write(part: Part, out: OutputStream): Boolean {
        if (part.copied != null) {
            out.write(part.copied.toByteArray())
            return true
        }
        val prompt = part.prompt!!
        val marked = part.quote?.marked(out) ?: out
        val alone = prompt.alone?.takeIf { profile.confusesBackground } ?: return generate(prompt, marked)
        val watch = BackgroundWatch(part.text, marked)
        return try {
            generate(prompt, watch).also { watch.release() }
        } catch (_: BackgroundTranslated) {
            generate(alone, marked)
        }
    }

    private fun background(texts: List<String>, i: Int): String? = if (context) backgroundOf(texts, i) else null

    companion object {
        /**
         * The background of paragraph [i]: the paragraphs before it, back to some 1,000 characters, at least the
         * one just before (shortened from its start when it alone is longer); null for the first. The source
         * text, not its translation: so paragraphs can be translated at the same time.
         */
        fun backgroundOf(texts: List<String>, i: Int): String? =
            textsBefore(texts, i).takeIf { it.isNotEmpty() }?.joinToString("\n\n")?.takeLast(BACKGROUND * 2)

        /** The paragraphs of [backgroundOf] and no more of them than it reads, for who has a text translated in more than one go. */
        fun textsBefore(texts: List<String>, i: Int): List<String> {
            val before = mutableListOf<String>()
            var length = 0
            for (j in i - 1 downTo 0) {
                val paragraph = texts[j].trim().takeLast(BACKGROUND * 2)
                if (paragraph.isEmpty()) continue
                if (before.isNotEmpty() && length + paragraph.length > BACKGROUND) break
                before.add(0, paragraph)
                length += paragraph.length
            }
            return before
        }
    }

    /**
     * Writes the answer to [prompt] to [out]; false when the token limit ended it. Now and then a model ends its
     * answer before the last lines of a paragraph. So one with fewer lines than its text is given back to the
     * model to go on from: it then writes what it left out, or nothing when it had only joined the lines.
     */
    private fun generate(prompt: Prompt, out: OutputStream): Boolean {
        val answer = TrimmedOutput(out)
        val written = StringBuilder()
        var tokens = prompt.tokens
        var left = prompt.maxNewTokens
        while (true) {
            val before = written.trimEnd().length
            val generated = generate(tokens, left) { text ->
                written.append(text)
                answer.write(text)
            }
            if (!generated.complete) return false
            left -= generated.tokens
            val soFar = written.trim()
            // nothing yet, or nothing more: the model is done
            if (soFar.isEmpty() || written.trimEnd().length == before || soFar.lines().size >= prompt.lines) return true
            tokens = prompt.tokens + generator.tokenize("$soFar\n", addSpecial = false, parseSpecial = false)
            left = minOf(left, generator.contextSize - tokens.size)
            if (left <= 0) return true
            // the line end the model goes on after; TrimmedOutput drops it when nothing follows
            if ('\n' !in written.substring(written.trimEnd().length)) {
                written.append('\n')
                answer.write("\n")
            }
        }
    }

    /** One answer of the model, to [tokens], counted and timed for --stats. */
    private fun generate(tokens: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
        // The generation is timed from its first piece, after the prompt has been evaluated.
        var firstPiece: Long? = null
        val generated = generator.generate(tokens, maxNewTokens) { text ->
            val now = System.nanoTime()
            firstPiece = firstPiece ?: now
            firstTokenAt = firstTokenAt ?: now
            onText(text)
        }
        val now = System.nanoTime()
        firstTokenAt = firstTokenAt ?: now
        promptTokens += tokens.size
        generatedTokens += generated.tokens
        generationNanos += now - (firstPiece ?: now)
        return generated
    }
}
