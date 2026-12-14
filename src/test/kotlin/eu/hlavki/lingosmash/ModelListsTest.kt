package eu.hlavki.lingosmash

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * get-model.sh (Linux) and windows/get-model.ps1 (Windows) each carry the list of models: name, file,
 * address, size, SHA-256, licence. This keeps the two the same.
 */
class ModelListsTest {
    private val home = Locations.home

    private data class Entry(val id: String, val file: String, val url: String, val bytes: String, val sha256: String, val licence: String)

    /** The `case` branches of get-model.sh: `id)` followed by FILE=, URL=, BYTES=, SHA256=, LICENSE=. */
    private fun shell(): List<Entry> {
        val text = Files.readString(home.resolve("get-model.sh"))
        return Regex("""\n\s+([a-z0-9.-]+)\)\n((?:\s+[A-Z0-9]+=.*\n)+)""").findAll(text).map { match ->
            val values = Regex("""([A-Z0-9]+)=(.*)""").findAll(match.groupValues[2])
                .associate { it.groupValues[1] to it.groupValues[2].trim().removeSurrounding("\"") }
            Entry(match.groupValues[1], values.getValue("FILE"), values.getValue("URL"), values.getValue("BYTES"),
                values.getValue("SHA256"), values.getValue("LICENSE"))
        }.toList()
    }

    /** The hashtable of get-model.ps1: `'id' = @{ File = '...' ... }`. */
    private fun powershell(): List<Entry> {
        val text = Files.readString(home.resolve(Path.of("windows", "get-model.ps1")))
        return Regex("""'([a-z0-9.-]+)' = @\{([^}]*)}""").findAll(text).map { match ->
            val values = Regex("""(\w+)\s*=\s*'?([^'\n]*)'?""").findAll(match.groupValues[2])
                .associate { it.groupValues[1] to it.groupValues[2].trim() }
            Entry(match.groupValues[1], values.getValue("File"), values.getValue("Url"), values.getValue("Bytes"),
                values.getValue("Sha256"), values.getValue("Licence"))
        }.toList()
    }

    @Test
    fun `the PowerShell script offers the same models as get-model sh`() {
        val shell = shell().sortedBy { it.id }
        assertEquals(listOf("hymt3-1.8b", "hymt3-7b", "translategemma-4b"), shell.map { it.id })
        assertEquals(shell, powershell().sortedBy { it.id })
    }

    @Test
    fun `its parameter accepts exactly those names`() {
        val text = Files.readString(home.resolve(Path.of("windows", "get-model.ps1")))
        val accepted = Regex("""ValidateSet\(([^)]*)\)""").find(text)!!.groupValues[1].split(',').map { it.trim().trim('\'') }
        assertEquals(shell().map { it.id }.sorted(), accepted.sorted())
        assertTrue("[string] \$Model = 'hymt3-7b'" in text, "the default is the default model")
    }
}
