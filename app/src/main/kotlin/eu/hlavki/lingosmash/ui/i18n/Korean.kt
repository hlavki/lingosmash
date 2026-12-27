package eu.hlavki.lingosmash.ui.i18n

import eu.hlavki.lingosmash.Language

/**
 * The window in Korean: noun phrases on labels and buttons, the formal polite style (hamnida) in sentences. After a
 * name that is put in, a noun carries the particle ("Hy-MT3 7B 모델을"), or both forms stand ("을(를)"): which
 * one is right depends on how the name is read.
 */
object Korean : Texts {
    override val decimalSeparator = '.'

    private val names = LanguageNames("ko")

    override fun languageName(language: Language) = names.of(language)

    override fun tokensPerSecond(perSecond: Double, digits: Int) = "${decimal(perSecond, digits)}토큰/초"
    override fun seconds(seconds: Double) = "${decimal(seconds)}초"

    override val loadingModel = "모델을 불러오는 중…"
    override fun checkingModel(model: String) = "$model 확인 중"
    override fun downloadingModel(model: String) = "$model 다운로드 중"
    override fun checked(percent: Long) = "$percent% 확인됨"
    override fun downloaded(done: Long, total: Long, bytesPerSecond: Double) =
        "${decimal(done / 1e9)} / ${gigabytes(total)}, ${megabytesPerSecond(bytesPerSecond)}"
    override fun keptForLaterStarts(licence: String) = "한 번만 다운로드합니다. 모델($licence)은 다음 시작부터 계속 사용할 수 있도록 보관됩니다."
    override fun askDownload(model: String) = "$model 모델을 다운로드하시겠습니까?"
    override fun aboutDownload(size: String, licence: String, folder: String) =
        "LingoSmash는 이 컴퓨터에서 실행되는 모델로 번역합니다. 모델은 한 번만 다운로드합니다. Hugging Face에서 $size" +
                "(라이선스: $licence)를 다운로드하여 $folder 폴더에 저장합니다. 그 후에는 인터넷 없이 번역할 수 있습니다."
    override fun download(size: String) = "$size 다운로드"
    override fun keepUsing(model: String) = "$model 계속 사용"
    override val chooseAnotherModel = "다른 모델 선택"
    override val cannotStart = "번역기를 시작할 수 없습니다"

    override val typeOrPaste = "번역할 텍스트를 입력하거나 붙여넣으세요"
    override val paste = "붙여넣기"
    override val clear = "지우기"
    override fun characters(count: Int) = "${count}자"
    override val copy = "복사"
    override val swapLanguages = "언어 바꾸기"
    override val detectLanguage = "언어 감지"
    override fun detected(language: String) = "$language · 감지됨"
    override val noLanguageMatches = "일치하는 언어가 없습니다"
    override val search = "검색"
    override fun alreadyIn(target: String, second: String) = "이미 ${target}이므로 ${second}로 번역"
    override val cutShort = "토큰 한도에서 잘림"
    override fun unexpectedError(message: String) = "예기치 않은 오류: $message"
    override fun details(note: String) = "$note (자세히)"

    override val chooseDocument = "문서…"
    override val dropDocument = ".docx, .odt 또는 .pdf 문서를 여기에 놓으면 번역합니다"
    override val waiting = "대기 중"
    override fun doneOf(done: Int, total: Int) = "$done / $total"
    override val stop = "중지"
    override fun savedAs(name: String) = "원본과 같은 폴더에 $name 파일로 저장됨"
    override val textOnly = "텍스트만, 그림과 레이아웃 제외"
    override fun formattingLost(paragraphs: Int) = "단락 ${paragraphs}개의 서식이 손실됨"
    override fun notWhollyTranslated(paragraphs: Int) = "단락 ${paragraphs}개가 완전히 번역되지 않음"
    override val open = "열기"
    override val showInFolder = "폴더에서 보기"
    override val notTranslated = "번역할 수 없습니다. 이유는 창에 표시됩니다."
    override val tryAgain = "다시 시도"
    override fun takeOffList(name: String) = "목록에서 $name 제거"

    override val menu = "메뉴"
    override val settingsItem = "설정…"
    override val checkForUpdatesItem = "업데이트 확인…"
    override val aboutItem = "LingoSmash 정보"
    override val close = "닫기"
    override val thisComputer = "이 컴퓨터"
    override val measuring = "메모리, 디스크, 속도를 측정하는 중…"
    override val computerNotMeasured = "이 컴퓨터를 검사할 수 없습니다."
    override val processor = "프로세서"
    override fun threads(cpu: String, cores: Int) = "$cpu, 스레드 ${cores}개"
    override val memory = "메모리"
    override fun memoryFree(total: String, free: String) = "$total, 현재 $free 사용 가능"
    override val graphics = "그래픽"
    override val noUsableGraphics = "llama.cpp에서 사용할 수 있는 장치 없음"
    override val graphicsUnknown = "알 수 없음(llama.cpp를 불러오지 않음)"
    override fun graphicsCard(name: String, integrated: Boolean) = "$name, ${if (integrated) "내장" else "전용 메모리 있음"}"
    override val disk = "디스크"
    override val freeSpaceUnknown = "여유 공간을 알 수 없음"
    override fun freeForModels(size: String) = "모델에 $size 사용 가능"
    override fun onDevice(device: String) = "$device 사용"
    override val descriptor = "번거로움 없는 데스크톱 번역"
    override val licence = "GNU Affero General Public License 버전 3 이상을 따르는 자유 소프트웨어입니다."
    override fun sourceCode(url: String) = "소스 코드: $url"
    override val builtOn =
        "llama.cpp(MIT)를 기반으로 합니다. 모델: Tencent의 Hy-MT3(Apache-2.0), Google의 TranslateGemma(Gemma Terms of Use)."

