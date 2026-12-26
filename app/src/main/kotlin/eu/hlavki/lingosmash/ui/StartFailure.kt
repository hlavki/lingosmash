package eu.hlavki.lingosmash.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import eu.hlavki.lingosmash.ui.i18n.InterfaceLanguage
import eu.hlavki.lingosmash.ui.i18n.LocalTexts
import eu.hlavki.lingosmash.ui.i18n.WindowLanguage

/** A window that says why the program does not start, before there is an engine or a tray; returns when it is closed. */
internal fun showStartFailure(message: String) {
    val scale = desktopScale()
    val texts = WindowLanguage(chosen = WindowSettings().interfaceLanguage?.let(InterfaceLanguage::byCode)).texts
    application(exitProcessOnExit = false) {
        Window(
            onCloseRequest = ::exitApplication,
            title = "LingoSmash",
            state = rememberWindowState(size = DpSize(640.dp * scale, 360.dp * scale)),
        ) {
            CompositionLocalProvider(LocalTexts provides texts) {
                ScaledTheme(scale, dark = Brand.prefersDark(fallback = false)) { FailedScreen(message, openSettings = null) }
            }
        }
    }
}
