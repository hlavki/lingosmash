package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.languageTitle
import java.net.URI
import java.nio.file.Path

/** The [documents] under the panes, a row each: three in view, the last ones after a new one came. Nothing without any. */
@Composable
internal fun DocumentRows(documents: Documents, modifier: Modifier = Modifier) {
    if (documents.all.isEmpty()) return
    val scroll = rememberScrollState()
    LaunchedEffect(documents.all.lastOrNull()) {
        withFrameNanos {} // its row has been laid out by then
        scroll.animateScrollTo(scroll.maxValue)
    }
    Scrolling(scroll, modifier.heightIn(max = 156.dp), background = MaterialTheme.colorScheme.background) {
        for (document in documents.all) DocumentRow(document, documents)
    }
}

/** What the document is, how far it is, and what can be done about it. */
@Composable
private fun DocumentRow(document: GivenDocument, documents: Documents) {
    val texts = LocalTexts.current
    val state = document.state
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "${document.name}  ·  ${texts.languageTitle(document.into)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
            )
            Text(
                state.wordedIn(texts),
                style = MaterialTheme.typography.labelMedium,
                color = if (state.isBad) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        when (state) {
            is DocumentState.Waiting -> {}
            is DocumentState.Translating ->
                if (state.total == 0) LinearProgressIndicator(Modifier.width(200.dp))
                else LinearProgressIndicator(progress = { state.done.toFloat() / state.total }, modifier = Modifier.width(200.dp))

            is DocumentState.Translated -> {
                TextButton(onClick = { documents.open(state) }) { Text(texts.open) }
                TextButton(onClick = { documents.showInFolder(state) }) { Text(texts.showInFolder) }
            }

            is DocumentState.Failed -> TextButton(onClick = { documents.retry(document) }) { Text(texts.tryAgain) }
        }
        if (state is DocumentState.Translating) {
            TextButton(onClick = { documents.remove(document) }) { Text(texts.stop) }
        } else {
            IconButton(
                onClick = { documents.remove(document) },
                modifier = Modifier.semantics { contentDescription = texts.takeOffList(document.name) },
            ) { CloseMark() }
        }
    }
}

private val DocumentState.isBad: Boolean
    get() = this is DocumentState.Failed || this is DocumentState.Translated && outcome.unfinished > 0

private fun DocumentState.wordedIn(texts: Texts): String = when (this) {
    is DocumentState.Waiting -> texts.waiting
    is DocumentState.Translating -> if (total == 0) texts.translating else "${texts.translating} ${texts.doneOf(done, total)}"
    is DocumentState.Failed -> if (unexpected) texts.unexpectedError(message) else message
    is DocumentState.Translated -> listOfNotNull(
        texts.savedAs(file.fileName.toString()),
        texts.textOnly.takeIf { outcome.textOnly },
        texts.formattingLost(outcome.unformatted).takeIf { outcome.unformatted > 0 },
        texts.notWhollyTranslated(outcome.unfinished).takeIf { outcome.unfinished > 0 },
    ).joinToString("  ·  ")
}

/**
 * [content] on which files can be dropped: [documents] takes them, and says so while they are held over it. Without
 * [documents] nothing can.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
internal fun DropArea(documents: Documents?, content: @Composable () -> Unit) {
    var held by remember { mutableStateOf(false) }
    val target = remember(documents) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                held = true
            }

            override fun onExited(event: DragAndDropEvent) {
                held = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                held = false
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                held = false
                val files = (event.dragData() as? DragData.FilesList)?.readFiles().orEmpty().mapNotNull(::fileOf)
                documents?.add(files)
                return files.isNotEmpty()
            }
        }
    }
    Box(Modifier.fillMaxSize().dragAndDropTarget({ documents != null && it.dragData() is DragData.FilesList }, target)) {
        content()
        if (held) DropHere()
    }
}

/** The file [uri] names; null for what is no file of this computer. */
internal fun fileOf(uri: String): Path? = try {
    Path.of(URI(uri))
} catch (_: Exception) {
    null
}

@Composable
internal fun DropHere() {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxSize().padding(16.dp).background(colors.surface.copy(alpha = 0.94f), shape).border(2.dp, colors.primary, shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            LocalTexts.current.dropDocument,
            Modifier.padding(24.dp),
            style = MaterialTheme.typography.titleMedium, color = colors.primary, textAlign = TextAlign.Center,
        )
    }
}
