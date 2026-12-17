package eu.hlavki.lingosmash.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.DefaultWindowExceptionHandlerFactory
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowExceptionHandler
import androidx.compose.ui.window.WindowExceptionHandlerFactory
import androidx.compose.ui.window.application
import androidx.compose.ui.window.isTraySupported
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import picocli.CommandLine
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import eu.hlavki.lingosmash.describe
import eu.hlavki.lingosmash.Options.Companion.countsArePositive
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.NativeLog
import eu.hlavki.lingosmash.Installer
import eu.hlavki.lingosmash.UpdateCheck
import eu.hlavki.lingosmash.Updates
import eu.hlavki.lingosmash.updateKeys
import eu.hlavki.lingosmash.updateSource
import eu.hlavki.lingosmash.version
import java.io.IOException
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlin.system.exitProcess

@Command(
    name = "lingosmash-ui",
    description = ["The translator as a window with an icon in the system tray. The model stays loaded while it runs."],
    sortOptions = false,
    usageHelpWidth = 110,
)
class UiOptions {
    @Option(
        names = ["--smoke-test"], paramLabel = "FILE",
        description = ["start, translate a test sentence when the model is ready, write the result to FILE and exit (0, or 1 on a failure)"],
    )
    var smokeTest: java.nio.file.Path? = null

    @Option(names = ["--clipboard"], description = ["translate what is in the clipboard; with a window already running, in that one"])
    var clipboard = false

    @Option(names = ["--hidden"], description = ["start with the icon in the tray only"])
    var hidden = false

    @Option(names = ["--quit"], description = ["end the window that is running"])
    var quit = false

    @Option(names = ["--no-double-copy"], description = ["do not watch the clipboard for Ctrl+C+C (the same text copied twice)"])
    var noDoubleCopy = false

    /** For the builds: the smoke test also copies a text twice and wants Ctrl+C+C to notice it. */
    @Option(names = ["--smoke-test-double-copy"], hidden = true)
    var smokeTestDoubleCopy = false

    /** For the builds: the smoke test also starts the system's own tray and clicks its icon. */
    @Option(names = ["--smoke-test-tray"], hidden = true)
    var smokeTestTray = false

    // An update's hops (Installer.kt), between one version and the next: not for people.
    @Option(names = ["--install-update"], hidden = true)
    var installUpdate: java.nio.file.Path? = null

    @Option(names = ["--old-app"], hidden = true)
    var oldApp: java.nio.file.Path? = null

    @Option(names = ["--wait-for-pid"], hidden = true)
    var waitForPid: Long? = null

    @Option(names = ["--update-done"], hidden = true)
    var updateDone: java.nio.file.Path? = null

    @Option(names = ["--update-installer"], hidden = true)
    var updateInstaller: Long? = null

    @Option(names = ["--update-failed"], hidden = true)
    var updateFailed: String? = null

    /** Updates the distribution it runs from to what -Dlingosmash.updates.url offers, and writes the outcome to FILE. */
    @Option(names = ["--smoke-test-update"], paramLabel = "FILE", hidden = true)
    var smokeTestUpdate: java.nio.file.Path? = null

    @Option(
        names = ["-m", "--model"], paramLabel = "MODEL",
        description = ["hymt3-7b (the default), hymt3-1.8b, translategemma-4b or translategemma-12b, downloaded on first use; or a GGUF file"],
    )
    var model: String? = null

    @Option(
        names = ["--server"], paramLabel = "URL",
        description = [
            "translate with the model of a llama-server (llama.cpp's) at URL, e.g. http://host:8080",
            "(default: \$LINGOSMASH_SERVER when no --model is given; its API key in \$LINGOSMASH_SERVER_KEY)",
        ],
    )
    var server: String? = null

    @Option(names = ["--no-check"], description = ["download the model even when the check finds it too big or too slow here"])
    var noCheck = false

    @Option(
        names = ["--lib-dir"],
        paramLabel = "DIR",
        description = ["directory with the llama.cpp libraries (default: \$LLAMA_LIB_DIR, else native/lib)"]
    )
    var libDir: String? = null

    @Option(names = ["--threads"], paramLabel = "N", description = ["CPU threads (default: min(8, available processors))"])
    var threads: Int = minOf(8, Runtime.getRuntime().availableProcessors())

    @Option(names = ["--ctx"], paramLabel = "N", description = ["context size in tokens (default: 4096)"])
    var contextSize: Int = 4096

    @Option(names = ["--cpu"], description = ["use the CPU even when a GPU backend is installed"])
    var cpuOnly = false

    @Option(
        names = ["--scale"], paramLabel = "FACTOR",
        description = ["draw the window this much larger (default: the desktop's scale, from Xft.dpi on Linux)"],
    )
    var scale: Float? = null

