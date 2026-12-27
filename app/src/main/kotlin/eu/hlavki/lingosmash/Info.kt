package eu.hlavki.lingosmash

import eu.hlavki.lingosmash.ffi.llama_h
import java.io.PrintStream
import java.lang.foreign.Arena
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

/**
 * `lingosmash --info`: what the organisation has set for this computer, before anything else, and the [licence] its server
 * told of, null when it did not answer; nothing where nothing is set.
 */
fun printManagedSettings(out: PrintStream, managed: ManagedSettings, licence: LicensedTo?) {
    val holder = when {
        licence == null -> " (the licence could not be checked)"
        licence.ranOut() -> " (${licence.organisation}, the licence ran out on ${licence.expires})"
        else -> " (${licence.organisation}, licence until ${licence.expires})"
    }
    managed.summary?.let { out.println("Set by your organisation$holder: $it") }
    if (managed.unknown.isNotEmpty()) out.println("Set by your organisation$holder and not known to this version: ${managed.unknown.joinToString()}")
}

/**
 * `lingosmash --info`: facts about the loaded libraries, then about the model. A known model that has not been
 * downloaded yet is reported as such; any other model that cannot be loaded is a failure.
 */
fun printInfo(out: PrintStream, libDir: Path, choice: ModelChoice, cpuOnly: Boolean, managed: ManagedSettings) {
    val modelFile = choice.file
    fun line(label: String, value: Any) = out.println("%-20s%s".format(Locale.ROOT, "$label:", value))

    // A returned `const char *` is a MemorySegment; getString(0) reads the NUL-terminated UTF-8 text.
    line("llama.cpp", llama_h.llama_version().getString(0))
    line("java", Runtime.version())
    line("library dir", libDir)
    line("system info", llama_h.llama_print_system_info().getString(0).trim())
    line("backends", (0 until llama_h.ggml_backend_reg_count()).joinToString { i ->
        llama_h.ggml_backend_reg_name(llama_h.ggml_backend_reg_get(i)).getString(0)
    })
    for (i in 0 until llama_h.ggml_backend_dev_count()) {
        val device = llama_h.ggml_backend_dev_get(i)
        val name = llama_h.ggml_backend_dev_name(device).getString(0)
        val description = llama_h.ggml_backend_dev_description(device).getString(0)
        line("device", "$name: $description (${deviceType(llama_h.ggml_backend_dev_type(device))})")
    }
    line("GPU offload", if (llama_h.llama_supports_gpu_offload()) "yes" else "no")

    line("model", modelFile)
    val known = choice.known
    if (known != null && !Files.isRegularFile(modelFile)) {
        val next = if (managed.modelDownloads) "the first translation downloads it" else "your organisation has set that models are not downloaded"
        line("  status", "not downloaded yet (${known.title}, ${known.size}); $next")
        return
    }
    Model.load(modelFile, cpuOnly).use { model ->
        val description = Arena.ofConfined().use { arena ->
            // The function fills a buffer of the caller with NUL-terminated text.
            val buffer = arena.allocate(256)
            llama_h.llama_model_desc(model.handle, buffer, buffer.byteSize())
            buffer.getString(0)
        }
        line("  description", description)
        line("  size", "%.2f GiB".format(Locale.ROOT, llama_h.llama_model_size(model.handle) / 1073741824.0))
        line("  parameters", "%.2f billion".format(Locale.ROOT, llama_h.llama_model_n_params(model.handle) / 1e9))
        line("  trained context", "${llama_h.llama_model_n_ctx_train(model.handle)} tokens")
        line("  vocabulary", "${llama_h.llama_vocab_n_tokens(llama_h.llama_model_get_vocab(model.handle))} tokens")
        line("  prompt profile", Profile.detect(model.chatTemplate)?.id ?: "none (not a supported model)")
    }
}

/** `lingosmash --info --server URL`: the server and its model, as the server describes them. */
/** `--info` with a LingoSmash server: its address and version, and the model it runs. */
fun printServerInfo(out: PrintStream, server: LingoSmashServer) {
    fun line(label: String, value: Any) = out.println("%-20s%s".format(Locale.ROOT, "$label:", value))
    line("LingoSmash server", server.url)
    line("  version", if (server.isOutdated) "${server.version} (older than this program: it needs an update)" else server.version)
    line("java", Runtime.version())
    line("model", server.modelName)
    line("  prompt profile", server.profile.id)
}

fun printServerInfo(out: PrintStream, server: LlamaServer) {
    fun line(label: String, value: Any) = out.println("%-20s%s".format(Locale.ROOT, "$label:", value))
    line("llama-server", server.url)
    line("llama.cpp", server.build)
    line("java", Runtime.version())
    line("model", server.modelPath)
    line("  context", "${server.contextSize} tokens per request")
    line("  prompt profile", server.profile?.id ?: "none (not a supported model)")
}

private fun deviceType(type: Int): String = when (type) {
    llama_h.GGML_BACKEND_DEVICE_TYPE_CPU() -> "CPU"
    llama_h.GGML_BACKEND_DEVICE_TYPE_GPU() -> "GPU"
    llama_h.GGML_BACKEND_DEVICE_TYPE_IGPU() -> "integrated GPU"
    llama_h.GGML_BACKEND_DEVICE_TYPE_ACCEL() -> "accelerator"
    llama_h.GGML_BACKEND_DEVICE_TYPE_META() -> "meta device"
    else -> "type $type"
}
