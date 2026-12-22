package eu.hlavki.lingosmash.document

/** Makes a .docx of paragraphs found elsewhere: the smallest one that Word and LibreOffice open, with headings and links. */
internal object WordFile {
    private const val OFFICE = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val PACKAGE = "http://schemas.openxmlformats.org/package/2006"
    private const val WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml"
    private const val HEAD = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""

    const val TEXT = "word/document.xml"

    /** The files in the archive, by name. */
    fun of(paragraphs: List<FoundParagraph>): Map<String, ByteArray> {
        val links = paragraphs.flatMap { it.runs }.mapNotNull { it.look.link }.distinct()
        val relationships = links.withIndex().joinToString("") { (i, link) ->
            """<Relationship Id="link$i" Type="$OFFICE/hyperlink" Target="${Xml.escaped(link)}" TargetMode="External"/>"""
        }
        val body = rowsTogether(paragraphs).joinToString("") { if (it.size > 1) table(it, links) else paragraph(it.first().runs, it.first().heading, links) }
        return linkedMapOf(
            "[Content_Types].xml" to """$HEAD<Types xmlns="$PACKAGE/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/$TEXT" ContentType="$TYPE.document.main+xml"/><Override PartName="/word/styles.xml" ContentType="$TYPE.styles+xml"/></Types>""",
            "_rels/.rels" to """$HEAD<Relationships xmlns="$PACKAGE/relationships"><Relationship Id="text" Type="$OFFICE/officeDocument" Target="$TEXT"/></Relationships>""",
            TEXT to """$HEAD<w:document xmlns:w="$WORD" xmlns:r="$OFFICE"><w:body>$body<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="709" w:footer="709" w:gutter="0"/></w:sectPr></w:body></w:document>""",
            "word/_rels/document.xml.rels" to """$HEAD<Relationships xmlns="$PACKAGE/relationships"><Relationship Id="styles" Type="$OFFICE/styles" Target="styles.xml"/>$relationships</Relationships>""",
            "word/styles.xml" to """$HEAD<w:styles xmlns:w="$WORD"><w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:cs="Calibri"/><w:sz w:val="22"/></w:rPr></w:rPrDefault><w:pPrDefault><w:pPr><w:spacing w:after="120" w:line="264" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults><w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>${heading(1, 32)}${heading(2, 28)}${heading(3, 24)}<w:style w:type="character" w:styleId="Hyperlink"><w:name w:val="Hyperlink"/><w:rPr><w:color w:val="0563C1"/><w:u w:val="single"/></w:rPr></w:style></w:styles>""",
        ).mapValues { it.value.toByteArray() }
    }

    private fun heading(level: Int, size: Int) =
        """<w:style w:type="paragraph" w:styleId="Heading$level"><w:name w:val="heading $level"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:pPr><w:keepNext/><w:spacing w:before="240"/><w:outlineLvl w:val="${level - 1}"/></w:pPr><w:rPr><w:b/><w:sz w:val="$size"/></w:rPr></w:style>"""

    /** [paragraphs] one by one, but rows that follow each other and have as many cells together: a table. */
    private fun rowsTogether(paragraphs: List<FoundParagraph>): List<List<FoundParagraph>> =
        paragraphs.fold(mutableListOf<MutableList<FoundParagraph>>()) { groups, paragraph ->
            val before = groups.lastOrNull()?.last()
            if (before != null && before.isRow && paragraph.isRow && before.cells.size == paragraph.cells.size) groups.last() += paragraph
            else groups += mutableListOf(paragraph)
            groups
        }

    /** A table without lines, as wide as its texts; the empty paragraph keeps it apart from another one after it. */
    private fun table(rows: List<FoundParagraph>, links: List<String>): String = buildString {
        append("""<w:tbl><w:tblPr><w:tblW w:w="0" w:type="auto"/></w:tblPr><w:tblGrid>""")
        repeat(rows.first().cells.size) { append("<w:gridCol/>") }
        append("</w:tblGrid>")
        for (row in rows) row.cells.joinTo(this, "", "<w:tr>", "</w:tr>") { cell ->
            """<w:tc><w:tcPr><w:tcW w:w="0" w:type="auto"/></w:tcPr>${paragraph(cell, heading = 0, links)}</w:tc>"""
        }
        append("</w:tbl><w:p/>")
    }

    private fun paragraph(runs: List<Run>, heading: Int, links: List<String>): String = buildString {
        append("<w:p>")
        if (heading > 0) append("""<w:pPr><w:pStyle w:val="Heading$heading"/></w:pPr>""")
        for (run in runs) {
            // a heading is bold by its style
            val look = if (heading > 0) run.look.copy(bold = false) else run.look
            if (look.link != null) append("""<w:hyperlink r:id="link${links.indexOf(look.link)}">""")
            append("<w:r>")
            val properties = listOfNotNull(
                """<w:rStyle w:val="Hyperlink"/>""".takeIf { look.link != null }, "<w:b/>".takeIf { look.bold }, "<w:i/>".takeIf { look.italic },
                """<w:vertAlign w:val="superscript"/>""".takeIf { look.raised },
            )
            if (properties.isNotEmpty()) append(properties.joinToString("", "<w:rPr>", "</w:rPr>"))
            run.text.split('\t').forEachIndexed { i, text ->
                if (i > 0) append("<w:tab/>")
                if (text.isNotEmpty()) append("""<w:t xml:space="preserve">""").append(Xml.escaped(text)).append("</w:t>")
            }
            append("</w:r>")
            if (look.link != null) append("</w:hyperlink>")
        }
        append("</w:p>")
    }
}
