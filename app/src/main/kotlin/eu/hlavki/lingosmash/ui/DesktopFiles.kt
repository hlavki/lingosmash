package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.KeyboardFocusManager
import java.io.IOException
import java.net.URI
import java.nio.file.Path

/** Asks for documents; none when the dialog is cancelled. */
internal suspend fun askForDocuments(): List<Path> = askForFiles { dialog ->
    dialog.isMultipleMode = true
    dialog.setFilenameFilter { _, name -> DOCUMENTS.any { name.endsWith(it, ignoreCase = true) } }
    // Windows has no use for the filter, and takes patterns as the name
    if (System.getProperty("os.name").startsWith("Windows")) dialog.file = DOCUMENTS.joinToString(";") { "*$it" }
}

/** Asks for the file of a glossary, whatever its name ends in: programs save two columns as .tsv, .txt or .csv. Null when cancelled. */
internal suspend fun askForGlossary(): Path? = askForFiles {}.firstOrNull()

/** The system's own dialog to open files, as [prepare] wants it. Not on the UI thread, which goes on drawing. */
private suspend fun askForFiles(prepare: (FileDialog) -> Unit): List<Path> {
    val window = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? Frame
    return withContext(Dispatchers.IO) {
        val dialog = FileDialog(window, "LingoSmash", FileDialog.LOAD)
        prepare(dialog)
        dialog.isVisible = true
        dialog.files.map { it.toPath() }.also { dialog.dispose() }
    }
}

private val DOCUMENTS = listOf(".docx", ".odt", ".pdf")

/** Opens [url] in the browser. */
fun openInBrowser(url: String) = open(Desktop.Action.BROWSE, url) { it.browse(URI(url)) }

/** Opens [file] with the program the system has for it. */
internal fun openFile(file: Path) = open(Desktop.Action.OPEN, file.toString()) { it.open(file.toFile()) }

/** Shows [file] in the system's file manager: selected on Windows and macOS, else its folder. */
internal fun showInFolder(file: Path) {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
        Desktop.getDesktop().browseFileDirectory(file.toFile())
    } else {
        openFile(file.toAbsolutePath().parent)
    }
}

/** The desktop's own way where Java knows it, else xdg-open with [target]. */
private fun open(action: Desktop.Action, target: String, open: (Desktop) -> Unit) {
    try {
        val desktop = if (Desktop.isDesktopSupported()) Desktop.getDesktop() else null
        if (desktop != null && desktop.isSupported(action)) {
            open(desktop)
            return
        }
    } catch (_: Exception) {
        // below
    }
    try {
        ProcessBuilder("xdg-open", target).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    } catch (_: IOException) {
        // nothing to open it with: the window names the page's address, or the file
    }
}
