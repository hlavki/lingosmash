package eu.hlavki.lingosmash

import java.io.OutputStream

/**
 * The longest paragraph that is given to llama.cpp, in characters. Its tokenizer for Hy-MT3-1.8B calls
 * itself once for every character of a word (std::regex). On the 512 MB stack of our thread (Main.kt)
 * 1,500,000 letters without a space went through; 1,600,000 overflowed it, and that kills the JVM.
 * The limit is no loss: English text of a million characters makes about 190,000 tokens, and the default
 * context has room for 4096.
 */
private const val MAX_PARAGRAPH_LENGTH = 1_000_000

/**
 * Translates with a loaded model: builds the prompt, lets the model continue it token by token and writes
 * the answer while it is being generated.
 */
class Translator(
    private val model: Model,
    private val context: Context,
    profile: Profile,
    source: Language?,
    target: Language,
    /** The most tokens an answer may have; null derives the limit from the length of the text. */
    private val maxTokens: Int? = null,
) {
    // The prompt is tokenized in three parts and the ids are joined. Marker strings ("<|extra_0|>",
    // "<end_of_turn>") become control tokens in the prefix and the suffix only; in the text between them
    // they stay ordinary characters, whatever the user typed. Only the prefix may get a begin-of-text token.
    private val prefix = model.tokenize(profile.prefix(source, target), addSpecial = true, parseSpecial = true)
    private val suffix = model.tokenize(profile.suffix, addSpecial = false, parseSpecial = true)

    // Totals for --stats.
    var promptTokens = 0
        private set
    var generatedTokens = 0
        private set
    var generationNanos = 0L
        private set

    /** System.nanoTime() when the first token of the first answer was there. */
    var firstTokenAt: Long? = null
        private set

    class Prompt(val tokens: IntArray, val maxNewTokens: Int)

    /** The whole prompt for [text] as tokens. Fails when the text is too long or leaves no room for an answer. */
    fun prompt(text: String): Prompt {
        val trimmed = text.trim()
        fun tooLong(why: String) = Failure("the paragraph starting with \"${trimmed.lineSequence().first().take(40)}\" $why")

        if (trimmed.length > MAX_PARAGRAPH_LENGTH) {
            throw tooLong("has ${trimmed.length} characters, more than the limit of $MAX_PARAGRAPH_LENGTH: shorten it")
        }
        val textTokens = model.tokenize(trimmed, addSpecial = false, parseSpecial = false)
        val tokens = prefix + textTokens + suffix
        // Checked here, not left to llama.cpp: the context must have room for the prompt and some answer.
        if (tokens.size + 16 > context.size) {
            throw tooLong(
                "makes a prompt of ${tokens.size} tokens, too long for the context of ${context.size} tokens: " +
                    "shorten it or raise --ctx",
            )
        }
        // The limit is there to stop a model that has started to repeat itself. A translation can need
        // several times the tokens of its source (Chinese to Slovak was seen to take 5.3 times), so: 8 times.
        val limit = maxTokens ?: maxOf(128, 8 * textTokens.size)
        return Prompt(tokens, minOf(limit, context.size - tokens.size))
    }

    /**
     * Translates [text] with a single prompt and writes the answer to [out] as UTF-8, without the whitespace
     * around it and without a line end. Returns false when the token limit ended the answer before the model
     * was done. A failed write is an IOException.
     */
    fun translate(text: String, out: OutputStream): Boolean = generate(prompt(text), out)

    /**
     * Translates [input] paragraph by paragraph, each with a prompt of its own, copies the blank lines
     * between the paragraphs unchanged and ends the output with one line end.
     * Returns false when the token limit cut a paragraph short.
     */
    fun translateParagraphs(input: String, out: OutputStream): Boolean {
        val paragraphs = splitParagraphs(input)
        // All prompts first: a paragraph that does not fit is reported before anything is written.
        val prompts = paragraphs.texts.map(::prompt)
        var complete = true
        for ((i, prompt) in prompts.withIndex()) {
            if (i > 0) out.write(paragraphs.separators[i - 1].toByteArray())
            if (!generate(prompt, out)) complete = false
        }
        out.write('\n'.code)
        return complete
    }

    private fun generate(prompt: Prompt, out: OutputStream): Boolean {
        context.clear()
        context.evaluate(prompt.tokens)
        promptTokens += prompt.tokens.size

        val started = System.nanoTime()
        val utf8 = Utf8Decoder()
        val answer = TrimmedOutput(out)
        var count = 0
        var complete: Boolean
        while (true) {
            val token = context.sample()
            firstTokenAt = firstTokenAt ?: System.nanoTime()
            complete = model.isEndOfGeneration(token)
            // At the limit the token is only looked at: an answer of exactly that length is still complete.
            if (complete || count == prompt.maxNewTokens) break
            answer.write(utf8.decode(model.piece(token)))
            count++
            context.evaluate(intArrayOf(token))
        }
        // When the limit cut a character in two, its first bytes are dropped; they are not a character.
        if (complete) answer.write(utf8.finish())
        generatedTokens += count
        generationNanos += System.nanoTime() - started
        return complete
    }
}
