package eu.hlavki.lingosmash.document

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.SAXException

/**
 * The settings of a document, for [DocumentFormat.leaveBrokenLinesNarrow]: a translation that keeps the original has to
 * change one of them. A file that comes without any, as those of some converters and libraries do, gets some. Both
 * formats list what is in the file: a part that is not listed is not read, or taken for damage.
 */
internal object SettingsPart {
    private const val RELATIONSHIPS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val MANIFEST = "urn:oasis:names:tc:opendocument:xmlns:manifest:1.0"
    private const val OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0"

    /** The settings of an .odt. */
    const val SETTINGS = "settings.xml"

    /** What is in a .docx, and what each part of it is. */
    const val TYPES = "[Content_Types].xml"

    private const val WORD_SETTINGS = "application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"

    /**
     * The settings of a .docx, by name, and the lists of the file's types and of what its text belongs with where they
     * have to be changed for it. Word reads the settings that the text [main], in the part [text], has a relationship to, so
     * that decides which they are; where there is none, those beside the text that only the types list, or new ones, get it.
     * [names] are those of all parts, and [read] gives one.
     */
    fun ofWord(text: String, main: Document, names: Set<String>, read: (String) -> Document): Map<String, Document> {
        val folder = text.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
        val relationshipsName = "${folder}_rels/${text.substringAfterLast('/')}.rels"
        val relationships = if (relationshipsName in names) read(relationshipsName) else Xml.parse("""<Relationships xmlns="$RELATIONSHIPS"/>""".toByteArray())
        val types = read(TYPES)
        val changed = mutableMapOf<String, Document>()

        val known = relationships.documentElement.elements
        val overrides = types.documentElement.elements.filter { it.localName == "Override" }
        // one to a place outside the file is to no part of it
        val (outside, inside) = known.filter { it.getAttribute("Type").endsWith("/settings") }.partition { it.getAttribute("TargetMode") == "External" }
        val related = inside.firstOrNull()
        val name = if (related != null) nameOf(related.getAttribute("Target"), folder) else {
            // not those of another folder: a document's building blocks have settings of their own
            overrides.filter { it.getAttribute("ContentType") == WORD_SETTINGS }.map { it.getAttribute("PartName").removePrefix("/") }
                .firstOrNull { it in names && it.startsWith(folder) && '/' !in it.removePrefix(folder) }
                ?: (folder + free("settings") { "$folder$it.xml" in names } + ".xml")
        }

        // the names of the standard's strict form where the text has them
        val word = main.documentElement.namespaceURI
        if (related == null) {
            outside.forEach(relationships.documentElement::removeChild)
            val office = if ("purl.oclc.org" in word) "http://purl.oclc.org/ooxml/officeDocument" else "http://schemas.openxmlformats.org/officeDocument/2006"
            relationships.documentElement.add(
                "Relationship", "Id" to free("settings") { id -> known.any { it.getAttribute("Id") == id } },
                "Type" to "$office/relationships/settings", "Target" to name.removePrefix(folder),
            )
            changed[relationshipsName] = relationships
        }
        if (overrides.none { it.getAttribute("PartName") == "/$name" }) {
            types.documentElement.add("Override", "PartName" to "/$name", "ContentType" to WORD_SETTINGS)
            changed[TYPES] = types
        }
        return changed + (name to if (name in names) read(name) else Xml.parse("""<w:settings xmlns:w="$word"/>""".toByteArray()))
    }

    /**
     * The main text of a .docx as the file itself names it: for one whose types say it only of every .xml. Null when
     * it names none. [names] and [read] are as for [ofWord].
     */
    fun mainText(names: Set<String>, read: (String) -> Document): String? {
        val file = "_rels/.rels".takeIf(names::contains) ?: return null
        return read(file).documentElement.elements.firstOrNull { it.getAttribute("Type").endsWith("/officeDocument") }
            ?.let { nameOf(it.getAttribute("Target"), folder = "") }?.takeIf(names::contains)
    }

    /** The part that a relationship's [target] is: from the [folder] of the text, or from the top of the file. */
    private fun nameOf(target: String, folder: String): String =
        (if (target.startsWith('/')) target else folder + target).split('/').fold(emptyList<String>()) { path, step ->
            when (step) {
                "", "." -> path
                ".." -> path.dropLast(1)
                else -> path + step
            }
        }.joinToString("/")

    /**
     * What an .odt with the [parts] lacks for its settings, by name: new ones, of the same version of the format, where it
     * has none, and its [manifest] with an entry for them, where that does not list them. Empty when there is no manifest,
     * or it cannot be read.
     */
    fun ofOpenDocument(parts: Map<String, Document>, manifest: String): Map<String, Document> {
        if (manifest.isEmpty()) return emptyMap() // no list of parts to add it to: a part nobody lists is left out
        val listed = try {
            Xml.parse(manifest.toByteArray())
        } catch (_: SAXException) {
            return emptyMap() // the first OpenOffice.org wrote a DOCTYPE there: no reason to refuse the document
        }
        val missing = mutableMapOf<String, Document>()
        if (SETTINGS !in parts) {
            val settings = Xml.parse("""<office:document-settings xmlns:office="$OFFICE"/>""".toByteArray())
            val version = parts.values.first().documentElement.getAttributeNS(OFFICE, "version")
            if (version.isNotEmpty()) settings.documentElement.setAttributeNS(OFFICE, "office:version", version)
            missing[SETTINGS] = settings
        }
        val files = listed.documentElement
        if (files.elements.none { it.getAttributeNS(MANIFEST, "full-path") == SETTINGS }) {
            val prefix = files.prefix ?: "manifest"
            files.appendChild(listed.createElementNS(MANIFEST, "$prefix:file-entry").apply {
                setAttributeNS(MANIFEST, "$prefix:full-path", SETTINGS)
                setAttributeNS(MANIFEST, "$prefix:media-type", "text/xml")
            })
            missing["META-INF/manifest.xml"] = listed
        }
        return missing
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
