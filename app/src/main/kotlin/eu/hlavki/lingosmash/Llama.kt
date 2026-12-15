package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_context_params
import eu.hlavki.lingosmash.ffi.llama_h
import eu.hlavki.lingosmash.ffi.llama_model_params
import java.lang.foreign.Arena
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.nio.file.Files
import java.nio.file.Path

/*
 * A thin layer over the llama.cpp C API: every function here is one or a few calls into `llama_h`, the
 * bindings jextract generated from llama.h. Native objects (model, context, sampler, batch) are plain
 * addresses, held as MemorySegment. NativeLibs.load() must have run first.
 *
 * A failed assertion inside llama.cpp aborts the whole JVM, so arguments are checked here, before the call.
 */

/** A loaded GGUF file: the weights and the vocabulary. */
class Model private constructor(internal val handle: MemorySegment) : AutoCloseable {
    private val vocab: MemorySegment = llama_h.llama_model_get_vocab(handle)

    /** The chat template stored in the file (Jinja source), if any. Used only to recognise the model. */
    val chatTemplate: String? = llama_h.llama_model_chat_template(handle, MemorySegment.NULL)
        .takeIf { it != MemorySegment.NULL }?.getString(0)

    /**
     * Text to token ids. [addSpecial] lets the tokenizer add its begin-of-text token when the model wants
     * one; [parseSpecial] turns marker strings such as "<|extra_0|>" into their control tokens.
     */
    fun tokenize(text: String, addSpecial: Boolean, parseSpecial: Boolean): IntArray = Arena.ofConfined().use { arena ->
        // The length is passed along, so the UTF-8 bytes need no terminating NUL.
        val utf8 = text.toByteArray(Charsets.UTF_8)
        val bytes = arena.allocateFrom(ValueLayout.JAVA_BYTE, *utf8)
        // Without room for the result the function returns minus the number of tokens.
        val count = -llama_h.llama_tokenize(vocab, bytes, utf8.size, MemorySegment.NULL, 0, addSpecial, parseSpecial)
        check(count >= 0) { "llama_tokenize failed ($count)" }
        val tokens = arena.allocate(ValueLayout.JAVA_INT, count.toLong()) // llama_token is int32_t
        val written = llama_h.llama_tokenize(vocab, bytes, utf8.size, tokens, count, addSpecial, parseSpecial)
        check(written == count) { "llama_tokenize returned $written, expected $count" }
        tokens.toArray(ValueLayout.JAVA_INT)
    }

    /**
     * The bytes of one token. They are UTF-8, but not necessarily whole characters: a character can be
     * spread over several tokens. Control tokens give no bytes.
     */
    fun piece(token: Int): ByteArray = Arena.ofConfined().use { arena ->
        var buffer = arena.allocate(64)
        var length = llama_h.llama_token_to_piece(vocab, token, buffer, buffer.byteSize().toInt(), 0, false)
        if (length < 0) {
            // Too small: the result is minus the size that is needed. The longest piece of Hy-MT3-1.8B has 512 bytes.
            buffer = arena.allocate(-length.toLong())
            length = llama_h.llama_token_to_piece(vocab, token, buffer, buffer.byteSize().toInt(), 0, false)
        }
        check(length >= 0) { "llama_token_to_piece failed ($length)" }
        buffer.asSlice(0, length.toLong()).toArray(ValueLayout.JAVA_BYTE)
    }

    /** True for the tokens that end an answer (end of text, end of turn). */
    fun isEndOfGeneration(token: Int): Boolean = llama_h.llama_vocab_is_eog(vocab, token)

    /** A context for [size] tokens (prompt and answer together) that computes with [threads] threads. */
    fun newContext(size: Int, threads: Int): Context = Arena.ofConfined().use { arena ->
        require(size > 0 && threads > 0)
        val params = llama_h.llama_context_default_params(arena)
        // Never 0: that means "as trained", 262144 tokens for Hy-MT3, and the cache for it would take 32 GiB.
        llama_context_params.n_ctx(params, size)
        llama_context_params.n_batch(params, 2048)
        llama_context_params.n_threads(params, threads) // for single tokens
        llama_context_params.n_threads_batch(params, threads) // for the prompt
        val context = llama_h.llama_init_from_model(handle, params)
        if (context == MemorySegment.NULL) {
            throw Failure("cannot create a context of $size tokens (a smaller --ctx needs less memory; with -v, llama.cpp says why)")
        }
        Context(context)
    }

    override fun close() = llama_h.llama_model_free(handle)

