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
    override fun keptForLaterStarts(licence: String) = "ダウンロードは1回だけです。次回以降は保存したモデル（$licence）を使います。"
    override fun askDownload(model: String) = "${model}をダウンロードしますか？"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmashはこのコンピューター上でモデルを使って翻訳します。初回のみ、Hugging Faceからモデル（$size、ライセンス：$licence）をダウンロードし、" +
        "${folder}に保存します。以後はオフラインで翻訳できます。"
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
    override val dropDocument = ".docx、.odt、.pdfのいずれかのファイルをここにドロップすると翻訳します"
    override val waiting = "待機中"
    override fun doneOf(done: Int, total: Int) = "$done / $total"
    override val stop = "中止"
    override fun savedAs(name: String) = "元のファイルと同じフォルダーに${name}として保存しました"
    override val textOnly = "テキストのみ、画像とレイアウトなし"
    override fun formattingLost(paragraphs: Int) = "${paragraphs}段落で書式が失われました"
    override fun notWhollyTranslated(paragraphs: Int) = "${paragraphs}段落に未翻訳の箇所があります"
    override val open = "開く"
    override val showInFolder = "フォルダーで表示"
    override val notTranslated = "翻訳できませんでした。理由はウィンドウに表示されています。"
    override val tryAgain = "再試行"
    override fun takeOffList(name: String) = "${name}をリストから外す"

    override val menu = "メニュー"
    override val settingsItem = "設定…"
    override val checkForUpdatesItem = "更新を確認…"
    override val aboutItem = "LingoSmashについて"
    override val close = "閉じる"
    override val thisComputer = "このコンピューター"
    override val measuring = "メモリとディスクの容量、処理速度を測定中…"
    override val computerNotMeasured = "このコンピューターを診断できませんでした。"
    override val processor = "プロセッサ"
    override fun threads(cpu: String, cores: Int) = "$cpu、${cores}スレッド"
    override val memory = "メモリ"
    override fun memoryFree(total: String, free: String) = "$total（現在の空き容量：$free）"
    override val graphics = "グラフィックス"
    override val noUsableGraphics = "llama.cppで使えるものはありません"
    override val graphicsUnknown = "不明（llama.cppが読み込まれていません）"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name、${if (integrated) "内蔵" else "専用メモリあり"}"
    override val disk = "ディスク"
    override val freeSpaceUnknown = "空き容量は不明"
    override fun freeForModels(size: String) = "モデル用の空き容量：$size"
    override fun onDevice(device: String) = "${device}を使用"
    override val descriptor = "手間のかからないデスクトップ翻訳"
    override val licence = "GNU Affero General Public License（バージョン3以降）に基づくフリーソフトウェアです。"
    override fun sourceCode(url: String) = "ソースコード：$url"
    override val builtOn =
        "llama.cpp（MIT）を使用しています。モデル：TencentのHy-MT3（Apache-2.0）、GoogleのTranslateGemma（Gemma Terms of Use）。"

    override fun runsWellHere(tokensPerSecond: Double?) = "この環境では快適に動作" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "この環境では低速" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "このコンピューターでは遅すぎます" + about(tokensPerSecond)
    override val needsMoreMemory = "このコンピューターのメモリでは足りません"
    override val noDiskSpace = "ディスクの空き容量が足りません"
    override fun needed(size: String) = "${size}が必要"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "このコンピューターでは低速" + about(tokensPerSecond)
    override val tooBigForMemory = "モデルが大きすぎて、このコンピューターのメモリに収まりません"
    override val serverRunsModel = "モデルはサーバーで動作します。このコンピューターはテキストを送るだけです。"
    override fun alsoRunsWellHere(model: String) = "このコンピューターなら、${model}も快適に動作します。"
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "最も高性能なモデルの${model}が、このコンピューターで快適に動作します。${if (chooseIt) "設定で選択してください。" else ""}"
    override fun runsWell(model: String, chooseIt: Boolean) =
        "このコンピューターでは${model}が快適に動作します。${if (chooseIt) "設定で選択してください。" else ""}"
    override fun betterButSlow(model: String) = "${model}のほうが翻訳の質は高いですが、このコンピューターでは動作が遅くなります。"
    override val modelsRunSlowly = "このコンピューターではモデルの動作が遅くなります。"
    override val computerTooSmall = "このコンピューターの性能では、モデルを動かせません。"
    override val elsewhere = "ネットワーク内のより高速なコンピューターに翻訳を任せられます。そのコンピューターでモデルを指定してllama-serverを起動し、" +
            "設定でそのアドレスを入力してください。テキストがネットワークの外に出ることはありません。"

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { "、約${tokensPerSecond(it)}" } ?: ""

    override val settings = "設定"
    override val general = "全般"
    override val models = "モデル"
    override val interfaceLanguage = "表示言語"
    override val systemDefault = "デフォルト"
    override fun followsSystem(language: String) = "デフォルトではシステムの言語を使います（$language）"
    override fun noFontFor(languages: String) = "次の言語に対応するフォントがこのコンピューターにありません：$languages"
    override val formOfAddress = "相手の呼び方"
    override val formOfAddressExample = "スロバキア語のvyとty、ドイツ語のSieとdu"
    override val modelsChoice = "モデルに任せる"
    override val formal = "丁寧な表現"
    override val informal = "くだけた表現"
    override val glossary = "用語集"
    override val glossaryExplained = "用語と訳語をタブで区切ったファイル"
    override val chooseFile = "選択…"
    override fun stopUsing(name: String) = "${name}の使用をやめる"
    override fun glossaryInUse(name: String) = "用語集：$name"
    override val glossaryNotForModel = "用語集は適用されません。対応モデルはHy-MT3のみです"
    override val glossaryNotForServer = "用語集は適用されません。LingoSmashサーバーはまだ対応していません"
    override fun textAlreadyIn(language: String) = "テキストがすでに${language}の場合"
    override val goesIntoThisLanguage = "代わりにこの言語に翻訳します"
    override val doubleCopyOpens = "Ctrl+C+Cで開く画面"
    override val copyTwice = "2回続けてコピーすると翻訳します"
    override val aPopup = "ポップアップ"
    override val thisWindow = "このウィンドウ"
    override val keepOriginal = "翻訳したドキュメントに原文を残す"
    override val originalAbove = "原文の各段落の下に訳文を表示"
    override val lookDaily = "新しいバージョンを毎日確認"
    override val asksGitHubDaily = "1日1回、GitHubに問い合わせます"
    override fun onlyVersion(version: String) = "${version}のみ"
    override val setByOrganisation = "組織によって設定されています"
    override fun licenceRanOut(organisation: String, day: String) = "${organisation}のLingoSmash Enterpriseライセンスは${day}に失効しました"
    override fun licensedTo(organisation: String, day: String) = "組織によって設定されています（$organisation、ライセンスは${day}まで）"
    override val licenceUnchecked = "サーバーが応答しなかったため、組織のライセンスを確認できませんでした"
    override val settingsChanged = "組織の設定が変更されました。LingoSmashを再起動してください。"
    override val translateWith = "翻訳方法"
    override val aServer = "サーバー"
    override val serverAddress = "アドレス"
    override val serverKey = "APIキー（必要な場合）"
    override val connect = "接続"
    override val connecting = "接続中…"
    override fun connectedTo(model: String) = "接続済み：$model"
    override val noServerAddress = "アドレスを入力してください（例：http://host:8080 または grpc://host:8070）。"
    override val serverNotReached = "サーバーに接続できませんでした。"
    override val serverGetsText = "翻訳するテキストはこのサーバーに送信されます。通信が暗号化されるのは https:// または grpcs:// を使う場合だけです。"
    override val serverOutdated = "サーバーのバージョンが古いため、一部の設定が反映されません"
    override val checkingComputer = "このコンピューターを診断中…"
    override fun onThisComputer(size: String) = "このコンピューターでの使用容量：$size"
    override val checkThisComputer = "このコンピューターを診断…"
    override fun downloadOf(size: String) = "ダウンロード：$size"
    override val notDownloadedHere = "未ダウンロード（組織の設定による）"
    override val asksForSource = "原文の言語が必要"
    override fun remove(size: String) = "${size}を削除"

    override val removeItem = "削除"
    override val keepIt = "残す"
    override fun removeQuestion(model: String) = "${model}を削除しますか？"
    override fun removeExplained(freed: String, size: String) = "削除すると${freed}の空き容量を確保できます。次に選択すると、モデル（$size）を再ダウンロードします。"
    override fun removed(model: String, freed: String) = "${model}を削除し、${freed}の空き容量を確保しました"
    override val notRemoved = "モデルを削除できませんでした"
    override val keepThem = "残す"
    override fun freeQuestion(size: String) = "${size}の空き容量を確保しますか？"
    override val freeExplained = "これらのモデルはこのコンピューターに保存されていますが、翻訳ツールでは現在使っていません。" +
        "削除しても、次に選択したときに再ダウンロードします。"

    override val translating = "翻訳中…"
    override val openInWindow = "ウィンドウで開く"
    override val resize = "サイズを変更"

    override fun updateFailed(why: String) = "更新に失敗しました：$why"
    override fun stillThisVersion(current: String) = "引き続きLingoSmash ${current}を使用しています。"
    override fun available(version: String, current: String) = "LingoSmash ${version}が公開されています。現在のバージョンは${current}です。"
    override val noBuildHere = "このコンピューター用のビルドはありません。"
    override fun cannotUpdateItself(obstacle: String) = "この環境ではLingoSmashを自動更新できません：$obstacle。"
    override fun latestVersion(current: String) = "LingoSmash ${current}は最新バージョンです。"
    override fun versionIsSet(version: String, current: String) =
        "現在はLingoSmash ${current}を使用中です。組織が指定したのは同じか、それ以前のバージョン（${version}）です。"
    override fun checkFailed(message: String) = "新しいバージョンを確認できませんでした：$message。"
    override val noVersionToCompare = "このビルドには比較に必要なバージョン情報がありません。"
    override val lookingForUpdate = "更新を探しています…"
    override val noUpdateFound = "更新は見つかりませんでした"
    override fun cannotInstallHere(version: String) =
        "この環境ではLingoSmash ${version}を自動インストールできません。リリースページからダウンロードしてください"
    override fun checkingUpdate(version: String, percent: Long) = "LingoSmash ${version}を検証中… $percent%"
    override fun downloadingUpdate(version: String, percent: Long) = "LingoSmash ${version}をダウンロード中… $percent%"
    override val restarting = "再起動中…"
    override fun updateTo(version: String) = "LingoSmash ${version}に更新"
    override fun versionAvailable(version: String) = "LingoSmash ${version}が公開されています"
    override fun updatedTo(version: String) = "LingoSmash ${version}に更新しました · 変更点"
    override fun alsoOnItsPage(version: String) = "LingoSmash ${version}はリリースページからもダウンロードできます。"
    override val checkDaily = "毎日確認"
    override val no = "いいえ"
    override val lookForNewVersions = "新しいバージョンを確認しますか？"
    override val lookQuestion = "LingoSmashでは、1日1回GitHubで新しいバージョンを確認し、見つかればここでお知らせできます。" +
        "送信するのはアプリ名とバージョンだけです。翻訳する内容はこのコンピューターに残ります。更新の確認は設定でオン・オフを切り替えられます。"
    override val updateAndRestart = "更新して再起動"
    override val openDownloadPage = "ダウンロードページを開く"
    override val notNow = "後で"
    override val updates = "更新"

    override val openTranslator = "翻訳ツールを開く"
    override val translateClipboard = "クリップボードの内容を翻訳"
    override val quit = "終了"
}
