package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.TrayState
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberTrayState
import eu.hlavki.lingosmash.KnownModel
import eu.hlavki.lingosmash.LicensedTo
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.Verdict
import eu.hlavki.lingosmash.WrappedLines
import eu.hlavki.lingosmash.version
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

/** What the window is asked to do from outside: by later starts of the program, by the tray and by the clipboard. */
internal sealed interface Request {
    data object Show : Request
    data object Clipboard : Request
    data object Quit : Request

    /** The tray's "Check for updates…". */
    data object CheckForUpdates : Request

    /** A text copied twice in a row. */
    class Translate(val text: String) : Request
}

/**
 * The translator on the screen: the icon in the tray, the window and the popup of Ctrl+C+C, around the one
 * model the [engine] has loaded. It answers the [requests] from its start, also during the first download.
 *
 * [memory] is [settings] where the window remembers what is chosen, and null in a smoke test, which starts from
 * the defaults and leaves nothing behind. [managed] is what the organisation has set, which the settings show and do
 * not change. [server] is the one the engine started with, null for this computer.
 * [licence] is what that server said of the organisation's licence; [end] quits with a last message.
 * [inUse] is the known model the window starts with, when the models
 * folder is to be looked at for what it could do without. [nativeTray] is the tray of the system's own; where
 * there is none, Compose's takes its place. All of it speaks [language], and follows when it changes.
 */
