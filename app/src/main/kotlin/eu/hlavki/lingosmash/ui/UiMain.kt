package eu.hlavki.lingosmash.ui

import androidx.compose.ui.window.application
import eu.hlavki.lingosmash.Failure
import eu.hlavki.lingosmash.LingoSmashServer
import eu.hlavki.lingosmash.LlamaServer
import eu.hlavki.lingosmash.Locations
import eu.hlavki.lingosmash.ManagedSettings
import eu.hlavki.lingosmash.ModelChoice
import eu.hlavki.lingosmash.ModelStore
import eu.hlavki.lingosmash.NativeLog
import eu.hlavki.lingosmash.Options.Companion.countsArePositive
import eu.hlavki.lingosmash.describe
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.Texts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import picocli.CommandLine
import java.awt.Toolkit
import java.io.IOException
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess

/**
 * `lingosmash-ui`: the translator as a window with an icon in the system tray. Most starts become that window;
 * the others end before there is one: `--help`, a step of an update, and a start that finds a window already
 * running, which hands it its request.
 */
fun main(args: Array<String>) {
    completeSystemProperties()
    val options = parseOptions(args) ?: return
    val managed = managedSettings(options)
    runUpdateStep(options, managed)?.let { exitProcess(it) }
    val server = serverOf(options, managed)
    // a window that started this one in its place is still ending
    options.waitForPid?.let(::waitForEnd)

    // A window that is already running takes the request, and this start is done; else this start becomes the
    // window (a smoke test is a window of its own and does neither).
    val instance = if (options.isSmokeTest) null else SingleInstance()
    if (instance != null && handedOver(instance, options)) return

    exitProcess(runWindow(options, managed, server, instance))
}

/** What a native image (the experimental native window) does not set as the JVM does. */
private fun completeSystemProperties() {
    // A native image has no java.home, and AWT's fonts look there for their configuration: the executable's
    // folder will do, AWT then asks fontconfig.
    if (System.getProperty("java.home") == null) {
        ProcessHandle.current().info().command().ifPresent { System.setProperty("java.home", Path.of(it).parent.toString()) }
    }
    // A user without an entry in /etc/passwd (a container) has the home "?"; the JVM then takes $HOME, a native
    // image does not, and Skia's library loader unpacks itself there.
    if (System.getProperty("user.home").let { it == null || it == "?" }) {
        System.getenv("HOME")?.let { System.setProperty("user.home", it) }
    }
}

/** The command line as options; null after `--help`, which it prints. A wrong command line ends the program (2). */
private fun parseOptions(args: Array<String>): UiOptions? {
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
        return null
    }
    return options
}

/**
 * What the organisation has set for this computer. What cannot be understood ends the program, after a window with the
 * reason: started from the desktop, nobody would see standard error. A test and a step of an update show none.
 */
private fun managedSettings(options: UiOptions): ManagedSettings = try {
    ManagedSettings.ofThisComputer()
} catch (e: Failure) {
    System.err.println("lingosmash-ui: ${e.message}")
    if (!options.isSmokeTest && options.smokeTestUpdate == null && options.installUpdate == null) showLastWindow(e.message.orEmpty())
    exitProcess(e.exitCode)
}

/**
 * The address of the server to translate with (the one [managed] sets, else `--server`, else `$LINGOSMASH_SERVER` when no
 * model is named): a llama-server's, or a LingoSmash server's (`grpc://`); null: the model is loaded here. One that is no
 * such address ends the program, and so does a model where none may run.
 */
private fun serverOf(options: UiOptions, managed: ManagedSettings): ServerAddress? = try {
    if (managed.replaces(options.server)) System.err.println("lingosmash-ui: warning: your organisation has set the server; --server is ignored")
    managed.serverUrl(options.server, options.model)?.let { url ->
        if (LingoSmashServer.isNamedBy(url)) LingoSmashServer.parse(url) else LlamaServer.parse(url)
        ServerAddress(url, LlamaServer.keyOf())
    }
} catch (e: Failure) {
    System.err.println("lingosmash-ui: ${e.message} (see --help)")
    exitProcess(e.exitCode)
}

/** A server to translate with, and its API key where it wants one. */
internal class ServerAddress(val url: String, val key: String?)

/**
 * The server the window starts with: [given] by the organisation, the command line or the environment, else the one the
 * settings chose last ([memory]). The organisation's server gets the key the user typed for it in the settings, unless
 * the environment has one.
 */
internal fun startServer(given: ServerAddress?, options: UiOptions, managed: ManagedSettings, memory: WindowSettings?): ServerAddress? = when {
    given == null -> rememberedServer(options, memory)
    given.key == null && given.url == managed.server -> ServerAddress(given.url, memory?.keyOf(given.url))
    else -> given
}

