package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage

/**
 * The height of both pages, or less in a window that has less room, so that the dialog keeps its size from tab to tab.
 * A page that needs more (the general one in a distribution, which has every setting) scrolls.
 */
private val PAGE_HEIGHT = 364.dp

/**
 * The settings, in two pages ([SettingsPage]): how translations are made, what Ctrl+C+C opens, whether
 * translated documents keep the original and whether new versions are looked for; and where translations are made, by a model here, with how each would run on this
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
    /** Why what translates now takes no glossary; null: it takes one, or nothing is loaded. */
    noTerms: NoTerms? = null,
) {
    val page = menu.settings ?: return
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = menu::closeSettings,
        confirmButton = { TextButton(onClick = menu::closeSettings) { Text(texts.close) } },
        title = { Text(texts.settings) },
        text = {
            Column {
                val organisation = menu.organisation?.takeIf { it.hasSettings }
                organisation?.let { LicenceLine(it.licence) }
                PageTabs(page, menu::showPage)
                // the dialog keeps its height, the line over the pages or not
                ScrollingPage(page, if (organisation == null) PAGE_HEIGHT else PAGE_HEIGHT - 24.dp) {
                    when (page) {
                        SettingsPage.GENERAL -> GeneralPage(menu, updates, translator, formality, noTerms)
                        SettingsPage.MODELS -> ModelsPage(menu, current, serverModel)
                    }
                }
            }
        },
    )
}

