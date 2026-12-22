package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

/** The bar of a translation under way, without a display. */
@OptIn(ExperimentalTestApi::class)
class BusyBarTest {
    @Test
    fun `it moves, and does not have the window drawn for every frame`() = runComposeUiTest {
        var drawn = 0
        mainClock.autoAdvance = false
        setContent { TranslatorTheme { BusyBar(Modifier.size(200.dp, 3.dp).drawBehind { drawn++ }) } }
        repeat(60) { mainClock.advanceTimeByFrame() } // about a second
        assertTrue(drawn in 5..15, "drawn $drawn times in 60 frames")
    }
}