/** Whether the command line or the environment names a model for this start. */
private fun namesModel(options: UiOptions): Boolean = options.model != null || !System.getenv("LINGOSMASH_MODEL").isNullOrEmpty()

/** The server the settings chose last, or null: this computer translates, or [options] name a model for this start. */
private fun rememberedServer(options: UiOptions, memory: WindowSettings?): ServerAddress? =
    memory?.takeIf { it.serverInUse && !namesModel(options) }?.let { chosen -> chosen.server?.let { ServerAddress(it, chosen.serverKey) } }

/**
 * Whether this start is done: a window that is already running took its request, or it was `--quit` and there
 * is none to end. False when this process is the window now. A window that does not answer ends the program.
 */
private fun handedOver(instance: SingleInstance, options: UiOptions): Boolean = try {
    instance.handOver(wordFor(options)) || options.quit
} catch (e: Failure) {
    System.err.println("lingosmash-ui: ${e.message}")
    exitProcess(e.exitCode)
} catch (e: IOException) {
    System.err.println("lingosmash-ui: ${describe(e)}")
    exitProcess(1)
}

/** The word this start hands to the window that is running ([SingleInstance]). */
private fun wordFor(options: UiOptions): String = if (options.quit) "quit" else if (options.clipboard) "clipboard" else "show"

/** What the word of a later start asks the window for. */
private fun requestOf(word: String): Request = when (word) {
    "clipboard" -> Request.Clipboard
    "quit" -> Request.Quit
    else -> Request.Show
}

/**
 * This start is the window: starts what the window is made of (the requests it answers, the engine with its
 * model, the tray) and draws it until it is quit. A smoke test takes the model it is given and the defaults,
 * and neither the socket of a running window ([instance] is null) nor, unless it asks, the clipboard and the tray.
 * Returns the exit code.
 */
private fun runWindow(options: UiOptions, managed: ManagedSettings, givenServer: ServerAddress?, instance: SingleInstance?): Int {
    NativeLog.verbose = options.verbose
    fun log(message: String) {
        if (options.verbose) System.err.println("lingosmash-ui: $message")
    }

    // what the window is asked to do from outside: by later starts of the program, the clipboard and the tray
    val requests = Channel<Request>(Channel.UNLIMITED)
    instance?.listen { word -> requests.trySend(requestOf(word)) }
    if (options.clipboard) requests.trySend(Request.Clipboard)

    val scale = options.scale ?: desktopScale()
    log("window scale: $scale")

    val settings = WindowSettings()
    val memory = settings.takeIf { !options.isSmokeTest }
    val language = windowLanguage(memory, ::log)
    val selfUpdate = SelfUpdate(options, managed, ::log, quit = { requests.trySend(Request.Quit) })

    managed.summary?.let { log("set by the organisation: $it") }
    // first of all that is done: without a licence the program removes no file and watches no clipboard
    val licence = try {
        managed.askForLicence(LlamaServer.keyOf() ?: memory?.keyOf(managed.server))
    } catch (e: Failure) {
        System.err.println("lingosmash-ui: ${e.message}")
        if (!options.isSmokeTest) showLastWindow(e.message.orEmpty())
        return e.exitCode
    }
    val watchingDoubleCopy = watchDoubleCopy(options, requests, ::log)
    // files of earlier versions whose replacement is there are not used any more
    if (!options.isSmokeTest) {
        ModelStore.removeReplaced(Locations.modelsDir()).forEach { log("removed $it, an earlier version, no longer used") }
    }
    val server = startServer(givenServer, options, managed, memory)
    val startChoice = startChoice(options, server, memory, ::log)
    val engine = TranslationEngine(
        libDir = Locations.libDir(options.libDir),
        choice = startChoice,
        managed = managed,
        cpuOnly = options.cpuOnly,
        threads = options.threads,
        contextSize = options.contextSize,
        server = server?.url,
        serverKey = server?.key,
        checkFirst = !options.noCheck,
        askBeforeDownload = !options.isSmokeTest,
    )
    // the form of address and the glossary chosen last in the settings
    memory?.let {
        engine.formality = it.formality
        engine.glossary = it.glossary
    }

    val popupFrame = PopupFrame()
    val trayClicks = AtomicInteger()
    val trayActions = trayActions(requests, trayClicks, checksForUpdates = selfUpdate.active)
    val nativeTray = startSystemTray(options, trayActions, texts = { language.texts }, ::log)

    options.smokeTest?.let { file ->
        val checks = buildList<() -> String?> {
            if (options.smokeTestDoubleCopy) add { checkDoubleCopy(watchingDoubleCopy, popupFrame) }
            if (options.smokeTestTray) add { checkTray(nativeTray, trayClicks) }
        }
        smokeTest(engine, file, ::log, checks)
    }

    // what the window says once it is gone, and whether that is a failure
    var last: Pair<String, Boolean>? = null
    application(exitProcessOnExit = false) {
        TranslatorApp(
            options = options,
            managed = managed,
            engine = engine,
            requests = requests,
            settings = settings,
            memory = memory,
            selfUpdate = selfUpdate,
            language = language,
            server = server,
            licence = licence,
            // The models folder is looked at once, at the start, for models it could do without: only when the
            // window uses one of the catalog's own models, not a llama-server's or a file of the user's, and when what
            // is removed can be downloaded again.
            inUse = startChoice.known.takeIf { server == null && !options.isSmokeTest && managed.modelDownloads },
            nativeTray = nativeTray,
            trayActions = trayActions,
            popupFrame = popupFrame,
            scale = scale,
            end = { message, isFailure ->
                last = message to isFailure
                requests.trySend(Request.Quit)
            },
            log = ::log,
        )
    }
    val (message, isFailure) = last ?: return 0
    System.err.println("lingosmash-ui: $message")
    if (!options.isSmokeTest) showLastWindow(message, isFailure)
    return if (isFailure) 1 else 0
}

