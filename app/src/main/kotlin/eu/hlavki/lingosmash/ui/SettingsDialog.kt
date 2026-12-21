package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage

/**
 * As high as the longer page, so that the dialog keeps its size from tab to tab; a page that needs more (a small
 * window) scrolls.
 */
private val PAGE_HEIGHT = 364.dp

/**
 * The settings, in two pages ([SettingsPage]): how translations are made, what Ctrl+C+C opens and whether new
 * versions are looked for; and where translations are made, by a model here, with how each would run on this
 * computer, or by a server. A choice counts at once, a server once it has answered: there is nothing to save, only
 * Close.
 */
@Composable
fun SettingsDialog(
    menu: WindowMenu,
    /** The model loaded; null while none is, and for one that is not of the catalog. */
    current: KnownModel?,
    updates: UpdateNotice? = null,
    /** The translator of the loaded model, for the second language; null while none is loaded. */
    translator: TranslatorModel? = null,
    /** Whether the loaded model takes a form of address (Hy-MT3). */
    formality: Boolean = false,
    /** The model of the server in use, once it has answered; else null. */
    serverModel: String? = null,
) {
    val page = menu.settings ?: return
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = menu::closeSettings,
        confirmButton = { TextButton(onClick = menu::closeSettings) { Text(texts.close) } },
        title = { Text(texts.settings) },
        text = {
            Column {
                PageTabs(page, menu::showPage)
                ScrollingPage(page) {
                    when (page) {
                        SettingsPage.GENERAL -> GeneralPage(menu, updates, translator, formality)
                        SettingsPage.MODELS -> ModelsPage(menu, current, serverModel)
                    }
                }
            }
        },
    )
}

/**
 * A page of the settings, [PAGE_HEIGHT] high, from its top whenever another [page] is shown. One that is longer
 * says so: a scrollbar that stays in view, and an edge that fades where there is more.
 */
@Composable
private fun ScrollingPage(page: SettingsPage, content: @Composable () -> Unit) {
    val scroll = remember(page) { ScrollState(0) }
    Box(Modifier.fillMaxWidth().height(PAGE_HEIGHT)) {
        // the scrollbar's room is kept on every page, so that nothing moves when it comes
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 16.dp)) { content() }
        if (scroll.canScrollBackward) Fade(Modifier.align(Alignment.TopCenter), up = true)
        if (scroll.canScrollForward) Fade(Modifier.align(Alignment.BottomCenter), up = false)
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
}

/** The edge of a page that goes on behind it: into the dialog's own colour, [up] or down. */
@Composable
private fun Fade(modifier: Modifier, up: Boolean) {
    val solid = AlertDialogDefaults.containerColor
    val colors = listOf(solid.copy(alpha = 0f), solid)
    Box(modifier.fillMaxWidth().padding(end = 16.dp).height(28.dp).background(Brush.verticalGradient(if (up) colors.reversed() else colors)))
}

