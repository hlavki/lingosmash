package eu.hlavki.lingosmash

/**
 * Asks a model which language a text is in ([Profile.languageQuestion]): what the window shows as the detected
 * source. It is a second, short prompt after a translation, because the translation itself does not tell.
 */
class LanguageQuestion(private val generator: Generator, private val profile: Profile) {
    /**
     * The language of [text] as the model names it. Null when the model cannot tell ([Profile.languageQuestion]),
     * the text is blank, or the answer is no language of the model's table.
     */
    fun ask(text: String): Language? {
        val question = profile.languageQuestion() ?: return null
        val sample = sampleOf(text)
        if (sample.isEmpty()) return null
        // the question is the program's own, the sample the user's: a marker typed in it stays characters
        val prompt = generator.tokenize(question, addSpecial = true, parseSpecial = true) +
                generator.tokenize(sample, addSpecial = false, parseSpecial = false) +
                generator.tokenize(profile.suffix, addSpecial = false, parseSpecial = true)
        val answer = StringBuilder()
        generator.generate(prompt, ANSWER_TOKENS) { answer.append(it) }
        return profile.languages.find(answer.toString().trim().trimEnd('.'))
    }

    companion object {
        /** Room for a language's name: the longest of the table has four words. */
        private const val ANSWER_TOKENS = 12

        /** As much of a text as tells its language; more only takes longer to read. */
        private const val SAMPLE_LENGTH = 300

        /**
         * The beginning of [text]'s first paragraph that is no code block, up to [SAMPLE_LENGTH] characters and
         * ended at a word.
         */
        internal fun sampleOf(text: String): String {
            val first = splitParagraphs(text).texts.firstOrNull { !CodeBlocks.isBlock(it) }.orEmpty()
            if (first.length <= SAMPLE_LENGTH) return first
            val cut = first.take(SAMPLE_LENGTH)
            return cut.substringBeforeLast(' ', cut).trimEnd()
        }
    }
}
