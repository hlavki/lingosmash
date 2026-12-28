package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/**
 * The window in French, addressing the user as the website does (vous), with its typography: a narrow no-break
 * space before a colon, a semicolon and a question mark, and sizes in octets (Go, Mo/s).
 */
object French : Texts {
    override val decimalSeparator = ','

    private val names = LanguageNames("fr")

    override fun languageName(language: Language) = names.of(language)

    override fun gigabytes(bytes: Long) = "${decimal(bytes / 1e9)} Go"
    override fun gibibytes(bytes: Long) = "${decimal(bytes / (1024.0 * 1024 * 1024))} Gio"
    override fun megabytesPerSecond(bytesPerSecond: Double) = "${decimal(bytesPerSecond / 1e6, digits = 0)} Mo/s"
    override fun tokensPerSecond(perSecond: Double, digits: Int) = decimal(perSecond, digits).let { "$it ${if (it == "1") "jeton" else "jetons"}/s" }

    override val loadingModel = "Chargement du modèle…"
    override fun checkingModel(model: String) = "Vérification de $model"
    override fun downloadingModel(model: String) = "Téléchargement de $model"
    override fun checked(percent: Long) = "$percent % vérifiés"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} sur ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) =
        "Une seule fois$NB: le modèle ($licence) est conservé pour tous les démarrages suivants."
    override fun askDownload(model: String) = "Télécharger $model$NB?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash traduit avec un modèle qui tourne sur cet ordinateur. Il est téléchargé une seule fois$NB: $size " +
                "depuis Hugging Face (licence $licence), dans $folder. Ensuite, la traduction n’a plus besoin d’Internet."
    override fun download(size: String) = "Télécharger $size"
    override fun keepUsing(model: String) = "Garder $model"
    override val chooseAnotherModel = "Choisir un autre modèle"
    override val cannotStart = "Le traducteur ne peut pas démarrer"

    override val typeOrPaste = "Saisissez ou collez le texte à traduire"
    override val paste = "Coller"
    override val clear = "Effacer"
    override fun characters(count: Int) = "$count ${if (count <= 1) "caractère" else "caractères"}"
    override val copy = "Copier"
    override val swapLanguages = "Inverser les langues"
    override val detectLanguage = "Détecter la langue"
    override fun detected(language: String) = "$language · détectée"
    override val noLanguageMatches = "Aucune langue ne correspond"
    override val search = "Rechercher"
    override fun alreadyIn(target: String, second: String) = "Déjà en $target, donc en $second"
    override val cutShort = "coupée à la limite de jetons"
    override fun unexpectedError(message: String) = "erreur inattendue$NB: $message"
    override fun details(note: String) = "$note (détails)"

    override val chooseDocument = "Document…"
    override val dropDocument = "Déposez un document .docx, .odt ou .pdf pour le traduire"
    override val waiting = "En attente"
    override fun doneOf(done: Int, total: Int) = "$done sur $total"
    override val stop = "Arrêter"
    override fun savedAs(name: String) = "Enregistré sous le nom $name, à côté de l’original"
    override val textOnly = "texte seul, sans images ni mise en page"
    override fun formattingLost(paragraphs: Int) =
        "mise en forme perdue dans $paragraphs ${if (paragraphs <= 1) "paragraphe" else "paragraphes"}"
    override fun notWhollyTranslated(paragraphs: Int) =
        "$paragraphs ${if (paragraphs <= 1) "paragraphe n’est pas entièrement traduit" else "paragraphes ne sont pas entièrement traduits"}"
    override val open = "Ouvrir"
    override val showInFolder = "Afficher dans le dossier"
    override val notTranslated = "La traduction a échoué. La fenêtre indique pourquoi."
    override val tryAgain = "Réessayer"
    override fun takeOffList(name: String) = "Retirer $name de la liste"

    override val menu = "Menu"
    override val settingsItem = "Paramètres…"
    override val checkForUpdatesItem = "Rechercher des mises à jour…"
    override val aboutItem = "À propos de LingoSmash"
    override val close = "Fermer"
    override val thisComputer = "Cet ordinateur"
    override val measuring = "Mesure de la mémoire, du disque et de la vitesse…"
    override val computerNotMeasured = "La vérification n’a pas pu mesurer cet ordinateur."
    override val processor = "Processeur"
    override fun threads(cpu: String, cores: Int) = "$cpu, $cores threads"
    override val memory = "Mémoire"
    override fun memoryFree(total: String, free: String) = "$total, $free libres en ce moment"
    override val graphics = "Carte graphique"
    override val noUsableGraphics = "aucune que llama.cpp puisse utiliser"
    override val graphicsUnknown = "inconnue (llama.cpp n’est pas chargé)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "intégrée" else "avec sa propre mémoire"}"
    override val disk = "Disque"
    override val freeSpaceUnknown = "espace libre inconnu"
    override fun freeForModels(size: String) = "$size libres pour les modèles"
    override fun onDevice(device: String) = "sur $device"
    override val descriptor = "La traduction sur ordinateur, sans accroc"
    override val licence = "Logiciel libre sous la GNU Affero General Public License, version 3 ou ultérieure."
    override fun sourceCode(url: String) = "Code source$NB: $url"
    override val builtOn = "Repose sur llama.cpp (MIT). Modèles$NB: Hy-MT3 de Tencent (Apache-2.0), TranslateGemma de Google " +
            "(Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "Fonctionne bien ici" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "Lent ici" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "Trop lent pour cet ordinateur" + about(tokensPerSecond)
    override val needsMoreMemory = "Demande plus de mémoire que n’en a cet ordinateur"
    override val noDiskSpace = "Pas assez d’espace libre sur le disque"
    override fun needed(size: String) = "$size nécessaires"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "Lent sur cet ordinateur" + about(tokensPerSecond)
    override val tooBigForMemory = "Trop gros pour la mémoire de cet ordinateur"
    override val serverRunsModel = "Le modèle tourne sur le serveur$NB: cet ordinateur ne lui envoie que le texte."
    override fun alsoRunsWellHere(model: String) = "$model fonctionnerait bien aussi sur cet ordinateur."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "$model, le meilleur des modèles, fonctionne bien ici${if (chooseIt) "$NB: choisissez-le dans les paramètres" else ""}."
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model fonctionne bien ici${if (chooseIt) "$NB: choisissez-le dans les paramètres" else ""}."
    override fun betterButSlow(model: String) = "$model traduit mieux, mais lentement sur cet ordinateur."
    override val modelsRunSlowly = "Les modèles sont lents ici."
    override val computerTooSmall = "Cet ordinateur est trop petit pour les modèles."
    override val elsewhere = "Un ordinateur plus rapide de votre réseau peut se charger de la traduction. Lancez-y llama-server " +
            "avec le modèle, puis saisissez l’adresse du serveur ici, dans les paramètres. Le texte reste sur votre réseau."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", environ ${tokensPerSecond(it)}" } ?: ""

    override val settings = "Paramètres"
    override val general = "Général"
    override val models = "Modèles"
    override val interfaceLanguage = "Langue de l’interface"
    override val systemDefault = "Par défaut"
    override fun followsSystem(language: String) = "Par défaut, la langue du système$NB: $language"
    override fun noFontFor(languages: String) = "Sans police sur cet ordinateur$NB: $languages"
    override val formOfAddress = "Forme d’adresse"
    override val formOfAddressExample = "Vous ou tu, en allemand Sie ou du"
    override val modelsChoice = "Au choix du modèle"
    override val formal = "Vous"
    override val informal = "Tu"
    override val glossary = "Glossaire"
    override val glossaryExplained = "Un fichier de vos termes$NB: un terme, une tabulation, sa traduction"
    override val chooseFile = "Choisir…"
    override fun stopUsing(name: String) = "Ne plus utiliser $name"
    override fun glossaryInUse(name: String) = "Glossaire$NB: $name"
    override val glossaryNotForModel = "Glossaire non utilisé$NB: seul Hy-MT3 en accepte un"
    override val glossaryNotForServer = "Glossaire non utilisé$NB: un serveur LingoSmash n’en accepte pas encore"
    override fun textAlreadyIn(language: String) = "Texte déjà en $language"
    override val goesIntoThisLanguage = "Va dans cette langue à la place"
    override val doubleCopyOpens = "Ctrl+C+C ouvre"
    override val copyTwice = "Copiez un texte deux fois pour le traduire"
    override val aPopup = "Une petite fenêtre"
    override val thisWindow = "Cette fenêtre"
    override val keepOriginal = "Garder l’original dans les documents traduits"
    override val originalAbove = "Chaque paragraphe, puis sa traduction"
    override val lookDaily = "Chercher les nouvelles versions chaque jour"
    override val asksGitHubDaily = "Interroge GitHub une fois par jour"
    override fun onlyVersion(version: String) = "Seulement $version"
    override val setByOrganisation = "Défini par votre organisation"
    override fun licenceRanOut(organisation: String, day: String) = "La licence LingoSmash Enterprise de $organisation a expiré le $day"
    override fun licensedTo(organisation: String, day: String) = "Défini par votre organisation ($organisation, licence jusqu’au $day)"
    override val licenceUnchecked = "La licence de votre organisation n’a pas pu être vérifiée$NB: son serveur n’a pas répondu"
    override val settingsChanged = "Les réglages de votre organisation ont changé. Relancez LingoSmash."
    override val translateWith = "Traduire avec"
    override val aServer = "Un serveur"
    override val serverAddress = "Adresse"
    override val serverKey = "Clé d’API, si nécessaire"
    override val connect = "Se connecter"
    override val connecting = "Connexion…"
    override fun connectedTo(model: String) = "Connecté$NB: $model"
    override val noServerAddress = "Saisissez une adresse comme http://host:8080 ou grpc://host:8070."
    override val serverNotReached = "Le serveur est injoignable."
    override val serverGetsText = "Le texte que vous traduisez est envoyé à ce serveur. La transmission n’est chiffrée que si " +
            "l’adresse commence par https:// ou grpcs://."
    override val serverOutdated = "Le serveur est trop ancien$NB: certains réglages restent sans effet"
    override val checkingComputer = "Vérification de cet ordinateur…"
    override fun onThisComputer(size: String) = "$size sur cet ordinateur"
    override val checkThisComputer = "Vérifier cet ordinateur…"
    override fun downloadOf(size: String) = "$size à télécharger"
    override val notDownloadedHere = "pas de téléchargement$NB: défini par votre organisation"
    override val asksForSource = "demande la langue source"
    override fun remove(size: String) = "Supprimer $size"

    override val removeItem = "Supprimer"
    override val keepIt = "Le garder"
    override fun removeQuestion(model: String) = "Supprimer $model$NB?"
    override fun removeExplained(freed: String, size: String) =
        "Cela libère $freed. Si vous le choisissez à nouveau, il sera de nouveau téléchargé ($size)."
    override fun removed(model: String, freed: String) = "$model supprimé$NB: $freed libérés"
    override val notRemoved = "Le modèle n’a pas pu être supprimé"
    override val keepThem = "Les garder"
    override fun freeQuestion(size: String) = "Libérer $size$NB?"
    override val freeExplained = "Ces modèles sont sur cet ordinateur et le traducteur ne les utilise pas en ce moment. Un " +
            "modèle supprimé est de nouveau téléchargé quand vous le choisissez."

    override val translating = "Traduction…"
    override val openInWindow = "Ouvrir dans la fenêtre"
    override val resize = "Redimensionner"

    override fun updateFailed(why: String) = "La mise à jour a échoué$NB: $why"
    override fun stillThisVersion(current: String) = "C’est toujours LingoSmash $current."
    override fun available(version: String, current: String) = "LingoSmash $version est disponible$NB; vous avez $current."
    override val noBuildHere = "Elle n’existe pas pour cet ordinateur."
    override fun cannotUpdateItself(obstacle: String) = "Cette copie ne peut pas se mettre à jour elle-même$NB: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash $current est la dernière version."
    override fun versionIsSet(version: String, current: String) =
        "Ceci est LingoSmash $current. Votre organisation a défini la version $version, qui n’est pas plus récente."
    override fun checkFailed(message: String) = "Impossible de chercher une nouvelle version$NB: $message."
    override val noVersionToCompare = "Cette compilation n’a pas de version à comparer."
    override val lookingForUpdate = "Recherche de la mise à jour…"
    override val noUpdateFound = "Aucune mise à jour trouvée"
    override fun cannotInstallHere(version: String) =
        "LingoSmash $version ne peut pas s’installer ici$NB: téléchargez-le depuis sa page"
    override fun checkingUpdate(version: String, percent: Long) = "Vérification de LingoSmash $version… $percent %"
    override fun downloadingUpdate(version: String, percent: Long) = "Téléchargement de LingoSmash $version… $percent %"
    override val restarting = "Redémarrage…"
    override fun updateTo(version: String) = "Mettre à jour vers LingoSmash $version"
    override fun versionAvailable(version: String) = "LingoSmash $version est disponible"
    override fun updatedTo(version: String) = "Mis à jour vers LingoSmash $version · Nouveautés"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version peut aussi être téléchargé depuis sa page."
    override val checkDaily = "Chercher chaque jour"
    override val no = "Non"
    override val lookForNewVersions = "Chercher les nouvelles versions$NB?"
    override val lookQuestion = "Une fois par jour, LingoSmash peut demander à GitHub s’il existe une nouvelle version, et le " +
            "signaler ici. La requête ne contient que le nom et la version du programme$NB; ce que vous traduisez reste sur cet " +
            "ordinateur. Vous pouvez changer cela dans les paramètres."
    override val updateAndRestart = "Mettre à jour et redémarrer"
    override val openDownloadPage = "Ouvrir la page de téléchargement"
    override val notNow = "Pas maintenant"
    override val updates = "Mises à jour"

    override val openTranslator = "Ouvrir le traducteur"
    override val translateClipboard = "Traduire le presse-papiers"
    override val quit = "Quitter"
}

/** The narrow no-break space French puts before a colon, a semicolon and a question mark, as its website does. */
private const val NB = "\u202F"