    @Option(
        names = ["--theme"], paramLabel = "THEME",
        description = ["light, dark, or system (the default: the desktop's choice, on Linux from its settings portal)"],
    )
    var theme: Theme = Theme.SYSTEM

    @Option(
        names = ["--tray-icon"], paramLabel = "KIND",
        description = ["color (the default: the symbol in the brand's colours) or mono (in one colour: white on a dark panel, ink on a light one)"],
    )
    var trayIcon: TrayIcon = TrayIcon.COLOR

    @Option(names = ["-v", "--verbose"], description = ["say on standard error what happens, and show llama.cpp's own log"])
    var verbose = false

    @Option(names = ["-h", "--help"], usageHelp = true, description = ["print this help and exit"])
    var help = false
}

@OptIn(ExperimentalComposeUiApi::class) // LocalWindowExceptionHandlerFactory
fun main(args: Array<String>) {
    // A native image (the experimental native window) has no java.home, and AWT's fonts look there for their
    // configuration: the executable's folder will do, AWT then asks fontconfig.
    if (System.getProperty("java.home") == null) {
        ProcessHandle.current().info().command().ifPresent { System.setProperty("java.home", java.nio.file.Path.of(it).parent.toString()) }
    }
    // A user without an entry in /etc/passwd (a container) has the home "?"; the JVM then takes $HOME, a native
    // image does not, and Skia's library loader unpacks itself there.
    if (System.getProperty("user.home").let { it == null || it == "?" }) {
        System.getenv("HOME")?.let { System.setProperty("user.home", it) }
    }
    val options = UiOptions()
    val commandLine = CommandLine(options).countsArePositive().setCaseInsensitiveEnumValuesAllowed(true)
    try {
        commandLine.parseArgs(*args)
    } catch (e: CommandLine.ParameterException) {
        System.err.println("lingosmash-ui: ${e.message} (see --help)")
        exitProcess(2)
    }
    if (options.help) {
        commandLine.usage(System.out)
        return
    }
    // hop 2 of an update: this is the new version, started from where it was unpacked, and the old one is ending
    options.installUpdate?.let { staged ->
        val old = options.oldApp
        val pid = options.waitForPid
        if (old == null || pid == null) {
            System.err.println("lingosmash-ui: --install-update needs --old-app and --wait-for-pid")
            exitProcess(2)
        }
        exitProcess(Installer.install(staged, old, pid, log = { System.err.println("lingosmash-ui: $it") }))
    }
    options.smokeTestUpdate?.let { exitProcess(smokeTestUpdate(it)) }
    // the end of an update's smoke test: the old version again, told why the update failed
    smokeUpdateResult()?.let { result ->
        options.updateFailed?.let { why ->
            java.nio.file.Files.writeString(result, "failed: $why\n")
            exitProcess(1)
        }
    }
    val server = try {
        LlamaServer.urlOf(options.server, options.model)?.also(LlamaServer::parse)
    } catch (e: Failure) {
        System.err.println("lingosmash-ui: ${e.message} (see --help)")
        exitProcess(e.exitCode)
    }

    // A window that is already running takes the request, and this start is done; else this start becomes the
    // window (a smoke test is a window of its own and does neither).
    val request = if (options.quit) "quit" else if (options.clipboard) "clipboard" else "show"
    val instance = if (options.smokeTest == null) SingleInstance() else null
    try {
        if (instance != null && (instance.handOver(request) || options.quit)) return
    } catch (e: Failure) {
        System.err.println("lingosmash-ui: ${e.message}")
        exitProcess(e.exitCode)
    } catch (e: IOException) {
        System.err.println("lingosmash-ui: ${describe(e)}")
        exitProcess(1)
    }

    NativeLog.verbose = options.verbose
    fun log(message: String) {
        if (options.verbose) System.err.println("lingosmash-ui: $message")
    }

    // What the window is asked to do from outside: by later starts of the program and by the clipboard.
    // A smoke test is a window of its own: it neither takes the socket of a running window nor the clipboard.
    val requests = Channel<Request>(Channel.UNLIMITED)
    instance?.run {
        listen { word ->
            requests.trySend(
                when (word) {
                    "clipboard" -> Request.Clipboard; "quit" -> Request.Quit; else -> Request.Show
                }
            )
        }
    }
    if (options.clipboard) requests.trySend(Request.Clipboard)
    // the smoke test watches when asked to: it copies a text twice and wants the popup to come up
    var doubleCopyWatching = false
    if (!options.noDoubleCopy && (options.smokeTest == null || options.smokeTestDoubleCopy)) {
        val watching = watchForDoubleCopy { requests.trySend(Request.Translate(it)) }
        doubleCopyWatching = watching
        log(if (watching) "watching the clipboard for Ctrl+C+C" else "no Ctrl+C+C: on Linux that needs a Wayland session and wl-paste")
    }

    val scale = options.scale ?: desktopScale()
    log("window scale: $scale")

    // The model chosen in the window's menu, the last time: when neither --model nor $LINGOSMASH_MODEL names
    // one and no llama-server is used (a smoke test takes the model it is given, or the default).
    val settings = WindowSettings()
    val remembered =
        if (server == null && options.model == null && System.getenv("LINGOSMASH_MODEL").isNullOrEmpty() && options.smokeTest == null) {
            settings.model
        } else {
            null
        }
    remembered?.let { log("the model chosen last: ${it.id}") }
    // files of earlier versions whose replacement is there are not used any more
    if (options.smokeTest == null) {
        eu.hlavki.lingosmash.ModelStore.removeReplaced(Locations.modelsDir())
            .forEach { log("removed $it, an earlier version, no longer used") }
    }
    // updates: only a distribution updates itself, and only where it can write
    val updatesActive = options.smokeTest == null &&
            (System.getProperty("jpackage.app-path") != null || System.getProperty("lingosmash.updates.url") != null)
    val appPath = System.getProperty("jpackage.app-path")?.let { java.nio.file.Path.of(it) }
    val installation = appPath?.let { Installer.locate(it) }
    val updateObstacle = when {
        installation != null -> Installer.obstacle(installation)
        else -> "it is no distribution of LingoSmash"
    }
    updateObstacle?.let { log("updates cannot be installed here: $it") }
    val startChoice = Locations.model(options.model ?: remembered?.id)
    // The models folder is looked at once, at the start, for models it could do without: only when the window
    // uses one of the catalog's own models, not a llama-server's, a file of the user's, or in a smoke test.
    val inUse = startChoice.known.takeIf { server == null && options.smokeTest == null }
    val engine = TranslationEngine(
        Locations.libDir(options.libDir), startChoice, options.cpuOnly, options.threads,
        options.contextSize, server, LlamaServer.keyOf(), checkFirst = !options.noCheck,
        askBeforeDownload = options.smokeTest == null,
    )
    // the form of address chosen last in the settings
    if (options.smokeTest == null) engine.formality = settings.formality

    // The popup of Ctrl+C+C, seen from outside the composition: by the smoke test
    val popupShows = java.util.concurrent.atomic.AtomicInteger()
    val popupWindow = java.util.concurrent.atomic.AtomicReference<java.awt.Window?>()
    // what Ctrl+C+C shows, as chosen last in the settings (a smoke test: the popup)
    val doubleCopyPopup = if (options.smokeTest == null) settings.doubleCopyPopup else true
    // the target language chosen last, for the window and the popup (a smoke test: the system's)
    val rememberedTarget = if (options.smokeTest == null) settings.targetLanguage else null

    // The tray of the system's own, with a menu the system draws (Linux, Windows), else Compose's below. Not in
    // a smoke test unless asked for: the icon would come and go on the desktop of whoever runs it.
    val trayClicks = java.util.concurrent.atomic.AtomicInteger()
    val trayActions = TrayActions(
        open = {
            trayClicks.incrementAndGet()
            requests.trySend(Request.Show)
        },
        translateClipboard = { requests.trySend(Request.Clipboard) },
        quit = { requests.trySend(Request.Quit) },
        checkForUpdates = if (updatesActive) ({ requests.trySend(Request.CheckForUpdates) }) else null,
    )
    val nativeTray = if (options.smokeTest == null || options.smokeTestTray) {
        val windows = System.getProperty("os.name").startsWith("Windows")
        // AWT first: on Windows it sets how the process scales for the display, which the tray's menu follows
        if (windows) java.awt.Toolkit.getDefaultToolkit()
        val kind = options.trayIcon
        // the panel's colour matters only to the icon in one colour
        val panelDark = when {
            kind == TrayIcon.COLOR -> false
            windows -> WindowsTray.taskbarIsDark()
            else -> Brand.prefersDark(fallback = false)
        }
        startNativeTray(kind, panelDark, trayActions, ::log)
    } else {
        null
    }
    if (nativeTray != null) log("tray: the system's own")

    options.smokeTest?.let { file ->
        val doubleCopy = if (options.smokeTestDoubleCopy) ({ checkDoubleCopy(doubleCopyWatching, popupShows, popupWindow) }) else null
        val tray = if (options.smokeTestTray) ({ checkTray(nativeTray, trayClicks) }) else null
        smokeTest(engine, file, ::log, listOfNotNull(doubleCopy, tray))
    }

    application {
        // the brand's app tile for the window and the task bar, the transparent symbol for the tray
        val density = LocalDensity.current
        val windowIcon = remember { Brand.appIcon(density) }
        val systemDark = isSystemInDarkTheme()
        val dark = remember {
            when (options.theme) {
                Theme.LIGHT -> false
                Theme.DARK -> true
                Theme.SYSTEM -> Brand.prefersDark(fallback = systemDark)
            }
        }
        // the panel follows the desktop's theme, not --theme: white on a dark desktop, ink on a light one
        val trayIcon = remember {
            when (options.trayIcon) {
                TrayIcon.MONO -> Brand.monochromeSymbol(density, dark = Brand.prefersDark(fallback = systemDark))
                TrayIcon.COLOR -> Brand.symbol(density)
            }
        }
        val scope = rememberCoroutineScope()
        val state by engine.state.collectAsState()
        val fit by engine.fit.collectAsState()
        val model = remember(state) {
            (state as? EngineState.Ready)?.let {
                log("ready: ${it.modelName}, ${it.device}")
                TranslatorModel(
                    engine, it.profile.languages, it.profile.needsSource, scope, log = ::log,
                    remembered = rememberedTarget,
                    onTargetChosen = { language -> if (options.smokeTest == null) settings.targetLanguage = language.code },
                    rememberedSecond = if (options.smokeTest == null) settings.secondLanguage else null,
                    onSecondChosen = { language -> if (options.smokeTest == null) settings.secondLanguage = language.code },
                )
            }
        }
        // the model a switch in the settings replaced: the new one takes over its text and languages
        val previous = remember { arrayOfNulls<TranslatorModel>(1) }
        // the offer to free space, when the models folder has something to free that the user did not keep before
        var freeSpace by remember { mutableStateOf<FreeSpace?>(null) }
        LaunchedEffect(Unit) {
            if (inUse == null) return@LaunchedEffect
            val dir = Locations.modelsDir()
            val items =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { eu.hlavki.lingosmash.ModelStore.freeable(dir, inUse) }
            val kept = settings.keptFiles
            if (items.any { it.file.fileName.toString() !in kept }) {
                log("could free: ${items.joinToString { "${it.file.fileName} (${it.bytes} bytes)" }}")
                freeSpace = FreeSpace(
                    items, scope,
                    remove = { chosen ->
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            eu.hlavki.lingosmash.ModelStore.free(
                                chosen,
                                dir
                            )
                        }
                            .also { log("freed $it bytes: ${chosen.joinToString { item -> item.file.fileName.toString() }}") }
                    },
                    keep = { left -> settings.keptFiles = left.map { it.file.fileName.toString() }.toSet() },
                )
            }
        }
        // New versions: only in a distribution (its launcher sets jpackage.app-path) or with a test's own server.
        val updates = remember {
            val current = eu.hlavki.lingosmash.Version.parse(version())
            UpdateNotice(
                scope, current, settings,
                active = updatesActive,
                check = {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        eu.hlavki.lingosmash.Updates.check(
                            current!!,
                            eu.hlavki.lingosmash.updateSource(),
                            eu.hlavki.lingosmash.updateKeys()
                        )
                    }
                },
                log = ::log,
                open = ::openInBrowser,
                install = if (installation != null && updateObstacle == null && appPath != null) {
                    { available, progress ->
                        val command = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            Installer.stage(
                                available.release, available.asset!!, eu.hlavki.lingosmash.updateSource(), Locations.updatesDir(),
                                appPath, ProcessHandle.current().pid(), progress,
                            )
                        }
                        log("handing over to ${available.release.version}: $command")
                        try {
                            Installer.startDetached(command)
                        } catch (e: IOException) {
                            throw Failure("cannot start the new version: ${describe(e)}")
                        }
                        requests.trySend(Request.Quit)
                    }
                } else {
                    null
                },
                obstacle = updateObstacle,
                updatedTo = if (options.updateDone != null) current else null,
                failedBefore = options.updateFailed,
            )
        }
        // hop 3 of an update: this is the new version, installed; it tells the installer that it came up, and
        // then removes the old version and the download. At a usual start: what an interrupted update left.
        LaunchedEffect(Unit) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val done = options.updateDone
                if (done != null) {
                    delay(1_000)
                    Installer.finish(done, options.updateInstaller, installation, ::log)
                    log("updated to ${version()}")
                    smokeUpdateResult()?.let { result ->
                        java.nio.file.Files.writeString(result, "ok: updated to ${version()}\n")
                        requests.trySend(Request.Quit)
                    }
                } else if (updatesActive && installation != null && options.smokeTest == null) {
                    Installer.sweep(installation, Locations.updatesDir(), ::log)
                }
            }
        }
        LaunchedEffect(Unit) { updates.watch() }
        // the question whether to look for new versions: once the translator is ready, after the offer to free space
        LaunchedEffect(Unit) {
            engine.state.first { it is EngineState.Ready }
            androidx.compose.runtime.snapshotFlow { freeSpace?.shown == true }.first { !it }
            delay(1_500)
            updates.askIfNeeded()
        }
        // for the settings' callbacks, which are made once: the model of the latest composition
        val modelNow by rememberUpdatedState(model)
        val menu = remember {
            WindowMenu(
                scope, engine.local, engine::models, engine::check,
                choose = { known ->
                    log("model chosen in the settings: ${known.id}")
                    settings.model = known
                    engine.use(Locations.model(known.id))
                },
                version = version(),
                doubleCopyPopup = doubleCopyPopup,
                removeModel = engine::removeModel,
                formality = engine.formality,
                onFormality = { choice ->
                    log("addresses the reader: ${choice?.id ?: "as the model chooses"}")
                    engine.formality = choice
                    if (options.smokeTest == null) settings.formality = choice
                    modelNow?.retranslate()
                },
                onDoubleCopyPopup = { popup ->
                    log("Ctrl+C+C opens ${if (popup) "the popup" else "the window"}")
                    if (options.smokeTest == null) settings.doubleCopyPopup = popup
                },
            )
        }

        var visible by remember { mutableStateOf(!options.hidden) }
        var raised by remember { mutableStateOf(0) } // counts the times the window was asked for

        fun show() {
            visible = true
            raised++
        }

        // The requests below are handled from the start, also during the first download: they read the model
        // of the latest composition, and a text that comes before the model waits for it.
        val currentModel by rememberUpdatedState(model)
        var pending by remember { mutableStateOf<String?>(null) }

        fun translate(copied: String) {
            show()
            // copied text: its lines wrapped by a PDF or a terminal joined (as Pot does it)
            val text = eu.hlavki.lingosmash.WrappedLines.join(copied)
            val ready = currentModel
            if (ready != null) {
                pending = null // older than this text: it must not take over when the model's effect runs
                ready.replace(text)
            } else {
                pending = text
            }
        }

        // the popup of Ctrl+C+C: the same model, so the window shows the same text when it is opened
        var popupVisible by remember { mutableStateOf(false) }

        fun translateInPopup(copied: String) {
            val text = eu.hlavki.lingosmash.WrappedLines.join(copied)
            popupWindow.get()?.let { it.location = popupLocation(it.size) }
            popupVisible = true
            popupShows.incrementAndGet()
            val ready = currentModel
            if (ready != null) {
                pending = null
                ready.replace(text)
            } else {
                pending = text
            }
        }

        fun translateClipboard() {
            show()
            // a moment for the window to get the focus: under Wayland, only then can it read the clipboard
            scope.launch {
                delay(200)
                val text = clipboardText()
                log("clipboard: ${text?.length ?: "no"} characters")
                text?.let(::translate)
            }
        }

        fun quit() {
            // the icon goes first: on Windows one left behind stays until the mouse passes over it
            nativeTray?.close()
            engine.close()
            // the libraries are unloaded at exit: not while the engine thread is still inside them
            engine.awaitClosed(5)
            exitApplication()
        }

        // what later starts of the program and Ctrl+C+C ask for
        LaunchedEffect(Unit) {
            for (request in requests) {
                when (request) {
                    Request.Show -> show()
                    Request.Clipboard -> translateClipboard()
                    Request.CheckForUpdates -> {
                        // what the check found is said in the window
                        show()
                        updates.checkNow()
                    }

                    Request.Quit -> quit()
                    is Request.Translate -> if (menu.doubleCopyPopup) translateInPopup(request.text) else translate(request.text)
                }
                log("request: ${request::class.simpleName}")
            }
        }

        // a text that came before the model, translated once the model is there; after a switch of models,
        // the text of the one before
        LaunchedEffect(model) {
            val ready = model ?: return@LaunchedEffect
            previous[0]?.let(ready::takeOver)
            previous[0] = ready
            pending?.let { ready.replace(it) }
            pending = null
        }
        LaunchedEffect(fit) {
            fit?.let {
                log(
                    "fit of ${it.model.id} here: ${it.fit}${
                        it.tokensPerSecond?.let { speed ->
                            ", about %.0f tokens/s".format(
                                java.util.Locale.ROOT,
                                speed
                            )
                        } ?: ""
                    }")
            }
        }

        // with the system's own tray there is no second one
        val trayShown = nativeTray != null || isTraySupported
        if (nativeTray == null && isTraySupported) {
            Tray(
                icon = trayIcon,
                tooltip = "LingoSmash",
                onAction = ::show,
                menu = {
                    for ((label, action) in trayMenu(trayActions)) {
                        if (label == null) Separator() else Item(label, onClick = action)
                    }
                },
            )
        }

        Window(
            // with a tray icon the window only hides: the model stays loaded
            onCloseRequest = { if (trayShown) visible = false else quit() },
            visible = visible,
            title = "LingoSmash",
            icon = windowIcon,
            state = rememberWindowState(size = DpSize(980.dp * scale, 560.dp * scale)),
            onKeyEvent = { event ->
                (trayShown && event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) visible = false }
            },
        ) {
            LaunchedEffect(raised) {
                if (raised > 0) {
                    // "always on top" for a moment: a window that is open but covered comes up as well
                    window.isAlwaysOnTop = true
                    window.toFront()
                    window.requestFocus()
                    window.isAlwaysOnTop = false
                }
            }
            // Everything in the window drawn [scale] times larger (see desktopScale()), and every error
            // reported on standard error as well as in Compose's own dialog.
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density * scale, base.fontScale),
                LocalWindowExceptionHandlerFactory provides LoggingExceptionHandlerFactory,
            ) {
                TranslatorTheme(dark) {
                    // The window is a composition of its own: when the model is ready it can be drawn before
                    // `model` above has been made for the new state. For that frame it shows the loading screen.
                    val ready = state as? EngineState.Ready
                    Box(Modifier.fillMaxSize()) {
                        when {
                            state is EngineState.Failed -> FailedScreen((state as EngineState.Failed).message)
                            state is EngineState.AskDownload -> (state as EngineState.AskDownload).let { ask ->
                                val alternative = ask.alternative
                                AskDownloadScreen(
                                    ask.model,
                                    ask.verdict,
                                    ask.folder.toString(),
                                    alternative = alternative?.let { it.known?.title ?: it.file.fileName.toString() },
                                    download = engine::download,
                                    keep = {
                                        if (alternative != null) {
                                            log("keeps ${alternative.file.fileName} instead of downloading ${ask.model.id}")
                                            alternative.known?.let { if (options.smokeTest == null) settings.model = it }
                                            engine.use(alternative)
                                        }
                                    },
                                    chooseAnother = { menu.showSettings(SettingsPage.MODELS) },
                                )
                            }

                            state is EngineState.Downloading -> DownloadScreen((state as EngineState.Downloading).progress)
                            ready == null || model == null -> LoadingScreen()
                            else -> TranslatorScreen(
                                model,
                                status = "${ready.modelName}  ·  ${ready.device}",
                                copy = ::copyToClipboard,
                                paste = { clipboardText()?.let(eu.hlavki.lingosmash.WrappedLines::join) },
                                note = FitAdvice.statusNote(fit?.takeIf { it.model == ready.known }),
                                showNote = menu::showCheck,
                                update = updates.status,
                                showUpdate = updates::statusClicked,
                            )
                        }
                        // on every screen, also while a model downloads or when it could not start: another
                        // model can be chosen there
                        MenuButton(menu, Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 10.dp), updates)
                        // the dialogs the settings lead to come after them, and so lie over them
                        SettingsDialog(
                            menu, ready?.known, updates,
                            translator = model, formality = ready?.profile?.takesHints == true,
                        )
                        CheckDialog(menu, ready?.known)
                        AboutDialog(menu)
                        RemoveModelDialog(menu)
                        FreeSpaceDialog(freeSpace)
                        UpdateDialogs(updates, ::openInBrowser)
                    }
                }
            }
        }

        // The popup: borderless, above the other windows, a tool window (no button in the taskbar), made once and
        // shown when Ctrl+C+C asks. It goes when it loses the focus, with Esc, Copy, or its close button.
        Window(
            visible = popupVisible,
            onPreviewKeyEvent = { false },
            onKeyEvent = { event ->
                (event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) popupVisible = false }
            },
            create = {
                androidx.compose.ui.awt.ComposeWindow().apply {
                    type = java.awt.Window.Type.UTILITY
                    isUndecorated = true
                    isAlwaysOnTop = true
                    isResizable = true
                    title = "LingoSmash"
                    iconImage = null
                    // as the user left it, else 440 x 270 at the desktop's scale
                    val (width, height) = (if (options.smokeTest == null) settings.popupSize else null)
                        ?: ((440 * scale).toInt() to (270 * scale).toInt())
                    size = java.awt.Dimension(width, height)
                    // no narrower than its top bar: both languages and the close button
                    minimumSize = java.awt.Dimension((360 * scale).toInt(), (180 * scale).toInt())
                    addWindowFocusListener(object : java.awt.event.WindowAdapter() {
                        override fun windowLostFocus(e: java.awt.event.WindowEvent) {
                            popupVisible = false
                        }
                    })
                    popupWindow.set(this)
                }
            },
            dispose = { it.dispose() },
        ) {
            LaunchedEffect(popupVisible) {
                if (popupVisible) {
                    roundWindowsCorners(window.windowHandle)
                    window.toFront()
                    window.requestFocus()
                    log("popup at ${window.x},${window.y}, ${window.width}x${window.height}")
                } else if (popupShows.get() > 0 && options.smokeTest == null) {
                    // its size, for the next time
                    settings.popupSize = window.width to window.height
                }
            }
            // A drag comes in pixels of the canvas; the window is placed in the window system's units, which
            // on a display that scales (Windows at 150 %) are larger.
            fun scaleOf(w: java.awt.Window) = w.graphicsConfiguration?.defaultTransform?.scaleX ?: 1.0
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density * scale, base.fontScale),
                LocalWindowExceptionHandlerFactory provides LoggingExceptionHandlerFactory,
            ) {
                TranslatorTheme(dark) {
                    TranslationPopup(
                        model,
                        copy = ::copyToClipboard,
                        openWindow = {
                            popupVisible = false
                            show()
                        },
                        close = { popupVisible = false },
                        move = { dx, dy ->
                            val s = scaleOf(window)
                            window.setLocation(window.x + (dx / s).toInt(), window.y + (dy / s).toInt())
                        },
                        resize = { dx, dy ->
                            val s = scaleOf(window)
                            window.setSize(
                                maxOf(window.minimumSize.width, window.width + (dx / s).toInt()),
                                maxOf(window.minimumSize.height, window.height + (dy / s).toInt()),
                            )
                        },
                    )
                }
            }
        }
    }
    exitProcess(0)
}