    override fun runsWellHere(tokensPerSecond: Double?) = "여기서 원활하게 실행됨" + about(tokensPerSecond)
    override fun slowHere(tokensPerSecond: Double?) = "여기서는 느림" + about(tokensPerSecond)
    override fun tooSlow(tokensPerSecond: Double?) = "이 컴퓨터에서는 너무 느림" + about(tokensPerSecond)
    override val needsMoreMemory = "이 컴퓨터의 메모리보다 더 많은 메모리가 필요함"
    override val noDiskSpace = "디스크 여유 공간이 부족함"
    override fun needed(size: String) = "$size 필요"
    override fun slowOnThisComputer(tokensPerSecond: Double?) = "이 컴퓨터에서는 느림" + about(tokensPerSecond)
    override val tooBigForMemory = "이 컴퓨터의 메모리에 비해 너무 큼"
    override val serverRunsModel = "모델은 서버에서 실행됩니다. 이 컴퓨터는 서버에 텍스트만 보냅니다."
    override fun alsoRunsWellHere(model: String) = "$model 모델은 이 컴퓨터에서도 원활하게 실행됩니다."
    override fun bestRunsWell(model: String, chooseIt: Boolean) =
        "가장 뛰어난 $model 모델이 여기서 원활하게 실행됩니다.${if (chooseIt) " 설정에서 선택할 수 있습니다." else ""}"
    override fun runsWell(model: String, chooseIt: Boolean) =
        "$model 모델은 여기서 원활하게 실행됩니다.${if (chooseIt) " 설정에서 선택할 수 있습니다." else ""}"
    override fun betterButSlow(model: String) = "$model 모델은 번역이 더 뛰어나지만 이 컴퓨터에서는 느립니다."
    override val modelsRunSlowly = "여기서는 모델이 느리게 실행됩니다."
    override val computerTooSmall = "이 컴퓨터의 사양으로는 모델을 실행할 수 없습니다."
    override val elsewhere = "네트워크에 있는 더 빠른 컴퓨터가 대신 번역할 수 있습니다. 그 컴퓨터에서 모델을 지정하여 llama-server를 시작하고, " +
            "설정에 그 주소를 입력하세요. 텍스트는 네트워크 밖으로 나가지 않습니다."

    private fun about(tokensPerSecond: Double?) = tokensPerSecond?.let { ", 약 ${tokensPerSecond(it)}" } ?: ""

    override val settings = "설정"
    override val general = "일반"
    override val models = "모델"
    override val interfaceLanguage = "인터페이스 언어"
    override val systemDefault = "기본값"
    override fun followsSystem(language: String) = "기본값은 시스템 언어: $language"
    override val formOfAddress = "높임 표현"
    override val formOfAddressExample = "슬로바키아어 vy 또는 ty, 독일어 Sie 또는 du"
    override val modelsChoice = "모델에 맡김"
    override val formal = "존댓말"
    override val informal = "반말"
    override val glossary = "용어집"
    override val glossaryExplained = "내 용어가 담긴 파일: 용어, 탭, 번역"
    override val chooseFile = "선택…"
    override fun stopUsing(name: String) = "$name 사용 중지"
    override fun glossaryInUse(name: String) = "용어집: $name"
    override val glossaryNotForModel = "용어집 사용 안 함: Hy-MT3만 지원"
    override val glossaryNotForServer = "용어집 사용 안 함: LingoSmash 서버는 아직 지원하지 않음"
    override fun textAlreadyIn(language: String) = "텍스트가 이미 ${language}인 경우"
    override val goesIntoThisLanguage = "대신 이 언어로 번역합니다"
    override val doubleCopyOpens = "Ctrl+C+C로 열기"
    override val copyTwice = "텍스트를 연달아 두 번 복사하면 번역합니다"
    override val aPopup = "팝업"
    override val thisWindow = "이 창"
    override val keepOriginal = "번역된 문서에 원문 유지"
    override val originalAbove = "각 문단 뒤에 번역문"
    override val lookDaily = "매일 새 버전 확인"
    override val asksGitHubDaily = "하루에 한 번 GitHub에서 확인합니다"
    override fun onlyVersion(version: String) = "${version}만"
    override val setByOrganisation = "조직에서 설정함"
    override fun licenceRanOut(organisation: String, day: String) = "${organisation}의 LingoSmash Enterprise 라이선스가 ${day}에 만료되었습니다"
    override val translateWith = "번역 방법"
    override val aServer = "서버"
    override val serverAddress = "주소"
    override val serverKey = "API 키(필요한 경우)"
    override val connect = "연결"
    override val connecting = "연결 중…"
    override fun connectedTo(model: String) = "연결됨: $model"
    override val noServerAddress = "http://host:8080 또는 grpc://host:8070과 같은 주소를 입력하세요."
    override val serverNotReached = "서버에 연결할 수 없습니다."
    override val serverGetsText = "번역할 텍스트는 이 서버로 전송됩니다. https://와 grpcs://만 전송 중에 텍스트를 암호화합니다."
    override val serverOutdated = "서버 버전이 오래됨: 일부 설정이 적용되지 않음"
    override val checkingComputer = "이 컴퓨터를 검사하는 중…"
    override fun onThisComputer(size: String) = "이 컴퓨터에 $size"
    override val checkThisComputer = "이 컴퓨터 검사…"
    override fun downloadOf(size: String) = "$size 다운로드"
    override val notDownloadedHere = "다운로드하지 않음: 조직에서 설정함"
    override val asksForSource = "원문 언어 지정 필요"
    override fun remove(size: String) = "$size 삭제"

