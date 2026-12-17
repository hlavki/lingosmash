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
    fun `a name or a number that comes back as it is does not make a translation a copy`() {
        // as Hy-MT3 7B put them into Slovak: one word to translate, the rest the same in any language
        assertEquals(
            false,
            SameLanguage.copies("Abgesagt: ÖGD Architecture Weekly", "Zrušené: ÖGD Architecture Weekly", finished = true)
        )
        assertEquals(
            false,
            SameLanguage.copies("ÖGD Architecture Weekly abgesagt", "ÖGD Architecture Weekly zrušené", finished = true)
        )
        assertEquals(false, SameLanguage.copies("Abgesagt: 12.12.2026 14:00", "Zrušené: 12.12.2026 14:00", finished = true))
        assertEquals(
            false,
            SameLanguage.copies(
                "Fehler: Spring Boot Actuator Health Check", "Chyba: Spring Boot Actuator Health Check", finished = true
            )
        )
        // while it streams, a name at the start does not tell yet
        assertNull(SameLanguage.copies("ÖGD Architecture Weekly abgesagt", "ÖGD Architecture Weekly zru"))
    }

    @Test
    fun `text in the target is a copy with its names, and with the one word the model changed`() {
        assertEquals(
            true,
            SameLanguage.copies("Zrušené: ÖGD Architecture Weekly", "Zrušené: ÖGD Architecture Weekly", finished = true)
        )
        assertEquals(true, SameLanguage.copies("Microsoft Teams", "Microsoft Teams", finished = true))
        assertEquals(true, SameLanguage.copies("Toto je iba test.", "Toto je len test.", finished = true))
        // German nouns have capitals as names do: the words between them tell
        assertEquals(
            true,
            SameLanguage.copies(
                "Die neue Version von LingoSmash bringt Unterstützung für acht Sprachen.",
                "Die neue Version von LingoSmash bietet Unterstützung für acht Sprachen.",
                finished = true
            )
        )
        // a script without capitals has no names to leave out
        assertEquals(
            true,
            SameLanguage.copies("شكرا جزيلا على تفهمكم اليوم", "شكرا جزيلا على صبركم اليوم", finished = true)
        )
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
