package eu.hlavki.lingosmash.ui

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.awt.Canvas
import java.awt.Font
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.system.exitProcess

/**
 * `--smoke-test FILE`: when the engine is ready, translates a test sentence through it, lets the window draw for
 * two seconds, writes "ok: <translation>" or "failed: <why>" to [file] and ends the program (0 or 1). It runs
 * on a thread of its own, beside the window: the window must come up and draw without errors as well.
 * [checks] are what the build asked for besides (Ctrl+C+C, the tray): each returns null, or what went wrong.
 */
internal fun smokeTest(engine: TranslationEngine, file: Path, log: (String) -> Unit, checks: List<() -> String?>) =
    thread(isDaemon = true, name = "smoke-test") {
        val outcome = translateTestSentence(engine)
        Thread.sleep(2_000)
        val fonts = awtFontsFailure()
        val checkFailure = if (outcome.startsWith("ok: ")) checks.firstNotNullOfOrNull { it() } else null
        val result = when {
            !outcome.startsWith("ok: ") -> outcome
            windowErrors.get() > 0 -> "failed: the window reported an error"
            fonts != null -> "failed: $fonts"
            checkFailure != null -> "failed: $checkFailure"
            else -> outcome
        }
        if (checks.isNotEmpty() && checkFailure == null) log("smoke test: ${checks.size} further check(s) passed")
        Files.writeString(file, result + "\n")
        log("smoke test: $result")
        // As on Quit: the popup may still be translating, and the exit unloads llama.cpp under its threads.
        engine.close()
        engine.awaitClosed(5)
        exitProcess(if (result.startsWith("ok: ")) 0 else 1)
    }

/** Waits for the engine and translates a Slovak sentence into English: "ok: <translation>", or "failed: <why>". */
private fun translateTestSentence(engine: TranslationEngine): String = runBlocking {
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

/**
 * The tray's menu is AWT's, drawn with AWT's fonts: they must work too (in a native image they need care).
 * Null when they measure a text, else what went wrong.
 */
private fun awtFontsFailure(): String? = try {
    val width = Canvas().getFontMetrics(Font(Font.DIALOG, Font.PLAIN, 12)).stringWidth("Translate clipboard")
    if (width > 0) null else "AWT's fonts measure the menu's text as empty"
} catch (e: Throwable) {
    "AWT's fonts, for the tray's menu: $e"
}

/**
 * `--smoke-test-double-copy`: copies a text twice, 300 ms apart, as two presses of Ctrl+C do, and waits for the
 * popup to come up with it. Null when it did, else what went wrong.
 */
internal fun checkDoubleCopy(watching: Boolean, popup: PopupFrame): String? {
    if (!watching) return "Ctrl+C+C: the clipboard cannot be watched here"
    val before = popup.shows.get()
    val text = "LingoSmash checks Ctrl+C+C ${System.nanoTime()}"
    copyToClipboard(text)
    Thread.sleep(300)
    copyToClipboard(text)
    repeat(50) {
        if (popup.shows.get() > before && popup.window.get()?.isShowing == true) return null
        Thread.sleep(100)
    }
    return if (popup.shows.get() > before) "Ctrl+C+C: the popup did not come up" else "Ctrl+C+C: two copies of the same text were not noticed"
}

/** `--smoke-test-tray`: the system's own tray is there, shows a message, and a click on its icon reaches the window. */
internal fun checkTray(tray: NativeTray?, clicks: AtomicInteger): String? {
    tray ?: return "the tray: there is no tray of the system's own (${nativeTrayFailure ?: "not started"})"
    try {
        tray.show(TrayMessage("LingoSmash", "A message by the tray"))
    } catch (e: Exception) {
        return "the tray: no message (${e.message})"
    }
    val before = clicks.get()
    tray.simulateClick()
    repeat(50) {
        if (clicks.get() > before) return null
        Thread.sleep(100)
    }
    return "the tray: a click on the icon did not reach the window"
}
