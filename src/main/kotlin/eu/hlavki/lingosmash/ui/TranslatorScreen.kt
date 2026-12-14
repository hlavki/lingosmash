package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import java.util.Locale

private val Navy = Color(0xFF0F2B46)
private val LanguageStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
private val Line = Color(0xFFDDE2E7)
private val Colors = lightColorScheme(
    primary = Navy,
    background = Color(0xFFF3F5F7),
    surface = Color.White,
    surfaceVariant = Color(0xFFF7F8FA),
    onSurface = Color(0xFF1B1E25),
    onSurfaceVariant = Color(0xFF6B7480),
    error = Color(0xFFB3261E),
)

@Composable
fun TranslatorTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)

/** While the model is being loaded. */
@Composable
fun LoadingScreen() = Centered {
    CircularProgressIndicator()
    Spacer(Modifier.height(16.dp))
    Text("Loading the model…", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The first start: the model is downloaded once, then kept. */
@Composable
fun DownloadScreen(progress: DownloadProgress) = Centered {
    val model = progress.model
    Text(if (progress.checking) "Checking ${model.title}" else "Downloading ${model.title}", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(16.dp))
    LinearProgressIndicator(progress = { progress.done.toFloat() / progress.total }, modifier = Modifier.width(360.dp))
    Spacer(Modifier.height(12.dp))
    Text(
        if (progress.checking) {
            "%d %% checked".format(Locale.ROOT, progress.done * 100 / progress.total)
        } else {
            "%.1f of %.1f GB, %.0f MB/s".format(Locale.ROOT, progress.done / 1e9, progress.total / 1e9, progress.bytesPerSecond / 1e6)
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "This happens once: the model (${model.licence}) is kept for every later start.",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The libraries or the model could not be loaded. */
@Composable
fun FailedScreen(message: String) = Centered {
    Text("The translator cannot start", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    SelectionContainer { Text(message, color = MaterialTheme.colorScheme.error) }
}

@Composable
private fun Centered(content: @Composable () -> Unit) = Column(
    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
) { content() }

/**
 * The translator: the text on the left, its translation on the right, the languages above them.
 * [status] is the line under the panes (model and device); [copy] and [paste] reach the clipboard.
 */
@Composable
fun TranslatorScreen(model: TranslatorModel, status: String, copy: (String) -> Unit, paste: () -> String?) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface).border(1.dp, Line, RoundedCornerShape(12.dp)),
        ) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    val source = model.source
                    if (source == null) {
                        Text("Detect language", Modifier.padding(horizontal = 12.dp), style = LanguageStyle, color = Navy)
                    } else {
                        LanguagePicker(source, model.languages, model::chooseSource)
                    }
                }
                VerticalDivider(color = Line)
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    LanguagePicker(model.target, model.languages, model::chooseTarget)
                }
            }
            HorizontalDivider(color = Line)
            Row(Modifier.weight(1f)) {
                SourcePane(model, paste, Modifier.weight(1f).fillMaxHeight())
                VerticalDivider(color = Line)
                TranslationPane(model, copy, Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        Text(
            status,
            Modifier.padding(top = 10.dp, start = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SourcePane(model: TranslatorModel, paste: () -> String?, modifier: Modifier) = Column(modifier) {
    Spacer(Modifier.height(3.dp)) // as high as the progress bar of the other pane: the two texts start level
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp, color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = model.text,
        onValueChange = model::edit,
        modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
        textStyle = style,
        cursorBrush = SolidColor(Navy),
        decorationBox = { field ->
            if (model.text.isEmpty()) {
                Text("Type or paste text to translate", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            field()
        },
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { paste()?.let(model::replace) }) { Text("Paste") }
        if (model.text.isNotEmpty()) TextButton(onClick = { model.replace("") }) { Text("Clear") }
        Spacer(Modifier.weight(1f))
        Text(
            "${model.text.length} characters",
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TranslationPane(model: TranslatorModel, copy: (String) -> Unit, modifier: Modifier) = Column(modifier) {
    // the bar keeps its place, so that the text does not jump when a translation starts
    Box(Modifier.fillMaxWidth().height(3.dp)) {
        if (model.busy) LinearProgressIndicator(Modifier.fillMaxSize())
    }
    SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
        Text(
            model.translation,
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { copy(model.translation) }, enabled = model.translation.isNotEmpty()) { Text("Copy") }
        Spacer(Modifier.weight(1f))
        Text(
            model.note,
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (model.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The name of a language; a click opens the list of all of them, with a field to narrow it down. */
@Composable
private fun LanguagePicker(chosen: Language, languages: Languages, onChoose: (Language) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    TextButton(onClick = { open = true; filter = "" }) {
        Text(chosen.name, style = LanguageStyle)
        Text("  ▾")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.width(280.dp).heightIn(max = 420.dp)) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            placeholder = { Text("Search") },
            singleLine = true,
        )
        val matching = languages.all
            .filter { it.name.contains(filter.trim(), ignoreCase = true) || it.code.equals(filter.trim(), ignoreCase = true) }
            .sortedBy { it.name }
        for (language in matching) {
            DropdownMenuItem(
                text = { Text(language.name, fontWeight = if (language == chosen) FontWeight.SemiBold else FontWeight.Normal) },
                onClick = { open = false; onChoose(language) },
            )
        }
    }
}