/** Errors the window reported, for --smoke-test. */
private val windowErrors = java.util.concurrent.atomic.AtomicInteger()

/**
 * `--smoke-test FILE`: when the engine is ready, translates a test sentence through it, lets the window draw for
 * two seconds, writes "ok: <translation>" or "failed: <why>" to [file] and ends the program (0 or 1). It runs
 * on a thread of its own, beside the window: the window must come up and draw without errors as well.
 */
private fun smokeTest(engine: TranslationEngine, file: java.nio.file.Path, log: (String) -> Unit, checks: List<() -> String?>) =
    kotlin.concurrent.thread(isDaemon = true, name = "smoke-test") {
        val outcome = kotlinx.coroutines.runBlocking {
            when (val state = engine.state.first { it is EngineState.Ready || it is EngineState.Failed }) {
                is EngineState.Ready -> try {
                    val english = state.profile.languages.resolve("en")
                    val source = if (state.profile.needsSource) state.profile.languages.resolve("sk") else null
                    "ok: " + engine.translate("Dobrý deň, ako sa máte?", source, english) {}.text
                } catch (e: Exception) {
                    "failed: $e"
                }

                else -> "failed: ${(state as EngineState.Failed).message}"
            }
        }
        Thread.sleep(2_000)
        // The tray's menu is AWT's, drawn with AWT's fonts: they must work too (in a native image they need care).
        val fonts = try {
            val width = java.awt.Canvas().getFontMetrics(java.awt.Font(java.awt.Font.DIALOG, java.awt.Font.PLAIN, 12))
                .stringWidth("Translate clipboard")
            if (width > 0) null else "AWT's fonts measure the menu's text as empty"
        } catch (e: Throwable) {
            "AWT's fonts, for the tray's menu: $e"
        }
        // what the build asked for besides: Ctrl+C+C, the tray
        val checkFailure = if (outcome.startsWith("ok: ")) checks.firstNotNullOfOrNull { it() } else null
        val result = when {
            !outcome.startsWith("ok: ") -> outcome
            windowErrors.get() > 0 -> "failed: the window reported an error"
            fonts != null -> "failed: $fonts"
            checkFailure != null -> "failed: $checkFailure"
            else -> outcome
        }
        if (checks.isNotEmpty() && checkFailure == null) log("smoke test: ${checks.size} further check(s) passed")
        java.nio.file.Files.writeString(file, result + "\n")
        log("smoke test: $result")
        exitProcess(if (result.startsWith("ok: ")) 0 else 1)
    }