    companion object {
        /** [cpuOnly] keeps the model off the GPU when the library directory has a GPU backend. */
        fun load(file: Path, cpuOnly: Boolean): Model = Arena.ofConfined().use { arena ->
            if (!Files.exists(file)) throw Failure("model file not found: $file (--model takes ${KnownModel.ids}, or a GGUF file)")
            // A struct returned by value: the binding takes an allocator and returns the segment it filled.
            val params = llama_h.llama_model_default_params(arena)
            if (cpuOnly) {
                // `devices` is a NULL-terminated array of devices to use; an empty one means "none".
                // n_gpu_layers = 0 is not the same: a GPU backend then still does part of the work.
                val noDevices = arena.allocate(ValueLayout.ADDRESS, 1)
                noDevices.set(ValueLayout.ADDRESS, 0, MemorySegment.NULL)
                llama_model_params.devices(params, noDevices)
            }
            // The struct is passed by value. A failed load returns NULL; the reason is in llama.cpp's log.
            val model = llama_h.llama_model_load_from_file(arena.allocateFrom(file.toString()), params)
            if (model == MemorySegment.NULL) throw Failure("cannot load model $file (llama.cpp's messages above say why)")
            Model(model)
        }
    }
}

/**
 * The state of one conversation with a model: the cache of the tokens evaluated so far, and a sampler that
 * picks the next token. Use it from the thread that created it.
 */
class Context internal constructor(private val handle: MemorySegment) : AutoCloseable {
    /** Room for prompt and answer together. The library rounds the requested size up to a multiple of 256. */
    val size: Int = llama_h.llama_n_ctx(handle)

    /** The largest number of tokens llama_process() takes at once: at most the requested context size. */
    private val batchSize: Int = llama_h.llama_n_batch(handle)

    /** A reusable list of tokens to evaluate, with room for [batchSize] entries. */
    private val batch: MemorySegment = llama_h.llama_batch_ext_init(handle)

    /** A chain of one: the greedy sampler always takes the most probable token. The chain owns it. */
    private val sampler: MemorySegment = Arena.ofConfined().use { arena ->
        llama_h.llama_sampler_chain_init(llama_h.llama_sampler_chain_default_params(arena))
    }.also { llama_h.llama_sampler_chain_add(it, llama_h.llama_sampler_init_greedy()) }

    private val arena = Arena.ofConfined()

    /** llama_batch_ext_set_pos() takes a pointer to the position (a llama_pos, which is an int32_t). */
    private val position = arena.allocate(ValueLayout.JAVA_INT)

    /** The number of tokens in the context, which is also the position of the next one. */
    private var length = 0

    /** Forgets all tokens, so that the next prompt starts from nothing. */
    fun clear() {
        llama_h.llama_memory_clear(llama_h.llama_get_memory(handle), true)
        llama_h.llama_sampler_reset(sampler)
        length = 0
    }

    /** Appends [tokens] to the context and computes the probabilities of the token that follows them. */
    fun evaluate(tokens: IntArray) {
        check(tokens.isNotEmpty() && length + tokens.size <= size) { "${tokens.size} more tokens do not fit" }
        // Everything goes in one batch when it fits. Splitting is only for prompts longer than a batch:
        // the result of a split prompt differs in the last bits, enough to change a word now and then.
        for (start in tokens.indices step batchSize) {
            val end = minOf(start + batchSize, tokens.size)
            llama_h.llama_batch_ext_clear(batch)
            for (i in start until end) {
                val index = llama_h.llama_batch_ext_add_token(batch, 0, tokens[i]) // 0: the only sequence
                check(index >= 0) { "llama_batch_ext_add_token failed ($index)" }
                position.set(ValueLayout.JAVA_INT, 0, length++)
                check(llama_h.llama_batch_ext_set_pos(batch, index, position)) { "llama_batch_ext_set_pos failed" }
            }
            // Only the very last token needs its output: that is where sample() reads from.
            if (end == tokens.size) {
                check(
                    llama_h.llama_batch_ext_set_output_logits(
                        batch,
                        end - start - 1,
                        true
                    )
                ) { "llama_batch_ext_set_output_logits failed" }
            }
            val status = llama_h.llama_process(handle, llama_h.LLAMA_PROCESS_TYPE_DECODE(), batch)
            if (status != 0) throw Failure("llama.cpp could not evaluate the text (status $status; with -v, its messages say why)")
        }
    }

    /** The most probable next token after the last [evaluate]. Without one, llama.cpp would abort the process. */
    fun sample(): Int {
        check(length > 0) { "nothing was evaluated" }
        return llama_h.llama_sampler_sample(sampler, handle, -1) // -1: the last output
    }

    /** The batch and the sampler go before the context, the context before its model. */
    override fun close() {
        llama_h.llama_batch_ext_free(batch)
        llama_h.llama_sampler_free(sampler)
        llama_h.llama_free(handle)
        arena.close()
    }
}
