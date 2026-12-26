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

    /**
     * Whether the model was trained for Hy-MT3's prompt templates beyond the plain one: background information
     * (the text before, as context), a style (formal, informal) and terms with their translations. See
     * docs/research/desktop-translators.md and docs/research/glossary.md.
     */
    val takesHints: Boolean get() = this != TRANSLATEGEMMA

    /**
     * Whether the model at times translates the background in place of the text, so that its answers are watched
     * for that ([BackgroundWatch]). Hy-MT3 7B did so in none of 190. See docs/research/background-answered.md.
     */
    val confusesBackground: Boolean get() = this == HYMT3_1_8B

    /**
     * The prompt before the text, in pieces: each with whether it is the program's own (its markers are
     * control tokens) or text of the user's ([background], tokenized as plain text, so that a marker typed in it
     * stays characters). Without [background], [formality] and a [source] to tell ([sourceNote]), or for a model
     * that does not take them, it is [prefix].
     *
     * [terms] of a [Glossary] are the user's text as well: Hy-MT3's "Terminology" template, or with something else to
     * tell the last lines of the background, because that template has no place for it and loses it. See
     * docs/research/glossary.md.
     */
    fun prefixParts(
        source: Language?, target: Language, background: String?, formality: Formality?, terms: List<Term> = emptyList(),
    ): List<PromptPart> {
        // What the model is told about the text: what came before it, then its language. In that order: with
        // the language first, the model no longer read the text in the light of the paragraph before.
        val told = listOfNotNull(background?.trim()?.takeIf(String::isNotEmpty), sourceNote(source))
        if (!takesHints || (told.isEmpty() && formality == null && terms.isEmpty())) {
            return listOf(PromptPart(prefix(source, target), own = true))
        }
        val style = formality?.let { " Note that the translation style must strictly conform to [${it.style}]" }.orEmpty()
        val styleSentence = if (style.isEmpty()) "" else "$style."
        val termLines = terms.joinToString("\n") { it.text + TRANSLATES_TO + it.translation }
        if (told.isEmpty() && terms.isNotEmpty()) return terminologyParts(target, listOf(PromptPart(termLines, own = false)), styleSentence)
        if (told.isEmpty()) {
            // Hy-MT3's "Style" template
            return listOf(PromptPart(opening + "Please translate the following text into ${target.name}.$style:\n\n", own = true))
        }
        // Hy-MT3's "Background Information" template, with the style's sentence when there is one
        return listOf(
            PromptPart(opening + "[Background Information]\n", own = true),
            PromptPart((told + termLines).filter(String::isNotEmpty).joinToString("\n\n"), own = false),
            PromptPart(
                "\n\nPlease translate the following text into ${target.name}, taking the provided background information " +
                        "into consideration.$styleSentence\n\n[Source Text]\n",
                own = true,
            ),
        )
    }

    /**
     * The prompt before a text with tags ([FormattedText]) whose [translation] without them is there already:
     * Hy-MT3's "Terminology" template, which makes it use the same words and only put the tags in. Null for a
     * model that has no such template. See docs/research/document-translation.md.
     */
    fun referenceParts(target: Language, text: String, translation: String): List<PromptPart>? = if (!takesHints) null else terminologyParts(
        target,
        listOf(PromptPart(text, own = false), PromptPart(TRANSLATES_TO, own = true), PromptPart(translation, own = false)),
    )

    /** Hy-MT3's "Terminology" template with [references], lines of a text and its translation; [style] is a further sentence. */
    private fun terminologyParts(target: Language, references: List<PromptPart>, style: String = ""): List<PromptPart> =
        listOf(PromptPart(opening + "Reference the following translations:\n", own = true)) + references + PromptPart(
            "\n\nTranslate the following text into ${target.name}.$style Note that you must ONLY output the translated result " +
                    "without any additional explanation:\n\n",
            own = true,
        )

    /**
     * What Hy-MT3 is told about the language of the text, as background information: its templates have no place
     * for the source language, and named in the instruction ("from German into Slovak") it is ignored. As
     * background, the German "Gift" becomes poison and not a present.
     *
     * Null with no [source], for a model whose own prompt names it, and for English: the model takes a text for
     * English anyway, and told so it copies the words that are also words of the target ("Gift" into German stays
     * "Gift", "host" into Slovak "host"). The measurements are in docs/research/desktop-translators.md.
     */
    fun sourceNote(source: Language?): String? =
        source?.takeIf { takesHints && it.code != ENGLISH }?.let { "The source text is in ${it.name}." }

    /**
     * Everything before the text in a prompt that asks which language the text is in, or null for a model that
     * cannot tell. A translation does not say what the model took the text for; Hy-MT3 7B names it when asked
     * (23 of 24 texts right, the sentences in 15 languages all), Hy-MT3 1.8B does not (13 of 24), and
     * TranslateGemma is told the source. The answer ends as a translation does, after [suffix].
     */
    fun languageQuestion(): String? = when (this) {
        HYMT3_7B -> opening + "What language is the following text written in? Answer with the name of the language only:\n\n"
        HYMT3_1_8B, TRANSLATEGEMMA -> null
    }

    /** The markers that start Hy-MT3's prompt, before the instruction. */
    private val opening: String
        get() = when (this) {
            HYMT3_7B -> "<|startoftext|>"
            HYMT3_1_8B -> "<\uFF5Chy_begin\u2581of\u2581sentence\uFF5C><\uFF5Chy_User\uFF5C>"
            TRANSLATEGEMMA -> ""
        }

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
        /** The code of English in the tables of languages: what Hy-MT3 takes a text for when it is not told. */
        private const val ENGLISH = "en"

        /** Between a text and its translation, in the "Terminology" template. */
        private const val TRANSLATES_TO = " translates to "

        /** The names of all profiles, for messages. */
        val ids: String get() = entries.joinToString(", ") { it.id }

        fun byId(id: String): Profile? = entries.firstOrNull { it.id == id }

        /** The profile of the model whose GGUF file carries [chatTemplate], or null for any other model. */
        fun detect(chatTemplate: String?): Profile? =
            if (chatTemplate == null) null else entries.firstOrNull { it.templateMarker in chatTemplate }
    }
}

/** A piece of a prompt: the program's own text ([own]: its markers are control tokens), or the user's. */
data class PromptPart(val text: String, val own: Boolean)

/** How the translation addresses the reader, for languages that tell (Slovak "vy" and "ty", German "Sie" and "du"). */
enum class Formality(val id: String, val style: String) {
    FORMAL("formal", "formal"),
    INFORMAL("informal", "informal"),
    ;

    companion object {
        fun byId(id: String): Formality? = entries.firstOrNull { it.id == id }
    }
}
