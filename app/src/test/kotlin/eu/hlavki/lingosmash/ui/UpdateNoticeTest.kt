package eu.hlavki.lingosmash.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import eu.hlavki.lingosmash.Release
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Version
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The window's side of new versions: asked once, a check a day at most, the notice, the dialogs. */
@OptIn(ExperimentalTestApi::class)
class UpdateNoticeTest {
    private val store = MemoryPreferences()
    private val settings = WindowSettings { store }
    private var clock = 1_000_000_000_000L
    private var checks = 0
    private var answer: UpdateCheck = UpdateCheck.Available(Release(Version.parse("0.3.0")!!, "", emptyMap()), null)

    private fun notice(current: String? = "0.2.1", active: Boolean = true) = UpdateNotice(
        CoroutineScope(Dispatchers.Unconfined), current?.let(Version::parse), settings, active,
        check = { checks++; answer }, now = { clock },
    )

    @Test
    fun `it asks once, and a yes checks at once and remembers what it found`() {
        val updates = notice()
        updates.askIfNeeded()
        assertTrue(updates.asking)
        updates.answer(true)
        assertFalse(updates.asking)
        assertEquals(1, checks)
        assertEquals(Version.parse("0.3.0"), updates.available)
        assertEquals("https://github.com/hlavki/lingosmash/releases/tag/app/v0.3.0", updates.notes)
        assertEquals("true", store.values["checkForUpdates"])
        assertEquals("0.3.0", store.values["latestVersion"])
        assertEquals(clock.toString(), store.values["lastUpdateCheck"])
        // the next start: not asked again, and the notice is still there
        val next = notice()
        next.askIfNeeded()
        assertFalse(next.asking)
        assertEquals(Version.parse("0.3.0"), next.available)
        // once it runs 0.3.0, there is no notice
        assertNull(notice(current = "0.3.0").available)
    }

    @Test
    fun `a no is remembered and checks nothing, and a build that cannot be updated never asks`() {
        notice().apply { askIfNeeded(); answer(false) }
        assertEquals(0, checks)
        assertEquals("false", store.values["checkForUpdates"])
        notice().apply { askIfNeeded(); assertFalse(asking) }
        store.values.clear()
        notice(active = false).apply { askIfNeeded(); assertFalse(asking) }
        notice(current = null).apply { askIfNeeded(); assertFalse(asking) }
    }

    @Test
    fun `daily means at most once a day`() {
        settings.checkForUpdates = false
        settings.lastUpdateCheck = clock - 3_600_000 // an hour ago
        val updates = notice()
        updates.toggleDaily()
        assertTrue(updates.daily)
        assertEquals(0, checks, "checked an hour ago")
        updates.toggleDaily()
        clock += 24 * 3_600_000L
        updates.toggleDaily()
        assertEquals(1, checks)
    }

    @Test
    fun `Check for updates says what it found`() {
        val updates = notice()
        updates.checkNow()
        assertContains(updates.outcome!!, "0.3.0 is available")
        updates.closeOutcome()
        answer = UpdateCheck.UpToDate(Version.parse("0.2.1")!!)
        updates.checkNow()
        assertEquals("LingoSmash 0.2.1 is the latest version.", updates.outcome)
        assertNull(updates.available)
        answer = UpdateCheck.Failed("GitHub could not be reached: timeout")
        updates.checkNow()
        assertContains(updates.outcome!!, "Could not check")
    }

    private val installable = UpdateCheck.Available(
        Release(Version.parse("0.3.0")!!, "", emptyMap()),
        eu.hlavki.lingosmash.ReleaseAsset("lingosmash-linux-x86_64.tar.gz", 100, "0".repeat(64), install = listOf("x", "--install-update")),
    )

    private fun installing(
        opened: MutableList<String> = mutableListOf(),
        updatedTo: String? = null,
        failedBefore: String? = null,
        install: suspend (UpdateCheck.Available, (eu.hlavki.lingosmash.DownloadProgress) -> Unit) -> Unit,
    ) = UpdateNotice(
        CoroutineScope(Dispatchers.Unconfined), Version.parse("0.2.1"), settings, true,
        check = { checks++; answer }, now = { clock }, open = { opened.add(it) }, install = install,
        updatedTo = updatedTo?.let(Version::parse), failedBefore = failedBefore,
    )