@Composable
internal fun ApplicationScope.TranslatorApp(
    options: UiOptions,
    managed: ManagedSettings,
    engine: TranslationEngine,
    requests: ReceiveChannel<Request>,
    settings: WindowSettings,
    memory: WindowSettings?,
    selfUpdate: SelfUpdate,
    language: WindowLanguage,
    server: ServerAddress?,
    licence: LicensedTo?,
    inUse: KnownModel?,
    nativeTray: NativeTray?,
    trayActions: TrayActions,
    popupFrame: PopupFrame,
    scale: Float,
    end: (message: String, isFailure: Boolean) -> Unit,
    log: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val dark = rememberDark(options.theme)
    val state by engine.state.collectAsState()
    val fit by engine.fit.collectAsState()

    val texts = { language.texts }
    val model = rememberTranslatorModel(state, engine, scope, memory, texts, log)
    // for what is made once and lives on (the windows' requests, the settings' callbacks): the model of the
    // latest composition
    val currentModel by rememberUpdatedState(model)
    val windows = remember { TranslatorWindows(options.hidden, model = { currentModel }, popupFrame, scope, log) }

    // the offer to free space, when the models folder has something to free that the user did not keep before
    var freeSpace by remember { mutableStateOf<FreeSpace?>(null) }
    LaunchedEffect(Unit) { freeSpace = inUse?.let { freeSpaceOffer(it, settings, scope, log) } }

    val updates = remember { selfUpdate.notice(scope, settings, texts) }
    LaunchedEffect(Unit) { selfUpdate.finishOrSweep() }
    LaunchedEffect(Unit) { updates.watch() }
    // the question whether to look for new versions: once the translator is ready, after the offer to free space
    LaunchedEffect(Unit) {
        engine.state.first { it is EngineState.Ready }
        snapshotFlow { freeSpace?.shown == true }.first { !it }
        delay(1_500.milliseconds)
        updates.askIfNeeded()
    }

    // made below, with the organisation's watch it shows, which asks the documents: they ask the menu only for a document
    lateinit var menu: WindowMenu

    // Compose's tray shows its messages through this; one without that tray shows none
    val composeTray = rememberTrayState()
    val currentState by rememberUpdatedState(state)
    val documents = remember {
        Documents(
            engine, scope,
            // none between two models: until the next composition, `model` is still the one before
            model = { currentModel.takeIf { currentState === engine.state.value } },
            askForFiles = ::askForDocuments, bilingual = { menu.bilingualDocuments }, openFile = ::openFile, openFolderOf = ::showInFolder,
            ended = { document ->
                messageAbout(document, windows.visible, texts())?.let { showByTray(it, nativeTray, composeTray, scope, log) }
            },
            log = log,
        )
    }

    val serverSettings = remember { serverSettings(scope, managed, server, engine, memory, log) }
    val organisation = remember {
        OrganisationWatch(
            managed, licence, key = { LlamaServer.keyOf() ?: serverSettings.key.trim().ifEmpty { null } },
            isBusy = documents::isBusy, startAgain = selfUpdate::startAgain, end = end, texts = texts, log = log,
        )
    }
    // a smoke test ends before anything could change
    LaunchedEffect(Unit) { if (!options.isSmokeTest) organisation.watch(isHidden = { !windows.visible }) }
    // a server that answers the engine now may also say what its licence is
    LaunchedEffect(state) { if (state is EngineState.Ready) organisation.askAgain() }

    menu = remember {
        windowMenu(
            scope, serverSettings, managed, engine, settings, memory, language, organisation,
            translator = { currentModel }, log,
        )
    }
    // the tray of the system's own asks for its words; told when they change
    LaunchedEffect(Unit) { snapshotFlow { language.current }.drop(1).collect { nativeTray?.relabel() } }

    fun quit() {
        // the icon goes first: on Windows one left behind stays until the mouse passes over it
        nativeTray?.close()
        engine.close()
        // the libraries are unloaded at exit: not while the engine thread is still inside them
        engine.awaitClosed(5)
        exitApplication()
    }

    // Keyed on Unit: the requests are answered from the start to the end, whatever else changes.
    LaunchedEffect(Unit) {
        for (request in requests) {
            when (request) {
                // from a later start or the tray: what the organisation sets may have changed since the window started
                Request.Show -> if (!organisation.hasChanged()) windows.show()
                Request.Clipboard -> if (!organisation.hasChanged(listOf("--clipboard"))) windows.translateClipboard()
                Request.CheckForUpdates -> {
                    // what the check found is said in the window
                    windows.show()
                    updates.checkNow()
                }

                Request.Quit -> quit()
                is Request.Translate ->
                    if (menu.doubleCopyPopup) windows.translateInPopup(request.text) else windows.translate(request.text)
            }
            log("request: ${request::class.simpleName}")
        }
    }
    LaunchedEffect(model) { model?.let(windows::modelReady) }
    LaunchedEffect(fit) {
        fit?.let {
            val speed = it.tokensPerSecond?.let { speed -> ", about %.0f tokens/s".format(Locale.ROOT, speed) } ?: ""
            log("fit of ${it.model.id} here: ${it.fit}$speed")
        }
    }

    CompositionLocalProvider(LocalTexts provides language.texts) {
        // with the system's own tray there is no second one
        if (nativeTray == null && isTraySupported) ComposeTray(options.trayIcon, composeTray, trayActions, onClick = windows::show)

        TranslatorWindow(windows, hidesToTray = nativeTray != null || isTraySupported, quit = ::quit, scale = scale, dark = dark) {
            // Read here, in the window's own composition: when the model is ready, the window can be drawn before
            // `model` above has been made for the new state. For that frame it shows the loading screen.
            WindowContent(
                state, model, fit, menu, updates, freeSpace, documents,
                download = engine::download,
                keep = { alternative, asked ->
                    log("keeps ${alternative.file.fileName} instead of downloading ${asked.id}")
                    alternative.known?.let { memory?.model = it }
                    engine.use(alternative)
                },
            )
        }

        PopupWindow(windows, popupFrame, model, scale = scale, dark = dark, memory = memory, log = log)
    }
}

/**
 * What the windows show of the model the engine has ready, made anew for every [state] that has one; null while
 * none is ready. Its languages are the ones chosen last ([memory]), and it tells [memory] of every other choice.
 */
@Composable
private fun rememberTranslatorModel(
    state: EngineState,
    engine: Engine,
    scope: CoroutineScope,
    memory: WindowSettings?,
    texts: () -> Texts,
    log: (String) -> Unit,
): TranslatorModel? {
    // the target language chosen last, as it was at the start: a later model begins with it as well
    val rememberedTarget = remember { memory?.targetLanguage }
    return remember(state) {
        (state as? EngineState.Ready)?.let { ready ->
            log("ready: ${ready.modelName}, ${ready.device}")
            TranslatorModel(
                engine, ready.profile.languages, ready.profile.needsSource, scope,
                log = log,
                remembered = rememberedTarget,
                onTargetChosen = { language -> memory?.targetLanguage = language.code },
                rememberedSecond = memory?.secondLanguage,
                onSecondChosen = { language -> memory?.secondLanguage = language.code },
                texts = texts,
            )
        }
    }
}

