package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import eu.hlavki.lingosmash.Languages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.fail

/** The glossary as the settings choose it: the state, then the row and the status line that draw it. */
@OptIn(ExperimentalTestApi::class)
class GlossarySettingsTest {
    @TempDir
    lateinit var dir: Path

    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val changes = mutableListOf<Pair<String?, Int>>()

    /** What the dialog for a file gives back; null: it was cancelled. */
    private var answer: Path? = null

    private fun settings(file: Path? = null, askForFile: suspend () -> Path? = { answer }) =
        GlossarySettings(scope, file, askForFile, onChange = { chosen, terms -> changes += chosen?.fileName?.toString() to terms })

    private fun file(name: String, content: String): Path = Files.writeString(dir.resolve(name), content)

    /** The file is read on another thread. */
    private fun await(what: String, condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            if (System.nanoTime() > deadline) fail("timed out waiting for: $what")
            Thread.sleep(5)
        }
    }

    @Test
    fun `a file that is chosen is used, also the same one again, and can be taken away without touching it`() {
        val glossary = settings()
        answer = file("lease.tsv", "landlord\tprenajímateľ\ntenant\tnájomca\n")
        glossary.choose()
        await("the file") { changes.size == 1 }
        assertEquals(answer, glossary.file)
        glossary.choose()
        await("the same file") { changes.size == 2 }
        glossary.remove()
        assertNull(glossary.file)
        assertEquals(listOf("lease.tsv" to 2, "lease.tsv" to 2, null to 0), changes)
        assertEquals(true, Files.exists(answer!!))
    }

    @Test
    fun `a file that is no glossary leaves the one in use, and says why until the settings are opened again`() {
        val inUse = file("lease.tsv", "landlord\tprenajímateľ\n")
        val glossary = settings(inUse)
        answer = file("letter.txt", "Dear Sir")
        glossary.choose()
        await("the refusal") { glossary.failure != null }
        assertContains(glossary.failure!!, Regex("line 1 of .*letter.txt has no tab"))
        assertEquals(inUse, glossary.file)
        assertEquals(emptyList(), changes)
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1", glossary = glossary,
        )
        menu.showSettings()
        assertNull(glossary.failure)
    }

    @Test
    fun `a cancelled dialog changes nothing, and while it is open there is no second one`() {
        val dialog = CompletableDeferred<Path?>()
        var opened = 0
        val glossary = settings {
            opened++
            dialog.await()
        }
        glossary.choose()
        glossary.choose()
        assertEquals(1, opened)
        dialog.complete(null)
        assertNull(glossary.file)
        assertNull(glossary.failure)
        assertEquals(emptyList(), changes)
        glossary.choose()
        assertEquals(2, opened)
    }

    @Test
    fun `the settings choose the file, name it, say when it is not used, and take it away`() = runComposeUiTest {
        val glossary = settings()
        val menu = WindowMenu(
            scope, ServerSettings(scope), options = { emptyList() }, measure = { error("not measured") }, choose = {}, version = "1", glossary = glossary,
        )
        val noTerms = mutableStateOf<NoTerms?>(null)
        setContent { TranslatorTheme { SettingsDialog(menu, current = null, noTerms = noTerms.value) } }
        menu.showSettings()
        waitForIdle()
        onNodeWithText("A file with your terms: a term, a tab, its translation").assertExists()
        answer = file("lease.tsv", "landlord\tprenajímateľ\n")
        onNodeWithText("Choose…").performClick()
        waitUntil(timeoutMillis = 5_000) { glossary.file != null }
        waitForIdle()
        onNodeWithText("lease.tsv").assertExists()

        onNodeWithText("Glossary not used", substring = true).assertDoesNotExist()
        noTerms.value = NoTerms.MODEL
        waitForIdle()
        onNodeWithText("Glossary not used: only Hy-MT3 takes one").assertExists()

        // why another file was not taken goes first
        answer = dir.resolve("none.tsv")
        onNodeWithText("Choose…").performClick()
        waitUntil(timeoutMillis = 5_000) { glossary.failure != null }
        waitForIdle()
        onNodeWithText("no such file: $answer").assertExists()

        onNodeWithContentDescription("Stop using lease.tsv").performClick()
        waitForIdle()
        assertNull(glossary.file)
        onNodeWithText("lease.tsv").assertDoesNotExist()
        onNodeWithText("Glossary not used", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the status line names the file, or says that it is not used and why`() = runComposeUiTest {
        val glossary = mutableStateOf<Path?>(null)
        val noTerms = mutableStateOf<NoTerms?>(NoTerms.SERVER)
        val model = TranslatorModel(FakeEngine(), Languages.HYMT3, needsSource = false, scope, typingPause = 0)
        setContent {
            TranslatorTheme { TranslatorScreen(model, "status", copy = {}, paste = { null }, glossary = glossary.value, noTerms = noTerms.value) }
        }
        onNodeWithText("Glossary", substring = true).assertDoesNotExist()
        glossary.value = Path.of("/home/user/lease.tsv")
        waitForIdle()
        onNodeWithText("Glossary not used: a LingoSmash server takes none yet").assertExists()
        noTerms.value = null
        waitForIdle()
        onNodeWithText("Glossary: lease.tsv").assertExists()
    }
}
