package eu.hlavki.lingosmash.document

import kotlin.test.Test
import kotlin.test.assertEquals

/** What makes a paragraph of a PDF's lines, on lines given as they are set: where they begin, how long they are, how far apart. */
class PdfParagraphsTest {
    /** A page's lines, one under the other: 11 points high, 14 apart, a letter 5 points wide. */
    private class Pages {
        val lines = mutableListOf<Line>()
        var page = 1
        private var y = 70f

        fun line(text: String, left: Float = 70f, right: Float? = null, size: Float = 11f, step: Float = 14f, look: Look = Look()) {
            y += step
            val width = size * 5 / 11
            lines += Line(page, left, right ?: (left + text.length * width), y, size, text.substringBefore(' ').length * width, listOf(Run(text, look)))
        }

        fun at(y: Float) = apply { this.y = y }

        fun newPage() {
            page++
            y = 70f
        }
    }

    private fun paragraphs(lines: Pages.() -> Unit) = PdfParagraphs.of(Pages().apply(lines).lines)
    private fun texts(lines: Pages.() -> Unit) = paragraphs(lines).map { it.text }

    private companion object {
        const val FULL = "A line of the text that is as long as there is room for it and"
        const val FULL_TOO = "goes on in the next one, which is as long as the one before it"
    }

    @Test
    fun `lines that are full go on, one that ends earlier was ended on purpose`() {
        assertEquals(
            listOf("$FULL $FULL_TOO and ends here.", "$FULL ends here.", "Kind regards,", "Anna Novak"),
            texts {
                line(FULL); line(FULL_TOO); line("and ends here.")
                line(FULL); line("ends here.")
                line("Kind regards,"); line("Anna Novak")
            },
        )
    }

    @Test
    fun `in ragged text a line is full when the next word had no room in it`() {
        val shorter = FULL.dropLast(9)
        assertEquals(
            listOf("$FULL $shorter extraordinarily long words", "$shorter", "a new one"),
            texts { line(FULL); line(shorter); line("extraordinarily long words"); line(shorter); line("a new one") },
        )
    }

    @Test
    fun `one line over the margin does not make every line look short`() {
        assertEquals(
            listOf("$FULL $FULL_TOO $FULL", "$FULL $FULL_TOO", "$FULL $FULL_TOO"),
            texts {
                line(FULL, right = 540f); line(FULL_TOO, right = 540f); line(FULL, right = 610f)
                line(FULL, right = 540f, step = 24f); line(FULL_TOO, right = 540f)
                line(FULL, right = 540f, step = 24f); line(FULL_TOO, right = 540f)
            },
        )
    }

    @Test
    fun `a gap, a line further in and another size begin a paragraph`() {
        assertEquals(
            listOf("$FULL $FULL_TOO", FULL_TOO, "$FULL $FULL_TOO", "The small print of it"),
            texts {
                line(FULL); line(FULL_TOO)
                line(FULL_TOO, step = 24f)
                line(FULL, left = 85f, step = 14f); line(FULL_TOO)
                line("The small print of it", size = 8f, step = 12f)
            },
        )
    }

    @Test
    fun `a word cut at a line's end is whole again, a compound keeps its hyphen`() {
        assertEquals(
            listOf("The components that make up the whole architecture of it", "He lives in Baden- Württemberg and in the north"),
            texts {
                line("The components that make up the whole archi-", right = 300f); line("tecture of it", right = 130f)
                line("He lives in Baden-", right = 300f, step = 24f); line("Württemberg and in the north", right = 200f)
            },
        )
        assertEquals(listOf("The whole architecture of it"), texts { line("The whole archi\u00AD"); line("tecture of it") })
    }

    @Test
    fun `each item of a list is a paragraph, its marker is apart and its second line belongs to it`() {
        val item = FULL.drop(7)
        assertEquals(
            listOf("The list:", "•\tShort", "•\t$item ends", "1.\tFirst", "2.\tSecond"),
            texts {
                line("The list:")
                line("• Short"); line("• $item"); line("ends", left = 85f)
                line("1. First"); line("2. Second")
            },
        )
    }

    @Test
    fun `a number at the start of a line is no list in the middle of a sentence`() {
        val before = "The windows are replaced by the company that gave the best offer on"
        assertEquals(listOf("$before 12 March at the latest, says the board"), texts { line(before); line("12 March at the latest, says the board") })
    }

