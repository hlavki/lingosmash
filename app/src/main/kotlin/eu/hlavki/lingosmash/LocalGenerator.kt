package eu.hlavki.lingosmash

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
