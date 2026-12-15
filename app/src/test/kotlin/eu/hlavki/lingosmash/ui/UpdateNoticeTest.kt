package eu.hlavki.lingosmash.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import eu.hlavki.lingosmash.Release
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Version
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
}
