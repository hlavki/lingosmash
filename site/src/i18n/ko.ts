import type { Texts } from './en';

/** The site's texts in Korean (see en.ts), in the formal polite style (hamnida), as in the window. */
const ko: Texts = {
  meta: {
    title: 'LingoSmash: 번거로움 없는 데스크톱 번역',
    description:
      '어떤 앱에서든 텍스트를 두 번 연달아 복사하면(Ctrl+C+C) 마우스 포인터 옆에 번역문이 표시됩니다. LingoSmash는 내 컴퓨터에서 오프라인으로 작동하며, 내장 업데이트 기능으로 최신 버전을 유지할 수 있습니다. Windows, macOS, Linux에서 무료로 사용할 수 있는 오픈 소스 앱입니다.',
  },
  nav: {
    label: '주 메뉴',
    home: 'LingoSmash 홈',
    modes: '실행 방식',
    features: '기능',
    server: '서버',
    companies: '기업용',
    download: '다운로드',
    contact: '문의',
    coffee: '커피 한 잔 사 주기',
    language: '언어',
  },
  hero: {
    eyebrow: '무료 오픈 소스 · Windows · macOS · Linux',
    title: '언어의 장벽을 허무세요.',
    lead: '어떤 앱에서든 텍스트를 두 번 연달아 복사하면(<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>) 마우스 포인터 옆에 번역문이 표시됩니다. LingoSmash는 내 컴퓨터에서 실행되며 인터넷 연결 없이도 번역할 수 있습니다. 내장 업데이트 기능으로 최신 버전을 유지할 수 있습니다.',
    download: '다운로드',
    source: 'GitHub 소스 코드',
    alt: 'LingoSmash 창: 왼쪽에는 영어 텍스트, 오른쪽에는 슬로바키아어 번역',
  },
  copy: {
    title: '두 번 복사하고 번역문을 읽으세요.',
    steps: [
      '<strong>텍스트를 두 번 복사하세요.</strong> 브라우저, PDF, 이메일, 채팅 어디서든 <kbd>Ctrl</kbd>+<kbd>C</kbd>를 두 번 누르세요(Mac에서는 <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>번역문을 읽으세요.</strong> 마우스 포인터 옆에 작은 팝업이 열리고, 마지막으로 선택한 언어로 번역되는 내용이 차례로 표시됩니다.',
      '<strong>번역문을 복사하거나 작업을 계속하세요.</strong> 한 번 클릭하면 번역문이 복사됩니다. <em>‘창에서 열기’</em>를 누르면 앱 창에서 작업을 이어갈 수 있습니다. <kbd>Esc</kbd>를 누르거나 다른 곳을 클릭하면 팝업이 닫힙니다.',
    ],
    note: '단축키를 따로 설정하거나 다른 앱에 추가 기능을 설치할 필요가 없습니다.',
    alt: 'Ctrl+C+C 팝업에 표시된 슬로바키아어 번역문과 ‘복사’, ‘창에서 열기’ 버튼',
  },
  modes: {
    title: '두 가지 실행 방식 모두 오프라인으로 사용할 수 있습니다.',
    lead: '모델을 다운로드하고 나면 LingoSmash는 인터넷 연결 없이도 작동합니다. 내 컴퓨터에서 번역하면 텍스트가 컴퓨터 밖으로 나가지 않고, 자체 서버를 사용하면 네트워크 안에만 머뭅니다.',
    local: {
      title: '내 컴퓨터에서',
      text: '앱, llama.cpp, 모델이 모두 한 컴퓨터에 있습니다. 모델은 GPU에서 실행되고, GPU가 없으면 CPU에서 실행됩니다. 네트워크를 끊어도 번역은 계속됩니다.',
      note: '별도 설정은 필요 없습니다. <code>lingosmash</code> 명령을 실행하거나 앱 창을 여세요. 처음 번역할 때 모델을 다운로드합니다.',
    },
    server: {
      title: '내 서버에서',
      text: '각 컴퓨터에서 앱을 실행하고, 같은 네트워크에 있는 고성능 컴퓨터 한 대에서 llama.cpp의 <code>llama-server</code>로 모델을 실행합니다. 사양이 낮은 노트북에서도 대형 모델로 번역할 수 있고, 텍스트는 네트워크 밖으로 나가지 않습니다.',
      note: '<code>lingosmash --server http://your-server:8080</code> 명령으로 앱을 실행하세요. 같은 모델을 사용하면 내 컴퓨터에서 직접 실행할 때와 번역 결과가 같습니다.',
    },
  },
  diagrams: {
    computer: '내 컴퓨터',
    app: '창 · 명령줄 · llama.cpp 내장',
    hardware: '컴퓨터의 GPU 또는 CPU',
    downloaded: '한 번만 다운로드하는 모델',
    server: '내 네트워크의 서버',
    serverParts: 'llama-server · 모두가 공유하는 모델 하나',
    gpu: '서버의 GPU',
    loaded: '한 번만 불러오는 모델',
  },
  features: {
    title: '작업을 방해하지 않습니다',
    items: [
      {
        title: '최신 버전 유지',
        text: '업데이트 확인을 켜면 하루에 한 번 새 버전이 있는지 확인합니다. 한 번 클릭하면 새 버전을 다운로드하고 서명된 릴리스와 대조해 검증한 다음, 설치를 마치고 앱을 다시 시작합니다. 새 버전이 실행되지 않으면 이전 버전으로 돌아갑니다.',
      },
      {
        title: 'Windows, macOS, Linux',
        text: '세 운영 체제에서 같은 앱을 사용할 수 있으며 시스템 트레이에 아이콘이 표시됩니다. 웹 페이지를 창에 띄우는 방식이 아닌 데스크톱 앱으로, 브라우저 엔진을 내장하지 않습니다. GPU는 Vulkan을 통해 사용하며, Mac에서는 Metal을 사용합니다.',
      },
      {
        title: '문맥을 고려한 번역',
        text: '각 문단을 번역할 때 앞의 내용도 참고합니다. 예를 들어 ‘the doctor’가 남성을 가리키는지 여성을 가리키는지 원문에 따라 구분해 번역합니다. 존댓말과 반말 중에서 선택할 수도 있습니다. 기본 모델인 Hy-MT3는 두 기능을 모두 지원합니다. 원문이 이미 번역하려는 언어로 되어 있으면 두 번째 언어로 번역합니다.',
      },
      {
        title: '입력하는 동안 번역',
        text: '원문과 번역문이 나란히 표시되고, 입력하는 대로 번역문이 나타납니다. 100개가 넘는 언어를 지원합니다. PDF에서 복사한 텍스트는 중간에 끊긴 줄을 먼저 이어 붙인 다음 번역합니다.',
      },
      {
        title: '문서 전체 번역',
        text: '<code>.docx</code> 또는 <code>.odt</code> 문서를 창에 놓으면 스타일, 표, 그림을 유지한 채 번역하여 원본과 같은 폴더에 저장합니다. PDF는 텍스트만 번역하여 <code>.docx</code> 문서로 저장하며, 그림과 레이아웃은 제외됩니다.',
      },
      {
        title: '내 텍스트는 나만의 것',
        text: '계정도 클라우드도 필요 없습니다. 모델은 내 컴퓨터나 내 서버에서 실행되며, 번역할 텍스트는 다른 곳으로 전송되지 않습니다.',
      },
      {
        title: '공개 모델',
        text: 'Tencent의 Hy-MT3(7B, 사양이 낮은 컴퓨터에는 1.8B) 또는 TranslateGemma를 llama.cpp로 실행합니다. LingoSmash가 먼저 컴퓨터를 검사하여 어떤 모델이 원활하게 실행되는지 알려 줍니다.',
      },
      {
        title: '내 언어로 사용',
        text: '창은 11개 언어를 지원합니다: 영어, 프랑스어, 독일어, 슬로바키아어, 체코어, 스웨덴어, 덴마크어, 노르웨이어, 중국어 간체, 일본어, 한국어. 시스템 언어를 따르며 설정에서 선택할 수도 있습니다.',
      },
    ],
  },
  themes: {
    title: '밝은 테마와 어두운 테마 모두 지원',
    lead: '창의 테마는 데스크톱 테마에 맞춰 자동으로 바뀝니다.',
    light: '밝은 테마의 창',
    dark: '어두운 테마의 창',
  },
  server: {
    title: '내 서버 운영하기',
    lead: 'GPU가 장착된 컴퓨터 한 대가 네트워크 내 모든 컴퓨터의 번역 요청을 처리합니다. 이 컴퓨터에서 llama.cpp의 <code>llama-server</code>로 모델을 실행합니다. 각 앱은 이 서버로 텍스트를 보내며, 텍스트는 네트워크 밖으로 나가지 않습니다.',
    callout:
      '<strong>아직 초기 단계입니다.</strong> 서버 기능은 새로 추가되어 아직 자체 사용자 인터페이스가 없습니다. 아래 명령으로 설정합니다. 앱에서는 창의 설정에서 서버를 지정하거나, 시작할 때 <code>--server</code> 옵션을 지정합니다.',
    model: {
      title: '모델 서버',
      text: '서버로 쓸 컴퓨터에서 LingoSmash로 한 번 번역하면 첫 번역 때 모델이 <code>~/.local/share/lingosmash/models</code> 폴더에 다운로드됩니다(<code>lingosmash --models</code> 명령으로 목록을 볼 수 있습니다). 그런 다음 이 모델로 llama.cpp의 공식 컨테이너를 시작하세요.',
      note: '<code>-np 4</code>를 지정하면 번역 요청 4건을 동시에 처리할 수 있습니다. Intel 또는 AMD GPU를 쓸 때는 <code>:server-vulkan</code> 이미지에 <code>--device /dev/dri</code> 옵션을, NVIDIA GPU를 쓸 때는 <code>:server-cuda</code> 이미지에 <code>--gpus all</code> 옵션을 사용하세요. 두 경우 모두 <code>-ngl 99</code>를 추가하세요. <code>--api-key</code>를 설정하면 접속할 때 키가 필요합니다.',
    },
    apps: {
      title: '앱',
      text: '각 컴퓨터의 앱 창이나 명령줄에서 연결할 서버를 지정하세요.',
      note: '키가 필요하면 환경 변수를 <code>LINGOSMASH_SERVER_KEY=...</code>로 설정하세요. 같은 모델을 사용하면 내 컴퓨터에서 직접 실행할 때와 번역 결과가 같습니다.',
    },
    api: {
      title: '필요에 따라 설정하는 API 키와 요청 제한',
      text: 'LingoSmash 서버는 모델 서버 앞단에서 API 키, 요청 속도 제한, 상태 확인, 메트릭을 제공합니다. 여러 llama-server 인스턴스에 작업을 나눠 보낼 수도 있습니다. 앱에서 연결하는 방법은 모델 서버에 연결할 때와 같습니다. 직접 만든 프로그램에서는 gRPC로 번역 결과를 받을 수 있습니다.',
      note: '키가 필요하면 위와 같이 환경 변수를 <code>LINGOSMASH_SERVER_KEY=...</code>로 설정하세요. 번역 결과는 모델 서버에 직접 연결했을 때와 같습니다. 설치 및 설정 방법과 Compose 파일은 {readme}에서 확인하세요.',
    },
  },
  download: {
    title: '다운로드',
    lead: '압축을 풀고 바로 실행하세요. 별도 설치 프로그램이 없으며 Java도 설치할 필요가 없습니다. 처음 번역할 때 동의를 받은 후 모델을 한 번만 다운로드합니다(5.1 GB, 다른 모델은 1.3~7.3 GB). 이후에는 LingoSmash의 업데이트 기능으로 최신 버전을 유지할 수 있습니다.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora 등.',
    windows: 'x64. 명령줄은 <code>lingosmash.exe</code>, 창은 <code>lingosmash-ui.exe</code>입니다.',
    macos: 'Apple Silicon이 탑재된 Mac에서는 Metal을 통해 GPU를 사용합니다. <code>LingoSmash.app</code>을 여세요.',
    all: '모든 버전과 체크섬: {releases}.',
    releases: 'GitHub 릴리스',
  },
  start: {
    title: '시작하기',
    lead: '터미널을 열고 압축을 푼 폴더에서 실행하세요. Windows에서는 <code>./</code>를 빼고, macOS에서 창을 쓰려면 <code>LingoSmash.app</code>을 여세요.',
    check: '# 이 컴퓨터에서 모델이 원활하게 실행될까요?',
    translate: '# 번역',
    window: '# 창',
  },
  support: {
    title: '무료이며, 앞으로도 무료입니다',
    text: 'LingoSmash는 GNU AGPL을 따르는 자유 소프트웨어입니다. 시간을 절약하는 데 도움이 됐다면 커피 한 잔으로 응원해 주세요.',
    button: '커피 한 잔 사 주기',
  },
  contact: {
    title: '질문이나 제안이 있으신가요? 버그를 발견하셨나요?',
    text: '{email} 주소로 메일을 보내거나 GitHub에 이슈를 등록하세요. LingoSmash는 GNU AGPL을 따르는 자유 소프트웨어입니다.',
    email: '이메일 쓰기',
    issue: '이슈 등록',
  },
  enterprise: {
    meta: {
      title: '기업용 LingoSmash',
      description: '모든 번역은 사내 네트워크 안에서 처리됩니다. 자체 서버 한 대가 모든 컴퓨터의 번역 요청을 처리하며, LingoSmash 설정은 한 번만 지정하면 모든 컴퓨터에 적용됩니다.',
    },
    hero: {
      title: '사내 네트워크 안에서 처리되는 번역',
      lead: '직원들이 LingoSmash로 번역하면 자체 서버 한 대가 모든 번역 요청을 처리합니다. 텍스트는 이 서버로만 전송됩니다.',
      write: '메일 보내기',
      how: '작동 방식',
    },
    how: {
      title: '작동 방식',
      steps: [
        '<strong>서버를 운영하세요.</strong> 그래픽 카드가 장착된 컴퓨터에서 llama.cpp의 <code>llama-server</code>로 모델을 실행하세요. LingoSmash 서버는 모델 서버 앞단에서 API 키, 요청 속도 제한, 상태 확인, 메트릭을 제공합니다. 두 서버 모두 자유 소프트웨어입니다.',
        '<strong>앱을 설치하세요.</strong> 일반 사용자와 같은 앱을 다운로드하면 됩니다. Windows, macOS, Linux를 지원하며 계정이나 로그인이 필요 없습니다.',
        '<strong>모든 컴퓨터를 한 번에 설정하세요.</strong> Windows에서는 Group Policy나 Intune, macOS에서는 구성 프로파일, Linux에서는 <code>/etc</code> 폴더의 파일로 서버 주소와 앱에 허용할 동작을 지정합니다.',
      ],
      note: '설정한 내용은 창에 표시되며 사용자가 변경할 수 없습니다.',
    },
    settings: {
      title: '설정할 수 있는 항목',
      items: [
        {
          title: '자체 서버',
          text: '모든 컴퓨터가 이 서버를 통해 번역합니다.',
        },
        {
          title: '컴퓨터에 모델을 두지 않음',
          text: '각 컴퓨터에서 모델을 실행하지 않으며, 1.3~7.3 GB 크기의 모델 파일도 다운로드하지 않습니다.',
        },
        {
          title: '모델 다운로드 안 함',
          text: '이미 저장된 모델은 사용할 수 있지만 새 모델은 다운로드하지 않습니다.',
        },
        {
          title: '업데이트 정책 선택',
          text: '업데이트를 완전히 끄거나 직접 테스트한 버전으로만 업데이트할 수 있습니다.',
        },
      ],
    },
    price: {
      title: '무료 기능과 유료 기능',
      free: '앱과 서버는 모두 GNU AGPL을 따르는 자유 소프트웨어입니다. 기업도 개인과 마찬가지로 무료로 서버를 운영하고 각 앱의 연결 대상을 직접 설정할 수 있습니다.',
      paid: '모든 컴퓨터를 한 번에 설정하는 기능은 LingoSmash Enterprise에서 제공합니다. 조직 단위로 구독하는 유료 기능입니다. 라이선스는 서버에 텍스트 한 줄로 저장하며, 각 컴퓨터에는 별도 라이선스가 필요 없습니다. 소스 코드는 같은 저장소에서 누구나 읽을 수 있습니다.',
      seller: '구독은 MoresApp s.r.o.에서 판매합니다.',
      note: '체험용 라이선스는 30일 동안 유효합니다.',
    },
    limits: {
      title: '관리 대상에서 제외되는 항목',
      text: 'LingoSmash에서는 조직이 설정한 방식으로만 번역할 수 있습니다. 다른 번역기 사용을 차단하거나 직원이 번역하는 내용을 감시하지는 않습니다.',
    },
    contact: {
      title: '체험용 라이선스 또는 가격 문의',
      text: '컴퓨터가 몇 대인지, 어떤 운영 체제를 쓰는지, 그래픽 카드가 장착된 서버가 있는지 {email}로 알려 주세요. 제가 직접 답장합니다.',
    },
  },
  footer: {
    runsOn: 'LingoSmash는 {llama}(MIT)로 실행됩니다. 모델: Hy-MT3(Apache-2.0), TranslateGemma(Gemma Terms of Use).',
    licence: '{agpl}을 따르는 자유 소프트웨어',
  },
};

export default ko;
