package eu.hlavki.lingosmash.server

/**
 * How each model wants to be asked for a translation: `prefix + text + suffix`, its chat template written out.
 *
 * The same strings as the app's `Profile.kt` (`app/src/main/kotlin/eu/hlavki/lingosmash/Profile.kt`), so that
 * the server translates as the app does; `PromptsTest` fails when the two drift apart. Both are to move into
 * a module of their own that the app and the server share.
 */
enum class Prompts(val id: String, private val templateMarker: String, val languages: Languages, val needsSource: Boolean) {
    // in the order in which the markers are tried
    TRANSLATEGEMMA("translategemma", "source_lang_code", Languages.TRANSLATEGEMMA, needsSource = true),
    HYMT3_7B("hymt3-7b", "<|extra_0|>", Languages.HYMT3, needsSource = false),

    // ｜ is FULLWIDTH VERTICAL LINE, ▁ LOWER ONE EIGHTH BLOCK
    HYMT3_1_8B("hymt3-1.8b", "<｜hy_User｜>", Languages.HYMT3, needsSource = false);

    /** Everything before the text. [source] only for a model that [needsSource]. */
    fun prefix(source: Language?, target: Language): String = when (this) {
        HYMT3_7B -> "<|startoftext|>" + hymt3Instruction(target)
        HYMT3_1_8B -> "<｜hy_begin▁of▁sentence｜><｜hy_User｜>" + hymt3Instruction(target)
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

    /** Everything after the text: the end of the user's turn and the start of the model's answer. */
    val suffix: String
        get() = when (this) {
            HYMT3_7B -> "<|extra_0|>"
            HYMT3_1_8B -> "<｜hy_Assistant｜>"
            TRANSLATEGEMMA -> "<end_of_turn>\n<start_of_turn>model\n"
        }

    private fun hymt3Instruction(target: Language) =
        "Translate the following text into ${target.name}. " +
            "Note that you should only output the translated result without any additional explanation:\n\n"

    companion object {
        /** The prompts of the model whose chat template this is, or null for a model the server does not know. */
        fun detect(chatTemplate: String?): Prompts? =
            if (chatTemplate == null) null else entries.firstOrNull { it.templateMarker in chatTemplate }
    }
}
