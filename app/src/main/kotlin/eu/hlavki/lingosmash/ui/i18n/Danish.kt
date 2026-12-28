package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in Danish. */
object Danish : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("da")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { "$it ${if (it == "1") "token" else "tokens"}/s" }

    override val loadingModel = "Indlæser modellen…"
    override fun checkingModel(model: String) = "Kontrollerer $model"
    override fun downloadingModel(model: String) = "Henter $model"
    override fun checked(percent: Long) = "$percent % kontrolleret"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} af ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Det sker kun én gang: modellen ($licence) gemmes til alle senere opstarter."
    override fun askDownload(model: String) = "Hent $model?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash oversætter med en model, der kører på denne computer. Den hentes én gang: $size fra Hugging Face " +
                "(licens $licence), til $folder. Derefter kræver oversættelse ikke internet."
    override fun download(size: String) = "Hent $size"
    override fun keepUsing(model: String) = "Brug fortsat $model"
    override val chooseAnotherModel = "Vælg en anden model"
    override val cannotStart = "Oversætteren kan ikke starte"

    override val typeOrPaste = "Skriv eller indsæt tekst, der skal oversættes"
    override val paste = "Indsæt"
    override val clear = "Ryd"
    override fun characters(count: Int) = "$count tegn"
    override val copy = "Kopiér"
    override val swapLanguages = "Byt sprog"
    override val detectLanguage = "Genkend sprog"
    override fun detected(language: String) = "$language · genkendt"
    override val noLanguageMatches = "Intet sprog passer"
    override val search = "Søg"
    override fun alreadyIn(target: String, second: String) = "Allerede på $target, så på $second"
    override val cutShort = "afkortet ved token-grænsen"
    override fun unexpectedError(message: String) = "uventet fejl: $message"
    override fun details(note: String) = "$note (detaljer)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Slip et .docx-, .odt- eller .pdf-dokument her for at oversætte det"
    override val waiting = "Venter"
    override fun doneOf(done: Int, total: Int) = "$done af $total"
    override val stop = "Afbryd"
    override fun savedAs(name: String) = "Gemt som $name ved siden af originalen"
    override val textOnly = "kun tekst, uden billeder og layout"
    override fun formattingLost(paragraphs: Int) = "formatering mistet i $paragraphs afsnit"
    override fun notWhollyTranslated(paragraphs: Int) = "$paragraphs afsnit er ikke fuldt oversat"
    override val open = "Åbn"
    override val showInFolder = "Vis i mappe"
    override val notTranslated = "Kunne ikke oversættes. Vinduet viser hvorfor."
    override val tryAgain = "Prøv igen"
    override fun takeOffList(name: String) = "Fjern $name fra listen"

    override val menu = "Menu"
    override val settingsItem = "Indstillinger…"
    override val checkForUpdatesItem = "Søg efter opdateringer…"
    override val aboutItem = "Om LingoSmash"
    override val close = "Luk"
    override val thisComputer = "Denne computer"
    override val measuring = "Måler hukommelse, disk og hastighed…"
    override val computerNotMeasured = "Kontrollen kunne ikke måle denne computer."
    override val processor = "Processor"
    override fun threads(cpu: String, cores: Int) = "$cpu, $cores tråde"
    override val memory = "Hukommelse"
    override fun memoryFree(total: String, free: String) = "$total, $free ledig nu"
    override val graphics = "Grafik"
    override val noUsableGraphics = "ingen, som llama.cpp kan bruge"
    override val graphicsUnknown = "ukendt (llama.cpp er ikke indlæst)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integreret" else "med egen hukommelse"}"
    override val disk = "Disk"
    override val freeSpaceUnknown = "ledig plads ukendt"
    override fun freeForModels(size: String) = "$size ledigt til modellerne"
    override fun onDevice(device: String) = "på $device"
    override val descriptor = "Oversættelse på skrivebordet, uden besvær"
    override val licence = "Fri software under GNU Affero General Public License, version 3 eller senere."
    override fun sourceCode(url: String) = "Kildekode: $url"
    override val builtOn =
        "Bygger på llama.cpp (MIT). Modeller: Hy-MT3 fra Tencent (Apache-2.0), TranslateGemma fra Google (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Kører godt her" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Langsom her" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "For langsom til denne computer" + about(tokensPerSecond)
    override val needsMoreMemory = "Kræver mere hukommelse, end denne computer har"
    override val noDiskSpace = "Ikke nok ledig diskplads til den"
    override fun needed(size: String) = "$size kræves"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Langsom på denne computer" + about(tokensPerSecond)
    override val tooBigForMemory = "For stor til denne computers hukommelse"
    override val serverRunsModel = "Modellen kører på serveren: denne computer sender den kun teksten."
    override fun alsoRunsWellHere(model: String) = "$model ville også køre godt på denne computer."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, den bedste af modellerne, kører godt her${if (chooseIt) ": vælg den i indstillingerne" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model kører godt her${if (chooseIt) ": vælg den i indstillingerne" else ""}."
    override fun betterButSlow(model: String) = "$model oversætter bedre, men langsomt på denne computer."
    override val modelsRunSlowly = "Modellerne kører langsomt her."
    override val computerTooSmall = "Denne computer er for lille til modellerne."
    override val elsewhere = "En hurtigere computer på dit netværk kan stå for oversættelsen. Start llama-server med modellen på " +
            "den computer, og indtast serverens adresse her i indstillingerne. Teksten bliver på dit netværk."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", omkring ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Indstillinger"
    override val general = "Generelt"
    override val models = "Modeller"
    override val interfaceLanguage = "Grænsefladens sprog"
    override val systemDefault = "Standard"
    override fun followsSystem(language: String) = "Standard er systemets sprog: $language"
    override fun noFontFor(languages: String) = "Ingen skrifttype på denne computer til $languages"
    override val formOfAddress = "Tiltale"
    override val formOfAddressExample = "De eller du, på tysk Sie eller du"
    override val modelsChoice = "Modellens valg"
    override val formal = "Formel"
    override val informal = "Uformel"
    override val glossary = "Ordliste"
    override val glossaryExplained = "En fil med dine termer: en term, en tabulator, dens oversættelse"
    override val chooseFile = "Vælg…"
    override fun stopUsing(name: String) = "Brug ikke længere $name"
    override fun glossaryInUse(name: String) = "Ordliste: $name"
    override val glossaryNotForModel = "Ordlisten bruges ikke: kun Hy-MT3 tager imod en"
    override val glossaryNotForServer = "Ordlisten bruges ikke: en LingoSmash-server tager ikke imod en endnu"
    override fun textAlreadyIn(language: String) = "Tekst allerede på $language"
    override val goesIntoThisLanguage = "Oversættes til dette sprog i stedet"
    override val doubleCopyOpens = "Ctrl+C+C åbner"
    override val copyTwice = "Kopiér en tekst to gange for at oversætte den"
    override val aPopup = "Et pop op-vindue"
    override val thisWindow = "Dette vindue"
    override val keepOriginal = "Behold originalen i oversatte dokumenter"
    override val originalAbove = "Hvert afsnit, derefter dets oversættelse"
    override val lookDaily = "Søg efter nye versioner dagligt"
    override val asksGitHubDaily = "Spørger GitHub én gang om dagen"
    override fun onlyVersion(version: String) = "Kun $version"
    override val setByOrganisation = "Angivet af din organisation"
    override fun licenceRanOut(organisation: String, day: String) = "LingoSmash Enterprise-licensen for $organisation udløb $day"
    override fun licensedTo(organisation: String, day: String) = "Angivet af din organisation ($organisation, licens til $day)"
    override val licenceUnchecked = "Din organisations licens kunne ikke kontrolleres: dens server svarede ikke"
    override val settingsChanged = "Din organisations indstillinger er ændret. Start LingoSmash igen."
    override val translateWith = "Oversæt med"
    override val aServer = "En server"
    override val serverAddress = "Adresse"
    override val serverKey = "API-nøgle, hvis den kræves"
    override val connect = "Forbind"
    override val connecting = "Forbinder…"
    override fun connectedTo(model: String) = "Forbundet: $model"
    override val noServerAddress = "Indtast en adresse som http://host:8080 eller grpc://host:8070."
    override val serverNotReached = "Serveren kunne ikke nås."
    override val serverGetsText = "Teksten, du oversætter, sendes til denne server. Overførslen er kun krypteret, hvis adressen " +
            "begynder med https:// eller grpcs://."
    override val serverOutdated = "Serveren er forældet: nogle indstillinger har ingen virkning"
    override val checkingComputer = "Kontrollerer denne computer…"
    override fun onThisComputer(size: String) = "$size på denne computer"
    override val checkThisComputer = "Kontrollér denne computer…"
    override fun downloadOf(size: String) = "$size at hente"
    override val notDownloadedHere = "hentes ikke: angivet af din organisation"
    override val asksForSource = "spørger efter kildesproget"
    override fun remove(size: String) = "Fjern $size"

    override val removeItem = "Fjern"
    override val keepIt = "Behold den"
    override fun removeQuestion(model: String) = "Fjern $model?"
    override fun removeExplained(freed: String, size: String) =
        "Det frigør $freed. Vælger du den igen, hentes den igen ($size)."
    override fun removed(model: String, freed: String) = "$model fjernet: $freed frigjort"
    override val notRemoved = "Modellen kunne ikke fjernes"
    override val keepThem = "Behold dem"
    override fun freeQuestion(size: String) = "Frigør $size?"
    override val freeExplained = "Disse modeller ligger på denne computer, og oversætteren bruger dem ikke nu. En fjernet " +
            "model hentes igen, når du vælger den."

    override val translating = "Oversætter…"
    override val openInWindow = "Åbn i vinduet"
    override val resize = "Tilpas størrelse"

    override fun updateFailed(why: String) = "Opdateringen mislykkedes: $why"
    override fun stillThisVersion(current: String) = "Dette er stadig LingoSmash $current."
    override fun available(version: String, current: String) = "LingoSmash $version er tilgængelig, dette er $current."
    override val noBuildHere = "Der er ingen version til denne computer."
    override fun cannotUpdateItself(obstacle: String) = "Denne kopi kan ikke opdatere sig selv: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current er den nyeste version."
    override fun versionIsSet(version: String, current: String) =
        "Dette er LingoSmash $current. Din organisation har angivet version $version, som ikke er nyere."
    override fun checkFailed(message: String) = "Kunne ikke søge efter en ny version: $message."
    override val noVersionToCompare = "Denne build har ingen version at sammenligne med."
    override val lookingForUpdate = "Søger efter opdateringen…"
    override val noUpdateFound = "Ingen opdatering fundet"
    override fun cannotInstallHere(version: String) = "LingoSmash $version kan ikke installere sig selv her: hent den fra dens side"
    override fun checkingUpdate(version: String, percent: Long) = "Kontrollerer LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Henter LingoSmash $version… $percent %"
    override val restarting = "Genstarter…"
    override fun updateTo(version: String) = "Opdatér til LingoSmash $version"
    override fun versionAvailable(version: String) = "LingoSmash $version er tilgængelig"
    override fun updatedTo(version: String) = "Opdateret til LingoSmash $version · Nyheder"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version kan også hentes fra dens side."
    override val checkDaily = "Søg dagligt"
    override val no = "Nej"
    override val lookForNewVersions = "Søge efter nye versioner?"
    override val lookQuestion = "Én gang om dagen kan LingoSmash spørge GitHub, om der er en ny version, og sige det her. " +
            "Forespørgslen indeholder kun programmets navn og version; det, du oversætter, bliver på denne computer. Du kan " +
            "ændre det i indstillingerne."
    override val updateAndRestart = "Opdatér og genstart"
    override val openDownloadPage = "Åbn downloadsiden"
    override val notNow = "Ikke nu"
    override val updates = "Opdateringer"

    override val openTranslator = "Åbn oversætteren"
    override val translateClipboard = "Oversæt udklipsholderen"
    override val quit = "Afslut"
}
