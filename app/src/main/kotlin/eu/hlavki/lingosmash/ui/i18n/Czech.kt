package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in Czech, addressing the user as the website does (vy). */
object Czech : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("cs")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { number ->
        "$number " + when (number) {
            "1" -> "token"
            "2", "3", "4" -> "tokeny"
            else -> "tokenů"
        } + "/s"
    }

    override val loadingModel = "Načítá se model…"
    override fun checkingModel(model: String) = "Kontroluje se $model"
    override fun downloadingModel(model: String) = "Stahuje se $model"
    override fun checked(percent: Long) = "Zkontrolováno: $percent %"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} z ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Stane se to jednou: model ($licence) zůstane pro všechna další spuštění."
    override fun askDownload(model: String) = "Stáhnout $model?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash překládá modelem, který běží na tomto počítači. Stáhne se jednou: $size z Hugging Face " +
                "(licence $licence) do složky $folder. Potom už překlad internet nepotřebuje."
    override fun download(size: String) = "Stáhnout $size"
    override fun keepUsing(model: String) = "Dál používat $model"
    override val chooseAnotherModel = "Vybrat jiný model"
    override val cannotStart = "Překladač nelze spustit"

    override val typeOrPaste = "Napište nebo vložte text k překladu"
    override val paste = "Vložit"
    override val clear = "Vymazat"
    override fun characters(count: Int) = "$count " + when (count) {
        1 -> "znak"
        in 2..4 -> "znaky"
        else -> "znaků"
    }
    override val copy = "Kopírovat"
    override val swapLanguages = "Prohodit jazyky"
    override val detectLanguage = "Rozpoznat jazyk"
    override fun detected(language: String) = "$language · rozpoznáno"
    override val noLanguageMatches = "Žádný jazyk neodpovídá"
    override val search = "Hledat"
    override fun alreadyIn(target: String, second: String) = "Už je to $target, proto $second"
    override val cutShort = "zkráceno na limitu tokenů"
    override fun unexpectedError(message: String) = "neočekávaná chyba: $message"
    override fun details(note: String) = "$note (podrobnosti)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Pusťte sem dokument .docx, .odt nebo .pdf k překladu"
    override val waiting = "Čeká"
    override fun doneOf(done: Int, total: Int) = "$done z $total"
    override val stop = "Zastavit"
    override fun savedAs(name: String) = "Uloženo jako $name vedle originálu"
    override val textOnly = "pouze text, bez obrázků a rozvržení"
    override fun formattingLost(paragraphs: Int) = "odstavce se ztraceným formátováním: $paragraphs"
    override fun notWhollyTranslated(paragraphs: Int) = "odstavce nepřeložené do konce: $paragraphs"
    override val open = "Otevřít"
    override val showInFolder = "Zobrazit ve složce"
    override val notTranslated = "Nepodařilo se přeložit. Důvod je v okně."
    override val tryAgain = "Zkusit znovu"
    override fun takeOffList(name: String) = "Odebrat $name ze seznamu"

    override val menu = "Nabídka"
    override val settingsItem = "Nastavení…"
    override val checkForUpdatesItem = "Zkontrolovat aktualizace…"
    override val aboutItem = "O aplikaci LingoSmash"
    override val close = "Zavřít"
    override val thisComputer = "Tento počítač"
    override val measuring = "Měří se paměť, disk a rychlost…"
    override val computerNotMeasured = "Kontrola nedokázala změřit tento počítač."
    override val processor = "Procesor"
    override fun threads(cpu: String, cores: Int) = "$cpu, vlákna: $cores"
    override val memory = "Paměť"
    override fun memoryFree(total: String, free: String) = "$total, nyní volných $free"
    override val graphics = "Grafika"
    override val noUsableGraphics = "žádná, kterou llama.cpp umí použít"
    override val graphicsUnknown = "neznámá (llama.cpp není načtena)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integrovaná" else "s vlastní pamětí"}"
    override val disk = "Disk"
    override val freeSpaceUnknown = "volné místo není známo"
    override fun freeForModels(size: String) = "$size volných pro modely"
    override fun onDevice(device: String) = "na $device"
    override val descriptor = "Překládání na počítači, bez zádrhelů"
    override val licence = "Svobodný software pod licencí GNU Affero General Public License, verze 3 nebo novější."
    override fun sourceCode(url: String) = "Zdrojový kód: $url"
    override val builtOn =
        "Postaveno na llama.cpp (MIT). Modely: Hy-MT3 od Tencentu (Apache-2.0), TranslateGemma od Googlu (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Běží tu dobře" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Běží tu pomalu" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "Na tento počítač je příliš pomalý" + about(tokensPerSecond)
    override val needsMoreMemory = "Potřebuje víc paměti, než má tento počítač"
    override val noDiskSpace = "Není pro něj dost volného místa na disku"
    override fun needed(size: String) = "je potřeba $size"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Na tomto počítači pomalý" + about(tokensPerSecond)
    override val tooBigForMemory = "Na paměť tohoto počítače je příliš velký"
    override val serverRunsModel = "Model běží na serveru: tento počítač mu jen posílá text."
    override fun alsoRunsWellHere(model: String) = "I $model by na tomto počítači běžel dobře."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, nejlepší z modelů, tu běží dobře${if (chooseIt) ": vyberte ho v nastavení" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) = "$model tu běží dobře${if (chooseIt) ": vyberte ho v nastavení" else ""}."
    override fun betterButSlow(model: String) = "$model překládá lépe, ale na tomto počítači pomalu."
    override val modelsRunSlowly = "Modely tu běží pomalu."
    override val computerTooSmall = "Tento počítač je na modely příliš slabý."
    override val elsewhere = "Překládání může převzít rychlejší počítač ve vaší síti. Spusťte na něm llama-server s modelem a " +
            "tady v nastavení zadejte adresu serveru. Text zůstane ve vaší síti."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", přibližně ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Nastavení"
    override val general = "Obecné"
    override val models = "Modely"
    override val interfaceLanguage = "Jazyk rozhraní"
    override val systemDefault = "Výchozí"
    override fun followsSystem(language: String) = "Výchozí je jazyk systému: $language"
    override fun noFontFor(languages: String) = "Bez písma na tomto počítači: $languages"
    override val formOfAddress = "Oslovení"
    override val formOfAddressExample = "Vykání nebo tykání, německy Sie nebo du"
    override val modelsChoice = "Podle modelu"
    override val formal = "Vykání"
    override val informal = "Tykání"
    override val glossary = "Slovník pojmů"
    override val glossaryExplained = "Soubor s vašimi pojmy: pojem, tabulátor, jeho překlad"
    override val chooseFile = "Vybrat…"
    override fun stopUsing(name: String) = "Přestat používat $name"
    override fun glossaryInUse(name: String) = "Slovník pojmů: $name"
    override val glossaryNotForModel = "Slovník pojmů se nepoužívá: bere ho jen Hy-MT3"
    override val glossaryNotForServer = "Slovník pojmů se nepoužívá: server LingoSmash ho zatím nebere"
    override fun textAlreadyIn(language: String) = "Text už v cílovém jazyce ($language)"
    override val goesIntoThisLanguage = "Přeloží se místo toho do tohoto jazyka"
    override val doubleCopyOpens = "Ctrl+C+C otevře"
    override val copyTwice = "Text zkopírovaný dvakrát se přeloží"
    override val aPopup = "Okénko"
    override val thisWindow = "Toto okno"
    override val keepOriginal = "Ponechat originál v přeložených dokumentech"
    override val originalAbove = "Každý odstavec a za ním jeho překlad"
    override val lookDaily = "Denně hledat nové verze"
    override val asksGitHubDaily = "Jednou denně se zeptá GitHubu"
    override fun onlyVersion(version: String) = "Jen $version"
    override val setByOrganisation = "Nastavila vaše organizace"
    override fun licenceRanOut(organisation: String, day: String) = "Licence LingoSmash Enterprise pro $organisation vypršela $day"
    override fun licensedTo(organisation: String, day: String) = "Nastavila vaše organizace ($organisation, licence do $day)"
    override val licenceUnchecked = "Licenci vaší organizace se nepodařilo ověřit: její server neodpověděl"
    override val settingsChanged = "Nastavení vaší organizace se změnilo. Spusťte LingoSmash znovu."
    override val translateWith = "Překládat bude"
    override val aServer = "Server"
    override val serverAddress = "Adresa"
    override val serverKey = "Klíč API, pokud ho server vyžaduje"
    override val connect = "Připojit"
    override val connecting = "Připojuje se…"
    override fun connectedTo(model: String) = "Připojeno: $model"
    override val noServerAddress = "Zadejte adresu, například http://host:8080 nebo grpc://host:8070."
    override val serverNotReached = "Server je nedostupný."
    override val serverGetsText = "Text, který překládáte, se posílá na tento server. Při přenosu se šifruje jen tehdy, když adresa " +
            "začíná na https:// nebo grpcs://."
    override val serverOutdated = "Server je zastaralý: některá nastavení nemají účinek"
    override val checkingComputer = "Kontroluje se tento počítač…"
    override fun onThisComputer(size: String) = "$size na tomto počítači"
    override val checkThisComputer = "Zkontrolovat tento počítač…"
    override fun downloadOf(size: String) = "ke stažení $size"
    override val notDownloadedHere = "nestahuje se: nastavila vaše organizace"
    override val asksForSource = "chce zdrojový jazyk"
    override fun remove(size: String) = "Odstranit $size"

    override val removeItem = "Odstranit"
    override val keepIt = "Ponechat"
    override fun removeQuestion(model: String) = "Odstranit $model?"
    override fun removeExplained(freed: String, size: String) =
        "Uvolní se $freed. Když ho znovu vyberete, znovu se stáhne ($size)."
    override fun removed(model: String, freed: String) = "Odstraněn $model: uvolnilo se $freed"
    override val notRemoved = "Model se nepodařilo odstranit"
    override val keepThem = "Ponechat"
    override fun freeQuestion(size: String) = "Uvolnit $size?"
    override val freeExplained = "Tyto modely jsou na tomto počítači a překladač je teď nepoužívá. Odstraněný model se znovu " +
            "stáhne, když ho vyberete."

    override val translating = "Překládá se…"
    override val openInWindow = "Otevřít v okně"
    override val resize = "Změnit velikost"

    override fun updateFailed(why: String) = "Aktualizace selhala: $why"
    override fun stillThisVersion(current: String) = "Stále je to LingoSmash $current."
    override fun available(version: String, current: String) = "Je k dispozici LingoSmash $version, toto je $current."
    override val noBuildHere = "Pro tento počítač nemá sestavení."
    override fun cannotUpdateItself(obstacle: String) = "Tato kopie se nedokáže aktualizovat sama: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current je nejnovější verze."
    override fun versionIsSet(version: String, current: String) =
        "Toto je LingoSmash $current. Vaše organizace nastavila verzi $version, která není novější."
    override fun checkFailed(message: String) = "Nepodařilo se zjistit, zda je k dispozici nová verze: $message."
    override val noVersionToCompare = "Toto sestavení nemá verzi k porovnání."
    override val lookingForUpdate = "Hledá se aktualizace…"
    override val noUpdateFound = "Žádná aktualizace se nenašla"
    override fun cannotInstallHere(version: String) = "LingoSmash $version se tu nedokáže nainstalovat sám: stáhněte ho z jeho stránky"
    override fun checkingUpdate(version: String, percent: Long) = "Ověřuje se LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Stahuje se LingoSmash $version… $percent %"
    override val restarting = "Restartuje se…"
    override fun updateTo(version: String) = "Aktualizovat na LingoSmash $version"
    override fun versionAvailable(version: String) = "Je k dispozici LingoSmash $version"
    override fun updatedTo(version: String) = "Aktualizováno na LingoSmash $version · Co je nového"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version lze stáhnout i z jeho stránky."
    override val checkDaily = "Kontrolovat denně"
    override val no = "Ne"
    override val lookForNewVersions = "Hledat nové verze?"
    override val lookQuestion = "LingoSmash se může jednou denně zeptat GitHubu, zda je k dispozici nová verze, a říct vám " +
            "to tady. Požadavek obsahuje jen název a verzi programu; to, co překládáte, zůstává na tomto počítači. Dá se to " +
            "změnit v nastavení."
    override val updateAndRestart = "Aktualizovat a restartovat"
    override val openDownloadPage = "Otevřít stránku ke stažení"
    override val notNow = "Teď ne"
    override val updates = "Aktualizace"

    override val openTranslator = "Otevřít překladač"
    override val translateClipboard = "Přeložit schránku"
    override val quit = "Ukončit"
}