/**
 * `--smoke-test-double-copy`: copies a text twice, 300 ms apart, as two presses of Ctrl+C do, and waits for the
 * popup to come up with it. Null when it did, else what went wrong.
 */
private fun checkDoubleCopy(
    watching: Boolean,
    popupShows: java.util.concurrent.atomic.AtomicInteger,
    popupWindow: java.util.concurrent.atomic.AtomicReference<java.awt.Window?>,
): String? {
    if (!watching) return "Ctrl+C+C: the clipboard cannot be watched here"
    val before = popupShows.get()
    val text = "LingoSmash checks Ctrl+C+C ${System.nanoTime()}"
    copyToClipboard(text)
    Thread.sleep(300)
    copyToClipboard(text)
    repeat(50) {
        if (popupShows.get() > before && popupWindow.get()?.isShowing == true) return null
        Thread.sleep(100)
    }
    return if (popupShows.get() > before) "Ctrl+C+C: the popup did not come up" else "Ctrl+C+C: two copies of the same text were not noticed"
}

/** `--smoke-test-tray`: the system's own tray is there, and a click on its icon reaches the window. */
private fun checkTray(tray: NativeTray?, clicks: java.util.concurrent.atomic.AtomicInteger): String? {
    tray ?: return "the tray: there is no tray of the system's own (${nativeTrayFailure ?: "not started"})"
    val before = clicks.get()
    tray.simulateClick()
    repeat(50) {
        if (clicks.get() > before) return null
        Thread.sleep(100)
    }
    return "the tray: a click on the icon did not reach the window"
}