    override val removeItem = "삭제"
    override val keepIt = "유지"
    override fun removeQuestion(model: String) = "$model 모델을 삭제하시겠습니까?"
    override fun removeExplained(freed: String, size: String) = "$freed 공간이 확보됩니다. 다시 선택하면 다시 다운로드합니다($size)."
    override fun removed(model: String, freed: String) = "$model 삭제됨: $freed 확보"
    override val notRemoved = "모델을 삭제할 수 없습니다"
    override val keepThem = "유지"
    override fun freeQuestion(size: String) = "$size 공간을 확보하시겠습니까?"
    override val freeExplained = "이 모델들은 이 컴퓨터에 있지만 번역기가 지금 사용하지 않습니다. 삭제한 모델은 선택하면 다시 다운로드합니다."

    override val translating = "번역 중…"
    override val openInWindow = "창에서 열기"
    override val resize = "크기 조정"

    override fun updateFailed(why: String) = "업데이트 실패: $why"
    override fun stillThisVersion(current: String) = "현재 버전은 여전히 LingoSmash ${current}입니다."
    override fun available(version: String, current: String) = "LingoSmash $version 버전이 나왔습니다. 현재 버전은 ${current}입니다."
    override val noBuildHere = "이 컴퓨터용 빌드가 없습니다."
    override fun cannotUpdateItself(obstacle: String) = "이 사본은 스스로 업데이트할 수 없습니다: $obstacle."
    override fun latestVersion(current: String) = "LingoSmash ${current}은(는) 최신 버전입니다."
    override fun versionIsSet(version: String, current: String) =
        "현재 LingoSmash ${current}입니다. 조직에서 설정한 버전 ${version}은(는) 더 최신 버전이 아닙니다."
    override fun checkFailed(message: String) = "새 버전을 확인할 수 없습니다: $message."
    override val noVersionToCompare = "이 빌드에는 비교할 버전이 없습니다."
    override val lookingForUpdate = "업데이트를 찾는 중…"
    override val noUpdateFound = "업데이트를 찾을 수 없습니다"
    override fun cannotInstallHere(version: String) =
        "LingoSmash $version 버전은 여기서 스스로 설치할 수 없습니다. 릴리스 페이지에서 다운로드하세요"
    override fun checkingUpdate(version: String, percent: Long) = "LingoSmash $version 확인 중… $percent%"
    override fun downloadingUpdate(version: String, percent: Long) = "LingoSmash $version 다운로드 중… $percent%"
    override val restarting = "다시 시작하는 중…"
    override fun updateTo(version: String) = "LingoSmash $version 버전으로 업데이트"
    override fun versionAvailable(version: String) = "LingoSmash $version 버전이 나왔습니다"
    override fun updatedTo(version: String) = "LingoSmash $version 버전으로 업데이트됨 · 새로운 기능"
    override fun alsoOnItsPage(version: String) = "LingoSmash $version 버전은 릴리스 페이지에서도 다운로드할 수 있습니다."
    override val checkDaily = "매일 확인"
    override val no = "아니요"
    override val lookForNewVersions = "새 버전을 확인하시겠습니까?"
    override val lookQuestion = "LingoSmash는 하루에 한 번 GitHub에서 새 버전이 있는지 확인하고 여기에 알려 줄 수 있습니다. " +
            "요청에는 프로그램의 이름과 버전만 포함되며, 번역하는 내용은 이 컴퓨터에 남습니다. 설정에서 변경할 수 있습니다."
    override val updateAndRestart = "업데이트 후 다시 시작"
    override val openDownloadPage = "다운로드 페이지 열기"
    override val notNow = "나중에"
    override val updates = "업데이트"

    override val openTranslator = "번역기 열기"
    override val translateClipboard = "클립보드 번역"
    override val quit = "종료"
}
