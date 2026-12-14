package eu.hlavki.lingosmash

/** How a prompt was continued: [tokens] new tokens; [complete] is false when the limit stopped the model. */
class Generated(val tokens: Int, val complete: Boolean)

/**
 * What continues a prompt, greedily: llama.cpp in the app's process (its LocalGenerator) or a llama-server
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
