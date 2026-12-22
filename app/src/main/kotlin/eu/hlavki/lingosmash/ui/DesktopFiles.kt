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

/** The system's own dialog to open files, for documents; none when it is cancelled. Not on the UI thread, which goes on drawing. */
internal suspend fun askForDocuments(): List<Path> {
    val window = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow as? Frame
    return withContext(Dispatchers.IO) {
        val dialog = FileDialog(window, "LingoSmash", FileDialog.LOAD)
        dialog.isMultipleMode = true
        dialog.setFilenameFilter { _, name -> DOCUMENTS.any { name.endsWith(it, ignoreCase = true) } }
        // Windows has no use for the filter, and takes patterns as the name
        if (System.getProperty("os.name").startsWith("Windows")) dialog.file = DOCUMENTS.joinToString(";") { "*$it" }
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
