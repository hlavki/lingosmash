package eu.hlavki.lingosmash.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import eu.hlavki.lingosmash.Language
import java.util.Locale

/**
 * Every text of the window, its dialogs, the popup and the tray's menu, in one language ([InterfaceLanguage]).
 * [English] is the source, as `site/src/i18n/en.ts` is the website's, and every other language implements the
 * same members: a text missing in one does not compile. A text with something in it is a function, so that each
 * language words the whole sentence, in its own order and with its own plurals.
 *
 * Not here: what the window passes on from the code it shares with the command line (a Failure's message, a
 * device's name, the labels of the files it could free). It stays English.
 */
interface Texts {
    /** Between a number's whole part and its fraction: a point in English. */
    val decimalSeparator: Char

    /** What ends a sentence: a full-width stop in Chinese and Japanese, which has the space after it within itself. */
    val fullStop: Char get() = '.'

    /**
     * The name of a language to translate from or into, as it stands in a sentence: "nemčina" in Slovak. English
     * takes the model's own name.
     */
    fun languageName(language: Language): String = language.name

    // sizes and speeds
    fun gigabytes(bytes: Long): String = "${decimal(bytes / 1e9)} GB"
    fun gibibytes(bytes: Long): String = "${decimal(bytes / GIB)} GiB"
    fun megabytesPerSecond(bytesPerSecond: Double): String = "${decimal(bytesPerSecond / 1e6, digits = 0)} MB/s"
    fun tokensPerSecond(perSecond: Double, digits: Int = 0): String
    fun seconds(seconds: Double): String = "${decimal(seconds)} s"

    // the model, before the translator: loading, the first download, a failure
    val loadingModel: String
    fun checkingModel(model: String): String
    fun downloadingModel(model: String): String
    fun checked(percent: Long): String
    fun downloaded(done: Long, total: Long, bytesPerSecond: Double): String
    fun keptForLaterStarts(licence: String): String
    fun askDownload(model: String): String
    fun aboutDownload(size: String, licence: String, folder: String): String
    fun download(size: String): String
    fun keepUsing(model: String): String
    val chooseAnotherModel: String
    val cannotStart: String

    // the translator
    val typeOrPaste: String
    val paste: String
    val clear: String
    fun characters(count: Int): String
    val copy: String
    val swapLanguages: String
    val detectLanguage: String
    fun detected(language: String): String
    val noLanguageMatches: String
    val search: String
    /** The note of a translation that went into [second] because the text already was in [target]. */
    fun alreadyIn(target: String, second: String): String
    val cutShort: String
    /** Under a translation: the [time] it took and its [speed], and [cutShort] where it is not [complete]. */
    fun timeAndSpeed(time: String, speed: String, complete: Boolean): String = "$time, $speed" + if (complete) "" else " ($cutShort)"
    fun unexpectedError(message: String): String
    /** A note one can click for more: the status line's. */
    fun details(note: String): String

    // the documents
    /** The button that asks for one, beside Paste. */
    val chooseDocument: String
    /** Over the window while a file is held above it. */
    val dropDocument: String
    val waiting: String
    /** After [translating]: how many of a document's texts are done. */
    fun doneOf(done: Int, total: Int): String
    val stop: String
    fun savedAs(name: String): String
    /** After [savedAs]: the translation of a PDF is a document with its text and without its pictures and layout. */
    val textOnly: String
    fun formattingLost(paragraphs: Int): String
    fun notWhollyTranslated(paragraphs: Int): String
    val open: String
    val showInFolder: String
    /** Of a document, in the desktop's message about it. */
    val notTranslated: String
    val tryAgain: String
    fun takeOffList(name: String): String

    // the menu, the check of this computer, About
    val menu: String
    val settingsItem: String
    val checkForUpdatesItem: String
    val aboutItem: String
    val close: String
    val thisComputer: String
    val measuring: String
    val computerNotMeasured: String
    val processor: String
    fun threads(cpu: String, cores: Int): String
    val memory: String
    fun memoryFree(total: String, free: String): String
    val graphics: String
    val noUsableGraphics: String
    val graphicsUnknown: String
    fun graphicsCard(name: String, integrated: Boolean): String
    val disk: String
    val freeSpaceUnknown: String
    fun freeForModels(size: String): String
    fun onDevice(device: String): String
    val descriptor: String
    val licence: String
    fun sourceCode(url: String): String
    val builtOn: String

    // how a model fits this computer
    fun runsWellHere(tokensPerSecond: Double?): String
    fun slowHere(tokensPerSecond: Double?): String
    fun tooSlow(tokensPerSecond: Double?): String
    val needsMoreMemory: String
    val noDiskSpace: String
    /** How much memory or disk space a model that has too little of it needs. */
    fun needed(size: String): String
    fun slowOnThisComputer(tokensPerSecond: Double?): String
    val tooBigForMemory: String
    val serverRunsModel: String
    fun alsoRunsWellHere(model: String): String
    fun bestRunsWell(model: String, chooseIt: Boolean): String
    fun runsWell(model: String, chooseIt: Boolean): String
    fun betterButSlow(model: String): String
    val modelsRunSlowly: String
    val computerTooSmall: String
    /** Another computer translating for this one, both offline: where the models run slowly here, or not at all. */
    val elsewhere: String

