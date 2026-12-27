package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.ui.i18n.English
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
import eu.hlavki.lingosmash.ui.i18n.sentence
import eu.hlavki.lingosmash.ui.i18n.sentences

/**
 * A known model as the menu offers it: how it would run here, whether it is downloaded already, and the bytes it
 * takes in the models folder (0: none there; what arrived of a download counts too).
 */
class ModelOption(val verdict: Verdict, val downloaded: Boolean, val stored: Long = 0L)

/** The pages of the settings. */
enum class SettingsPage { GENERAL, MODELS }

/**
 * The window's menu, behind the button at the top right, and what it leads to: the settings (how translations
 * are made, what Ctrl+C+C opens, and the models with how each would run on this computer), "Check this
 * computer" and "About". It is state and actions only; [MenuButton] and [SettingsDialog] draw it.
 */
class WindowMenu(
    private val scope: CoroutineScope,
    /** Where translations are made: here, or by a server. */
    val server: ServerSettings,
    private val options: suspend () -> List<ModelOption>,
    private val measure: suspend () -> CheckResult,
    private val choose: (KnownModel) -> Unit,
    /** For "About": the program's version. */
    val version: String,
    /** What Ctrl+C+C shows at the start: the popup, or the window. */
    doubleCopyPopup: Boolean = true,
    /** Removes a model from the models folder; the bytes freed. */
    private val removeModel: suspend (KnownModel) -> Long = { 0L },
    /** Told when the choice of what Ctrl+C+C shows changes; the window remembers it. */
    private val onDoubleCopyPopup: (Boolean) -> Unit = {},
    /** How translations address the reader at the start; null: as the model chooses. */
    formality: Formality? = null,
    /** Told when the form of address changes; the window remembers it and translates again. */
    private val onFormality: (Formality?) -> Unit = {},
    /** Whether translated documents keep the original at the start. */
    bilingualDocuments: Boolean = false,
    /** Told when that choice changes; the window remembers it. */
    private val onBilingualDocuments: (Boolean) -> Unit = {},
    /**
     * The language the window speaks, which the settings choose; also that of what the menu says itself (a
     * removal's outcome, a check that failed). English and nothing else where none is given.
     */
    val language: WindowLanguage = WindowLanguage(system = InterfaceLanguage.ENGLISH),
    /** Whether models may be downloaded; where the organisation has set that they are not, one that is not here cannot be chosen. */
    val modelDownloads: Boolean = true,
    /** The licence of what the organisation has set, when it ran out: the settings say so. */
    val ranOut: LicensedTo? = null,
    /** The file with the user's own terms. */
    val glossary: GlossarySettings = GlossarySettings(scope),
) {
    private fun texts(): Texts = language.texts

    /** Whether the model is loaded here; false with a server. */
    val local: Boolean get() = !server.inUse

    /** How translations address the reader (Hy-MT3's style); null: as the model chooses. */
    var formality by mutableStateOf(formality)
        private set

    fun chooseFormality(choice: Formality?) {
        if (choice == formality) return
        formality = choice
        onFormality(choice)
    }

    /** Whether Ctrl+C+C shows the popup; else the window. */
    var doubleCopyPopup by mutableStateOf(doubleCopyPopup)
        private set

    fun chooseDoubleCopyPopup(popup: Boolean) {
        if (popup == doubleCopyPopup) return
        doubleCopyPopup = popup
        onDoubleCopyPopup(popup)
    }

    /** Whether the documents given from now on keep the original, each paragraph with its translation. */
    var bilingualDocuments by mutableStateOf(bilingualDocuments)
        private set

    fun toggleBilingualDocuments() {
        bilingualDocuments = !bilingualDocuments
        onBilingualDocuments(bilingualDocuments)
    }

    var open by mutableStateOf(false)
        private set

    /** The page of the settings that is shown; null while they are closed. */
    var settings by mutableStateOf<SettingsPage?>(null)
        private set

    /** Opens the settings at [page], with the models judged anew for their list. */
    fun showSettings(page: SettingsPage = SettingsPage.GENERAL) {
        open = false
        removal = null
        glossary.forgetFailure()
        settings = page
        scope.launch { models = attempt { options() } ?: models }
    }

    /** Another tab of the open settings. */
    fun showPage(page: SettingsPage) {
        if (settings != null) settings = page
    }

    fun closeSettings() {
        settings = null
    }

    /** The models with their verdicts, null while they are being judged. */
    var models by mutableStateOf<List<ModelOption>?>(null)
        private set

    var checkShown by mutableStateOf(false)
        private set

    /** The check of "Check this computer", null while it measures. */
    var check by mutableStateOf<CheckResult?>(null)
        private set

    /** Whether the last check could not measure. */
    private var measureFailed by mutableStateOf(false)

    /** Why "Check this computer" shows no check, or null. */
    val checkFailure: String? get() = if (measureFailed) texts().computerNotMeasured else null

    var aboutShown by mutableStateOf(false)
        private set

    /** The model whose removal waits for the user's yes, else null. */
    var removing by mutableStateOf<ModelOption?>(null)
        private set

    /** The last removal, until the settings are opened again. */
    private var removal by mutableStateOf<Removal?>(null)

    /** What the last removal freed, or why it failed: under the models, until the settings are opened again. */
    val removed: String?
        get() = when (val removal = removal) {
            null -> null
            is Removal.Freed -> texts().run { removed(removal.model.title, gigabytes(removal.bytes)) }
            is Removal.Failed -> removal.message ?: texts().notRemoved
        }

    private sealed interface Removal {
        class Freed(val model: KnownModel, val bytes: Long) : Removal

        /** [message] is the failure's own, from the models folder; null when it had none. */
        class Failed(val message: String?) : Removal
    }

    fun askRemove(option: ModelOption) {
        removing = option
    }

    fun cancelRemove() {
        removing = null
    }

    fun confirmRemove() {
        val option = removing ?: return
        removing = null
        scope.launch {
            removal = try {
                Removal.Freed(option.verdict.model, removeModel(option.verdict.model))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Removal.Failed(e.message)
            }
            models = attempt { options() } ?: models
        }
    }

    fun openMenu() {
        open = true
    }

    fun dismiss() {
        open = false
    }

    /** Loads [model] in place of the current one; the settings close, and the window shows the loading. */
    fun pick(model: KnownModel) {
        settings = null
        choose(model)
    }

    fun showCheck() {
        open = false
        checkShown = true
        check = null
        measureFailed = false
        scope.launch {
            val result = attempt { measure() }
            check = result
            measureFailed = result == null
        }
    }

    fun closeCheck() {
        checkShown = false
    }

    fun showAbout() {
        open = false
        aboutShown = true
    }

    fun closeAbout() {
        aboutShown = false
    }

    private suspend fun <T> attempt(step: suspend () -> T): T? = try {
        step()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Failure) {
        null
    } catch (_: Exception) {
        null
    }
}