    @Test
    fun `bigger letters are headings, by their size`() {
        val found = paragraphs {
            line("The report", size = 24f)
            line("The first part", size = 16f, step = 30f)
            line(FULL, step = 24f); line(FULL_TOO)
            line("The second part", size = 16f, step = 30f)
            line(FULL, step = 24f)
        }
        assertEquals(listOf(1 to "The report", 2 to "The first part", 0 to "$FULL $FULL_TOO", 2 to "The second part", 0 to FULL), found.map { it.heading to it.text })
    }

    @Test
    fun `a bold line over a paragraph stays apart from it`() {
        assertEquals(listOf(FULL, FULL_TOO), texts { line(FULL, look = Look(bold = true)); line(FULL_TOO) })
    }

    @Test
    fun `a sentence goes on over the end of a page, around the title and the number of the page`() {
        val found = texts {
            for (i in 1..3) {
                at(26f).line("Chapter ${if (i == 3) "two" else "one"}")
                line("the ${listOf("first", "second", "third")[i - 1]} page begins", right = 380f, step = 40f)
                if (i == 3) line("and ends here.") else line("and is full to its end", right = 380f)
                at(780f).line("$i", left = 290f)
                newPage()
            }
            at(26f).line("Chapter one"); line("The end.", step = 40f); at(780f).line("4", left = 290f)
        }
        assertEquals(
            listOf(
                "Chapter one", "Chapter two",
                "the first page begins and is full to its end the second page begins and is full to its end the third page begins and ends here.",
                "The end.",
            ),
            found,
        )
    }

    @Test
    fun `a title over a page that begins with a new paragraph stays between the two`() {
        val found = texts {
            for (i in 1..3) {
                at(26f).line("The report")
                val page = listOf("first", "second", "third")[i - 1]
                line("the $page page is full to its end", right = 380f, step = 40f)
                line("and the $page ends.")
                newPage()
            }
            at(26f).line("The appendix"); line("The end.", step = 40f)
        }
        assertEquals("The report", found.first())
        assertEquals(listOf("the third page is full to its end and the third ends.", "The appendix", "The end."), found.takeLast(3))
    }

    @Test
    fun `a sentence goes on at the top of the next column, and one that ended does not`() {
        val found = texts {
            fun column(left: Float, vararg lines: String) {
                at(70f)
                // the last word of a column can be a short one
                for (line in lines) line(line, left, right = if (line.endsWith(".")) left + 80f else left + 200f)
            }
            column(70f, "the left column is", "full to its end and")
            column(300f, "goes on in the right one", "and ends there.")
            newPage()
            column(70f, "here the left column", "ends itself.")
            column(300f, "This is another one", "on the right.")
        }
        assertEquals(
            listOf(
                "the left column is full to its end and goes on in the right one and ends there.",
                "here the left column ends itself.", "This is another one on the right.",
            ),
            found,
        )
    }

    @Test
    fun `a letter to three people keeps its greeting`() {
        val found = texts {
            for (name in listOf("Anna", "Jan", "Eva")) {
                line("Dear members,"); line("this one is for $name", step = 24f)
                newPage()
            }
        }
        assertEquals(1, found.count { it == "Dear members," }, "$found")
        for (name in listOf("Anna", "Jan", "Eva")) assertEquals(1, found.count { name in it }, "$found")
    }

    @Test
    fun `lines that differ in a number that is no page's stay, each of them`() {
        val found = texts {
            for (order in listOf(48, 75, 76)) {
                line("Order $order"); line("Thank you for it, Anna.".drop(order % 3), step = 24f)
                newPage()
            }
        }
        for (order in listOf(48, 75, 76)) assertEquals(1, found.count { "Order $order" in it }, "$found")
    }

    @Test
    fun `the rows of a table stay rows`() {
        assertEquals(
            listOf("Item\tPlanned\tPaid", "Roof\t48,000\t43,500", "Lift\t61,000\t61,200"),
            texts { line("Item\tPlanned\tPaid"); line("Roof\t48,000\t43,500"); line("Lift\t61,000\t61,200") },
        )
    }

    @Test
    fun `a language written without spaces gets none where its lines meet`() {
        assertEquals(listOf("冬が来る前に交換しなければなりません。"), texts { line("冬が来る前に交換しなけ", right = 540f); line("ればなりません。", right = 200f) })
    }
}
