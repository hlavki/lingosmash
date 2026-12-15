package eu.hlavki.lingosmash

/** What a model download needs to know; ModelDownloadTest has its own. */
interface ModelSource {
    val title: String
    val url: String
    val bytes: Long
    val sha256: String
    val licence: String

    /** "5.1 GB" */
    val size: String get() = "%.1f GB".format(java.util.Locale.ROOT, bytes / 1e9)

    /** Files of earlier versions of this model, in its folder: its download removes them, they are no longer used. */
    val replaces: List<String> get() = emptyList()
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
    override val replaces: List<String> = emptyList(),
) : ModelSource {
    HYMT3_7B(
        // Q4_K_M: the IQ2 file (3.87 GB) of LingoSmash 0.1 and 0.2 misspelled words and translated worse, and
        // was slower on a GPU, its 2-bit weights costing computation
        "hymt3-7b", "Hy-MT3 7B", "Hy-MT3-7B-Q4_K_M.gguf",
        "https://huggingface.co/tencent/Hy-MT3-7B-GGUF/resolve/4447cb3fa166b0a9b7219fe942a7fa979ac46423/Hy-MT3-7B-Q4_K_M.gguf",
        5_145_531_232, "e08a5098918c6615e1a84fbe714637237bfdc832e17761bdde4bb65878eb17c9", "Apache-2.0", Profile.HYMT3_7B,
        replaces = listOf("Hy-MT3-7B-IQ2.gguf"),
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
    ),
    TRANSLATEGEMMA_12B(
        "translategemma-12b", "TranslateGemma 12B", "translategemma-12b-it.Q4_K_M.gguf",
        "https://huggingface.co/mradermacher/translategemma-12b-it-GGUF/resolve/41d7c8aa650b26791225ad9d0597e674e680da96/translategemma-12b-it.Q4_K_M.gguf",
        7_300_794_112, "b7aac4b4be7ab0c49b6556c29c4467e74313df7f1e95d9f9676bb2adf0afa528", "Gemma Terms of Use", Profile.TRANSLATEGEMMA,
    );

    companion object {
        val DEFAULT = HYMT3_7B

        /** The names, for messages and help. */
        val ids: String get() = entries.joinToString(", ") { it.id }

        fun byId(id: String): KnownModel? = entries.firstOrNull { it.id == id }
    }
}
