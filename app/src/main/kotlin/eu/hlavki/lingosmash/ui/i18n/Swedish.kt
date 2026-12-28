package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in Swedish. */
object Swedish : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("sv")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = "${decimal(perSecond, digits)} token/s"

    override val loadingModel = "Läser in modellen…"
    override fun checkingModel(model: String) = "Kontrollerar $model"
    override fun downloadingModel(model: String) = "Laddar ned $model"
    override fun checked(percent: Long) = "$percent % kontrollerat"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} av ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Det sker bara en gång: modellen ($licence) sparas till alla senare starter."
    override fun askDownload(model: String) = "Ladda ned $model?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash översätter med en modell som körs på den här datorn. Den laddas ned en gång: $size från " +
                "Hugging Face (licens $licence), till $folder. Sedan behöver översättningen inget internet."
    override fun download(size: String) = "Ladda ned $size"
    override fun keepUsing(model: String) = "Fortsätt med $model"
    override val chooseAnotherModel = "Välj en annan modell"
    override val cannotStart = "Översättaren kan inte starta"

    override val typeOrPaste = "Skriv eller klistra in text att översätta"
    override val paste = "Klistra in"
    override val clear = "Rensa"
    override fun characters(count: Int) = "$count tecken"
    override val copy = "Kopiera"
    override val swapLanguages = "Byt språk"
    override val detectLanguage = "Identifiera språk"
    override fun detected(language: String) = "$language · identifierat"
    override val noLanguageMatches = "Inget språk matchar"
    override val search = "Sök"
    override fun alreadyIn(target: String, second: String) = "Redan på $target, så till $second"
    override val cutShort = "avkortad vid tokengränsen"
    override fun unexpectedError(message: String) = "oväntat fel: $message"
    override fun details(note: String) = "$note (detaljer)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Släpp ett .docx-, .odt- eller .pdf-dokument här för att översätta det"
    override val waiting = "Väntar"
    override fun doneOf(done: Int, total: Int) = "$done av $total"
    override val stop = "Stoppa"
    override fun savedAs(name: String) = "Sparat som $name bredvid originalet"
    override val textOnly = "endast text, utan bilder och layout"
    override fun formattingLost(paragraphs: Int) =
        "formatering förlorad i $paragraphs ${if (paragraphs == 1) "stycke" else "stycken"}"
    override fun notWhollyTranslated(paragraphs: Int) =
        "$paragraphs ${if (paragraphs == 1) "stycke är inte helt översatt" else "stycken är inte helt översatta"}"
    override val open = "Öppna"
    override val showInFolder = "Visa i mappen"
    override val notTranslated = "Kunde inte översättas. Fönstret visar varför."
    override val tryAgain = "Försök igen"
    override fun takeOffList(name: String) = "Ta bort $name från listan"

    override val menu = "Meny"
    override val settingsItem = "Inställningar…"
    override val checkForUpdatesItem = "Sök efter uppdateringar…"
    override val aboutItem = "Om LingoSmash"
    override val close = "Stäng"
    override val thisComputer = "Den här datorn"
    override val measuring = "Mäter minne, disk och hastighet…"
    override val computerNotMeasured = "Kontrollen kunde inte mäta den här datorn."
    override val processor = "Processor"
    override fun threads(cpu: String, cores: Int) = "$cpu, $cores trådar"
    override val memory = "Minne"
    override fun memoryFree(total: String, free: String) = "$total, $free ledigt nu"
    override val graphics = "Grafik"
    override val noUsableGraphics = "ingen som llama.cpp kan använda"
    override val graphicsUnknown = "okänd (llama.cpp är inte inläst)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integrerad" else "med eget minne"}"
    override val disk = "Disk"
    override val freeSpaceUnknown = "ledigt utrymme okänt"
    override fun freeForModels(size: String) = "$size ledigt för modellerna"
    override fun onDevice(device: String) = "på $device"
    override val descriptor = "Översättning på skrivbordet, utan krångel"
    override val licence = "Fri programvara under GNU Affero General Public License, version 3 eller senare."
    override fun sourceCode(url: String) = "Källkod: $url"
    override val builtOn =
        "Bygger på llama.cpp (MIT). Modeller: Hy-MT3 från Tencent (Apache-2.0), TranslateGemma från Google (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Fungerar bra här" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Långsam här" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "För långsam för den här datorn" + about(tokensPerSecond)
    override val needsMoreMemory = "Behöver mer minne än den här datorn har"
    override val noDiskSpace = "Inte tillräckligt med ledigt diskutrymme för den"
    override fun needed(size: String) = "$size krävs"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Långsam på den här datorn" + about(tokensPerSecond)
    override val tooBigForMemory = "För stor för den här datorns minne"
    override val serverRunsModel = "Modellen körs på servern: den här datorn skickar bara texten till den."
    override fun alsoRunsWellHere(model: String) = "$model skulle också fungera bra på den här datorn."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, den bästa av modellerna, fungerar bra här${if (chooseIt) ": välj den i inställningarna" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model fungerar bra här${if (chooseIt) ": välj den i inställningarna" else ""}."
    override fun betterButSlow(model: String) = "$model översätter bättre, men långsamt på den här datorn."
    override val modelsRunSlowly = "Modellerna är långsamma här."
    override val computerTooSmall = "Den här datorn är för liten för modellerna."
    override val elsewhere = "En snabbare dator i ditt nätverk kan sköta översättningen. Starta llama-server med modellen på den " +
            "datorn och ange serverns adress här i inställningarna. Texten stannar i ditt nätverk."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", cirka ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Inställningar"
    override val general = "Allmänt"
    override val models = "Modeller"
    override val interfaceLanguage = "Gränssnittets språk"
    override val systemDefault = "Standard"
    override fun followsSystem(language: String) = "Standard är systemets språk: $language"
    override fun noFontFor(languages: String) = "Inget typsnitt på den här datorn för $languages"
    override val formOfAddress = "Tilltal"
    override val formOfAddressExample = "Ni eller du, på tyska Sie eller du"
    override val modelsChoice = "Modellens val"
    override val formal = "Formellt"
    override val informal = "Informellt"
    override val glossary = "Ordlista"
    override val glossaryExplained = "En fil med dina termer: en term, en tabb, dess översättning"
    override val chooseFile = "Välj…"
    override fun stopUsing(name: String) = "Sluta använda $name"
    override fun glossaryInUse(name: String) = "Ordlista: $name"
    override val glossaryNotForModel = "Ordlistan används inte: bara Hy-MT3 tar emot en"
    override val glossaryNotForServer = "Ordlistan används inte: en LingoSmash-server tar inte emot någon än"
    override fun textAlreadyIn(language: String) = "Text redan på $language"
    override val goesIntoThisLanguage = "Översätts till det här språket i stället"
    override val doubleCopyOpens = "Ctrl+C+C öppnar"
    override val copyTwice = "Kopiera en text två gånger för att översätta den"
    override val aPopup = "Ett popupfönster"
    override val thisWindow = "Det här fönstret"
    override val keepOriginal = "Behåll originalet i översatta dokument"
    override val originalAbove = "Varje stycke, sedan dess översättning"
    override val lookDaily = "Sök efter nya versioner dagligen"
    override val asksGitHubDaily = "Frågar GitHub en gång om dagen"
    override fun onlyVersion(version: String) = "Bara $version"
    override val setByOrganisation = "Inställt av din organisation"
    override fun licenceRanOut(organisation: String, day: String) = "LingoSmash Enterprise-licensen för $organisation gick ut $day"
    override fun licensedTo(organisation: String, day: String) = "Inställt av din organisation ($organisation, licens till $day)"
    override val licenceUnchecked = "Din organisations licens kunde inte kontrolleras: dess server svarade inte"
    override val settingsChanged = "Din organisations inställningar har ändrats. Starta LingoSmash igen."
    override val translateWith = "Översätt med"
    override val aServer = "En server"
    override val serverAddress = "Adress"
    override val serverKey = "API-nyckel, om den behövs"
    override val connect = "Anslut"
    override val connecting = "Ansluter…"
    override fun connectedTo(model: String) = "Ansluten: $model"
    override val noServerAddress = "Ange en adress som http://host:8080 eller grpc://host:8070."
    override val serverNotReached = "Servern kunde inte nås."
    override val serverGetsText = "Texten du översätter skickas till den här servern. Överföringen är bara krypterad om adressen " +
            "börjar med https:// eller grpcs://."
    override val serverOutdated = "Servern är föråldrad: vissa inställningar har ingen effekt"
    override val checkingComputer = "Kontrollerar den här datorn…"
    override fun onThisComputer(size: String) = "$size på den här datorn"
    override val checkThisComputer = "Kontrollera den här datorn…"
    override fun downloadOf(size: String) = "$size att ladda ned"
    override val notDownloadedHere = "laddas inte ned: inställt av din organisation"
    override val asksForSource = "frågar efter källspråket"
    override fun remove(size: String) = "Ta bort $size"

    override val removeItem = "Ta bort"
    override val keepIt = "Behåll den"
    override fun removeQuestion(model: String) = "Ta bort $model?"
    override fun removeExplained(freed: String, size: String) =
        "Det frigör $freed. Väljer du den igen laddas den ned på nytt ($size)."
    override fun removed(model: String, freed: String) = "$model borttagen: $freed frigjort"
    override val notRemoved = "Modellen kunde inte tas bort"
    override val keepThem = "Behåll dem"
    override fun freeQuestion(size: String) = "Frigöra $size?"
    override val freeExplained = "De här modellerna finns på den här datorn och översättaren använder dem inte nu. En " +
            "borttagen modell laddas ned på nytt när du väljer den."

    override val translating = "Översätter…"
    override val openInWindow = "Öppna i fönstret"
    override val resize = "Ändra storlek"

    override fun updateFailed(why: String) = "Uppdateringen misslyckades: $why"
    override fun stillThisVersion(current: String) = "Det här är fortfarande LingoSmash $current."
    override fun available(version: String, current: String) = "LingoSmash $version finns, det här är $current."
    override val noBuildHere = "Det finns ingen version för den här datorn."
    override fun cannotUpdateItself(obstacle: String) = "Den här kopian kan inte uppdatera sig själv: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current är den senaste versionen."
    override fun versionIsSet(version: String, current: String) =
        "Det här är LingoSmash $current. Din organisation har ställt in version $version, som inte är nyare."
    override fun checkFailed(message: String) = "Kunde inte söka efter en ny version: $message."
    override val noVersionToCompare = "Det här bygget har ingen version att jämföra."
    override val lookingForUpdate = "Söker efter uppdateringen…"
    override val noUpdateFound = "Ingen uppdatering hittades"
    override fun cannotInstallHere(version: String) =
        "LingoSmash $version kan inte installera sig själv här: ladda ned den från dess sida"
    override fun checkingUpdate(version: String, percent: Long) = "Kontrollerar LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Laddar ned LingoSmash $version… $percent %"
    override val restarting = "Startar om…"
    override fun updateTo(version: String) = "Uppdatera till LingoSmash $version"
    override fun versionAvailable(version: String) = "LingoSmash $version finns"
    override fun updatedTo(version: String) = "Uppdaterad till LingoSmash $version · Nyheter"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version kan också laddas ned från dess sida."
    override val checkDaily = "Sök dagligen"
    override val no = "Nej"
    override val lookForNewVersions = "Söka efter nya versioner?"
    override val lookQuestion = "En gång om dagen kan LingoSmash fråga GitHub om det finns en ny version och säga det här. " +
            "Förfrågan innehåller bara programmets namn och version; det du översätter stannar på den här datorn. Du kan " +
            "ändra det i inställningarna."
    override val updateAndRestart = "Uppdatera och starta om"
    override val openDownloadPage = "Öppna nedladdningssidan"
    override val notNow = "Inte nu"
    override val updates = "Uppdateringar"

    override val openTranslator = "Öppna översättaren"
    override val translateClipboard = "Översätt urklipp"
    override val quit = "Avsluta"
}
