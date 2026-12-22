package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * [content] in the height [modifier] gives it, on [background], a dialog's by default. Content that is longer says
 * so: a scrollbar that stays in view, and an edge that fades where there is more.
 */
@Composable
internal fun Scrolling(
    scroll: ScrollState, modifier: Modifier = Modifier, background: Color = AlertDialogDefaults.containerColor, content: @Composable () -> Unit,
) = Box(modifier.fillMaxWidth()) {
    // the scrollbar's room is always kept, so that nothing moves when it comes
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(end = 16.dp)) { content() }
    if (scroll.canScrollBackward) Fade(Modifier.align(Alignment.TopCenter), background, up = true)
    if (scroll.canScrollForward) Fade(Modifier.align(Alignment.BottomCenter), background, up = false)
    if (scroll.canScrollBackward || scroll.canScrollForward) {
        VerticalScrollbar(
            rememberScrollbarAdapter(scroll),
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().testTag("scrollbar"),
            style = LocalScrollbarStyle.current.copy(
                thickness = 8.dp,
                unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                hoverColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}

/** The edge of content that goes on behind it: into the colour it stands on, [solid], [up] or down. */
@Composable
private fun Fade(modifier: Modifier, solid: Color, up: Boolean) {
    val colors = listOf(solid.copy(alpha = 0f), solid)
    Box(modifier.fillMaxWidth().padding(end = 16.dp).height(28.dp).background(Brush.verticalGradient(if (up) colors.reversed() else colors)))
}
