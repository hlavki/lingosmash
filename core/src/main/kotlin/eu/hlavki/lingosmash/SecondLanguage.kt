package eu.hlavki.lingosmash

/**
 * Where a text goes that may already be in the [target] language: the models give such a text back word for word
 * (docs/research/desktop-translators.md, "Text already in the target, measured"), and it goes into the [second]
 * language instead. A text whose [source] is the target goes there at once; any other is translated into the
 * target, its first words watched for a copy ([SameLanguage]), which then goes into the second language after
 * all. It decides and translates nothing itself: the window's engine does that through [RoutedTranslator], the
 * server in its own way, its paragraphs at the same time.
 */
class SecondLanguage(source: Language?, private val target: Language, second: Language?, needsSource: Boolean) {
    /** The second language; none when there is none, or it is the target. */
    private val other: Language? = second?.takeIf { it.code != target.code }

    /** The language the first translation goes into: the second at once when the source is the target. */
    val first: Language = if (other != null && source?.code == target.code) other else target

    /**
     * Whether the first translation is watched for a copy of the text. Not when a source was given to a model that
     * would detect it ([needsSource] is false): the text is then not in the target, and a copy is the model's
     * mistake. What a model that needs a source was given may be no more than a default, so its copies count.
     */
    val watched: Boolean = other != null && first == target && (source == null || needsSource)

    /** Where the text goes once its watched translation was a copy: the second language. */
    val afterCopy: Language get() = checkNotNull(other) { "nothing is watched without a second language" }

    /**
     * What the text was in, for one that went [into] another language than the target: the target, as its copy
     * told. Null for one that went into the target: only the model can say what it was in ([LanguageQuestion]).
     */
    fun textWasIn(into: Language): Language? = target.takeIf { into.code != target.code }
}
