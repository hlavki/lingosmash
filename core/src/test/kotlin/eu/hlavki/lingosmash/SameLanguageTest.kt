package eu.hlavki.lingosmash

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SameLanguageTest {
    private val slovak = "Schôdza bola presunutá na budúci utorok, pretože sa rekonštruuje konferenčná miestnosť."

    @Test
    fun `a stream that repeats its source is noticed after a few words`() {
        assertNull(SameLanguage.copies(slovak, "Schôdza bola"), "too early")
        assertNull(SameLanguage.copies(slovak, "Schôdza bola presunutá na budúci"), "the last word may still grow")
        assertEquals(true, SameLanguage.copies(slovak, "Schôdza bola presunutá na budúci utorok, pre"))
        assertEquals(true, SameLanguage.copies(slovak, slovak, finished = true))
    }

    @Test
    fun `a translation is told apart at its first different word, also between close languages`() {
        assertEquals(false, SameLanguage.copies(slovak, "The meeting"))
        assertEquals(
            false,
            SameLanguage.copies(
                "Schůzka byla přesunuta na příští úterý, protože se rekonstruuje zasedací místnost.",
                "Schôdza bola presunutá"
            )
        )
        assertEquals(
            false,
            SameLanguage.copies(
                "Die Besprechung wurde auf nächsten Dienstag verschoben.",
                "Diskusia bola odložená na najbližší utorok.",
                finished = true
            )
        )
    }

    @Test
    fun `short texts decide when they end, and a small change does not hide a copy`() {
        assertEquals(true, SameLanguage.copies("Ďakujem za vaše pochopenie.", "Ďakujem za vaše pochopenie.", finished = true))
        assertEquals(false, SameLanguage.copies("Thank you.", "Ďakujem.", finished = true))
        assertEquals(
            false,
            SameLanguage.copies("Ďakujem za vaše pochopenie.", "Ďakujem.", finished = true),
            "shorter: translated, not copied"
        )
        // a quote or a comma the model changes does not count; one word of six may differ
        assertEquals(
            true,
            SameLanguage.copies("„Dobre,“ povedal, že príde zajtra večer.", "\"Dobre\" povedal že príde zajtra ráno.", finished = true)
        )
        assertEquals(false, SameLanguage.copies("—", "—", finished = true), "no words: nothing to tell")
    }

    @Test
    fun `a code block that comes back as it is says nothing about the text around it`() {
        val block = "```\nrsync --archive --verbose /home/user /mnt/backup\n```"
        assertEquals(false, SameLanguage.copies("$block\n\nGood morning, how are you today?", "$block\n\nDobré ráno, ako sa máte dnes?", finished = true))
        assertEquals(true, SameLanguage.copies("$block\n\nDobré ráno, ako sa máte dnes?", "$block\n\nDobré ráno, ako sa máte dnes?", finished = true))
        // nothing but code: nothing to tell
        assertEquals(false, SameLanguage.copies(block, block, finished = true))
    }
}
