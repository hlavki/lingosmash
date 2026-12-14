package eu.hlavki.lingosmash

/** What a model download needs to know; ModelDownloadTest has its own. */
interface ModelSource {
    val title: String
    val url: String
    val bytes: Long
    val sha256: String
    val licence: String

    /** "3.9 GB" */
    val size: String get() = "%.1f GB".format(java.util.Locale.ROOT, bytes / 1e9)
}

/**
 * The models lingosmash knows: it downloads them on first use (ModelDownload.kt) and knows their prompt
 * profile without loading them. `--model` takes these names, or the path of any GGUF file.
 *
 * The URLs name a revision of the Hugging Face repository, not `main`: a file uploaded again there would
 * otherwise fail the SHA-256 on every new installation, and a released program could not be fixed.
 */
enum class KnownModel(
    val id: String,
    override val title: String,
    val file: String,
    override val url: String,
    override val bytes: Long,
    override val sha256: String,
    override val licence: String,
    val profile: Profile,
) : ModelSource {
    HYMT3_7B(
        "hymt3-7b", "Hy-MT3 7B", "Hy-MT3-7B-IQ2.gguf",
        "https://huggingface.co/tencent/Hy-MT3-7B-GGUF/resolve/4447cb3fa166b0a9b7219fe942a7fa979ac46423/Hy-MT3-7B-IQ2.gguf",
        3_868_365_664, "78a1aea29301d7aab917ce9fe29ed22f37713ea4c2a61bd0459d307930977e50", "Apache-2.0", Profile.HYMT3_7B,
    ),
    HYMT3_1_8B(
        "hymt3-1.8b", "Hy-MT3 1.8B", "Hy-MT3-1.8B-Q4_K_M.gguf",
        "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/02969629feae5b30a9c084179517a5de188f8862/Hy-MT3-1.8B-Q4_K_M.gguf",
        1_348_432_160, "bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942", "Apache-2.0", Profile.HYMT3_1_8B,
    ),
    TRANSLATEGEMMA_4B(
        "translategemma-4b", "TranslateGemma 4B", "translategemma-4b-it.Q4_K_M.gguf",
        "https://huggingface.co/mradermacher/translategemma-4b-it-GGUF/resolve/d37868f759d2f817a43d28dd80cf9f982ffa62fd/translategemma-4b-it.Q4_K_M.gguf",
        2_489_909_760, "81200d03e843d2ec1ece6eeafe7d13cb6e5211e1fcd336ade55790b683a08330", "Gemma Terms of Use", Profile.TRANSLATEGEMMA,
    );

    companion object {
        val DEFAULT = HYMT3_7B

        /** The names, for messages and help. */
        val ids: String get() = entries.joinToString(", ") { it.id }

        fun byId(id: String): KnownModel? = entries.firstOrNull { it.id == id }
    }
}
