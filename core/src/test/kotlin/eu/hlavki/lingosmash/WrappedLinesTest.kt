package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals

class WrappedLinesTest {
    @Test
    fun `prose wrapped by a PDF becomes one line, hyphenated words whole, paragraphs kept`() {
        val copied = """
            The meeting has been moved to next Tuesday because the confer-
            ence room is being renovated, and the new date was agreed with
            everyone who wanted to come.

            Thank you for your understanding.
        """.trimIndent()
        assertEquals(
            "The meeting has been moved to next Tuesday because the conference room is being renovated, and the new " +
                    "date was agreed with everyone who wanted to come.\n\nThank you for your understanding.",
            WrappedLines.join(copied),
        )
    }

    @Test
    fun `lists, short lines and indented code stay as they are`() {
        val list = "Bring the following to the meeting next week:\n- the signed contract from the client\n- the plan"
        assertEquals(list, WrappedLines.join(list))
        val address = "Michal Hlavac\nHlavna 12\n811 01 Bratislava"
        assertEquals(address, WrappedLines.join(address))
        val code = "Run the following command in a terminal window first:\n    ./mvnw -pl app -am package -DskipTests"
        assertEquals(code, WrappedLines.join(code))
        val numbered = "1. Open the window of the application on your computer\n2. Choose the model in the menu at the top right"
        assertEquals(numbered, WrappedLines.join(numbered))
    }

    @Test
    fun `a hyphen that belongs to the word stays, Windows line ends too`() {
        assertEquals(
            "The well-known translation tool runs entirely on this computer, and the twenty- Twenty plan.",
            WrappedLines.join("The well-known translation tool runs entirely on this computer, and the twenty-\r\nTwenty plan."),
        )
        assertEquals("one line", WrappedLines.join("one line"))
    }

    @Test
    fun `code keeps its lines however long they are, and a wrapped quote is joined behind one marker`() {
        val code = "```\nrsync --archive --verbose --delete /home/user/documents /mnt/backup/documents\n\n" +
                "rsync --archive --verbose --delete /home/user/pictures /mnt/backup/pictures\nrsync --archive /etc /mnt/backup/etc\n```"
        assertEquals(code, WrappedLines.join(code))
        val quote = "> The meeting has been moved to next Tuesday because the conference\n" +
                "> room is being renovated and the new hall is not ready yet, so please\n> plan for it."
        assertEquals(
            "> The meeting has been moved to next Tuesday because the conference room is being renovated and the new hall " +
                    "is not ready yet, so please plan for it.",
            WrappedLines.join(quote),
        )
        // short quoted lines are no wrapped prose
        assertEquals("> Peter: no.\n> Anna: agreed.", WrappedLines.join("> Peter: no.\n> Anna: agreed."))
    }
}
