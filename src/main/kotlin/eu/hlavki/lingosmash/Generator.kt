package eu.hlavki.lingosmash

/** How a prompt was continued: [tokens] new tokens; [complete] is false when the limit stopped the model. */
class Generated(val tokens: Int, val complete: Boolean)

/**
 * What continues a prompt, greedily: llama.cpp in this process ([LocalGenerator]) or a llama-server
 * ([LlamaServer]). The prompt itself is [Translator]'s, the same for both.
 */
interface Generator {
    /** Tokens of the prompt and of the answer together. */
    val contextSize: Int

    fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray

    /**
     * Continues [prompt] with at most [maxNewTokens] tokens and gives [onText] the answer as it comes, in
     * whole characters. An exception from [onText] ends the generation.
     */
    fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated

    /**
     * Called from another thread when nobody waits for the generation under way any more: it should end as soon
     * as it can, with any exception. llama.cpp here stops at its next token anyway; a server's answer can stall.
     */
    fun abort() {}
}

/** llama.cpp in this process: [model] and [context], which the caller frees. */
class LocalGenerator(private val model: Model, private val context: Context) : Generator {
    override val contextSize: Int get() = context.size

    override fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray =
        model.tokenize(text, addSpecial, parseSpecial)

    override fun generate(prompt: IntArray, maxNewTokens: Int, onText: (String) -> Unit): Generated {
        context.clear()
        context.evaluate(prompt)
        val utf8 = Utf8Decoder()
        var count = 0
        var complete: Boolean
        while (true) {
            val token = context.sample()
            complete = model.isEndOfGeneration(token)
            // At the limit the token is only looked at: an answer of exactly that length is still complete.
            if (complete || count == maxNewTokens) break
            onText(utf8.decode(model.piece(token)))
            count++
            context.evaluate(intArrayOf(token))
        }
        // When the limit cut a character in two, its first bytes are dropped; they are not a character.
        if (complete) onText(utf8.finish())
        return Generated(count, complete)
    }
}