    @Test
    fun `Update downloads with its progress shown and hands over`() {
        answer = installable
        val seen = mutableListOf<String?>()
        var handedOver: UpdateCheck.Available? = null
        lateinit var updates: UpdateNotice
        updates = installing { available, progress ->
            val source = object : eu.hlavki.lingosmash.ModelSource {
                override val title = "LingoSmash 0.3.0"
                override val url = ""
                override val bytes = 100L
                override val sha256 = ""
                override val licence = ""
            }
            progress(eu.hlavki.lingosmash.DownloadProgress(source, 42, 100, checking = false, 0.0))
            seen.add(updates.progress)
            progress(eu.hlavki.lingosmash.DownloadProgress(source, 100, 100, checking = true, 0.0))
            seen.add(updates.progress)
            handedOver = available
        }
        updates.checkNow()
        assertTrue(updates.offersUpdate)
        assertEquals("Update to LingoSmash 0.3.0", updates.status)
        updates.statusClicked()
        assertEquals(listOf<String?>("Downloading LingoSmash 0.3.0… 42 %", "Checking LingoSmash 0.3.0… 100 %"), seen)
        assertEquals(Version.parse("0.3.0"), handedOver?.release?.version)
        assertEquals("Restarting…", updates.status)
        assertNull(updates.outcome, "the dialog closes")
    }

    @Test
    fun `a failed update says why, and leads to the download page`() {
        answer = installable
        val opened = mutableListOf<String>()
        val updates = installing(opened) { _, _ -> throw eu.hlavki.lingosmash.Failure("cannot download LingoSmash 0.3.0: timeout") }
        updates.update()
        assertEquals("The update failed: cannot download LingoSmash 0.3.0: timeout (details)", updates.status)
        assertNull(updates.progress)
        updates.statusClicked()
        assertContains(updates.outcome!!, "can also be downloaded from its page")
        // without the command to install, only the page
        answer = UpdateCheck.Available(Release(Version.parse("0.3.0")!!, "", emptyMap()), null)
        val pageOnly = notice()
        pageOnly.checkNow()
        assertFalse(pageOnly.offersUpdate)
    }

    @Test
    fun `after an update, and after a failed one`() {
        val opened = mutableListOf<String>()
        val updated = installing(opened, updatedTo = "0.2.1") { _, _ -> }
        assertEquals("Updated to LingoSmash 0.2.1 · What's new", updated.status)
        updated.statusClicked()
        assertEquals(listOf("https://github.com/hlavki/lingosmash/releases/tag/app/v0.2.1"), opened)
        assertNull(updated.status)
        val failed = installing(failedBefore = "the new version did not start") { _, _ -> }
        assertEquals("The update failed: the new version did not start. This is still LingoSmash 0.2.1.", failed.outcome)
    }

    @Test
    fun `the dialogs answer the question and open the download page`() = runComposeUiTest {
        val updates = notice()
        var opened: String? = null
        setContent { TranslatorTheme { UpdateDialogs(updates) { opened = it } } }
        updates.askIfNeeded()
        onNodeWithText("Look for new versions?").assertExists()
        onNodeWithText("Check daily").performClick()
        assertEquals(true, settings.checkForUpdates)
        updates.checkNow()
        onNodeWithText("Open the download page").performClick()
        assertEquals("https://github.com/hlavki/lingosmash/releases/tag/app/v0.3.0", opened)
        assertNull(updates.outcome)
    }

    @Test
    fun `what it says follows a change of the interface language`() {
        val language = WindowLanguage(system = InterfaceLanguage.ENGLISH)
        val updates = UpdateNotice(
            CoroutineScope(Dispatchers.Unconfined), Version.parse("0.2.1"), settings, true,
            check = { answer }, now = { clock }, texts = { language.texts },
        )
        updates.checkNow()
        assertEquals("LingoSmash 0.3.0 is available", updates.status)
        assertEquals("LingoSmash 0.3.0 is available; this is 0.2.1. It has no build for this computer.", updates.outcome)
        language.choose(InterfaceLanguage.GERMAN)
        assertEquals("LingoSmash 0.3.0 ist verfügbar", updates.status)
        assertEquals("LingoSmash 0.3.0 ist verfügbar, dies ist 0.2.1. Für diesen Computer gibt es keinen Build.", updates.outcome)
    }
}