/**
 * The language the window speaks: the one chosen last in the settings ([memory]; a smoke test has none), else the
 * system's; one this computer has no font for is not spoken. A later choice is remembered.
 */
private fun windowLanguage(memory: WindowSettings?, log: (String) -> Unit): WindowLanguage {
    val language = WindowLanguage(
        chosen = memory?.interfaceLanguage?.let(InterfaceLanguage::byCode),
        onChosen = { chosen ->
            log("interface language chosen: ${chosen?.code ?: "the system's"}")
            memory?.interfaceLanguage = chosen?.code
        },
        hasFont = InterfaceLanguage::hasFont,
    )
    log("interface language: ${language.current.code}${if (language.chosen == null) ", the system's" else ""}")
    return language
}

/**
 * The model the window starts with: `--model`, else `$LINGOSMASH_MODEL`, else the one chosen in the window's menu
 * the last time ([memory]; a smoke test has none), else the default. With a llama-server ([server]) the model is
 * the server's, and what was chosen last is not looked at.
 */
private fun startChoice(options: UiOptions, server: ServerAddress?, memory: WindowSettings?, log: (String) -> Unit): ModelChoice {
    val isGiven = server != null || namesModel(options)
    val chosenLast = if (isGiven) null else memory?.model
    chosenLast?.let { log("the model chosen last: ${it.id}") }
    return Locations.model(options.model ?: chosenLast?.id)
}

/**
 * Ctrl+C+C: watches the clipboard for a text that is copied twice, which becomes a request. Returns whether it
 * watches: not with `--no-double-copy`, not where the clipboard cannot be watched, and in a smoke test only when
 * the test asks, which then copies a text twice itself and wants the popup to come up.
 */
private fun watchDoubleCopy(options: UiOptions, requests: SendChannel<Request>, log: (String) -> Unit): Boolean {
    if (options.noDoubleCopy || (options.isSmokeTest && !options.smokeTestDoubleCopy)) return false
    val watching = watchForDoubleCopy { requests.trySend(Request.Translate(it)) }
    log(if (watching) "watching the clipboard for Ctrl+C+C" else "no Ctrl+C+C: on Linux that needs wl-paste under Wayland, libXfixes under X11")
    return watching
}

/**
 * The tray's menu and a click on its icon, as requests to the window. [clicks] counts the clicks on the icon,
 * for the smoke test.
 */
private fun trayActions(requests: SendChannel<Request>, clicks: AtomicInteger, checksForUpdates: Boolean) = TrayActions(
    open = {
        clicks.incrementAndGet()
        requests.trySend(Request.Show)
    },
    translateClipboard = { requests.trySend(Request.Clipboard) },
    quit = { requests.trySend(Request.Quit) },
    checkForUpdates = if (checksForUpdates) ({ requests.trySend(Request.CheckForUpdates) }) else null,
)

/**
 * The tray of the system's own, with a menu the system draws (Linux, Windows); null where there is none, and
 * Compose's tray takes its place. Not in a smoke test unless it asks: the icon would come and go on the desktop
 * of whoever runs it.
 */
private fun startSystemTray(options: UiOptions, actions: TrayActions, texts: () -> Texts, log: (String) -> Unit): NativeTray? {
    if (options.isSmokeTest && !options.smokeTestTray) return null
    val windows = System.getProperty("os.name").startsWith("Windows")
    // AWT first: on Windows it sets how the process scales for the display, which the tray's menu follows
    if (windows) Toolkit.getDefaultToolkit()
    val kind = options.trayIcon
    // the panel's colour matters only to the icon in one colour
    val panelDark = when {
        kind == TrayIcon.COLOR -> false
        windows -> WindowsTray.taskbarIsDark()
        else -> Brand.prefersDark(fallback = false)
    }
    return startNativeTray(kind, panelDark, actions, texts, log)?.also { log("tray: the system's own") }
}
