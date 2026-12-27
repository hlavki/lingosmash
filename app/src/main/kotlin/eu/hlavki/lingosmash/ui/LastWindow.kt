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

/**
 * A window with the last thing the program says, where there is no other window, engine or tray: why it does not start
 * ([isFailure]), or what is to be done. Returns when it is closed.
 */
internal fun showLastWindow(message: String, isFailure: Boolean = true) {
    val scale = desktopScale()
    val texts = WindowLanguage(chosen = WindowSettings().interfaceLanguage?.let(InterfaceLanguage::byCode)).texts
    application(exitProcessOnExit = false) {
        Window(
            onCloseRequest = ::exitApplication,
            title = "LingoSmash",
            state = rememberWindowState(size = DpSize(640.dp * scale, 360.dp * scale)),
        ) {
            CompositionLocalProvider(LocalTexts provides texts) {
                ScaledTheme(scale, dark = Brand.prefersDark(fallback = false)) { LastScreen(message, isFailure) }
            }
        }
    }
}
