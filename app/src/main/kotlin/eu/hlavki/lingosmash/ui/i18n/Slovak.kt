package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/** The window in Slovak, addressing the user as the website does (vy). */
object Slovak : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("sk")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { number ->
        "$number " + when (number) {
            "1" -> "token"
            "2", "3", "4" -> "tokeny"
            else -> "tokenov"
        } + "/s"
    }

    override val loadingModel = "Načítava sa model…"
    override fun checkingModel(model: String) = "Kontroluje sa $model"
    override fun downloadingModel(model: String) = "Sťahuje sa $model"
    override fun checked(percent: Long) = "Skontrolované: $percent %"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} z ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "Stáva sa to raz: model ($licence) zostane pre všetky ďalšie spustenia."
    override fun askDownload(model: String) = "Stiahnuť $model?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash prekladá modelom, ktorý beží na tomto počítači. Stiahne sa raz: $size z Hugging Face " +
                "(licencia $licence) do priečinka $folder. Potom už preklad internet nepotrebuje."
    override fun download(size: String) = "Stiahnuť $size"
    override fun keepUsing(model: String) = "Ďalej používať $model"
    override val chooseAnotherModel = "Vybrať iný model"
    override val cannotStart = "Prekladač sa nedá spustiť"

    override val typeOrPaste = "Napíšte alebo vložte text na preklad"
    override val paste = "Vložiť"
    override val clear = "Vymazať"
    override fun characters(count: Int) = "$count " + when (count) {
        1 -> "znak"
        in 2..4 -> "znaky"
        else -> "znakov"
    }
    override val copy = "Kopírovať"
    override val swapLanguages = "Vymeniť jazyky"
    override val detectLanguage = "Rozpoznať jazyk"
    override fun detected(language: String) = "$language · rozpoznané"
    override val noLanguageMatches = "Žiadny jazyk sa nezhoduje"
    override val search = "Hľadať"
    override fun alreadyIn(target: String, second: String) = "Už je to $target, preto $second"
    override val cutShort = "skrátené na limite tokenov"
    override fun unexpectedError(message: String) = "neočakávaná chyba: $message"
    override fun details(note: String) = "$note (podrobnosti)"

    override val chooseDocument = "Dokument…"
    override val dropDocument = "Pustite sem dokument .docx, .odt alebo .pdf na preklad"
    override val waiting = "Čaká"
    override fun doneOf(done: Int, total: Int) = "$done z $total"
    override val stop = "Zastaviť"
    override fun savedAs(name: String) = "Uložené ako $name vedľa originálu"
    override val textOnly = "iba text, bez obrázkov a rozloženia"
    override fun formattingLost(paragraphs: Int) = "odseky so strateným formátovaním: $paragraphs"
    override fun notWhollyTranslated(paragraphs: Int) = "odseky nepreložené do konca: $paragraphs"
    override val open = "Otvoriť"
    override val showInFolder = "Zobraziť v priečinku"
    override val notTranslated = "Nepodarilo sa preložiť. Dôvod je v okne."
    override val tryAgain = "Skúsiť znova"
    override fun takeOffList(name: String) = "Odobrať $name zo zoznamu"

    override val menu = "Ponuka"
    override val settingsItem = "Nastavenia…"
    override val checkForUpdatesItem = "Skontrolovať aktualizácie…"
    override val aboutItem = "O aplikácii LingoSmash"
    override val close = "Zavrieť"
    override val thisComputer = "Tento počítač"
    override val measuring = "Meria sa pamäť, disk a rýchlosť…"
    override val computerNotMeasured = "Kontrola nedokázala zmerať tento počítač."
    override val processor = "Procesor"
    override fun threads(cpu: String, cores: Int) = "$cpu, vlákna: $cores"
    override val memory = "Pamäť"
    override fun memoryFree(total: String, free: String) = "$total, teraz voľných $free"
    override val graphics = "Grafika"
    override val noUsableGraphics = "žiadna, ktorú llama.cpp vie použiť"
    override val graphicsUnknown = "neznáma (llama.cpp nie je načítaná)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "integrovaná" else "s vlastnou pamäťou"}"
    override val disk = "Disk"
    override val freeSpaceUnknown = "voľné miesto nie je známe"
    override fun freeForModels(size: String) = "$size voľných pre modely"
    override fun onDevice(device: String) = "na $device"
    override val descriptor = "Preklad na počítači, bez komplikácií"
    override val licence = "Slobodný softvér pod licenciou GNU Affero General Public License, verzie 3 alebo novšej."
    override fun sourceCode(url: String) = "Zdrojový kód: $url"
    override val builtOn =
        "Postavené na llama.cpp (MIT). Modely: Hy-MT3 od Tencentu (Apache-2.0), TranslateGemma od Googlu (Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Beží tu dobre" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Beží tu pomaly" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "Na tento počítač je príliš pomalý" + about(tokensPerSecond)
    override val needsMoreMemory = "Potrebuje viac pamäte, než má tento počítač"
    override val noDiskSpace = "Nie je preň dosť voľného miesta na disku"
    override fun needed(size: String) = "treba $size"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Na tomto počítači pomalý" + about(tokensPerSecond)
    override val tooBigForMemory = "Na pamäť tohto počítača je príliš veľký"
    override val serverRunsModel = "Model beží na serveri: tento počítač mu len posiela text."
    override fun alsoRunsWellHere(model: String) = "Aj $model by na tomto počítači bežal dobre."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, najlepší z modelov, tu beží dobre${if (chooseIt) ": vyberte ho v nastaveniach" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) = "$model tu beží dobre${if (chooseIt) ": vyberte ho v nastaveniach" else ""}."
    override fun betterButSlow(model: String) = "$model prekladá lepšie, ale na tomto počítači pomaly."
    override val modelsRunSlowly = "Modely tu bežia pomaly."
    override val computerTooSmall = "Tento počítač je na modely príliš slabý."
    override val elsewhere = "Prekladanie môže prevziať rýchlejší počítač vo vašej sieti. Spustite na ňom llama-server s modelom " +
            "a tu v nastaveniach zadajte adresu servera. Text zostane vo vašej sieti."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", približne ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Nastavenia"
    override val general = "Všeobecné"
    override val models = "Modely"
    override val interfaceLanguage = "Jazyk rozhrania"
    override val systemDefault = "Predvolený"
    override fun followsSystem(language: String) = "Predvolený je jazyk systému: $language"
    override fun noFontFor(languages: String) = "Bez písma na tomto počítači: $languages"
    override val formOfAddress = "Oslovenie"
    override val formOfAddressExample = "Vykanie alebo tykanie, po nemecky Sie alebo du"
    override val modelsChoice = "Podľa modelu"
    override val formal = "Vykanie"
    override val informal = "Tykanie"
    override val glossary = "Slovník pojmov"
    override val glossaryExplained = "Súbor s vašimi pojmami: pojem, tabulátor, jeho preklad"
    override val chooseFile = "Vybrať…"
    override fun stopUsing(name: String) = "Prestať používať $name"
    override fun glossaryInUse(name: String) = "Slovník pojmov: $name"
    override val glossaryNotForModel = "Slovník pojmov sa nepoužíva: berie ho len Hy-MT3"
    override val glossaryNotForServer = "Slovník pojmov sa nepoužíva: server LingoSmash ho zatiaľ neberie"
    override fun textAlreadyIn(language: String) = "Text už v cieľovom jazyku ($language)"
    override val goesIntoThisLanguage = "Preloží sa namiesto toho do tohto jazyka"
    override val doubleCopyOpens = "Ctrl+C+C otvorí"
    override val copyTwice = "Text skopírovaný dvakrát sa preloží"
    override val aPopup = "Okienko"
    override val thisWindow = "Toto okno"
    override val keepOriginal = "Ponechať originál v preložených dokumentoch"
    override val originalAbove = "Každý odsek a za ním jeho preklad"
    override val lookDaily = "Denne hľadať nové verzie"
    override val asksGitHubDaily = "Raz denne sa opýta GitHubu"
    override fun onlyVersion(version: String) = "Len $version"
    override val setByOrganisation = "Nastavila vaša organizácia"
    override fun licenceRanOut(organisation: String, day: String) = "Licencia LingoSmash Enterprise pre $organisation vypršala $day"
    override fun licensedTo(organisation: String, day: String) = "Nastavila vaša organizácia ($organisation, licencia do $day)"
    override val licenceUnchecked = "Licenciu vašej organizácie sa nepodarilo overiť: jej server neodpovedal"
    override val settingsChanged = "Nastavenia vašej organizácie sa zmenili. Spustite LingoSmash znova."
    override val translateWith = "Prekladať bude"
    override val aServer = "Server"
    override val serverAddress = "Adresa"
    override val serverKey = "Kľúč API, ak ho server vyžaduje"
    override val connect = "Pripojiť"
    override val connecting = "Pripája sa…"
    override fun connectedTo(model: String) = "Pripojené: $model"
    override val noServerAddress = "Zadajte adresu, napríklad http://host:8080 alebo grpc://host:8070."
    override val serverNotReached = "Server je nedostupný."
    override val serverGetsText = "Text, ktorý prekladáte, sa posiela na tento server. Pri prenose sa šifruje len vtedy, ak sa adresa " +
            "začína na https:// alebo grpcs://."
    override val serverOutdated = "Server je zastaraný: niektoré nastavenia nemajú účinok"
    override val checkingComputer = "Kontroluje sa tento počítač…"
    override fun onThisComputer(size: String) = "$size na tomto počítači"
    override val checkThisComputer = "Skontrolovať tento počítač…"
    override fun downloadOf(size: String) = "na stiahnutie $size"
    override val notDownloadedHere = "nesťahuje sa: nastavila vaša organizácia"
    override val asksForSource = "pýta si zdrojový jazyk"
    override fun remove(size: String) = "Odstrániť $size"

    override val removeItem = "Odstrániť"
    override val keepIt = "Ponechať"
    override fun removeQuestion(model: String) = "Odstrániť $model?"
    override fun removeExplained(freed: String, size: String) =
        "Uvoľní sa $freed. Keď ho znova vyberiete, znova sa stiahne ($size)."
    override fun removed(model: String, freed: String) = "Odstránený $model: uvoľnilo sa $freed"
    override val notRemoved = "Model sa nepodarilo odstrániť"
    override val keepThem = "Ponechať"
    override fun freeQuestion(size: String) = "Uvoľniť $size?"
    override val freeExplained = "Tieto modely sú na tomto počítači a prekladač ich teraz nepoužíva. Odstránený model sa " +
            "znova stiahne, keď ho vyberiete."

    override val translating = "Prekladá sa…"
    override val openInWindow = "Otvoriť v okne"
    override val resize = "Zmeniť veľkosť"

    override fun updateFailed(why: String) = "Aktualizácia zlyhala: $why"
    override fun stillThisVersion(current: String) = "Stále je to LingoSmash $current."
    override fun available(version: String, current: String) = "Je k dispozícii LingoSmash $version, toto je $current."
    override val noBuildHere = "Pre tento počítač nemá zostavenie."
    override fun cannotUpdateItself(obstacle: String) = "Táto kópia sa nedokáže aktualizovať sama: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current je najnovšia verzia."
    override fun versionIsSet(version: String, current: String) =
        "Toto je LingoSmash $current. Vaša organizácia nastavila verziu $version, ktorá nie je novšia."
    override fun checkFailed(message: String) = "Nepodarilo sa zistiť, či je k dispozícii nová verzia: $message."
    override val noVersionToCompare = "Toto zostavenie nemá verziu na porovnanie."
    override val lookingForUpdate = "Hľadá sa aktualizácia…"
    override val noUpdateFound = "Nenašla sa žiadna aktualizácia"
    override fun cannotInstallHere(version: String) = "LingoSmash $version sa tu nedokáže nainštalovať sám: stiahnite ho z jeho stránky"
    override fun checkingUpdate(version: String, percent: Long) = "Overuje sa LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Sťahuje sa LingoSmash $version… $percent %"
    override val restarting = "Reštartuje sa…"
    override fun updateTo(version: String) = "Aktualizovať na LingoSmash $version"
    override fun versionAvailable(version: String) = "Je k dispozícii LingoSmash $version"
    override fun updatedTo(version: String) = "Aktualizované na LingoSmash $version · Čo je nové"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version sa dá stiahnuť aj z jeho stránky."
    override val checkDaily = "Kontrolovať denne"
    override val no = "Nie"
    override val lookForNewVersions = "Hľadať nové verzie?"
    override val lookQuestion = "LingoSmash sa môže raz denne opýtať GitHubu, či je k dispozícii nová verzia, a povedať vám " +
            "to tu. Požiadavka obsahuje len názov a verziu programu; to, čo prekladáte, zostáva na tomto počítači. Dá sa to " +
            "zmeniť v nastaveniach."
    override val updateAndRestart = "Aktualizovať a reštartovať"
    override val openDownloadPage = "Otvoriť stránku na stiahnutie"
    override val notNow = "Teraz nie"
    override val updates = "Aktualizácie"

    override val openTranslator = "Otvoriť prekladač"
    override val translateClipboard = "Preložiť schránku"
    override val quit = "Ukončiť"
}
