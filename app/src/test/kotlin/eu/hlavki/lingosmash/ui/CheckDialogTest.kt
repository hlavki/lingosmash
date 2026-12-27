package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.height
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import eu.hlavki.lingosmash.Machine
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.ChineseSimplified
import eu.hlavki.lingosmash.ui.i18n.German
import eu.hlavki.lingosmash.ui.i18n.Japanese
import eu.hlavki.lingosmash.ui.i18n.Korean
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/** "This computer" on a weak one, where it has the most to say, in the language with the longest words. */
@OptIn(ExperimentalTestApi::class)
class CheckDialogTest {
    private val gib = 1L shl 30

    private fun machine(memory: Long = 6 * gib, bandwidth: Double = 8e9, disk: Long = 100_000_000_000) =
        Machine("Test CPU", 4, "AVX2", memory, memory / 2, emptyList(), bandwidth, Path.of("/models"), disk)

    private fun ComposeUiTest.show(machine: Machine, texts: Texts = German) {
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val result = CheckResult(machine, SystemCheck.verdicts(machine) { false }, librariesLoaded = true)
        val menu = WindowMenu(scope, ServerSettings(scope), options = { emptyList() }, measure = { result }, choose = {}, version = "1")
        menu.showCheck()
        setContent { TranslatorTheme { CompositionLocalProvider(LocalTexts provides texts) { CheckDialog(menu, current = null) } } }
        waitForIdle()
    }

    @Test
    fun `why a model does not run here is told in the window's language`() = runComposeUiTest {
        show(machine())
        onNodeWithText("Braucht mehr Arbeitsspeicher, als dieser Computer hat · 5,2 GiB nötig").assertExists()
        onNodeWithText("Zu langsam für diesen Computer, etwa 2 Tokens/s").assertExists()
        for (english in listOf("would", "needs", "here")) onAllNodesWithText(english, substring = true).assertCountEquals(0)
    }

    @Test
    fun `a full disk is told with the space a model needs`() = runComposeUiTest {
        show(machine(memory = 32 * gib, bandwidth = 90e9, disk = 1_000_000_000), English)
        onNodeWithText("Not enough free disk space for it · 5.7 GB needed").assertExists()
    }

    @Test
    fun `a label keeps to one line, however long its word is`() = runComposeUiTest {
        show(machine())
        assertEquals(
            onNodeWithText("Prozessor").getUnclippedBoundsInRoot().height,
            onNodeWithText("Arbeitsspeicher").getUnclippedBoundsInRoot().height,
        )
    }

    @Test
    fun `a label keeps to one line in Chinese, Japanese and Korean, which may break anywhere`() {
        for (texts in listOf(ChineseSimplified, Japanese, Korean)) runComposeUiTest {
            show(machine(), texts)
            val heights = listOf(texts.processor, texts.memory, texts.graphics, texts.disk)
                .map { onNodeWithText(it).getUnclippedBoundsInRoot().height }
            assertEquals(1, heights.toSet().size, "$texts: $heights")
        }
    }

    @Test
    fun `where it goes on below, a scrollbar shows it`() = runSkikoComposeUiTest(size = Size(980f, 420f)) {
        show(machine())
        onNodeWithTag("scrollbar").assertExists()
    }

    @Test
    fun `where all of it fits, there is no scrollbar`() = runSkikoComposeUiTest(size = Size(980f, 900f)) {
        show(machine(memory = 32 * gib, bandwidth = 90e9))
        onNodeWithTag("scrollbar").assertDoesNotExist()
    }
}