/** A note beside the status line: the loaded model does not fit this computer well. A click shows the check. */
class StatusNote(val text: String, val severe: Boolean)

/**
 * What the window says about how the models fit this computer: plain sentences, for the menu and the check, in
 * the language of [Texts] (English when none is given).
 */
object FitAdvice {

    /** How [verdict]'s model runs here, in a few words: the menu's line under the model's name. */
    fun summary(verdict: Verdict, texts: Texts = English): String = when (verdict.fit) {
        Fit.GOOD -> texts.runsWellHere(verdict.tokensPerSecond)
        Fit.SLOW -> texts.slowHere(verdict.tokensPerSecond)
        Fit.TOO_SLOW -> texts.tooSlow(verdict.tokensPerSecond)
        Fit.NO_MEMORY -> texts.needsMoreMemory
        Fit.NO_DISK -> texts.noDiskSpace
    }

    /**
     * The status line's note for the loaded model, or null when it runs well (or was not checked). The
     * verdict's notes are left out: right after loading, the model itself holds the memory they count as taken.
     */
    fun statusNote(verdict: Verdict?, texts: Texts = English): StatusNote? = when (verdict?.fit) {
        null, Fit.GOOD -> null
        Fit.SLOW -> StatusNote(texts.slowOnThisComputer(verdict.tokensPerSecond), severe = false)
        Fit.TOO_SLOW -> StatusNote(texts.tooSlow(verdict.tokensPerSecond), severe = true)
        Fit.NO_MEMORY -> StatusNote(texts.tooBigForMemory, severe = true)
        Fit.NO_DISK -> null // a loaded model is on the disk already
    }

