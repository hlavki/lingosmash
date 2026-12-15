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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.Fit
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.Formality
import eu.hlavki.lingosmash.SystemCheck
import eu.hlavki.lingosmash.Verdict

/**
 * A known model as the menu offers it: how it would run here, whether it is downloaded already, and the bytes it
 * takes in the models folder (0: none there; what arrived of a download counts too).
 */
class ModelOption(val verdict: Verdict, val downloaded: Boolean, val stored: Long = 0L)

/**
 * The window's menu, behind the button at the top right: the models, with how each would run on this
 * computer, "Check this computer" and "About". It is state and actions only; [MenuButton] draws it.
 */
class WindowMenu(
    private val scope: CoroutineScope,
    /** Whether the model is loaded here and can be changed; false with a llama-server. */
    val local: Boolean,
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
) {
    /** How translations address the reader (Hy-MT3's style); null: as the model chooses. */
    var formality by mutableStateOf(formality)
        private set

    fun chooseFormality(choice: Formality?) {
        open = false
        if (choice == formality) return
        formality = choice
        onFormality(choice)
    }

    /** Whether the dialog that chooses the second language is shown. */
    var secondShown by mutableStateOf(false)
        private set

    fun showSecond() {
        open = false
        secondShown = true
    }

    fun closeSecond() {
        secondShown = false
    }

    /** Whether Ctrl+C+C shows the popup; else the window. */
    var doubleCopyPopup by mutableStateOf(doubleCopyPopup)
        private set

    fun toggleDoubleCopyPopup() {
        open = false
        doubleCopyPopup = !doubleCopyPopup
        onDoubleCopyPopup(doubleCopyPopup)
    }

    var open by mutableStateOf(false)
        private set

    /** The models with their verdicts, null while they are being judged. */
    var models by mutableStateOf<List<ModelOption>?>(null)
        private set

    var checkShown by mutableStateOf(false)
        private set

    /** The check of "Check this computer", null while it measures. */
    var check by mutableStateOf<CheckResult?>(null)
        private set
    var checkFailure by mutableStateOf<String?>(null)
        private set

    var aboutShown by mutableStateOf(false)
        private set

    /** The model whose removal waits for the user's yes, else null. */
    var removing by mutableStateOf<ModelOption?>(null)
        private set

    /** What the last removal freed, or why it failed: for the menu's next opening. */
    var removed by mutableStateOf<String?>(null)
        private set

    fun askRemove(option: ModelOption) {
        open = false
        removing = option
    }

    fun cancelRemove() {
        removing = null
    }

    fun confirmRemove() {
        val option = removing ?: return
        removing = null
        scope.launch {
            removed = try {
                "Removed ${option.verdict.model.title}: ${gigabytes(removeModel(option.verdict.model))} freed"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "The model could not be removed"
            }
            models = attempt { options() } ?: models
        }
    }

    fun openMenu() {
        open = true
        scope.launch { models = attempt { options() } ?: models }
    }

    fun dismiss() {
        open = false
    }

    fun pick(model: KnownModel) {
        open = false
        choose(model)
    }

    fun showCheck() {
        open = false
        checkShown = true
        check = null
        checkFailure = null
        scope.launch {
            val result = attempt { measure() }
            check = result
            if (result == null) checkFailure = "The check could not measure this computer."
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

/** What the window says about how the models fit this computer: plain sentences, for the menu and the check. */
object FitAdvice {

    /** How [verdict]'s model runs here, in a few words: the menu's line under the model's name. */
    fun summary(verdict: Verdict): String {
        val speed = verdict.tokensPerSecond?.let { ", about ${SystemCheck.tokens(it)}" } ?: ""
        return when (verdict.fit) {
            Fit.GOOD -> "Runs well here$speed"
            Fit.SLOW -> "Slow here$speed"
            Fit.TOO_SLOW -> "Too slow for this computer"
            Fit.NO_MEMORY -> "Needs more memory than this computer has"
            Fit.NO_DISK -> "Not enough free disk space for it"
        }
    }

    /**
     * The status line's note for the loaded model, or null when it runs well (or was not checked). The
     * verdict's notes are left out: right after loading, the model itself holds the memory they count as taken.
     */
    fun statusNote(verdict: Verdict?): StatusNote? = when (verdict?.fit) {
        null, Fit.GOOD -> null
        Fit.SLOW -> StatusNote(
            "Slow on this computer" + (verdict.tokensPerSecond?.let { ", about ${SystemCheck.tokens(it)}" } ?: ""),
            severe = false,
        )

        Fit.TOO_SLOW -> StatusNote("Too slow for this computer", severe = true)
        Fit.NO_MEMORY -> StatusNote("Too big for this computer's memory", severe = true)
        Fit.NO_DISK -> null // a loaded model is on the disk already
    }

    /**
     * What to do, for the check's dialog: the best model that runs well here, else a computer of one's own
     * network that translates for this one (an online service, once there is one, belongs here as well).
     * TranslateGemma is not proposed: it needs the source language chosen by hand.
     */
    fun advice(verdicts: List<Verdict>, current: KnownModel?, local: Boolean): String {
        val big = verdicts.first { it.model == KnownModel.HYMT3_7B }
        val small = verdicts.first { it.model == KnownModel.HYMT3_1_8B }
        fun choose(model: KnownModel) = if (current == model) "" else ": choose it in the menu"
        if (!local) {
            val here = listOf(big, small).firstOrNull { it.fit == Fit.GOOD }
            return "The model runs on the llama-server: this computer only sends it the text." +
                    (here?.let { " ${it.model.title} would also run well on this computer." } ?: "")
        }
        return when {
            big.fit == Fit.GOOD -> "${big.model.title}, the best of the models, runs well here${choose(big.model)}."
            small.fit == Fit.GOOD -> "${small.model.title} runs well here${choose(small.model)}." +
                    if (big.fit == Fit.SLOW) " ${big.model.title} translates better, but slowly on this computer." else ""

            big.fit.usable || small.fit.usable -> "The models run slowly here. $ELSEWHERE"
            else -> "This computer is too small for the models. $ELSEWHERE"
        }
    }

    /** Another computer translating for this one, both offline. */
    const val ELSEWHERE = "A faster computer in your network can translate for this one: start llama-server " +
            "there with the model, and LingoSmash here with --server http://THAT-COMPUTER:8080. The text stays in your network."
}

/** The menu's button, three lines, and the menu that opens under it. */
@Composable
fun MenuButton(
    menu: WindowMenu,
    current: KnownModel?,
    modifier: Modifier = Modifier,
    updates: UpdateNotice? = null,
    /** The translator of the loaded model, for the second language; null while none is loaded. */
    translator: TranslatorModel? = null,
    /** Whether the loaded model takes a form of address (Hy-MT3). */
    formality: Boolean = false,
) = Box(modifier) {
    IconButton(onClick = menu::openMenu, modifier = Modifier.semantics { contentDescription = "Menu" }) {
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
    DropdownMenu(expanded = menu.open, onDismissRequest = menu::dismiss, modifier = Modifier.width(340.dp)) {
        val inAll = menu.models.orEmpty().sumOf { it.stored }
        Text(
            if (inAll > 0) "Model · ${gigabytes(inAll)} on this computer" else "Model",
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        menu.removed?.let {
            Text(
                it,
                Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!menu.local) {
            DropdownMenuItem(
                text = { ItemText("The llama-server's model", "Started with --server: the server chooses it") },
                onClick = {},
                enabled = false,
            )
        } else {
            val models = menu.models
            if (models == null) {
                DropdownMenuItem(text = { ItemText("Checking this computer…", null) }, onClick = {}, enabled = false)
            }
            for (option in models.orEmpty()) {
                val model = option.verdict.model
                val usable = option.verdict.fit.usable
                val details = buildList {
                    add(FitAdvice.summary(option.verdict))
                    if (!option.downloaded && usable) add("${model.size} download")
                    if (model.profile.needsSource) add("asks for the source language")
                }.joinToString(" · ")
                DropdownMenuItem(
                    text = { ItemText(model.title, details, bold = model == current) },
                    onClick = { if (model == current) menu.dismiss() else menu.pick(model) },
                    enabled = usable || model == current,
                    leadingIcon = { Box(Modifier.size(18.dp)) { if (model == current) CheckMark() } },
                    // a model downloaded and not in use can go, to free its space
                    trailingIcon = if (option.stored > 0 && model != current) {
                        { TextButton(onClick = { menu.askRemove(option) }) { Text("Remove ${gigabytes(option.stored)}") } }
                    } else {
                        null
                    },
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
        DropdownMenuItem(
            text = {
                ItemText(
                    "Ctrl+C+C opens a popup",
                    if (menu.doubleCopyPopup) "Else it opens this window" else "Now it opens this window"
                )
            },
            onClick = menu::toggleDoubleCopyPopup,
            leadingIcon = { Box(Modifier.size(18.dp)) { if (menu.doubleCopyPopup) CheckMark() } },
        )
        if (translator != null) {
            val target = translator.target
            DropdownMenuItem(
                text = {
                    ItemText(
                        "Text already in ${target.name}",
                        "is translated into ${translator.secondFor(target)?.name ?: "nothing else"}"
                    )
                },
                onClick = menu::showSecond,
            )
        }
        if (formality) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outline)
            for ((choice, title, details) in listOf(
                Triple(null, "Address as the model chooses", null),
                Triple(Formality.FORMAL, "Address formally", "Slovak vy, German Sie, French vous"),
                Triple(Formality.INFORMAL, "Address informally", "Slovak ty, German du, French tu"),
            )) {
                DropdownMenuItem(
                    text = { ItemText(title, details) },
                    onClick = { menu.chooseFormality(choice) },
                    leadingIcon = { Box(Modifier.size(18.dp)) { if (menu.formality == choice) CheckMark() } },
                )
            }
        }
        DropdownMenuItem(text = { Text("Check this computer…") }, onClick = menu::showCheck)
        if (updates != null && updates.active) {
            val available = updates.available
            if (available != null && updates.canInstall) {
                DropdownMenuItem(
                    text = { ItemText("Update to LingoSmash $available", updates.progress ?: "Downloads it and restarts", bold = true) },
                    onClick = {
                        menu.dismiss()
                        updates.update()
                    },
                    enabled = updates.progress == null,
                )
            }
            DropdownMenuItem(
                text = {
                    ItemText(
                        "Check for updates…",
                        available?.takeIf { !updates.canInstall }?.let { "LingoSmash $it is available" },
                        bold = available != null && !updates.canInstall
                    )
                },
                onClick = {
                    menu.dismiss()
                    updates.checkNow()
                },
                enabled = !updates.checking,
            )
            DropdownMenuItem(
                text = { ItemText("Look for new versions daily", if (updates.daily) "Asks GitHub once a day" else "Only when asked") },
                onClick = updates::toggleDaily,
                leadingIcon = { Box(Modifier.size(18.dp)) { if (updates.daily) CheckMark() } },
            )
        }
        DropdownMenuItem(text = { Text("About LingoSmash") }, onClick = menu::showAbout)
    }
}

@Composable
private fun ItemText(title: String, details: String?, bold: Boolean = false) = Column(Modifier.padding(vertical = 4.dp)) {
    Text(title, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
    if (details != null) {
        Text(details, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CheckMark() {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(18.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.18f, size.height * 0.52f)
            lineTo(size.width * 0.42f, size.height * 0.75f)
            lineTo(size.width * 0.84f, size.height * 0.28f)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** "Check this computer": what it has, how each model would run on it, and what to do. */
@Composable
fun CheckDialog(menu: WindowMenu, current: KnownModel?) {
    if (!menu.checkShown) return
    AlertDialog(
        onDismissRequest = menu::closeCheck,
        confirmButton = { TextButton(onClick = menu::closeCheck) { Text("Close") } },
        title = { Text("This computer") },
        text = {
            val check = menu.check
            when {
                check != null -> SelectionContainer {
                    Column(
                        Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CheckFacts(check)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (verdict in check.verdicts) {
                                ItemText(verdict.model.title, verdictLine(verdict), bold = verdict.model == current)
                            }
                        }
                        Text(FitAdvice.advice(check.verdicts, current, menu.local), style = MaterialTheme.typography.bodyMedium)
                    }
                }

                menu.checkFailure != null -> Text(menu.checkFailure.orEmpty(), color = MaterialTheme.colorScheme.error)
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Measuring memory, disk and speed…")
                }
            }
        },
    )
}

@Composable
private fun CheckFacts(check: CheckResult) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    val machine = check.machine

    @Composable
    fun fact(label: String, value: String) = Row {
        Text(label, Modifier.width(92.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
    fact("Processor", "${machine.cpu}, ${machine.cores} threads")
    fact("Memory", "${SystemCheck.gib(machine.totalMemory)}, ${SystemCheck.gib(machine.availableMemory)} free now")
    if (machine.gpus.isEmpty()) {
        fact("Graphics", if (check.librariesLoaded) "none that llama.cpp can use" else "not known (llama.cpp is not loaded)")
    }
    for (gpu in machine.gpus) fact("Graphics", "${gpu.name}, ${if (gpu.integrated) "integrated" else "with its own memory"}")
    fact(
        "Disk",
        if (machine.freeDisk == Long.MAX_VALUE) "free space unknown" else "${SystemCheck.gb(machine.freeDisk)} free for the models"
    )
}

private fun verdictLine(verdict: Verdict): String = buildList {
    add(FitAdvice.summary(verdict))
    if (verdict.fit.usable) add("on the ${verdict.device}") else verdict.problem?.let { add(it) }
}.joinToString(" · ")

/** The question before a model is removed: its space, and that it downloads again. */
@Composable
fun RemoveModelDialog(menu: WindowMenu) {
    val option = menu.removing ?: return
    val model = option.verdict.model
    AlertDialog(
        onDismissRequest = menu::cancelRemove,
        confirmButton = { TextButton(onClick = menu::confirmRemove) { Text("Remove") } },
        dismissButton = { TextButton(onClick = menu::cancelRemove) { Text("Keep it") } },
        title = { Text("Remove ${model.title}?") },
        text = { Text("It frees ${gigabytes(option.stored)}. When you choose it again, it is downloaded again (${model.size}).") },
    )
}

internal fun gigabytes(bytes: Long) = "%.1f GB".format(java.util.Locale.ROOT, bytes / 1e9)

/** "About LingoSmash": the version, the licence, where the source is, and what it is built on. */
@Composable
fun AboutDialog(menu: WindowMenu) {
    if (!menu.aboutShown) return
    AlertDialog(
        onDismissRequest = menu::closeAbout,
        confirmButton = { TextButton(onClick = menu::closeAbout) { Text("Close") } },
        title = { Text("LingoSmash ${menu.version}") },
        text = {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Desktop translation, without the friction.", style = MaterialTheme.typography.bodyLarge)
                    Text("Free software under the GNU Affero General Public License, version 3 or later.")
                    Text("Source code: https://github.com/hlavki/lingosmash")
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Built on llama.cpp (MIT). Models: Hy-MT3 by Tencent (Apache-2.0), TranslateGemma by Google " +
                                "(Gemma Terms of Use).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
    )
}

/** The second language: where text goes that already is in the target language. */
@Composable
fun SecondLanguageDialog(menu: WindowMenu, translator: TranslatorModel?) {
    if (!menu.secondShown || translator == null) return
    val target = translator.target
    AlertDialog(
        onDismissRequest = menu::closeSecond,
        confirmButton = { TextButton(onClick = menu::closeSecond) { Text("Close") } },
        title = { Text("Text already in ${target.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "A text that already is in ${target.name} is translated into this language instead. The model gives " +
                            "such text back unchanged, which LingoSmash sees after its first words.",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Into ")
                    translator.secondFor(target)?.let { LanguagePicker(it, translator.languages, translator::chooseSecond) }
                }
            }
        },
    )
}
