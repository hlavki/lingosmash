package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.SAXException

/**
 * Settings for a document that comes without any, as those of some converters and libraries do: a translation that
 * keeps the original needs a place for [DocumentFormat.leaveBrokenLinesNarrow]. Both formats list what is in the
 * file: a part that is not listed is not read, or taken for damage.
 */
internal object MissingSettings {
    private const val RELATIONSHIPS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val MANIFEST = "urn:oasis:names:tc:opendocument:xmlns:manifest:1.0"
    private const val OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0"

    /** What is in a .docx, and what each part of it is. */
    const val TYPES = "[Content_Types].xml"

    /**
     * The parts that give a .docx its settings, by name: the new one, and the lists of the file's types and of what its
     * text [main], in the part [text], belongs with, each with an entry for it. [names] are those of all parts, and [read]
     * gives one. Empty when the text names settings already, which are then not where they should be.
     */
    fun ofWord(text: String, main: Document, names: Set<String>, read: (String) -> Document): Map<String, Document> {
        val folder = text.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        val relationshipsName = "${folder}_rels/${text.substringAfterLast('/')}.rels"
        val relationships = if (relationshipsName in names) read(relationshipsName) else Xml.parse("""<Relationships xmlns="$RELATIONSHIPS"/>""".toByteArray())
        val known = relationships.documentElement.elements
        if (known.any { it.getAttribute("Type").endsWith("/settings") }) return emptyMap()

        // the names of the standard's strict form where the text has them
        val word = main.documentElement.namespaceURI
        val office = if ("purl.oclc.org" in word) "http://purl.oclc.org/ooxml/officeDocument" else "http://schemas.openxmlformats.org/officeDocument/2006"
        val file = free("settings") { "$folder$it.xml" in names } + ".xml"
        val types = read(TYPES)
        types.documentElement.add("Override", "PartName" to "/$folder$file", "ContentType" to "application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml")
        relationships.documentElement.add(
            "Relationship", "Id" to free("settings") { id -> known.any { it.getAttribute("Id") == id } }, "Type" to "$office/relationships/settings", "Target" to file,
        )
        return mapOf(
            TYPES to types, relationshipsName to relationships,
            "$folder$file" to Xml.parse("""<w:settings xmlns:w="$word"/>""".toByteArray()),
        )
    }

    /**
     * The parts that give an .odt its settings, by name: the new one, and the file's [manifest] with an entry for it.
     * [text] is a part of the same file, whose version of the format they take. Empty when there is no manifest, or it cannot be read.
     */
    fun ofOpenDocument(text: Document, manifest: String): Map<String, Document> {
        val settings = Xml.parse("""<office:document-settings xmlns:office="$OFFICE"/>""".toByteArray())
        text.documentElement.getAttributeNS(OFFICE, "version").ifEmpty { null }?.let { settings.documentElement.setAttributeNS(OFFICE, "office:version", it) }
        if (manifest.isEmpty()) return emptyMap() // no list of parts to add it to: a part nobody lists is left out
        val listed = try {
            Xml.parse(manifest.toByteArray())
        } catch (_: SAXException) {
            return emptyMap() // the first OpenOffice.org wrote a DOCTYPE there: no reason to refuse the document
        }
        val files = listed.documentElement
        if (files.elements.none { it.getAttributeNS(MANIFEST, "full-path") == "settings.xml" }) {
            val prefix = files.prefix ?: "manifest"
            files.appendChild(listed.createElementNS(MANIFEST, "$prefix:file-entry").apply {
                setAttributeNS(MANIFEST, "$prefix:full-path", "settings.xml")
                setAttributeNS(MANIFEST, "$prefix:media-type", "text/xml")
            })
        }
        return mapOf("settings.xml" to settings, "META-INF/manifest.xml" to listed)
    }

    /** [name], or with the first number that is not [taken]. */
    private fun free(name: String, taken: (String) -> Boolean): String =
        generateSequence(0) { it + 1 }.map { if (it == 0) name else "$name$it" }.first { !taken(it) }

    private fun Element.add(name: String, vararg attributes: Pair<String, String>) {
        val added = ownerDocument.createElementNS(namespaceURI, if (prefix == null) name else "$prefix:$name")
        for ((attribute, value) in attributes) added.setAttribute(attribute, value)
        appendChild(added)
    }
}
