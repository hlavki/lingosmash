package eu.hlavki.lingosmash

/**
 * How a model wants to be asked for a translation: its prompt is `prefix + text + suffix`.
 *
 * The strings below are the models' own chat templates written out. llama_chat_apply_template() is not
 * used: its built-in templates format two of the three models wrongly.
 */
enum class Profile(
    val id: String,
    /** A string that, of the three chat templates, only this model's contains. */
    private val templateMarker: String,
    val languages: Languages,
    /** Whether the prompt names the source language. Hy-MT3 detects it by itself. */
    val needsSource: Boolean,
) {
    // In the order in which the markers are tried.
    TRANSLATEGEMMA("translategemma", "source_lang_code", Languages.TRANSLATEGEMMA, needsSource = true),
    HYMT3_7B("hymt3-7b", "<|extra_0|>", Languages.HYMT3, needsSource = false),

    // The markers of the small model are not written with '|' and '_': \uFF5C is FULLWIDTH VERTICAL LINE,
    // \u2581 is LOWER ONE EIGHTH BLOCK.
    HYMT3_1_8B("hymt3-1.8b", "<\uFF5Chy_User\uFF5C>", Languages.HYMT3, needsSource = false);

    /** Everything before the text to translate. [source] is only used when [needsSource]. */
    fun prefix(source: Language?, target: Language): String = when (this) {
        HYMT3_7B -> "<|startoftext|>" + hymt3Instruction(target)
        HYMT3_1_8B -> "<\uFF5Chy_begin\u2581of\u2581sentence\uFF5C><\uFF5Chy_User\uFF5C>" + hymt3Instruction(target)
        // No "<bos>" here, unlike the Hy-MT3 prefixes: this model's tokenizer adds its begin-of-text token itself.
        TRANSLATEGEMMA -> {
            val from = requireNotNull(source) { "the $id prompt needs a source language" }
            "<start_of_turn>user\n" +
                    "You are a professional ${from.name} (${from.code}) to ${target.name} (${target.code}) translator. " +
                    "Your goal is to accurately convey the meaning and nuances of the original ${from.name} text " +
                    "while adhering to ${target.name} grammar, vocabulary, and cultural sensitivities.\n" +
                    "Produce only the ${target.name} translation, without any additional explanations or commentary. " +
                    "Please translate the following ${from.name} text into ${target.name}:\n\n\n"
        }
    }

    /** Everything after the text: the marker that ends the user's turn and starts the model's answer. */
    val suffix: String
        get() = when (this) {
            HYMT3_7B -> "<|extra_0|>"
            HYMT3_1_8B -> "<\uFF5Chy_Assistant\uFF5C>"
            TRANSLATEGEMMA -> "<end_of_turn>\n<start_of_turn>model\n"
        }

    private fun hymt3Instruction(target: Language) =
        "Translate the following text into ${target.name}. " +
                "Note that you should only output the translated result without any additional explanation:\n\n"

    companion object {
        /** The names of all profiles, for messages. */
        val ids: String get() = entries.joinToString(", ") { it.id }

        fun byId(id: String): Profile? = entries.firstOrNull { it.id == id }

        /** The profile of the model whose GGUF file carries [chatTemplate], or null for any other model. */
        fun detect(chatTemplate: String?): Profile? =
            if (chatTemplate == null) null else entries.firstOrNull { it.templateMarker in chatTemplate }
    }
}