    /**
     * What to do, for the check's dialog: the best model that runs well here, else a computer of one's own
     * network that translates for this one (an online service, once there is one, belongs here as well).
     * TranslateGemma is not proposed: it needs the source language chosen by hand.
     */
    fun advice(verdicts: List<Verdict>, current: KnownModel?, local: Boolean, texts: Texts = English): String {
        val big = verdicts.first { it.model == KnownModel.HYMT3_7B }
        val small = verdicts.first { it.model == KnownModel.HYMT3_1_8B }
        if (!local) {
            val here = listOf(big, small).firstOrNull { it.fit == Fit.GOOD }
            return texts.sentences(texts.serverRunsModel, here?.let { texts.alsoRunsWellHere(it.model.title) })
        }
        return when {
            big.fit == Fit.GOOD -> texts.bestRunsWell(big.model.title, chooseIt = current != big.model)
            small.fit == Fit.GOOD -> texts.sentences(
                texts.runsWell(small.model.title, chooseIt = current != small.model),
                if (big.fit == Fit.SLOW) texts.betterButSlow(big.model.title) else null,
            )

            big.fit.usable || small.fit.usable -> texts.sentences(texts.modelsRunSlowly, texts.elsewhere)
            else -> texts.sentences(texts.computerTooSmall, texts.elsewhere)
        }
    }
}

/**
 * The menu's button, three lines, and the menu that opens under it: what can be done, one line each. What can
 * be chosen is in the settings.
 */
@Composable
fun MenuButton(menu: WindowMenu, modifier: Modifier = Modifier, updates: UpdateNotice? = null) = Box(modifier) {
    val texts = LocalTexts.current
    IconButton(onClick = menu::openMenu, modifier = Modifier.semantics { contentDescription = texts.menu }) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Canvas(Modifier.size(20.dp)) {
            val stroke = 2.dp.toPx()
            for (y in listOf(0.25f, 0.5f, 0.75f)) {
                drawLine(
                    color,
                    Offset(size.width * 0.12f, size.height * y),
                    Offset(size.width * 0.88f, size.height * y),
                    stroke,
                    StrokeCap.Round
                )
            }
        }
    }
    DropdownMenu(expanded = menu.open, onDismissRequest = menu::dismiss, modifier = Modifier.widthIn(min = 220.dp)) {
        val available = updates?.available?.takeIf { updates.active }
        if (updates != null && available != null) {
            // a newer version leads: installed from here, or found on its page through the check's dialog
            DropdownMenuItem(
                text = {
                    ItemText(
                        if (updates.canInstall) texts.updateTo("$available") else texts.versionAvailable("$available"),
                        updates.progress,
                        bold = true,
                    )
                },
                onClick = {
                    menu.dismiss()
                    if (updates.canInstall) updates.update() else updates.checkNow()
                },
                enabled = updates.progress == null && !updates.checking,
            )
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
        }
        DropdownMenuItem(text = { Text(texts.settingsItem) }, onClick = { menu.showSettings() })
        if (updates != null && updates.active) {
            DropdownMenuItem(
                text = { Text(texts.checkForUpdatesItem) },
                onClick = {
                    menu.dismiss()
                    updates.checkNow()
                },
                enabled = !updates.checking,
            )
        }
        DropdownMenuItem(text = { Text(texts.aboutItem) }, onClick = menu::showAbout)
    }
}