/** Compose shows an error in the window in a dialog; this prints it on standard error first. */
@OptIn(ExperimentalComposeUiApi::class)
private object LoggingExceptionHandlerFactory : WindowExceptionHandlerFactory {
    override fun exceptionHandler(window: java.awt.Window) = WindowExceptionHandler { throwable ->
        windowErrors.incrementAndGet()
        System.err.println("lingosmash-ui: error in the window:")
        throwable.printStackTrace()
        DefaultWindowExceptionHandlerFactory.exceptionHandler(window).onException(throwable)
    }
}

private sealed interface Request {
    data object Show : Request
    data object Clipboard : Request
    data object Quit : Request

    /** The tray's "Check for updates…". */
    data object CheckForUpdates : Request

    /** A text copied twice in a row. */
    class Translate(val text: String) : Request
}

private fun clipboardText(): String? = try {
    Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String
} catch (_: Exception) {
    null // empty, or not text
}

private fun copyToClipboard(text: String) {
    Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
}

/** The window's colours: `--theme`. */
enum class Theme { LIGHT, DARK, SYSTEM }

/** The tray's icon: `--tray-icon`. */
enum class TrayIcon { MONO, COLOR }

/** With --smoke-test-update the file for its outcome, which the versions of the update hand on to each other. */
private fun smokeUpdateResult(): java.nio.file.Path? =
    System.getenv("LINGOSMASH_SMOKE_UPDATE")?.takeIf { it.isNotEmpty() }?.let { java.nio.file.Path.of(it) }

