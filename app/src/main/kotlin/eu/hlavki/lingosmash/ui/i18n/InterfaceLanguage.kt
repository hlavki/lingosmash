package eu.hlavki.lingosmash.ui.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * The languages the window speaks: the website's (`site/src/i18n/languages.ts`), in its order, each with the name
 * it calls itself, as the setting lists them, and [code], the website's folder for it and what the window
 * remembers.
 */
enum class InterfaceLanguage(val code: String, val ownName: String, val texts: Texts) {
    ENGLISH("en", "English", English),
    FRENCH("fr", "Français", French),
    GERMAN("de", "Deutsch", German),
    SLOVAK("sk", "Slovenčina", Slovak),
    CZECH("cs", "Čeština", Czech),
    SWEDISH("sv", "Svenska", Swedish),
    DANISH("da", "Dansk", Danish),
    NORWEGIAN("no", "Norsk", Norwegian);

    companion object {
        /** The language of [code], or null for one the window does not speak. */
        fun byCode(code: String): InterfaceLanguage? = entries.firstOrNull { it.code == code }

        /**
         * The language for the system's [locale]: Norwegian for Bokmål, Nynorsk and plain "no", as the website
         * takes them; English for every language the window does not speak.
         */
        fun of(locale: Locale): InterfaceLanguage = when (locale.language) {
            "nb", "nn" -> NORWEGIAN
            else -> byCode(locale.language) ?: ENGLISH
        }
    }
}

/**
 * The language the window speaks: the one chosen in the settings, else the system's. State without drawing: the
 * settings change it, and the window, its dialogs, the popup and the tray's menu follow at once. Read from any
 * thread (the trays'), written on the window's.
 */
class WindowLanguage(
    /** The language chosen last; null is Default, the system's. */
    chosen: InterfaceLanguage? = null,
    /** The system's language, which Default follows: the language its user reads, not the one its numbers are in. */
    val system: InterfaceLanguage = InterfaceLanguage.of(Locale.getDefault(Locale.Category.DISPLAY)),
    /** Told when the user chooses another, to remember it; null is Default. */
    private val onChosen: (InterfaceLanguage?) -> Unit = {},
) {
    /** The language chosen in the settings; null is Default. */
    var chosen by mutableStateOf(chosen)
        private set

    /** The language the window speaks now. */
    val current: InterfaceLanguage get() = chosen ?: system

    val texts: Texts get() = current.texts

    fun choose(language: InterfaceLanguage?) {
        if (language == chosen) return
        chosen = language
        onChosen(language)
    }
}
