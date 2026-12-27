package eu.hlavki.lingosmash.ui

import picocli.CommandLine.Command
import picocli.CommandLine.Option
import java.nio.file.Path

/**
 * The command line of `lingosmash-ui`, as picocli fills it in. The hidden options are not for people: the builds'
 * smoke tests, and what the versions of an update tell each other.
 */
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
    var smokeTest: Path? = null

    /** Whether this start is a smoke test: a window of its own, which takes no socket and remembers nothing. */
    val isSmokeTest: Boolean get() = smokeTest != null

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

    /** For the builds: the smoke test also starts the system's own tray, has it show a message and clicks its icon. */
    @Option(names = ["--smoke-test-tray"], hidden = true)
    var smokeTestTray = false

    // An update's hops (Installer.kt), between one version and the next: not for people.
    @Option(names = ["--install-update"], hidden = true)
    var installUpdate: Path? = null

    @Option(names = ["--old-app"], hidden = true)
    var oldApp: Path? = null

    /** Also without the others: a window that starts itself again, once the one before has ended. */
    @Option(names = ["--wait-for-pid"], hidden = true)
    var waitForPid: Long? = null

    @Option(names = ["--update-done"], hidden = true)
    var updateDone: Path? = null

    @Option(names = ["--update-installer"], hidden = true)
    var updateInstaller: Long? = null

    @Option(names = ["--update-failed"], hidden = true)
    var updateFailed: String? = null

    /** Updates the distribution it runs from to what -Dlingosmash.updates.url offers, and writes the outcome to FILE. */
    @Option(names = ["--smoke-test-update"], paramLabel = "FILE", hidden = true)
    var smokeTestUpdate: Path? = null

    @Option(
        names = ["-m", "--model"], paramLabel = "MODEL",
        description = ["hymt3-7b (the default), hymt3-1.8b, translategemma-4b or translategemma-12b, downloaded on first use; or a GGUF file"],
    )
    var model: String? = null

    @Option(
        names = ["--server"], paramLabel = "URL",
        description = [
            "translate with the model of a server: a llama-server (llama.cpp's) at http://host:8080, or a LingoSmash",
            "server at grpc://host:8070",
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

/** The window's colours: `--theme`. */
enum class Theme { LIGHT, DARK, SYSTEM }

/** The tray's icon: `--tray-icon`. */
enum class TrayIcon { MONO, COLOR }