/** The pages' names in a row, the one shown underlined in the interaction colour, over a line across the dialog. */
@Composable
private fun PageTabs(shown: SettingsPage, show: (SettingsPage) -> Unit) = Column {
    val texts = LocalTexts.current
    Row(Modifier.selectableGroup()) {
        for (page in SettingsPage.entries) {
            val selected = page == shown
            val colors = MaterialTheme.colorScheme
            Column(
                Modifier.width(IntrinsicSize.Max).selectable(selected, role = Role.Tab) { show(page) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    when (page) {
                        SettingsPage.GENERAL -> texts.general
                        SettingsPage.MODELS -> texts.models
                    },
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                )
                Box(Modifier.fillMaxWidth().height(2.dp).background(if (selected) colors.primary else Color.Transparent))
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

/**
 * One row per setting, with a line between them: the interface language first, as every build and model has it.
 * A setting the loaded model or this build does not have is left out: the form of address (Hy-MT3 only), the
 * second language (no model loaded), the look for new versions (not a distribution).
 */
@Composable
private fun GeneralPage(menu: WindowMenu, updates: UpdateNotice?, translator: TranslatorModel?, formality: Boolean) {
    val texts = LocalTexts.current
    val settings = buildList<@Composable () -> Unit> {
        add {
            Setting(texts.interfaceLanguage, texts.followsSystem(menu.language.system.ownName)) {
                InterfaceLanguagePicker(menu.language)
            }
        }
        if (formality) add {
            Setting(texts.formOfAddress, texts.formOfAddressExample) {
                Segments(
                    menu.formality,
                    listOf(null to texts.modelsChoice, Formality.FORMAL to texts.formal, Formality.INFORMAL to texts.informal),
                    menu::chooseFormality,
                )
            }
        }
        if (translator != null) {
            val target = translator.target
            translator.secondFor(target)?.let { second ->
                add {
                    Setting(texts.textAlreadyIn(texts.languageName(target)), texts.goesIntoThisLanguage) {
                        LanguagePicker(second, translator.languages, translator::chooseSecond)
                    }
                }
            }
        }
        add {
            Setting(texts.doubleCopyOpens, texts.copyTwice) {
                Segments(menu.doubleCopyPopup, listOf(true to texts.aPopup, false to texts.thisWindow), menu::chooseDoubleCopyPopup)
            }
        }
        if (updates != null && updates.active) add {
            // the row is the switch: a click anywhere on it turns it
            Setting(
                texts.lookDaily, texts.asksGitHubDaily,
                Modifier.toggleable(updates.daily, role = Role.Switch) { updates.toggleDaily() },
            ) {
                Switch(
                    checked = updates.daily,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
    settings.forEachIndexed { i, setting ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        setting()
    }
}

/** Where translations are made, and below it what belongs to the choice: the models here, or the server's address. */
@Composable
private fun ModelsPage(menu: WindowMenu, current: KnownModel?, serverModel: String?) {
    val texts = LocalTexts.current
    val server = menu.server
    Setting(texts.translateWith, details = null, minHeight = 56.dp) {
        Segments(server.shown, listOf(false to texts.thisComputer, true to texts.aServer)) { chosen ->
            if (chosen) server.chooseServer() else server.chooseThisComputer()
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    if (server.shown) ServerForm(server, serverModel) else LocalModels(menu, current)
}

/**
 * The server's address and API key, and Connect, which Enter does as well. Below them what came of it: the
 * [model] of the server in use, or why it did not connect.
 */
@Composable
private fun ServerForm(server: ServerSettings, model: String?) = Column(Modifier.padding(top = 12.dp)) {
    val texts = LocalTexts.current
    val connected = model != null && server.inUse && !server.edited
    val enter = KeyboardActions(onDone = { if (!connected) server.connect() })
    val done = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false)
    OutlinedTextField(
        server.address, server::type, Modifier.fillMaxWidth(),
        label = { Text(texts.serverAddress) },
        placeholder = { Text("http://host:8080") },
        isError = server.failure is ServerSettings.Problem.NoAddress,
        singleLine = true, keyboardOptions = done, keyboardActions = enter,
    )
    OutlinedTextField(
        server.key, server::typeKey, Modifier.fillMaxWidth().padding(top = 8.dp),
        label = { Text(texts.serverKey) },
        visualTransformation = PasswordVisualTransformation(),
        singleLine = true, keyboardOptions = done.copy(keyboardType = KeyboardType.Password), keyboardActions = enter,
    )
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        ServerStatus(server, model.takeIf { connected }, Modifier.weight(1f).padding(end = 12.dp))
        Button(
            onClick = server::connect,
            enabled = !connected && !server.connecting && server.address.isNotBlank(),
            shape = RoundedCornerShape(8.dp),
        ) { Text(texts.connect) }
    }
    Text(texts.serverGetsText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Beside Connect: connecting, connected and to which [model], or the problem. */
@Composable
private fun ServerStatus(server: ServerSettings, model: String?, modifier: Modifier) {
    val texts = LocalTexts.current
    val colors = MaterialTheme.colorScheme
    val (text, color) = when (val failure = server.failure) {
        ServerSettings.Problem.NoAddress -> texts.noServerAddress to colors.error
        is ServerSettings.Problem.Refused -> (failure.message ?: texts.serverNotReached) to colors.error
        null -> (if (server.connecting) texts.connecting else model?.let(texts::connectedTo).orEmpty()) to colors.primary
    }
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, color = color)
}

/** The models of this computer, and what they take on its disk. */
@Composable
private fun LocalModels(menu: WindowMenu, current: KnownModel?) {
    val texts = LocalTexts.current
    val models = menu.models
    if (models == null) {
        Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(12.dp))
            Text(texts.checkingComputer)
        }
    }
    Column(Modifier.selectableGroup().padding(top = 6.dp)) {
        for (option in models.orEmpty()) ModelRow(menu, option, current)
    }
    menu.removed?.let {
        Text(
            it, Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
        )
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val inAll = models.orEmpty().sumOf { it.stored }
        Text(
            if (inAll > 0) texts.onThisComputer(texts.gigabytes(inAll)) else "",
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = menu::showCheck) { Text(texts.checkThisComputer) }
    }
}

/**
 * A model to choose: how it would run here, what it still has to download, and Remove for one that is here and
 * not in use, to free its space. One that cannot run here says why and cannot be chosen.
 */
@Composable
private fun ModelRow(menu: WindowMenu, option: ModelOption, current: KnownModel?) {
    val texts = LocalTexts.current
    val model = option.verdict.model
    val loaded = model == current
    val usable = option.verdict.fit.usable || loaded
    val details = buildList {
        add(FitAdvice.summary(option.verdict, texts))
        if (!option.downloaded && option.verdict.fit.usable) add(texts.downloadOf(texts.gigabytes(model.bytes)))
        if (model.profile.needsSource) add(texts.asksForSource)
    }.joinToString(" · ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .selectable(loaded, enabled = usable, role = Role.RadioButton) { if (!loaded) menu.pick(model) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = loaded, onClick = null, enabled = usable, modifier = Modifier.padding(horizontal = 8.dp))
        val dimmed = if (usable) 1f else 0.5f
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                model.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (loaded) FontWeight.SemiBold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = dimmed),
            )
            Text(
                details,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dimmed),
            )
        }
        if (option.stored > 0 && !loaded) {
            TextButton(onClick = { menu.askRemove(option) }) { Text(texts.remove(texts.gigabytes(option.stored))) }
        }
    }
}

/**
 * The interface language: Default, which follows the system, then the window's languages, each in its own name.
 * A choice counts at once, also for the dialog it is made in.
 */
@Composable
private fun InterfaceLanguagePicker(language: WindowLanguage) {
    val texts = LocalTexts.current
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text(language.chosen?.ownName ?: texts.systemDefault, style = LanguageStyle)
        Text("  ▾")
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        for (choice in listOf(null) + InterfaceLanguage.entries) {
            DropdownMenuItem(
                text = {
                    Text(
                        choice?.ownName ?: texts.systemDefault,
                        fontWeight = if (choice == language.chosen) FontWeight.SemiBold else FontWeight.Normal,
                    )
                },
                onClick = {
                    open = false
                    language.choose(choice)
                },
            )
            if (choice == null) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

/** One setting: what it is on the left, with a line that explains it, and its control on the right. */
@Composable
private fun Setting(
    title: String,
    details: String?,
    modifier: Modifier = Modifier,
    minHeight: Dp = 64.dp,
    control: @Composable () -> Unit,
) = Row(
    modifier.fillMaxWidth().heightIn(min = minHeight).padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f).padding(end = 16.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        if (details != null) {
            Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    control()
}

/** A choice of a few, all in view side by side: the one chosen is filled, as a segmented button shows it. */
@Composable
private fun <T> Segments(chosen: T, options: List<Pair<T, String>>, choose: (T) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.selectableGroup().height(IntrinsicSize.Min).clip(shape).border(1.dp, MaterialTheme.colorScheme.outline, shape),
    ) {
        options.forEachIndexed { i, (value, label) ->
            if (i > 0) VerticalDivider(color = MaterialTheme.colorScheme.outline)
            val selected = value == chosen
            Text(
                label,
                Modifier.selectable(selected, role = Role.RadioButton) { choose(value) }
                    .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