/** Whom what the organisation has set is licensed to and until when, that it ran out, or (null) that nobody could say. */
@Composable
private fun LicenceLine(licence: LicensedTo?) {
    val texts = LocalTexts.current
    val text = when {
        licence == null -> texts.licenceUnchecked
        licence.ranOut() -> texts.licenceRanOut(licence.organisation, "${licence.expires}")
        else -> texts.licensedTo(licence.organisation, "${licence.expires}")
    }
    val isInOrder = licence != null && !licence.ranOut()
    Text(
        text, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.labelMedium,
        color = if (isInOrder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
    )
}

/**
 * A page of the settings, [height] high, from its top whenever another [page] is shown. One that is longer
 * says so ([Scrolling]).
 */
@Composable
private fun ScrollingPage(page: SettingsPage, height: Dp, content: @Composable () -> Unit) =
    Scrolling(remember(page) { ScrollState(0) }, Modifier.height(height), content = content)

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
 * second language (no model loaded), the look for new versions (not a distribution). The glossary stays, and says
 * that it is not used: it can be taken away there.
 */
@Composable
private fun GeneralPage(menu: WindowMenu, updates: UpdateNotice?, translator: TranslatorModel?, formality: Boolean, noTerms: NoTerms?) {
    val texts = LocalTexts.current
    val settings = buildList<@Composable () -> Unit> {
        add {
            Setting(texts.interfaceLanguage, interfaceLanguageExplained(menu.language, texts)) {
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
        add { GlossarySetting(menu.glossary, noTerms) }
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
        add { SwitchSetting(texts.keepOriginal, texts.originalAbove, menu.bilingualDocuments, menu::toggleBilingualDocuments) }
        if (updates != null && updates.active && updates.only == null) add {
            SwitchSetting(texts.lookDaily, texts.asksGitHubDaily, updates.daily, updates::toggleDaily)
        }
        // what the organisation has set is shown in every build, also in one that never looks
        if (updates != null && (updates.off || updates.only != null)) add {
            Setting(texts.lookDaily, texts.setByOrganisation) {
                Text(updates.only?.let { texts.onlyVersion("$it") } ?: texts.no, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    settings.forEachIndexed { i, setting ->
        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        setting()
    }
}

/** The glossary: its file, why it is not used ([noTerms]) or why another one was not taken, and what changes it. */
@Composable
private fun GlossarySetting(glossary: GlossarySettings, noTerms: NoTerms?) {
    val texts = LocalTexts.current
    val name = glossary.file?.fileName?.toString()
    val problem = glossary.failure ?: noTerms?.takeIf { name != null }?.wordedIn(texts)
    Setting(texts.glossary, name ?: texts.glossaryExplained, problem = problem) {
        TextButton(onClick = glossary::choose) { Text(texts.chooseFile) }
        if (name != null) {
            IconButton(
                onClick = glossary::remove,
                modifier = Modifier.semantics { contentDescription = texts.stopUsing(name) },
            ) { CloseMark() }
        }
    }
}

/** Where translations are made, and below it what belongs to the choice: the models here, or the server's address. */
@Composable
private fun ModelsPage(menu: WindowMenu, current: KnownModel?, serverModel: String?) {
    val texts = LocalTexts.current
    val server = menu.server
    if (server.offersThisComputer) {
        Setting(texts.translateWith, details = null, minHeight = 56.dp) {
            Segments(server.shown, listOf(false to texts.thisComputer, true to texts.aServer)) { chosen ->
                if (chosen) server.chooseServer() else server.chooseThisComputer()
            }
        }
    } else {
        Setting(texts.translateWith, texts.setByOrganisation, minHeight = 56.dp) {
            Text(texts.aServer, style = MaterialTheme.typography.bodyLarge)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    if (server.shown) ServerForm(server, serverModel) else LocalModels(menu, current)
}

/**
 * The server's address and API key, and Connect, which Enter does as well. Below them what came of it: the
 * [model] of the server in use, or why it did not connect. An address the organisation has set is a text, not a field.
 */
@Composable
private fun ServerForm(server: ServerSettings, model: String?) = Column(Modifier.padding(top = 12.dp)) {
    val texts = LocalTexts.current
    val connected = model != null && server.inUse && !server.edited
    val enter = KeyboardActions(onDone = { if (!connected) server.connect() })
    val done = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false)
    if (server.addressIsSet) {
        Text(texts.serverAddress, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(server.address, style = MaterialTheme.typography.bodyLarge) }
        Text(texts.setByOrganisation, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        OutlinedTextField(
            server.address, server::type, Modifier.fillMaxWidth(),
            label = { Text(texts.serverAddress) },
            placeholder = { Text("http://host:8080") },
            isError = server.failure is ServerSettings.Problem.NoAddress,
            singleLine = true, keyboardOptions = done, keyboardActions = enter,
        )
    }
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
 * not in use, to free its space. One that cannot run here says why and cannot be chosen. Where models are not
 * downloaded, neither can one that is not here, and none is offered for removal: it could not come back.
 */
@Composable
private fun ModelRow(menu: WindowMenu, option: ModelOption, current: KnownModel?) {
    val texts = LocalTexts.current
    val model = option.verdict.model
    val loaded = model == current
    val isOutOfReach = !menu.modelDownloads && !option.downloaded
    val usable = (option.verdict.fit.usable && !isOutOfReach) || loaded
    val details = buildList {
        add(FitAdvice.summary(option.verdict, texts))
        if (isOutOfReach) add(texts.notDownloadedHere) else if (!option.downloaded && option.verdict.fit.usable) add(texts.downloadOf(texts.gigabytes(model.bytes)))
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
        if (option.stored > 0 && !loaded && menu.modelDownloads) {
            TextButton(onClick = { menu.askRemove(option) }) { Text(texts.remove(texts.gigabytes(option.stored))) }
        }
    }
}

/** What Default follows and, on a line of its own, the languages the list lacks because no font here can draw them. */
private fun interfaceLanguageExplained(language: WindowLanguage, texts: Texts): String {
    val withoutFont = language.withoutFont.joinToString { texts.languageName(it.language) }
    return listOfNotNull(
        texts.followsSystem(language.system.ownName),
        texts.noFontFor(withoutFont).takeIf { withoutFont.isNotEmpty() },
    ).joinToString("\n")
}

/**
 * The interface language: Default, which follows the system, then the languages this computer can draw, each
 * in its own name.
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
        for (choice in listOf(null) + language.offered) {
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

/** One setting: what it is on the left, with a line that explains it and a [problem] with it, and its control on the right. */
@Composable
private fun Setting(
    title: String,
    details: String?,
    modifier: Modifier = Modifier,
    minHeight: Dp = 64.dp,
    problem: String? = null,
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
        if (problem != null) Text(problem, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
    }
    control()
}

/** A setting that is on or off. The row is the switch: a click anywhere on it turns it. */
@Composable
private fun SwitchSetting(title: String, details: String, on: Boolean, toggle: () -> Unit) =
    Setting(title, details, Modifier.toggleable(on, role = Role.Switch) { toggle() }) {
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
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
