package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/**
 * The window in Japanese: noun phrases on labels and buttons, desu/masu in sentences, full-width punctuation, and no
 * space between Japanese and Latin letters or digits.
 */
object Japanese : Texts {
    override val decimalSeparator = '.'
    override val fullStop = '。'

    private val names = LanguageNames("ja")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = "${decimal(perSecond, digits)}トークン/秒"
    override fun seconds(seconds: Double) = "${decimal(seconds)}秒"

    override val loadingModel = "モデルを読み込み中…"
    override fun checkingModel(model: String) = "${model}を検証中"
    override fun downloadingModel(model: String) = "${model}をダウンロード中"
    override fun checked(percent: Long) = "$percent%検証済み"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} / ${gigabytes(total)}、${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "ダウンロードは1回だけです。モデル（$licence）は保存され、次回以降の起動でも使われます。"
    override fun askDownload(model: String) = "${model}をダウンロードしますか？"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmashは、このコンピューターで動作するモデルで翻訳します。モデルのダウンロードは1回だけです。Hugging Faceから$size" +
                "（ライセンス：$licence）をダウンロードし、${folder}に保存します。その後の翻訳にインターネットは不要です。"
    override fun download(size: String) = "${size}をダウンロード"
    override fun keepUsing(model: String) = "${model}を引き続き使用"
    override val chooseAnotherModel = "別のモデルを選択"
    override val cannotStart = "翻訳ツールを起動できません"

    override val typeOrPaste = "翻訳するテキストを入力または貼り付け"
    override val paste = "貼り付け"
    override val clear = "クリア"
    override fun characters(count: Int) = "${count}文字"
    override val copy = "コピー"
    override val swapLanguages = "言語を入れ替え"
    override val detectLanguage = "言語を検出"
    override fun detected(language: String) = "$language · 検出済み"
    override val noLanguageMatches = "一致する言語がありません"
    override val search = "検索"
    override fun alreadyIn(target: String, second: String) = "すでに${target}のため、${second}に翻訳"
    override val cutShort = "トークン数の上限で中断"
    override fun timeAndSpeed(time: String, speed: String, complete: Boolean) = "$time、$speed" + if (complete) "" else "（$cutShort）"
    override fun unexpectedError(message: String) = "予期しないエラー：$message"
    override fun details(note: String) = "$note（詳細）"

    override val chooseDocument = "ドキュメント…"
    override val dropDocument = ".docx、.odt、.pdfのドキュメントをここにドロップすると翻訳します"
    override val waiting = "待機中"
    override fun doneOf(done: Int, total: Int) = "$done / $total"
    override val stop = "中止"
    override fun savedAs(name: String) = "元のファイルと同じフォルダーに${name}として保存しました"
    override val textOnly = "テキストのみ、画像とレイアウトなし"
    override fun formattingLost(paragraphs: Int) = "${paragraphs}個の段落で書式が失われました"
    override fun notWhollyTranslated(paragraphs: Int) = "${paragraphs}個の段落は完全には翻訳されていません"
    override val open = "開く"
    override val showInFolder = "フォルダーに表示"
    override val notTranslated = "翻訳できませんでした。理由はウィンドウに表示されています。"
    override val tryAgain = "再試行"
    override fun takeOffList(name: String) = "${name}をリストから外す"

    override val menu = "メニュー"
    override val settingsItem = "設定…"
    override val checkForUpdatesItem = "更新を確認…"
    override val aboutItem = "LingoSmashについて"
    override val close = "閉じる"
    override val thisComputer = "このコンピューター"
    override val measuring = "メモリ、ディスク、速度を測定中…"
    override val computerNotMeasured = "このコンピューターを診断できませんでした。"
    override val processor = "プロセッサ"
    override fun threads(cpu: String, cores: Int) = "$cpu、${cores}スレッド"
    override val memory = "メモリ"
    override fun memoryFree(total: String, free: String) = "$total、現在の空き$free"
    override val graphics = "グラフィックス"
    override val noUsableGraphics = "llama.cppで使えるものはありません"
    override val graphicsUnknown = "不明（llama.cppが読み込まれていません）"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name、${if (integrated) "内蔵" else "専用メモリあり"}"
    override val disk = "ディスク"
    override val freeSpaceUnknown = "空き容量は不明"
    override fun freeForModels(size: String) = "モデル用の空き$size"
    override fun onDevice(device: String) = "${device}を使用"
    override val descriptor = "手間のかからないデスクトップ翻訳"
    override val licence = "GNU Affero General Public Licenseバージョン3以降に基づくフリーソフトウェアです。"
    override fun sourceCode(url: String) = "ソースコード：$url"
    override val builtOn =
        "llama.cpp（MIT）を使用しています。モデル：TencentのHy-MT3（Apache-2.0）、GoogleのTranslateGemma（Gemma Terms of Use）。"

    override fun runsWellHere(tokensPerSecond: Double?) = "ここで快適に動作" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "ここでは低速" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "このコンピューターでは遅すぎます" + about(tokensPerSecond)
    override val needsMoreMemory = "このコンピューターのメモリでは足りません"
    override val noDiskSpace = "ディスクの空き容量が足りません"
    override fun needed(size: String) = "${size}が必要"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "このコンピューターでは低速" + about(tokensPerSecond)
    override val tooBigForMemory = "このコンピューターのメモリには大きすぎます"
    override val serverRunsModel = "モデルはサーバーで動作します。このコンピューターはテキストを送るだけです。"
    override fun alsoRunsWellHere(model: String) = "${model}は、このコンピューターでも快適に動作します。"
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "最も優れたモデルの${model}が、ここで快適に動作します。${if (chooseIt) "設定で選択できます。" else ""}"
    override fun runsWell(model: String, chooseIt: Boolean) =
        "${model}は、ここで快適に動作します。${if (chooseIt) "設定で選択できます。" else ""}"
    override fun betterButSlow(model: String) = "${model}のほうが翻訳は優れていますが、このコンピューターでは低速です。"
    override val modelsRunSlowly = "ここではモデルの動作が低速です。"
    override val computerTooSmall = "このコンピューターの性能では、モデルを動かせません。"
    override val elsewhere = "ネットワーク内のより高速なコンピューターに翻訳を任せられます。そのコンピューターでモデルを指定してllama-serverを起動し、" +
            "設定でそのアドレスを入力してください。テキストがネットワークの外に出ることはありません。"

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { "、約${tokensPerSecond(it)}" } ?: ""

    override val settings = "設定"
    override val general = "全般"
    override val models = "モデル"
    override val interfaceLanguage = "表示言語"
    override val systemDefault = "デフォルト"
    override fun followsSystem(language: String) = "デフォルトはシステムの言語：$language"
    override fun noFontFor(languages: String) = "このコンピューターにフォントがない言語：$languages"
    override val formOfAddress = "敬称と親称"
    override val formOfAddressExample = "スロバキア語のvyとty、ドイツ語のSieとdu"
    override val modelsChoice = "モデルに任せる"
    override val formal = "敬称"
    override val informal = "親称"
    override val glossary = "用語集"
    override val glossaryExplained = "用語のファイル：用語、タブ、訳語"
    override val chooseFile = "選択…"
    override fun stopUsing(name: String) = "${name}の使用をやめる"
    override fun glossaryInUse(name: String) = "用語集：$name"
    override val glossaryNotForModel = "用語集は未使用：対応するのはHy-MT3だけです"
    override val glossaryNotForServer = "用語集は未使用：LingoSmashサーバーはまだ対応していません"
    override fun textAlreadyIn(language: String) = "テキストがすでに${language}の場合"
    override val goesIntoThisLanguage = "代わりにこの言語に翻訳します"
    override val doubleCopyOpens = "Ctrl+C+Cで開く画面"
    override val copyTwice = "2回続けてコピーすると翻訳します"
    override val aPopup = "ポップアップ"
    override val thisWindow = "このウィンドウ"
    override val keepOriginal = "翻訳したドキュメントに原文を残す"
    override val originalAbove = "各段落の後にその訳文"
    override val lookDaily = "新しいバージョンを毎日確認"
    override val asksGitHubDaily = "1日1回、GitHubに問い合わせます"
    override fun onlyVersion(version: String) = "${version}のみ"
    override val setByOrganisation = "組織によって設定されています"
    override fun licenceRanOut(organisation: String, day: String) = "${organisation}の LingoSmash Enterprise ライセンスは${day}に期限が切れました"
    override fun licensedTo(organisation: String, day: String) = "組織によって設定されています（$organisation、ライセンスは${day}まで）"
    override val licenceUnchecked = "組織のライセンスを確認できませんでした：サーバーが応答しませんでした"
    override val settingsChanged = "組織の設定が変更されました。LingoSmash を起動し直してください。"
    override val translateWith = "翻訳方法"
    override val aServer = "サーバー"
    override val serverAddress = "アドレス"
    override val serverKey = "APIキー（必要な場合）"
    override val connect = "接続"
    override val connecting = "接続中…"
    override fun connectedTo(model: String) = "接続済み：$model"
    override val noServerAddress = "http://host:8080やgrpc://host:8070のようなアドレスを入力してください。"
    override val serverNotReached = "サーバーに接続できませんでした。"
    override val serverGetsText = "翻訳するテキストはこのサーバーに送信されます。通信が暗号化されるのは、https://とgrpcs://の場合だけです。"
    override val serverOutdated = "サーバーのバージョンが古いため、一部の設定は効きません"
    override val checkingComputer = "このコンピューターを診断中…"
    override fun onThisComputer(size: String) = "このコンピューターに$size"
    override val checkThisComputer = "このコンピューターを診断…"
    override fun downloadOf(size: String) = "ダウンロード：$size"
    override val notDownloadedHere = "ダウンロードしません：組織によって設定されています"
    override val asksForSource = "原文の言語が必要"
    override fun remove(size: String) = "${size}を削除"

    override val removeItem = "削除"
    override val keepIt = "残す"
    override fun removeQuestion(model: String) = "${model}を削除しますか？"
    override fun removeExplained(freed: String, size: String) = "${freed}の空きができます。もう一度選択すると、再びダウンロードします（$size）。"
    override fun removed(model: String, freed: String) = "${model}を削除しました：${freed}の空きができました"
    override val notRemoved = "モデルを削除できませんでした"
    override val keepThem = "残す"
    override fun freeQuestion(size: String) = "${size}の空きを作りますか？"
    override val freeExplained = "これらのモデルはこのコンピューターにありますが、翻訳ツールは現在使用していません。" +
            "削除したモデルは、選択すると再びダウンロードします。"

    override val translating = "翻訳中…"
    override val openInWindow = "ウィンドウで開く"
    override val resize = "サイズを変更"

    override fun updateFailed(why: String) = "更新に失敗しました：$why"
    override fun stillThisVersion(current: String) = "現在もLingoSmash ${current}のままです。"
    override fun available(version: String, current: String) = "LingoSmash ${version}が公開されています。現在のバージョンは${current}です。"
    override val noBuildHere = "このコンピューター用のビルドはありません。"
    override fun cannotUpdateItself(obstacle: String) = "このコピーは自動で更新できません：$obstacle。"
    override fun latestVersion(current: String) = "LingoSmash ${current}は最新バージョンです。"
    override fun versionIsSet(version: String, current: String) =
        "これは LingoSmash ${current}です。組織が設定したバージョン ${version}は、これより新しくありません。"
    override fun checkFailed(message: String) = "新しいバージョンを確認できませんでした：$message。"
    override val noVersionToCompare = "このビルドには比較できるバージョンがありません。"
    override val lookingForUpdate = "更新を探しています…"
    override val noUpdateFound = "更新は見つかりませんでした"
    override fun cannotInstallHere(version: String) =
        "LingoSmash ${version}はここでは自動でインストールできません。公開ページからダウンロードしてください"
    override fun checkingUpdate(version: String, percent: Long) = "LingoSmash ${version}を検証中… $percent%"
    override fun downloadingUpdate(version: String, percent: Long) = "LingoSmash ${version}をダウンロード中… $percent%"
    override val restarting = "再起動中…"
    override fun updateTo(version: String) = "LingoSmash ${version}に更新"
    override fun versionAvailable(version: String) = "LingoSmash ${version}が公開されています"
    override fun updatedTo(version: String) = "LingoSmash ${version}に更新しました · 変更点"
    override fun alsoOnItsPage(version: String) = "LingoSmash ${version}は公開ページからもダウンロードできます。"
    override val checkDaily = "毎日確認"
    override val no = "いいえ"
    override val lookForNewVersions = "新しいバージョンを確認しますか？"
    override val lookQuestion = "LingoSmashは1日1回、新しいバージョンがあるかをGitHubに問い合わせ、ここでお知らせできます。" +
            "送信するのはプログラムの名前とバージョンだけです。翻訳する内容はこのコンピューターに残ります。設定で変更できます。"
    override val updateAndRestart = "更新して再起動"
    override val openDownloadPage = "ダウンロードページを開く"
    override val notNow = "後で"
    override val updates = "更新"

    override val openTranslator = "翻訳ツールを開く"
    override val translateClipboard = "クリップボードを翻訳"
    override val quit = "終了"
}