/**
 * `--smoke-test-update FILE`: hop 1 without a window. Asks -Dlingosmash.updates.url for a newer version, stages
 * it and hands over to it; the new version writes `ok: ...` to FILE once it runs installed (or the old one,
 * started again, `failed: ...`).
 */
private fun smokeTestUpdate(result: java.nio.file.Path): Int {
    fun fail(why: String): Int {
        System.err.println("lingosmash-ui: update smoke test: $why")
        java.nio.file.Files.writeString(result, "failed: $why\n")
        return 1
    }
    return try {
        java.nio.file.Files.deleteIfExists(result)
        val app =
            System.getProperty("jpackage.app-path")?.let { java.nio.file.Path.of(it) } ?: return fail("not started from a distribution")
        val installation = Installer.locate(app) ?: return fail("$app is in no installation")
        Installer.obstacle(installation)?.let { return fail(it) }
        val current = eu.hlavki.lingosmash.Version.parse(version()) ?: return fail("this build has no version")
        val found = Updates.check(current, updateSource(), updateKeys())
        if (found !is UpdateCheck.Available) return fail("no newer version: $found")
        val asset = found.asset ?: return fail("no build for ${Updates.platform()}")
        val command = Installer.stage(found.release, asset, updateSource(), Locations.updatesDir(), app, ProcessHandle.current().pid())
        System.err.println("lingosmash-ui: update smoke test: handing over: $command")
        Installer.startDetached(command, mapOf("LINGOSMASH_SMOKE_UPDATE" to result.toAbsolutePath().toString()))
        0
    } catch (e: Failure) {
        fail(e.message ?: "failed")
    } catch (e: IOException) {
        fail(describe(e))
    }
}
