package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in German, addressing the user as the website does (du). */
object German : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("de")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { "$it ${if (it == "1") "Token" else "Tokens"}/s" }

    override val loadingModel = "Modell wird geladen…"
    override fun checkingModel(model: String) = "$model wird geprüft"
    override fun downloadingModel(model: String) = "$model wird heruntergeladen"
    override fun checked(percent: Long) = "$percent % geprüft"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} von ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Das passiert nur einmal: Das Modell ($licence) bleibt für jeden weiteren Start."
    override fun askDownload(model: String) = "$model herunterladen?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash übersetzt mit einem Modell, das auf diesem Computer läuft. Es wird einmal heruntergeladen: $size von " +
                "Hugging Face (Lizenz $licence), nach $folder. Danach braucht das Übersetzen kein Internet."
    override fun download(size: String) = "$size herunterladen"
    override fun keepUsing(model: String) = "Weiter $model nutzen"
    override val chooseAnotherModel = "Anderes Modell wählen"
    override val cannotStart = "Der Übersetzer kann nicht starten"

    override val typeOrPaste = "Text zum Übersetzen eingeben oder einfügen"
    override val paste = "Einfügen"
    override val clear = "Leeren"
    override fun characters(count: Int) = "$count Zeichen"
    override val copy = "Kopieren"
    override val swapLanguages = "Sprachen tauschen"
    override val detectLanguage = "Sprache erkennen"
    override fun detected(language: String) = "$language · erkannt"
    override val noLanguageMatches = "Keine Sprache passt"
    override val search = "Suchen"
    override fun alreadyIn(target: String, second: String) = "Schon $target, daher $second"
    override val cutShort = "am Token-Limit abgeschnitten"
    override fun unexpectedError(message: String) = "unerwarteter Fehler: $message"
    override fun details(note: String) = "$note (Details)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Ein .docx-, .odt- oder .pdf-Dokument hier ablegen, um es zu übersetzen"
    override val waiting = "Wartet"
    override fun doneOf(done: Int, total: Int) = "$done von $total"
    override val stop = "Abbrechen"
    override fun savedAs(name: String) = "Gespeichert als $name, neben dem Original"
    override val textOnly = "nur der Text, ohne Bilder und Layout"
    override fun formattingLost(paragraphs: Int) =
        "Formatierung in $paragraphs ${if (paragraphs == 1) "Absatz" else "Absätzen"} verloren"
    override fun notWhollyTranslated(paragraphs: Int) =
        "$paragraphs ${if (paragraphs == 1) "Absatz ist" else "Absätze sind"} nicht vollständig übersetzt"
    override val open = "Öffnen"
    override val showInFolder = "Im Ordner anzeigen"
    override val notTranslated = "Konnte nicht übersetzt werden. Das Fenster zeigt den Grund."
    override val tryAgain = "Erneut versuchen"
    override fun takeOffList(name: String) = "$name aus der Liste entfernen"

    override val menu = "Menü"
    override val settingsItem = "Einstellungen…"
    override val checkForUpdatesItem = "Nach Updates suchen…"
    override val aboutItem = "Über LingoSmash"
    override val close = "Schließen"
    override val thisComputer = "Dieser Computer"
    override val measuring = "Arbeitsspeicher, Festplatte und Geschwindigkeit werden gemessen…"
    override val computerNotMeasured = "Die Prüfung konnte diesen Computer nicht messen."
    override val processor = "Prozessor"
    override fun threads(cpu: String, cores: Int) = "$cpu, $cores Threads"
    override val memory = "Arbeitsspeicher"
    override fun memoryFree(total: String, free: String) = "$total, jetzt $free frei"
    override val graphics = "Grafik"
    override val noUsableGraphics = "keine, die llama.cpp nutzen kann"
    override val graphicsUnknown = "unbekannt (llama.cpp ist nicht geladen)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integriert" else "mit eigenem Speicher"}"
    override val disk = "Festplatte"
    override val freeSpaceUnknown = "freier Platz unbekannt"
    override fun freeForModels(size: String) = "$size frei für die Modelle"
    override fun onDevice(device: String) = "auf $device"
    override val descriptor = "Übersetzen am Desktop, ohne Umwege"
    override val licence = "Freie Software unter der GNU Affero General Public License, Version 3 oder später."
    override fun sourceCode(url: String) = "Quellcode: $url"
    override val builtOn =
        "Basiert auf llama.cpp (MIT). Modelle: Hy-MT3 von Tencent (Apache-2.0), TranslateGemma von Google (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Läuft hier gut" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Hier langsam" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "Zu langsam für diesen Computer" + about(tokensPerSecond)
    override val needsMoreMemory = "Braucht mehr Arbeitsspeicher, als dieser Computer hat"
    override val noDiskSpace = "Nicht genug freier Speicherplatz dafür"
    override fun needed(size: String) = "$size nötig"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Langsam auf diesem Computer" + about(tokensPerSecond)
    override val tooBigForMemory = "Zu groß für den Arbeitsspeicher dieses Computers"
    override val serverRunsModel = "Das Modell läuft auf dem Server: Dieser Computer schickt ihm nur den Text."
    override fun alsoRunsWellHere(model: String) = "$model würde auch auf diesem Computer gut laufen."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, das beste der Modelle, läuft hier gut${if (chooseIt) ": Wähle es in den Einstellungen" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model läuft hier gut${if (chooseIt) ": Wähle es in den Einstellungen" else ""}."
    override fun betterButSlow(model: String) = "$model übersetzt besser, aber auf diesem Computer langsam."
    override val modelsRunSlowly = "Die Modelle laufen hier langsam."
    override val computerTooSmall = "Dieser Computer ist zu klein für die Modelle."
    override val elsewhere = "Ein schnellerer Computer in deinem Netzwerk kann die Übersetzung übernehmen. Starte dort " +
            "llama-server mit dem Modell und gib hier in den Einstellungen die Serveradresse ein. Der Text bleibt in deinem Netzwerk."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", etwa ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Einstellungen"
    override val general = "Allgemein"
    override val models = "Modelle"
    override val interfaceLanguage = "Sprache der Oberfläche"
    override val systemDefault = "Standard"
    override fun followsSystem(language: String) = "Standard ist die Sprache des Systems: $language"
    override fun noFontFor(languages: String) = "Keine Schriftart auf diesem Computer für $languages"
    override val formOfAddress = "Anrede"
    override val formOfAddressExample = "Sie oder du, slowakisch vy oder ty"
    override val modelsChoice = "Wie das Modell will"
    override val formal = "Sie"
    override val informal = "Du"
    override val glossary = "Glossar"
    override val glossaryExplained = "Eine Datei mit deinen Begriffen: Begriff, Tabulator, Übersetzung"
    override val chooseFile = "Auswählen…"
    override fun stopUsing(name: String) = "$name nicht mehr verwenden"
    override fun glossaryInUse(name: String) = "Glossar: $name"
    override val glossaryNotForModel = "Glossar nicht verwendet: Nur Hy-MT3 nutzt eines"
    override val glossaryNotForServer = "Glossar nicht verwendet: Ein LingoSmash-Server nimmt noch keines an"
    override fun textAlreadyIn(language: String) = "Text schon auf $language"
    override val goesIntoThisLanguage = "Wird stattdessen in diese Sprache übersetzt"
    override val doubleCopyOpens = "Strg+C+C öffnet"
    override val copyTwice = "Einen Text zweimal kopieren, um ihn zu übersetzen"
    override val aPopup = "Ein Pop-up"
    override val thisWindow = "Dieses Fenster"
    override val keepOriginal = "Original in übersetzten Dokumenten behalten"
    override val originalAbove = "Jeder Absatz, danach seine Übersetzung"
    override val lookDaily = "Täglich nach neuen Versionen suchen"
    override val asksGitHubDaily = "Fragt GitHub einmal am Tag"
    override fun onlyVersion(version: String) = "Nur $version"
    override val setByOrganisation = "Von deiner Organisation festgelegt"
    override fun licenceRanOut(organisation: String, day: String) = "Die LingoSmash-Enterprise-Lizenz von $organisation ist am $day abgelaufen"
    override fun licensedTo(organisation: String, day: String) = "Von deiner Organisation festgelegt ($organisation, Lizenz bis $day)"
    override val licenceUnchecked = "Die Lizenz deiner Organisation konnte nicht geprüft werden: Ihr Server hat nicht geantwortet"
    override val settingsChanged = "Die Einstellungen deiner Organisation haben sich geändert. Starte LingoSmash neu."
    override val translateWith = "Wer soll übersetzen?"
    override val aServer = "Ein Server"
    override val serverAddress = "Adresse"
    override val serverKey = "API-Schlüssel, falls nötig"
    override val connect = "Verbinden"
    override val connecting = "Verbindung wird aufgebaut…"
    override fun connectedTo(model: String) = "Verbunden: $model"
    override val noServerAddress = "Gib eine Adresse wie http://host:8080 oder grpc://host:8070 ein."
    override val serverNotReached = "Der Server ist nicht erreichbar."
    override val serverGetsText = "Der Text, den du übersetzt, wird an diesen Server gesendet. Die Übertragung ist nur verschlüsselt, " +
            "wenn die Adresse mit https:// oder grpcs:// beginnt."
    override val serverOutdated = "Der Server ist veraltet: Manche Einstellungen wirken nicht"
    override val checkingComputer = "Dieser Computer wird geprüft…"
    override fun onThisComputer(size: String) = "$size auf diesem Computer"
    override val checkThisComputer = "Diesen Computer prüfen…"
    override fun downloadOf(size: String) = "$size Download"
    override val notDownloadedHere = "kein Download: von deiner Organisation festgelegt"
    override val asksForSource = "fragt nach der Ausgangssprache"
    override fun remove(size: String) = "$size entfernen"

    override val removeItem = "Entfernen"
    override val keepIt = "Behalten"
    override fun removeQuestion(model: String) = "$model entfernen?"
    override fun removeExplained(freed: String, size: String) =
        "Das gibt $freed frei. Wenn du es wieder wählst, wird es erneut heruntergeladen ($size)."
    override fun removed(model: String, freed: String) = "$model entfernt: $freed frei"
    override val notRemoved = "Das Modell konnte nicht entfernt werden"
    override val keepThem = "Behalten"
    override fun freeQuestion(size: String) = "$size freigeben?"
    override val freeExplained = "Diese Modelle liegen auf diesem Computer, und der Übersetzer nutzt sie gerade nicht. Ein " +
            "entferntes Modell wird erneut heruntergeladen, wenn du es wählst."

    override val translating = "Wird übersetzt…"
    override val openInWindow = "Im Fenster öffnen"
    override val resize = "Größe ändern"

    override fun updateFailed(why: String) = "Das Update ist fehlgeschlagen: $why"
    override fun stillThisVersion(current: String) = "Das ist weiterhin LingoSmash $current."
    override fun available(version: String, current: String) = "LingoSmash $version ist verfügbar, dies ist $current."
    override val noBuildHere = "Für diesen Computer gibt es keinen Build."
    override fun cannotUpdateItself(obstacle: String) = "Diese Kopie kann sich nicht selbst aktualisieren: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current ist die neueste Version."
    override fun versionIsSet(version: String, current: String) =
        "Dies ist LingoSmash $current. Deine Organisation hat Version $version festgelegt, die nicht neuer ist."
    override fun checkFailed(message: String) = "Die Suche nach einer neuen Version ist fehlgeschlagen: $message."
    override val noVersionToCompare = "Dieser Build hat keine Version zum Vergleichen."
    override val lookingForUpdate = "Update wird gesucht…"
    override val noUpdateFound = "Kein Update gefunden"
    override fun cannotInstallHere(version: String) =
        "LingoSmash $version kann sich hier nicht selbst installieren: Lade es von seiner Seite herunter"
    override fun checkingUpdate(version: String, percent: Long) = "LingoSmash $version wird geprüft… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "LingoSmash $version wird heruntergeladen… $percent %"
    override val restarting = "Neustart…"
    override fun updateTo(version: String) = "Auf LingoSmash $version aktualisieren"
    override fun versionAvailable(version: String) = "LingoSmash $version ist verfügbar"
    override fun updatedTo(version: String) = "Auf LingoSmash $version aktualisiert · Was ist neu"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version lässt sich auch von seiner Seite herunterladen."
    override val checkDaily = "Täglich suchen"
    override val no = "Nein"
    override val lookForNewVersions = "Nach neuen Versionen suchen?"
    override val lookQuestion = "Einmal am Tag kann LingoSmash GitHub fragen, ob es eine neue Version gibt, und es hier sagen. " +
            "Die Anfrage enthält nur den Namen und die Version des Programms; was du übersetzt, bleibt auf diesem Computer. " +
            "Du kannst das in den Einstellungen ändern."
    override val updateAndRestart = "Aktualisieren und neu starten"
    override val openDownloadPage = "Download-Seite öffnen"
    override val notNow = "Nicht jetzt"
    override val updates = "Updates"

    override val openTranslator = "Übersetzer öffnen"
    override val translateClipboard = "Zwischenablage übersetzen"
    override val quit = "Beenden"
}
