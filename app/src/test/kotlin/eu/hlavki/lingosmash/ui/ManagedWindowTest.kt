package eu.hlavki.lingosmash.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.Release
import eu.hlavki.lingosmash.ReleaseAsset
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.Version
import eu.hlavki.lingosmash.ui.i18n.English
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The window on a computer an organisation has set up: where it starts, what its engine refuses, and what its settings show. */
@OptIn(ExperimentalTestApi::class)
class ManagedWindowTest {
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val store = MemoryPreferences()
    private val memory = WindowSettings { store }

    @Test
    fun `the organisation's server goes before the one the settings chose last, and does not get that one's key`() {
        memory.server = "http://mine:8080"
        memory.serverKey = "secret"
        memory.serverInUse = true
        val managed = ManagedSettings(server = "https://ours")
        val given = ServerAddress("https://ours", null)
        val start = startServer(given, UiOptions(), managed, memory)!!
        assertEquals("https://ours", start.url)
        assertNull(start.key, "the key was typed for another server")
        // once the user has typed one for it
        memory.server = "https://ours"
        assertEquals("secret", startServer(given, UiOptions(), managed, memory)!!.key)
        assertEquals("env", startServer(ServerAddress("https://ours", "env"), UiOptions(), managed, memory)!!.key)
        // and where nothing is set, a server of the command line gets no key of the settings, as before
        assertNull(startServer(given, UiOptions(), ManagedSettings.NONE, memory)!!.key)
        assertEquals("secret", startServer(null, UiOptions(), ManagedSettings.NONE, memory)!!.key)
    }

    private fun refusal(managed: ManagedSettings, dir: Path): String = runBlocking {
        TranslationEngine(
            Path.of("no-such-dir"), ModelChoice(dir.resolve(KnownModel.HYMT3_1_8B.file), KnownModel.HYMT3_1_8B),
            managed = managed, cpuOnly = true, threads = 2, contextSize = 2048, askBeforeDownload = true,
        ).use { engine -> assertIs<EngineState.Failed>(withTimeout(30_000) { engine.state.first { it != EngineState.Loading } }).message }
    }

    @Test
    fun `the engine loads no model where none may run, and asks for no download where there is none`(@TempDir dir: Path) {
        assertContains(refusal(ManagedSettings(modelDownloads = false), dir), "is not in $dir, and your organisation has set")
        assertEquals(emptyList(), Files.list(dir).use { it.toList() })
        Files.createFile(dir.resolve(KnownModel.HYMT3_1_8B.file))
        assertContains(refusal(ManagedSettings(server = "https://ours", localModels = false), dir), "with its server only")
    }

    @Test
    fun `an address that is set cannot be typed over, and this computer cannot be chosen`() {
        val connected = mutableListOf<String>()
        var left = 0
        val server = ServerSettings(
            scope, "https://ours", connectTo = { address, _ -> connected += address }, leave = { left++ },
            addressIsSet = true, offersThisComputer = false,
        )
        assertTrue(server.shown)
        server.type("http://mine:8080")
        server.typeKey("secret")
        server.connect()
        assertEquals(listOf("https://ours"), connected)
        server.chooseThisComputer()
        assertTrue(server.inUse && server.shown)
        assertEquals(0, left)
    }

    private val models = listOf(
        ModelOption(Verdict(KnownModel.HYMT3_7B, Fit.GOOD, 20.0, "", emptyList(), null), downloaded = true, stored = 5_100_000_000),
        ModelOption(Verdict(KnownModel.HYMT3_1_8B, Fit.GOOD, 40.0, "", emptyList(), null), downloaded = false),
    )

    private fun ComposeUiTest.show(
        page: SettingsPage, server: ServerSettings = ServerSettings(scope), modelDownloads: Boolean = true, updates: UpdateNotice? = null,
        ranOut: LicensedTo? = null,
    ) {
        val menu = WindowMenu(
            scope, server, options = { models }, measure = { error("not measured") }, choose = {}, version = "1",
            modelDownloads = modelDownloads, ranOut = ranOut,
        )
        menu.showSettings(page)
        setContent { TranslatorTheme { SettingsDialog(menu, current = null, updates = updates) } }
        waitForIdle()
    }

    @Test
    fun `the settings show the server that is set as text, and only its key can be typed`() = runComposeUiTest {
        val connected = mutableListOf<Pair<String, String?>>()
        show(
            SettingsPage.MODELS,
            ServerSettings(scope, "https://ours", connectTo = { address, key -> connected += address to key }, addressIsSet = true, offersThisComputer = false),
        )
        onNodeWithText("https://ours").assertExists()
        assertEquals(2, onAllNodes(hasText("Set by your organisation")).fetchSemanticsNodes().size, "the choice of a server, and its address")
        onNodeWithText("This computer").assertDoesNotExist()
        onNodeWithText("Hy-MT3 7B").assertDoesNotExist()
        onNode(hasSetTextAction()).performTextInput("secret")
        onNodeWithText("Connect").performClick()
        waitForIdle()
        assertEquals(listOf<Pair<String, String?>>("https://ours" to "secret"), connected)
    }

