package eu.hlavki.lingosmash.ui.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.hlavki.lingosmash.Language
import eu.hlavki.lingosmash.Languages
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import java.util.Locale

/**
 * The languages the window speaks: the website's (`site/src/i18n/languages.ts`), in its order; each with the name it
 * calls itself, as the setting lists them, and [code], what the window remembers. It is also the language's folder on
 * the website, except for Chinese, which has its script in the code ("zh" alone would say neither) and `zh` as its folder.
 */
enum class InterfaceLanguage(val code: String, val ownName: String, val texts: Texts) {
    ENGLISH("en", "English", English),
    FRENCH("fr", "Français", French),
    GERMAN("de", "Deutsch", German),
    SLOVAK("sk", "Slovenčina", Slovak),
    CZECH("cs", "Čeština", Czech),
    SWEDISH("sv", "Svenska", Swedish),
    DANISH("da", "Dansk", Danish),
    NORWEGIAN("no", "Norsk", Norwegian),
    CHINESE_SIMPLIFIED("zh-Hans", "简体中文", ChineseSimplified),
    JAPANESE("ja", "日本語", Japanese),
    KOREAN("ko", "한국어", Korean);

    /**
     * The language as one to translate into, for its name in another language ([Texts.languageName]). Hy-MT3's
     * table has every language the window speaks; its Chinese is the simplified one, and named just Chinese.
     */
    val language: Language get() = Languages.HYMT3.resolve(code)

    /**
     * Whether a font of this computer has the letters the language is written in. The window brings no font, and
     * Skia draws a box for a letter that no font has. Asked are the letters of the name and of one sentence that lie
     * beyond the Latin, Greek and Cyrillic a desktop always has; for the other languages Skia is not asked at all.
     */
    fun hasFont(): Boolean = (ownName + texts.typeOrPaste).codePoints().filter { it >= FIRST_EAST_ASIAN }.allMatch { letter ->
        FontMgr.default.matchFamilyStyleCharacter(null, FontStyle.NORMAL, arrayOf(code), letter)?.use { true } ?: false
    }


    companion object {
        /** The language of [code], or null for one the window does not speak. */
        fun byCode(code: String): InterfaceLanguage? = entries.firstOrNull { it.code == code }

        /**
         * The language for the system's [locale]: Norwegian for Bokmål, Nynorsk and plain "no", as the website
         * takes them; English for every language the window does not speak. Traditional Chinese is one of those:
         * its readers get English, not the other script.
         */
        fun of(locale: Locale): InterfaceLanguage = when (locale.language) {
            "nb", "nn" -> NORWEGIAN
            "zh" -> if (isTraditional(locale)) ENGLISH else CHINESE_SIMPLIFIED
            else -> byCode(locale.language) ?: ENGLISH
        }

        /** Whether a Chinese [locale] is written in the traditional script: as it says, else as its region writes. */
        private fun isTraditional(locale: Locale): Boolean =
            if (locale.script.isEmpty()) locale.country in setOf("TW", "HK", "MO") else locale.script == "Hant"

        /** Where Unicode's East Asian scripts begin (the CJK radicals; Hangul's syllables come later). */
        private const val FIRST_EAST_ASIAN = 0x2E80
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
    /** The system's language: the language its user reads, not the one its numbers are in. */
    system: InterfaceLanguage = InterfaceLanguage.of(Locale.getDefault(Locale.Category.DISPLAY)),
    /** Told when the user chooses another, to remember it; null is Default. */
    private val onChosen: (InterfaceLanguage?) -> Unit = {},
    /** Whether this computer can draw a language: one it cannot is neither offered nor spoken. */
    private val hasFont: (InterfaceLanguage) -> Boolean = { true },
) {
    /** What Default follows: the system's language, or English where this computer has no font for it. */
    val system: InterfaceLanguage = if (hasFont(system)) system else InterfaceLanguage.ENGLISH

    /** The languages the settings offer. Looked for once: a font installed meanwhile counts from the next start. */
    val offered: List<InterfaceLanguage> by lazy { InterfaceLanguage.entries.filter(hasFont) }

    /** The languages left out of [offered], which the settings name: this computer has no font for them. */
    val withoutFont: List<InterfaceLanguage> get() = InterfaceLanguage.entries - offered.toSet()

    /** The language chosen in the settings; null is Default, also for one chosen before whose font is gone. */
    var chosen by mutableStateOf(chosen?.takeIf(hasFont))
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
