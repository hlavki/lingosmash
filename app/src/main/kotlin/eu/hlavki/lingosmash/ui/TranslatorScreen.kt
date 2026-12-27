package eu.hlavki.lingosmash.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.KnownModel
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.hlavki.lingosmash.DownloadProgress
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.languageTitle
import java.nio.file.Path
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

internal val LanguageStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)

/** The brand's light or dark interface (Brand.kt). */
@Composable
fun TranslatorTheme(dark: Boolean = false, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Brand.colorScheme(if (dark) Brand.Dark else Brand.Light), content = content)

/** The folded L, [size] high. */
@Composable
internal fun Symbol(size: Dp) {
    val density = LocalDensity.current
    val symbol = remember(density) { Brand.symbol(density) }
    Image(symbol, contentDescription = null, modifier = Modifier.size(size))
}

/** While the model is being loaded. */
@Composable
fun LoadingScreen() = Centered {
    Symbol(64.dp)
    Spacer(Modifier.height(24.dp))
    CircularProgressIndicator()
    Spacer(Modifier.height(16.dp))
    Text(LocalTexts.current.loadingModel, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The first start: the model is downloaded once, then kept. */
@Composable
fun DownloadScreen(progress: DownloadProgress) = Centered {
    val texts = LocalTexts.current
    val model = progress.model
    Symbol(64.dp)
    Spacer(Modifier.height(24.dp))
    Text(
        if (progress.checking) texts.checkingModel(model.title) else texts.downloadingModel(model.title),
        style = MaterialTheme.typography.titleMedium,
    )
    Spacer(Modifier.height(16.dp))
    LinearProgressIndicator(progress = { progress.done.toFloat() / progress.total }, modifier = Modifier.width(360.dp))
    Spacer(Modifier.height(12.dp))
    Text(
        if (progress.checking) {
            texts.checked(progress.done * 100 / progress.total)
        } else {
            texts.downloaded(progress.done, progress.total, progress.bytesPerSecond)
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        texts.keptForLaterStarts(model.licence),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Before the first download of [model]: what it is, its size and licence, where it goes and how it would run
 * here ([verdict], null when not checked). Download it, keep the model that is already here ([alternative], its
 * name; [keep]), or choose another model in the settings ([chooseAnother]). It never quits: the window closes as
 * any window does.
 */
@Composable
fun AskDownloadScreen(
    model: KnownModel,
    verdict: Verdict?,
    folder: String,
    alternative: String?,
    download: () -> Unit,
    keep: () -> Unit,
    chooseAnother: () -> Unit,
) = Centered {
    val texts = LocalTexts.current
    val size = texts.gigabytes(model.bytes)
    Symbol(64.dp)
    Spacer(Modifier.height(24.dp))
    Text(texts.askDownload(model.title), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    Text(
        texts.aboutDownload(size, model.licence, folder),
        Modifier.widthIn(max = 520.dp),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (verdict != null) {
        Spacer(Modifier.height(8.dp))
        Text(FitAdvice.summary(verdict, texts), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    Spacer(Modifier.height(24.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = download,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ),
            shape = RoundedCornerShape(8.dp),
        ) { Text(texts.download(size), fontWeight = FontWeight.SemiBold) }
        if (alternative != null) {
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = keep) { Text(texts.keepUsing(alternative)) }
        }
        Spacer(Modifier.width(12.dp))
        TextButton(onClick = chooseAnother) { Text(texts.chooseAnotherModel) }
    }
}

/**
 * The translator could not start: libraries, model, download, the check before it, a server. The way on is in the
 * settings ([openSettings]): another model, another server, this computer in place of a server.
 */
@Composable
fun FailedScreen(message: String, openSettings: () -> Unit) = Centered {
    WhyNot(message)
    Spacer(Modifier.height(16.dp))
    TextButton(onClick = openSettings) { Text(LocalTexts.current.settingsItem) }
}

/** The last thing a program says that ends: why it cannot start ([isFailure]), or what is to be done. */
@Composable
internal fun LastScreen(message: String, isFailure: Boolean) = Centered {
    if (isFailure) {
        WhyNot(message)
    } else {
        Symbol(64.dp)
        Spacer(Modifier.height(24.dp))
        Text(message, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun WhyNot(message: String) {
    Symbol(64.dp)
    Spacer(Modifier.height(24.dp))
    Text(LocalTexts.current.cannotStart, style = MaterialTheme.typography.titleMedium)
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
 * [status] is the line under the panes (model and device), [warning] what follows it when the server is out of
 * date, [glossary] the file with the user's terms, which the line names, or says why it is not used ([noTerms]);
 * [note] when the model does not fit this computer well, [showNote] what a click on the note does; [copy] and
 * [paste] reach the clipboard.
 */
@Composable
fun TranslatorScreen(
    model: TranslatorModel,
    status: String,
    copy: (String) -> Unit,
    paste: () -> String?,
    warning: String? = null,
    note: StatusNote? = null,
    showNote: () -> Unit = {},
    /** A newer version, said after the status ("LingoSmash 0.3.0 is available"); [showUpdate] opens its page. */
    update: String? = null,
    showUpdate: () -> Unit = {},
    /** The documents dropped on the window or chosen; null where it takes none. */
    documents: Documents? = null,
    glossary: Path? = null,
    noTerms: NoTerms? = null,
) = DropArea(documents) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        // the guide's desktop application: the symbol and the name above the panes
        Row(Modifier.padding(start = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol(26.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "LingoSmash",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface).border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
        ) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                // the swap at the end of the left side, by the divider: both language names stay above their texts
                Row(Modifier.weight(1f).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SourcePicker(model) }
                    SwapButton(model)
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                Box(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    LanguagePicker(model.target, model.languages, model::chooseTarget)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(Modifier.weight(1f)) {
                SourcePane(model, paste, documents, Modifier.weight(1f).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outline)
                TranslationPane(model, copy, Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        if (documents != null) DocumentRows(documents, Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 10.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (glossary != null) GlossaryStatus(glossary, noTerms)
            if (warning != null) {
                Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(warning, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
            if (note != null) {
                Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    LocalTexts.current.details(note.text),
                    Modifier.clickable(onClick = showNote),
                    style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                    color = if (note.severe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            if (update != null) {
                Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    update,
                    Modifier.clickable(onClick = showUpdate),
                    style = MaterialTheme.typography.labelMedium.copy(textDecoration = TextDecoration.Underline),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** In the status line: the name of the [glossary] in use, or that it is not used, and why. */
@Composable
private fun GlossaryStatus(glossary: Path, noTerms: NoTerms?) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    Text("  ·  ", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
    Text(
        noTerms?.wordedIn(texts) ?: texts.glossaryInUse(glossary.fileName.toString()),
        // a long name leaves room for what follows it in the line; the reason is always said whole
        if (noTerms == null) Modifier.widthIn(max = 320.dp) else Modifier,
        style = MaterialTheme.typography.labelMedium,
        color = if (noTerms == null) colors.onSurfaceVariant else colors.error,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SourcePane(model: TranslatorModel, paste: () -> String?, documents: Documents?, modifier: Modifier) = Column(modifier) {
    val texts = LocalTexts.current
    Spacer(Modifier.height(3.dp)) // as high as the progress bar of the other pane: the two texts start level
    val style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 26.sp, color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = model.text,
        onValueChange = model::edit,
        modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp),
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { field ->
            if (model.text.isEmpty()) {
                Text(texts.typeOrPaste, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            field()
        },
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { paste()?.let(model::replace) }) { Text(texts.paste) }
        if (model.text.isNotEmpty()) TextButton(onClick = { model.replace("") }) { Text(texts.clear) }
        if (documents != null) TextButton(onClick = documents::choose) { Text(texts.chooseDocument) }
        Spacer(Modifier.weight(1f))
        Text(
            texts.characters(model.text.length),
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
        if (model.busy) BusyBar(Modifier.fillMaxSize())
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
        // the guide's one accent on the screen: orange, with its on-accent text
        Button(
            onClick = { copy(model.translation) },
            enabled = model.translation.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(start = 8.dp),
        ) { Text(LocalTexts.current.copy, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.weight(1f))
        Text(
            model.note,
            Modifier.padding(end = 12.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (model.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Two arrows, one each way: [TranslatorModel.swap]; dimmed while it cannot be done. */
@Composable
internal fun SwapButton(model: TranslatorModel) {
    val description = LocalTexts.current.swapLanguages
    IconButton(
        onClick = model::swap,
        enabled = model.canSwap,
        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.semantics { contentDescription = description },
    ) { SwapArrows() }
}

@Composable
private fun SwapArrows() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val head = size.width * 0.18f
        // the upper arrow to the right, the lower one back to the left
        for ((y, from, to) in listOf(Triple(0.32f, 0.14f, 0.86f), Triple(0.68f, 0.86f, 0.14f))) {
            val tip = Offset(size.width * to, size.height * y)
            val back = if (to > from) -head else head
            drawLine(color, Offset(size.width * from, tip.y), tip, stroke, StrokeCap.Round)
            drawLine(color, tip, Offset(tip.x + back, tip.y - head), stroke, StrokeCap.Round)
            drawLine(color, tip, Offset(tip.x + back, tip.y + head), stroke, StrokeCap.Round)
        }
    }
}

/**
 * The language of the text. A model that detects it starts with "Detect language", the first entry of its list;
 * a language chosen instead is what the model is told ([TranslatorModel.source]). While it detects, the picker
 * names the language the model took the translated text for ("Slovak · detected"), once the model has said.
 */
@Composable
internal fun SourcePicker(model: TranslatorModel) = LanguagePicker(
    model.source, model.languages, model::chooseSource,
    detect = if (model.needsSource) null else ({ model.chooseSource(null) }),
    detected = model.detected?.takeIf { model.source == null },
)

/**
 * The name of a language; a click opens the list of all of them ([LanguageList]). With [detect] the list starts
 * with "Detect language", which is also what the picker says for no language ([chosen] is null), until
 * [detected] names the one that was found.
 */
@Composable
internal fun LanguagePicker(
    chosen: Language?,
    languages: Languages,
    onChoose: (Language) -> Unit,
    detect: (() -> Unit)? = null,
    detected: Language? = null,
) {
    val texts = LocalTexts.current
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text(
            chosen?.let { texts.languageTitle(it) } ?: detected?.let { texts.detected(texts.languageTitle(it)) } ?: texts.detectLanguage,
            // one line: in the popup's top bar a long name ends in dots, not under the close button
            Modifier.weight(1f, fill = false),
            style = LanguageStyle, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text("  ▾")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.width(280.dp).heightIn(max = 420.dp)) {
        LanguageList(chosen, languages, detect?.let { { open = false; it() } }) { open = false; onChoose(it) }
    }
}

/**
 * The languages by name under a search field, which has the focus as soon as the list is shown: typing narrows
 * the list at once (the name shown or the model's English one, with or without accents, or a code), and Enter
 * takes the first that is left. The search starts empty each time the list opens: the menu composes it anew. With
 * [detect], "Detect language" leads the list until something is searched for: a search is for a language.
 */
@Composable
internal fun LanguageList(chosen: Language?, languages: Languages, detect: (() -> Unit)? = null, onChoose: (Language) -> Unit) {
    val texts = LocalTexts.current
    var filter by remember { mutableStateOf("") }
    val matching = languagesFound(languages, texts, filter)
    val first = detect?.takeIf { filter.isBlank() }
    SearchField(filter, { filter = it }, onEnter = { if (first != null) first() else matching.firstOrNull()?.let(onChoose) })
    if (first != null) {
        DropdownMenuItem(
            text = { Text(texts.detectLanguage, fontWeight = if (chosen == null) FontWeight.SemiBold else FontWeight.Normal) },
            onClick = first,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
    if (matching.isEmpty()) {
        Text(
            texts.noLanguageMatches,
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    for (language in matching) {
        DropdownMenuItem(
            text = { Text(texts.languageTitle(language), fontWeight = if (language == chosen) FontWeight.SemiBold else FontWeight.Normal) },
            onClick = { onChoose(language) },
        )
    }
}

/**
 * The languages [filter] finds: by the name shown or the model's English one, with or without accents, or by a
 * code; in the order of the names shown.
 */
internal fun languagesFound(languages: Languages, texts: Texts, filter: String): List<Language> {
    val sought = folded(filter.trim())
    return languages.all
        .filter { sought in folded(texts.languageTitle(it)) || sought in folded(it.name) || it.code.equals(filter.trim(), ignoreCase = true) }
        .sortedWith(compareBy(NAME_ORDER) { texts.languageTitle(it) })
}

/**
 * The order of the languages' names: Unicode's root collation, the same with the JDK's locale data and without
 * it (a distribution's runtime), which puts an accented letter by its base ("Čeština" by "Cebuánčina") and not
 * after Z. Used on the window's thread only.
 */
private val NAME_ORDER: Collator = Collator.getInstance(Locale.ROOT)

private val ACCENTS = Regex("\\p{M}+")

/** [text] in small letters and without its accents: "cestina" finds "Čeština". */
private fun folded(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase(Locale.ROOT)

/**
 * One line 36 dp high: Material's outlined field is 56, more than the entries under it. A magnifier says what it
 * is for, and the outline takes the focus colour while it has the focus.
 */
@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, onEnter: () -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .focusRequester(focus)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter))
                    .also { if (it) onEnter() }
            },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Row(
                Modifier.height(36.dp)
                    .border(1.dp, if (focused) colors.primary else colors.outline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchMark()
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(LocalTexts.current.search, style = style, color = colors.onSurfaceVariant)
                    field()
                }
            }
        },
    )
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
private fun SearchMark() {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(14.dp)) {
        val stroke = 1.6.dp.toPx()
        val radius = size.width * 0.32f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius, center, style = Stroke(stroke))
        val handle = radius * 0.71f // where the handle leaves the circle, at 45 degrees
        drawLine(color, Offset(center.x + handle, center.y + handle), Offset(size.width * 0.9f, size.height * 0.9f), stroke, StrokeCap.Round)
    }
}