    @Test
    fun `without downloads a model that is not here cannot be chosen, and one that is here not removed`() = runComposeUiTest {
        show(SettingsPage.MODELS, modelDownloads = false)
        onNodeWithText("not downloaded: set by your organisation", substring = true).assertIsNotEnabled()
        onNodeWithText("Remove 5.1 GB").assertDoesNotExist()
    }

    @Test
    fun `with updates off nothing is asked, looked for or offered, and the settings say who decided`() = runComposeUiTest {
        memory.latestVersion = "9.0.0"
        memory.checkForUpdates = true
        var checks = 0
        val updates = UpdateNotice(
            scope, Version.parse("0.4.1"), memory, active = false, off = true,
            check = { checks++; UpdateCheck.Failed("") }, install = { _, _ -> },
        )
        assertNull(updates.available, "found before updates were off")
        assertNull(updates.status)
        memory.checkForUpdates = null
        updates.askIfNeeded()
        assertFalse(updates.asking)
        runBlocking { withTimeout(5_000) { updates.watch(firstDelay = 0, every = 10) } }
        assertEquals(0, checks)
        show(SettingsPage.GENERAL, updates = updates)
        onNodeWithText("Look for new versions daily").assertExists()
        onNodeWithText("Set by your organisation").assertExists()
        onNodeWithText("Asks GitHub once a day").assertDoesNotExist()
    }

    @Test
    fun `the version that is set is looked for daily without a question, and no other is offered`() = runComposeUiTest {
        memory.latestVersion = "9.0.0"
        memory.checkForUpdates = false
        var checks = 0
        var installed: Version? = null
        val only = Version.parse("0.9.0")!!
        val asset = ReleaseAsset("x.tar.gz", 1, "0".repeat(64), install = listOf("x"))
        val updates = UpdateNotice(
            scope, Version.parse("0.8.0"), memory, active = true, only = only,
            check = { checks++; UpdateCheck.Available(Release(only, "", emptyMap()), asset) },
            install = { available, _ -> installed = available.release.version },
        )
        assertNull(updates.available, "9.0.0 was found before a version was set")
        val watching = scope.launch { updates.watch(firstDelay = 0) }
        waitUntil(timeoutMillis = 10_000) { checks == 1 }
        watching.cancel()
        assertEquals(only, updates.available)
        assertNull(installed, "installing is the user's click")
        updates.toggleDaily()
        assertTrue(updates.daily)
        show(SettingsPage.GENERAL, updates = updates)
        onNodeWithText("Only 0.9.0").assertExists()
        onNodeWithText("Set by your organisation").assertExists()
        memory.checkForUpdates = null
        updates.askIfNeeded()
        assertFalse(updates.asking)
        updates.update()
        assertEquals(only, installed)
    }

    @Test
    fun `where the version that is set is not newer the check says which it is, and not that this is the latest`() {
        val updates = UpdateNotice(
            scope, Version.parse("0.9.1"), memory, active = true, only = Version.parse("0.9.0"),
            check = { UpdateCheck.UpToDate(Version.parse("0.9.0")!!) },
        )
        updates.checkNow()
        assertEquals("This is LingoSmash 0.9.1. Your organisation has set version 0.9.0, which is not newer.", updates.outcome)
    }

    /** What a build that never looks for a new version has, as this one: it is no distribution. */
    private fun noticeOf(managed: ManagedSettings) =
        SelfUpdate(UiOptions(), managed, log = {}, quit = {}).also { assertFalse(it.active) }.notice(scope, memory) { English }

    @Test
    fun `the version that is set is shown also by a build that does not look for new ones`() = runComposeUiTest {
        show(SettingsPage.GENERAL, updates = noticeOf(ManagedSettings(version = Version.parse("0.9.0"))))
        onNodeWithText("Only 0.9.0").assertExists()
        onNodeWithText("Set by your organisation").assertExists()
    }

    @Test
    fun `updates that are off are shown also by a build that does not look for new versions, and nothing where nothing is set`() = runComposeUiTest {
        val off = noticeOf(ManagedSettings(updates = false))
        assertFalse(noticeOf(ManagedSettings.NONE).off)
        show(SettingsPage.GENERAL, updates = off)
        onNodeWithText("Set by your organisation").assertExists()
        onNodeWithText("No").assertExists()
    }

    @Test
    fun `the settings say when the organisation's licence ran out, on every page`() = runComposeUiTest {
        show(SettingsPage.MODELS, ranOut = LicensedTo("Example s.r.o.", LocalDate.of(2027, 12, 31), ranOut = true))
        val notice = "The LingoSmash Enterprise licence of Example s.r.o. ran out on 2027-12-31"
        onNodeWithText(notice).assertExists()
        onNodeWithText("General").performClick()
        waitForIdle()
        onNodeWithText(notice).assertExists()
    }
}