/** Whether the windows are drawn dark: `--theme`, where that is the system's, the desktop's choice at the start. */
@Composable
private fun rememberDark(theme: Theme): Boolean {
    val systemDark = isSystemInDarkTheme()
    return remember {
        when (theme) {
            Theme.LIGHT -> false
            Theme.DARK -> true
            Theme.SYSTEM -> Brand.prefersDark(fallback = systemDark)
        }
    }
}

/**
 * Where the window translates, joined to the engine and to what the window remembers: it starts with [server], or
 * with this computer, and with the address connected last in the form, or the one that [managed] sets.
 */
private fun serverSettings(
    scope: CoroutineScope,
    managed: ManagedSettings,
    server: ServerAddress?,
    engine: TranslationEngine,
    memory: WindowSettings?,
    log: (String) -> Unit,
) = ServerSettings(
    scope,
    address = server?.url ?: managed.server ?: memory?.server.orEmpty(),
    key = (if (server != null) server.key else memory?.keyOf(managed.server ?: memory.server)).orEmpty(),
    inUse = server != null,
    connectTo = { address, key ->
        engine.useServer(address, key)
        log("server chosen in the settings: $address")
        memory?.server = address
        memory?.serverKey = key
        memory?.serverInUse = true
    },
    leave = {
        log("this computer chosen in the settings")
        memory?.serverInUse = false
        engine.use(Locations.model(memory?.model?.id))
    },
    addressIsSet = managed.server != null,
    offersThisComputer = managed.localModels,
)

/** The window's menu and settings, joined to the engine and to what the window remembers. */
private fun windowMenu(
    scope: CoroutineScope,
    server: ServerSettings,
    managed: ManagedSettings,
    engine: TranslationEngine,
    settings: WindowSettings,
    memory: WindowSettings?,
    language: WindowLanguage,
    organisation: OrganisationWatch,
    translator: () -> TranslatorModel?,
    log: (String) -> Unit,
) = WindowMenu(
    scope, server, engine::models, engine::check,
    choose = { known ->
        log("model chosen in the settings: ${known.id}")
        settings.model = known
        engine.use(Locations.model(known.id))
    },
    version = version(),
    // what Ctrl+C+C shows, as chosen last in the settings (a smoke test: the popup)
    doubleCopyPopup = memory?.doubleCopyPopup ?: true,
    removeModel = engine::removeModel,
    formality = engine.formality,
    onFormality = { choice ->
        log("addresses the reader: ${choice?.id ?: "as the model chooses"}")
        engine.formality = choice
        memory?.formality = choice
        translator()?.retranslate()
    },
    onDoubleCopyPopup = { popup ->
        log("Ctrl+C+C opens ${if (popup) "the popup" else "the window"}")
        memory?.doubleCopyPopup = popup
    },
    bilingualDocuments = memory?.bilingualDocuments ?: false,
    onBilingualDocuments = { keep ->
        log("translated documents ${if (keep) "keep the original" else "are the translation alone"}")
        memory?.bilingualDocuments = keep
    },
    language = language,
    modelDownloads = managed.modelDownloads,
    organisation = organisation,
    glossary = glossarySettings(scope, engine, memory, translator, log),
)

/** The user's own terms, joined to the engine and to what the window remembers. */
internal fun glossarySettings(
    scope: CoroutineScope,
    engine: TranslationEngine,
    memory: WindowSettings?,
    translator: () -> TranslatorModel?,
    log: (String) -> Unit,
    askForFile: suspend () -> Path? = ::askForGlossary,
) = GlossarySettings(
    scope, file = engine.glossary, askForFile,
    onChange = { file, terms ->
        // how many terms, and neither them nor the file's name
        log(if (file == null) "no glossary any more" else "glossary chosen in the settings, terms: $terms")
        engine.glossary = file
        memory?.glossary = file
        translator()?.retranslate()
    },
)