    // the settings
    val settings: String
    val general: String
    val models: String
    val interfaceLanguage: String
    /** The interface language that follows the system's: the first entry of the setting's list. */
    val systemDefault: String
    /** The setting's line under its name: Default is the system's language, [language] (in its own name). */
    fun followsSystem(language: String): String
    /**
     * Under [followsSystem], why the setting's list lacks [languages]: this computer has no font for them. They are
     * named in the window's language, as their own letters could not be drawn; the names come as [languageName] has
     * them, so a language that would inflect them puts them after a colon.
     */
    fun noFontFor(languages: String): String
    val formOfAddress: String
    val formOfAddressExample: String
    val modelsChoice: String
    val formal: String
    val informal: String
    val glossary: String
    /** Under the setting's name while there is none: what its file has on a line. */
    val glossaryExplained: String
    val chooseFile: String
    /** What the cross beside the glossary's file does: the file itself stays. */
    fun stopUsing(name: String): String
    /** In the status line. */
    fun glossaryInUse(name: String): String
    val glossaryNotForModel: String
    val glossaryNotForServer: String
    fun textAlreadyIn(language: String): String
    val goesIntoThisLanguage: String
    val doubleCopyOpens: String
    val copyTwice: String
    val aPopup: String
    val thisWindow: String
    /** Whether the translation of a document has the original in it. */
    val keepOriginal: String
    val originalAbove: String
    val lookDaily: String
    val asksGitHubDaily: String
    /** In place of the switch where the organisation has set the one version that is looked for. */
    fun onlyVersion(version: String): String
    /** Under a setting an administrator has set for this computer: it is shown and cannot be changed. */
    val setByOrganisation: String
    /** Over the settings where the organisation's licence is over on [day]: what it has set stays in force. */
    fun licenceRanOut(organisation: String, day: String): String
    /** There as well, while the licence is good through [day]. */
    fun licensedTo(organisation: String, day: String): String
    val licenceUnchecked: String
    /** The last words of a window that cannot start itself again. */
    val settingsChanged: String
    val translateWith: String
    val aServer: String
    val serverAddress: String
    val serverKey: String
    val connect: String
    val connecting: String
    /** The server in use has answered; [model] is what it runs. */
    fun connectedTo(model: String): String
    val noServerAddress: String
    val serverNotReached: String
    /** Under the server's form: where the text goes, and which addresses protect it on the way. */
    val serverGetsText: String
    val serverOutdated: String
    val checkingComputer: String
    fun onThisComputer(size: String): String
    val checkThisComputer: String
    fun downloadOf(size: String): String
    /** In place of [downloadOf] where the organisation has set that models are not downloaded. */
    val notDownloadedHere: String
    val asksForSource: String
    fun remove(size: String): String

    // removing a model, freeing space
    val removeItem: String
    val keepIt: String
    fun removeQuestion(model: String): String
    fun removeExplained(freed: String, size: String): String
    fun removed(model: String, freed: String): String
    val notRemoved: String
    val keepThem: String
    fun freeQuestion(size: String): String
    val freeExplained: String

    // the popup
    val translating: String
    val openInWindow: String
    val resize: String

    // new versions
    fun updateFailed(why: String): String
    fun stillThisVersion(current: String): String
    fun available(version: String, current: String): String
    val noBuildHere: String
    fun cannotUpdateItself(obstacle: String): String
    fun latestVersion(current: String): String
    /** In place of [latestVersion] where the organisation has set [version]. */
    fun versionIsSet(version: String, current: String): String
    fun checkFailed(message: String): String
    val noVersionToCompare: String
    val lookingForUpdate: String
    val noUpdateFound: String
    fun cannotInstallHere(version: String): String
    fun checkingUpdate(version: String, percent: Long): String
    fun downloadingUpdate(version: String, percent: Long): String
    val restarting: String
    fun updateTo(version: String): String
    fun versionAvailable(version: String): String
    fun updatedTo(version: String): String
    fun alsoOnItsPage(version: String): String
    val checkDaily: String
    val no: String
    val lookForNewVersions: String
    val lookQuestion: String
    val updateAndRestart: String
    val openDownloadPage: String
    val notNow: String
    val updates: String

    // the tray's menu
    val openTranslator: String
    val translateClipboard: String
    val quit: String
}

private const val GIB = 1024.0 * 1024 * 1024

/**
 * [value] with [digits] decimals and the language's [Texts.decimalSeparator]: `1.3` in English, `1,3` in Slovak.
 * Not through the JDK's locale data: the runtime of a distribution is linked without it, and would write `1.3`.
 */
fun Texts.decimal(value: Double, digits: Int = 1): String =
    "%.${digits}f".format(Locale.ROOT, value).replace('.', decimalSeparator)

/** [text], which has no full stop of its own, as a sentence. */
fun Texts.sentence(text: String): String = "$text$fullStop"

/** The [sentences] one after another, without those that are null: a space between them only where the language has one. */
fun Texts.sentences(vararg sentences: String?): String =
    sentences.filterNotNull().joinToString(if (fullStop == '.') " " else "")

/**
 * The name of [language] as it stands alone, in a list or on a button: its first letter a capital, as the languages
 * that write their names small in a sentence ("nemčina") write them in a menu ("Nemčina").
 */
fun Texts.languageTitle(language: Language): String = languageName(language).replaceFirstChar { it.titlecase(Locale.ROOT) }

/** The texts the window speaks in, for the composables; English where nothing provides them (the tests). */
val LocalTexts = staticCompositionLocalOf<Texts> { English }
