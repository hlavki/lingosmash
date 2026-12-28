package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in Norwegian, Bokmål, as the website has it. */
object Norwegian : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("no")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { "$it ${if (it == "1") "token" else "tokens"}/s" }

    override val loadingModel = "Laster inn modellen…"
    override fun checkingModel(model: String) = "Kontrollerer $model"
    override fun downloadingModel(model: String) = "Laster ned $model"
    override fun checked(percent: Long) = "$percent % kontrollert"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} av ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Dette skjer bare én gang: modellen ($licence) beholdes for alle senere oppstarter."
    override fun askDownload(model: String) = "Laste ned $model?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash oversetter med en modell som kjører på denne datamaskinen. Den lastes ned én gang: $size fra " +
                "Hugging Face (lisens $licence), til $folder. Etter det trenger oversettelsen ikke internett."
    override fun download(size: String) = "Last ned $size"
    override fun keepUsing(model: String) = "Fortsett med $model"
    override val chooseAnotherModel = "Velg en annen modell"
    override val cannotStart = "Oversetteren kan ikke starte"

    override val typeOrPaste = "Skriv eller lim inn tekst som skal oversettes"
    override val paste = "Lim inn"
    override val clear = "Tøm"
    override fun characters(count: Int) = "$count tegn"
    override val copy = "Kopier"
    override val swapLanguages = "Bytt språk"
    override val detectLanguage = "Gjenkjenn språk"
    override fun detected(language: String) = "$language · gjenkjent"
    override val noLanguageMatches = "Ingen språk passer"
    override val search = "Søk"
    override fun alreadyIn(target: String, second: String) = "Allerede på $target, så til $second"
    override val cutShort = "avkortet ved token-grensen"
    override fun unexpectedError(message: String) = "uventet feil: $message"
    override fun details(note: String) = "$note (detaljer)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Slipp et .docx-, .odt- eller .pdf-dokument her for å oversette det"
    override val waiting = "Venter"
    override fun doneOf(done: Int, total: Int) = "$done av $total"
    override val stop = "Stopp"
    override fun savedAs(name: String) = "Lagret som $name ved siden av originalen"
    override val textOnly = "bare tekst, uten bilder og layout"
    override fun formattingLost(paragraphs: Int) = "formatering tapt i $paragraphs avsnitt"
    override fun notWhollyTranslated(paragraphs: Int) = "$paragraphs avsnitt er ikke fullstendig oversatt"
    override val open = "Åpne"
    override val showInFolder = "Vis i mappe"
    override val notTranslated = "Kunne ikke oversettes. Vinduet viser hvorfor."
    override val tryAgain = "Prøv igjen"
    override fun takeOffList(name: String) = "Fjern $name fra listen"

    override val menu = "Meny"
    override val settingsItem = "Innstillinger…"
    override val checkForUpdatesItem = "Se etter oppdateringer…"
    override val aboutItem = "Om LingoSmash"
    override val close = "Lukk"
    override val thisComputer = "Denne datamaskinen"
    override val measuring = "Måler minne, disk og hastighet…"
    override val computerNotMeasured = "Kontrollen kunne ikke måle denne datamaskinen."
    override val processor = "Prosessor"
    override fun threads(cpu: String, cores: Int) = "$cpu, $cores tråder"
    override val memory = "Minne"
    override fun memoryFree(total: String, free: String) = "$total, $free ledig nå"
    override val graphics = "Grafikk"
    override val noUsableGraphics = "ingen som llama.cpp kan bruke"
    override val graphicsUnknown = "ukjent (llama.cpp er ikke lastet inn)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integrert" else "med eget minne"}"
    override val disk = "Disk"
    override val freeSpaceUnknown = "ledig plass ukjent"
    override fun freeForModels(size: String) = "$size ledig for modellene"
    override fun onDevice(device: String) = "på $device"
    override val descriptor = "Oversettelse på skrivebordet, uten knot"
    override val licence = "Fri programvare under GNU Affero General Public License, versjon 3 eller nyere."
    override fun sourceCode(url: String) = "Kildekode: $url"
    override val builtOn =
        "Bygger på llama.cpp (MIT). Modeller: Hy-MT3 fra Tencent (Apache-2.0), TranslateGemma fra Google (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Kjører bra her" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Treg her" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "For treg for denne datamaskinen" + about(tokensPerSecond)
    override val needsMoreMemory = "Trenger mer minne enn denne datamaskinen har"
    override val noDiskSpace = "Ikke nok ledig diskplass til den"
    override fun needed(size: String) = "$size kreves"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Treg på denne datamaskinen" + about(tokensPerSecond)
    override val tooBigForMemory = "For stor for minnet på denne datamaskinen"
    override val serverRunsModel = "Modellen kjører på serveren: denne datamaskinen sender den bare teksten."
    override fun alsoRunsWellHere(model: String) = "$model ville også kjørt bra på denne datamaskinen."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, den beste av modellene, kjører bra her${if (chooseIt) ": velg den i innstillingene" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model kjører bra her${if (chooseIt) ": velg den i innstillingene" else ""}."
    override fun betterButSlow(model: String) = "$model oversetter bedre, men tregt på denne datamaskinen."
    override val modelsRunSlowly = "Modellene kjører tregt her."
    override val computerTooSmall = "Denne datamaskinen er for liten for modellene."
    override val elsewhere = "En raskere datamaskin i nettverket ditt kan ta seg av oversettelsen. Start llama-server med " +
            "modellen på den maskinen, og skriv inn serveradressen her i innstillingene. Teksten blir værende i nettverket ditt."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", omtrent ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Innstillinger"
    override val general = "Generelt"
    override val models = "Modeller"
    override val interfaceLanguage = "Språk i grensesnittet"
    override val systemDefault = "Standard"
    override fun followsSystem(language: String) = "Standard er systemets språk: $language"
    override fun noFontFor(languages: String) = "Ingen skrifttype på denne datamaskinen for $languages"
    override val formOfAddress = "Tiltale"
    override val formOfAddressExample = "De eller du, på tysk Sie eller du"
    override val modelsChoice = "Modellens valg"
    override val formal = "Formell"
    override val informal = "Uformell"
    override val glossary = "Ordliste"
    override val glossaryExplained = "En fil med termene dine: en term, en tabulator, oversettelsen"
    override val chooseFile = "Velg…"
    override fun stopUsing(name: String) = "Slutt å bruke $name"
    override fun glossaryInUse(name: String) = "Ordliste: $name"
    override val glossaryNotForModel = "Ordlisten brukes ikke: bare Hy-MT3 tar imot en"
    override val glossaryNotForServer = "Ordlisten brukes ikke: en LingoSmash-server tar ikke imot en ennå"
    override fun textAlreadyIn(language: String) = "Tekst allerede på $language"
    override val goesIntoThisLanguage = "Oversettes til dette språket i stedet"
    override val doubleCopyOpens = "Ctrl+C+C åpner"
    override val copyTwice = "Kopier en tekst to ganger for å oversette den"
    override val aPopup = "Et sprettoppvindu"
    override val thisWindow = "Dette vinduet"
    override val keepOriginal = "Behold originalen i oversatte dokumenter"
    override val originalAbove = "Hvert avsnitt, deretter oversettelsen"
    override val lookDaily = "Se etter nye versjoner daglig"
    override val asksGitHubDaily = "Spør GitHub én gang om dagen"
    override fun onlyVersion(version: String) = "Bare $version"
    override val setByOrganisation = "Angitt av organisasjonen din"
    override fun licenceRanOut(organisation: String, day: String) = "LingoSmash Enterprise-lisensen for $organisation utløp $day"
    override fun licensedTo(organisation: String, day: String) = "Angitt av organisasjonen din ($organisation, lisens til $day)"
    override val licenceUnchecked = "Lisensen til organisasjonen din kunne ikke kontrolleres: serveren svarte ikke"
    override val settingsChanged = "Innstillingene til organisasjonen din er endret. Start LingoSmash på nytt."
    override val translateWith = "Oversett med"
    override val aServer = "En server"
    override val serverAddress = "Adresse"
    override val serverKey = "API-nøkkel, hvis den kreves"
    override val connect = "Koble til"
    override val connecting = "Kobler til…"
    override fun connectedTo(model: String) = "Tilkoblet: $model"
    override val noServerAddress = "Skriv inn en adresse som http://host:8080 eller grpc://host:8070."
    override val serverNotReached = "Kunne ikke nå serveren."
    override val serverGetsText = "Teksten du oversetter, sendes til denne serveren. Overføringen er bare kryptert hvis adressen " +
            "begynner med https:// eller grpcs://."
    override val serverOutdated = "Serveren er utdatert: noen innstillinger har ingen virkning"
    override val checkingComputer = "Kontrollerer denne datamaskinen…"
    override fun onThisComputer(size: String) = "$size på denne datamaskinen"
    override val checkThisComputer = "Kontroller denne datamaskinen…"
    override fun downloadOf(size: String) = "$size å laste ned"
    override val notDownloadedHere = "lastes ikke ned: angitt av organisasjonen din"
    override val asksForSource = "spør etter kildespråket"
    override fun remove(size: String) = "Fjern $size"

    override val removeItem = "Fjern"
    override val keepIt = "Behold den"
    override fun removeQuestion(model: String) = "Fjerne $model?"
    override fun removeExplained(freed: String, size: String) =
        "Det frigjør $freed. Velger du den igjen, lastes den ned på nytt ($size)."
    override fun removed(model: String, freed: String) = "$model fjernet: $freed frigjort"
    override val notRemoved = "Modellen kunne ikke fjernes"
    override val keepThem = "Behold dem"
    override fun freeQuestion(size: String) = "Frigjøre $size?"
    override val freeExplained = "Disse modellene ligger på denne datamaskinen, og oversetteren bruker dem ikke nå. En " +
            "fjernet modell lastes ned på nytt når du velger den."

    override val translating = "Oversetter…"
    override val openInWindow = "Åpne i vinduet"
    override val resize = "Endre størrelse"

    override fun updateFailed(why: String) = "Oppdateringen mislyktes: $why"
    override fun stillThisVersion(current: String) = "Dette er fortsatt LingoSmash $current."
    override fun available(version: String, current: String) = "LingoSmash $version er tilgjengelig, dette er $current."
    override val noBuildHere = "Det finnes ingen versjon for denne datamaskinen."
    override fun cannotUpdateItself(obstacle: String) = "Denne kopien kan ikke oppdatere seg selv: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current er den nyeste versjonen."
    override fun versionIsSet(version: String, current: String) =
        "Dette er LingoSmash $current. Organisasjonen din har angitt versjon $version, som ikke er nyere."
    override fun checkFailed(message: String) = "Kunne ikke se etter en ny versjon: $message."
    override val noVersionToCompare = "Dette bygget har ingen versjon å sammenligne med."
    override val lookingForUpdate = "Ser etter oppdateringen…"
    override val noUpdateFound = "Fant ingen oppdatering"
    override fun cannotInstallHere(version: String) =
        "LingoSmash $version kan ikke installere seg selv her: last den ned fra siden dens"
    override fun checkingUpdate(version: String, percent: Long) = "Kontrollerer LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Laster ned LingoSmash $version… $percent %"
    override val restarting = "Starter på nytt…"
    override fun updateTo(version: String) = "Oppdater til LingoSmash $version"
    override fun versionAvailable(version: String) = "LingoSmash $version er tilgjengelig"
    override fun updatedTo(version: String) = "Oppdatert til LingoSmash $version · Nyheter"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version kan også lastes ned fra siden dens."
    override val checkDaily = "Se etter daglig"
    override val no = "Nei"
    override val lookForNewVersions = "Se etter nye versjoner?"
    override val lookQuestion = "Én gang om dagen kan LingoSmash spørre GitHub om det finnes en ny versjon, og si det her. " +
            "Forespørselen inneholder bare programmets navn og versjon; det du oversetter, blir på denne datamaskinen. Du " +
            "kan endre det i innstillingene."
    override val updateAndRestart = "Oppdater og start på nytt"
    override val openDownloadPage = "Åpne nedlastingssiden"
    override val notNow = "Ikke nå"
    override val updates = "Oppdateringer"

    override val openTranslator = "Åpne oversetteren"
    override val translateClipboard = "Oversett utklippstavlen"
    override val quit = "Avslutt"
}