/** Shows [message] by the tray there is: the system's own ([native]), else Compose's. */
private fun showByTray(message: TrayMessage, native: NativeTray?, compose: TrayState, scope: CoroutineScope, log: (String) -> Unit) {
    if (native == null) return compose.sendNotification(Notification(message.title, message.text))
    scope.launch(Dispatchers.IO) {
        try {
            native.show(message)
            log("the desktop was told of a document")
        } catch (e: Exception) {
            log("the desktop shows no messages: ${e.javaClass.simpleName}")
        }
    }
}

/**
 * Compose's icon in the tray, with the menu AWT draws: where the system has none of its own for the window
 * ([startNativeTray]). [kind] is `--tray-icon`.
 */
@Composable
private fun ApplicationScope.ComposeTray(kind: TrayIcon, state: TrayState, actions: TrayActions, onClick: () -> Unit) {
    val density = LocalDensity.current
    val texts = LocalTexts.current
    val systemDark = isSystemInDarkTheme()
    // the transparent symbol; in one colour it follows the desktop's theme, not --theme: white on a dark
    // desktop, ink on a light one
    val icon = remember {
        when (kind) {
            TrayIcon.MONO -> Brand.monochromeSymbol(density, dark = Brand.prefersDark(fallback = systemDark))
            TrayIcon.COLOR -> Brand.symbol(density)
        }
    }
    Tray(
        icon = icon,
        state = state,
        tooltip = "LingoSmash",
        onAction = onClick,
        menu = {
            for ((label, action) in trayMenu(actions, texts)) {
                if (label == null) Separator() else Item(label, onClick = action)
            }
        },
    )
}

/**
 * What the window shows: the screen that the engine's [state] calls for, and on every one of them, also while a
 * model downloads or when it could not start, the menu button (another model can be chosen there) and the
 * dialogs. [download] and [keep] are the answers to the question before a download: yes, or the model that is
 * already here instead of the one asked about.
 */
@Composable
private fun WindowContent(
    state: EngineState,
    model: TranslatorModel?,
    fit: Verdict?,
    menu: WindowMenu,
    updates: UpdateNotice,
    freeSpace: FreeSpace?,
    documents: Documents,
    download: () -> Unit,
    keep: (alternative: ModelChoice, asked: KnownModel) -> Unit,
) {
    val ready = state as? EngineState.Ready
    Box(Modifier.fillMaxSize()) {
        when {
            state is EngineState.Failed -> FailedScreen(state.message, openSettings = { menu.showSettings(SettingsPage.MODELS) })
            state is EngineState.AskDownload -> AskDownloadScreen(
                state.model,
                state.verdict,
                state.folder.toString(),
                alternative = state.alternative?.let { it.known?.title ?: it.file.fileName.toString() },
                download = download,
                keep = { state.alternative?.let { keep(it, state.model) } },
                chooseAnother = { menu.showSettings(SettingsPage.MODELS) },
            )

            state is EngineState.Downloading -> DownloadScreen(state.progress)
            ready == null || model == null -> LoadingScreen()
            else -> TranslatorScreen(
                model,
                status = "${ready.modelName}  ·  ${ready.device}",
                warning = LocalTexts.current.serverOutdated.takeIf { ready.serverOutdated },
                copy = ::copyToClipboard,
                paste = { clipboardText()?.let(WrappedLines::join) },
                glossary = menu.glossary.file,
                noTerms = ready.noTerms,
                note = FitAdvice.statusNote(fit?.takeIf { it.model == ready.known }, LocalTexts.current),
                showNote = menu::showCheck,
                update = updates.status,
                showUpdate = updates::statusClicked,
                documents = documents,
            )
        }
        MenuButton(menu, Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 10.dp), updates)
        // the dialogs the settings lead to come after them, and so lie over them
        SettingsDialog(
            menu, ready?.known, updates, serverModel = ready?.modelName?.takeUnless { menu.local },
            translator = model, formality = ready?.profile?.takesHints == true, noTerms = ready?.noTerms,
        )
        CheckDialog(menu, ready?.known)
        AboutDialog(menu)
        RemoveModelDialog(menu)
        FreeSpaceDialog(freeSpace)
        UpdateDialogs(updates, ::openInBrowser)
    }
}
