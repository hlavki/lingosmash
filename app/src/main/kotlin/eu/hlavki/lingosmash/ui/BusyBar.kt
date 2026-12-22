package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay

/**
 * Says that a translation is under way: a thin bar with a part that goes along it in steps. Material's bar
 * slides, and has the window drawn anew for every frame of the screen as long as the translation takes.
 */
@Composable
internal fun BusyBar(modifier: Modifier) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(STEP_MILLIS)
            step = (step + 1) % STEPS
        }
    }
    val track = MaterialTheme.colorScheme.secondaryContainer
    val part = MaterialTheme.colorScheme.primary
    Canvas(modifier.progressSemantics()) {
        drawRect(track)
        // it comes in at the left and leaves at the right, a step at a time
        val width = size.width / PARTS
        val left = size.width * (step + 1) / STEPS * (1 + 1f / PARTS) - width
        val from = left.coerceAtLeast(0f)
        drawRect(part, Offset(from, 0f), Size((left + width).coerceAtMost(size.width) - from, size.height))
    }
}

private const val STEP_MILLIS = 100L

/** Steps from one end to the other. */
private const val STEPS = 20

/** The moving part is one of so many that the bar has room for. */
private const val PARTS = 4