@Composable
internal fun ItemText(title: String, details: String?, bold: Boolean = false) = Column(Modifier.padding(vertical = 4.dp)) {
    Text(title, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    if (details != null) {
        Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "Check this computer": what it has, how each model would run on it, and what to do. */
@Composable
fun CheckDialog(menu: WindowMenu, current: KnownModel?) {
    if (!menu.checkShown) return
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = menu::closeCheck,
        confirmButton = { TextButton(onClick = menu::closeCheck) { Text(texts.close) } },
        title = { Text(texts.thisComputer) },
        text = {
            val check = menu.check
            when {
                check != null -> Scrolling(rememberScrollState(), Modifier.heightIn(max = 460.dp)) {
                    SelectionContainer {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            CheckFacts(check)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (verdict in check.verdicts) {
                                    ItemText(verdict.model.title, verdictLine(verdict, texts), bold = verdict.model == current)
                                }
                            }
                            Text(FitAdvice.advice(check.verdicts, current, menu.local, texts), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                menu.checkFailure != null -> Text(menu.checkFailure.orEmpty(), color = MaterialTheme.colorScheme.error)
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(texts.measuring)
                }
            }
        },
    )
}

@Composable
private fun CheckFacts(check: CheckResult) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    val texts = LocalTexts.current
    val machine = check.machine
    val labelStyle = MaterialTheme.typography.labelLarge
    val labelWidth = widestOf(listOf(texts.processor, texts.memory, texts.graphics, texts.disk), labelStyle) + 16.dp

    @Composable
    fun fact(label: String, value: String) = Row {
        Text(label, Modifier.width(labelWidth), style = labelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
    fact(texts.processor, texts.threads(machine.cpu, machine.cores))
    fact(texts.memory, texts.memoryFree(texts.gibibytes(machine.totalMemory), texts.gibibytes(machine.availableMemory)))
    if (machine.gpus.isEmpty()) {
        fact(texts.graphics, if (check.librariesLoaded) texts.noUsableGraphics else texts.graphicsUnknown)
    }
    for (gpu in machine.gpus) fact(texts.graphics, texts.graphicsCard(gpu.name, gpu.integrated))
    fact(
        texts.disk,
        if (machine.freeDisk == Long.MAX_VALUE) texts.freeSpaceUnknown else texts.freeForModels(texts.gigabytes(machine.freeDisk))
    )
}

/** The width of the widest of [labels] on one line: a column has the room its language needs. */
@Composable
private fun widestOf(labels: List<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    return with(LocalDensity.current) { labels.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
}

private fun verdictLine(verdict: Verdict, texts: Texts): String = listOfNotNull(
    FitAdvice.summary(verdict, texts),
    when (verdict.fit) {
        Fit.GOOD, Fit.SLOW -> texts.onDevice(verdict.device)
        Fit.TOO_SLOW -> null
        Fit.NO_MEMORY -> verdict.needed?.let { texts.needed(texts.gibibytes(it)) }
        Fit.NO_DISK -> verdict.needed?.let { texts.needed(texts.gigabytes(it)) }
    },
).joinToString(" · ")

/** The question before a model is removed: its space, and that it downloads again. */
@Composable
fun RemoveModelDialog(menu: WindowMenu) {
    val option = menu.removing ?: return
    val model = option.verdict.model
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = menu::cancelRemove,
        confirmButton = { TextButton(onClick = menu::confirmRemove) { Text(texts.removeItem) } },
        dismissButton = { TextButton(onClick = menu::cancelRemove) { Text(texts.keepIt) } },
        title = { Text(texts.removeQuestion(model.title)) },
        text = { Text(texts.removeExplained(texts.gigabytes(option.stored), texts.gigabytes(model.bytes))) },
    )
}

/** "About LingoSmash": the version, the licence, where the source is, and what it is built on. */
@Composable
fun AboutDialog(menu: WindowMenu) {
    if (!menu.aboutShown) return
    val texts = LocalTexts.current
    AlertDialog(
        onDismissRequest = menu::closeAbout,
        confirmButton = { TextButton(onClick = menu::closeAbout) { Text(texts.close) } },
        title = { Text("LingoSmash ${menu.version}") },
        text = {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(texts.sentence(texts.descriptor), style = MaterialTheme.typography.bodyLarge)
                    Text(texts.licence)
                    Text(texts.sourceCode("https://github.com/hlavki/lingosmash"))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        texts.builtOn,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}
