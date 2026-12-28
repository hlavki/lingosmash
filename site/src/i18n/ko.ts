import type { Texts } from './en';

/** The site's texts in Korean (see en.ts), in the formal polite style (hamnida), as in the window. */
const ko: Texts = {
  meta: {
    title: 'LingoSmash: 번거로움 없는 데스크톱 번역',
    description:
      '어떤 앱에서든 텍스트를 연달아 두 번 복사하면(Ctrl+C+C) 마우스 옆에 번역이 나타납니다. LingoSmash는 내 컴퓨터에서 오프라인으로 실행되고 스스로 최신 상태를 유지합니다. Windows, macOS, Linux 지원. 무료 오픈 소스.',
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
    coffee: '커피 사주기',
    language: '언어',
  },
  hero: {
    eyebrow: '무료 오픈 소스 · Windows · macOS · Linux',
    title: '언어의 장벽을 허무세요.',
    lead: '어떤 앱에서든 텍스트를 연달아 두 번 복사하면(<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>) 마우스 옆에 번역이 나타납니다. LingoSmash는 내 컴퓨터에서 실행되고, 스스로 최신 상태를 유지하며, 인터넷 없이도 작동합니다.',
    download: '다운로드',
    source: 'GitHub 소스 코드',
    alt: 'LingoSmash 창: 왼쪽에는 영어 텍스트, 오른쪽에는 슬로바키아어 번역',
  },
  copy: {
    title: '두 번 복사하고 읽으세요.',
    steps: [
      '<strong>텍스트를 두 번 복사하세요.</strong> 브라우저, PDF, 이메일, 채팅 어디서든 <kbd>Ctrl</kbd>+<kbd>C</kbd>를 두 번 누르세요(Mac에서는 <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>번역을 읽으세요.</strong> 마우스 옆의 작은 팝업에 번역이 진행되는 대로 표시됩니다. 언어는 마지막으로 선택한 언어입니다.',
      '<strong>복사하거나 계속 작업하세요.</strong> 한 번 클릭하면 복사됩니다. <em>‘창에서 열기’</em>를 누르면 창에서 이어서 작업할 수 있습니다. <kbd>Esc</kbd>를 누르거나 다른 곳을 클릭하면 닫힙니다.',
    ],
    note: '단축키를 설정하거나 다른 앱에 무언가를 설치할 필요가 없습니다.',
    alt: 'Ctrl+C+C 팝업: 슬로바키아어 번역과 Copy 및 Open in window 버튼',
  },
  modes: {
    title: '두 가지 실행 방식, 모두 오프라인.',
    lead: '모델을 다운로드한 후에는 LingoSmash에 인터넷이 필요 없습니다. 번역하는 내용은 내 컴퓨터나 내 네트워크 밖으로 나가지 않습니다.',
    local: {
      title: '내 컴퓨터에서',
      text: '앱, llama.cpp, 모델이 모두 한 컴퓨터에 있습니다. 모델은 GPU에서 실행되고, GPU가 없으면 CPU에서 실행됩니다. 네트워크를 끊어도 번역은 계속됩니다.',
      note: '설정할 것이 없습니다. <code>lingosmash</code> 명령이나 창을 시작하면 첫 번역 때 모델을 다운로드합니다.',
    },
    server: {
      title: '내 서버에서',
      text: '앱은 모든 컴퓨터에서, 모델은 네트워크에 있는 고성능 컴퓨터 한 대에서 llama.cpp의 <code>llama-server</code>로 실행됩니다. 작은 노트북에서도 큰 모델의 번역을 받을 수 있고, 텍스트는 내 네트워크 안에 머뭅니다.',
      note: '<code>lingosmash --server http://your-server:8080</code> 명령으로 시작하세요. 같은 모델이면 컴퓨터에서 직접 실행할 때와 번역이 같습니다.',
    },
  },
  diagrams: {
    computer: '내 컴퓨터',
    app: '창 · 명령줄 · llama.cpp 내장',
    hardware: '컴퓨터의 GPU 또는 CPU',
    downloaded: '모델, 한 번만 다운로드',
    server: '내 네트워크의 서버',
    serverParts: 'llama-server · 모두가 함께 쓰는 모델 하나',
    gpu: '서버의 GPU',
    loaded: '모델, 한 번만 불러옴',
  },
  features: {
    title: '작업을 방해하지 않습니다',
    items: [
      {
        title: '스스로 최신 상태 유지',
        text: '원하면 하루에 한 번 새 버전을 확인합니다. 한 번 클릭하면 새 버전을 다운로드하고, 서명된 릴리스와 대조해 확인한 뒤, 설치하고 다시 시작합니다. 새 버전이 시작되지 않으면 이전 버전으로 돌아갑니다.',
      },
      {
        title: 'Windows, macOS, Linux',
        text: '세 시스템에서 같은 앱을 사용하며, 시스템 트레이에 아이콘이 있습니다. 창에 띄운 웹 페이지가 아니라 데스크톱 프로그램이며, 브라우저 엔진이 들어 있지 않습니다. GPU는 Vulkan으로, Mac에서는 Metal로 사용합니다.',
      },
      {
        title: '문맥을 고려한 번역',
        text: '각 단락을 앞의 텍스트와 함께 번역합니다. 그래서 ‘the doctor’가 남자인지 여자인지도 글의 내용을 따릅니다. 존댓말과 반말 중에서 선택할 수도 있습니다(둘 다 기본 모델인 Hy-MT3에서 지원). 이미 내 언어로 된 텍스트는 두 번째 언어로 번역합니다.',
      },
      {
        title: '입력하는 동안 번역',
        text: '두 개의 입력란과 100개가 넘는 언어. 글을 쓰는 동안 번역이 나타납니다. PDF에서 복사한 텍스트는 끊어진 줄을 먼저 이어 붙입니다.',
      },
      {
        title: '문서 전체 번역',
        text: '<code>.docx</code> 또는 <code>.odt</code> 문서를 창에 놓으면 스타일, 표, 그림을 유지한 채 번역하여 원본과 같은 폴더에 저장합니다. PDF는 텍스트만 번역하여 <code>.docx</code> 문서로 저장하며, 그림과 레이아웃은 제외됩니다.',
      },
      {
        title: '내 텍스트는 나만의 것',
        text: '계정도 클라우드도 없습니다. 모델은 내 컴퓨터나 내 서버에서 실행됩니다. 번역하는 내용은 그 밖의 누구에게도 보이지 않습니다.',
      },
      {
        title: '공개 모델',
        text: 'Tencent의 Hy-MT3(7B, 사양이 낮은 컴퓨터에는 1.8B) 또는 TranslateGemma를 llama.cpp로 실행합니다. LingoSmash가 먼저 컴퓨터를 검사하여 어떤 모델이 원활하게 실행되는지 알려 줍니다.',
      },
    ],
  },
  themes: {
    title: '밝은 테마에도 어두운 테마에도',
    lead: '창은 데스크톱의 테마를 따릅니다.',
    light: '밝은 테마의 창',
    dark: '어두운 테마의 창',
  },
  server: {
    title: '내 서버 운영하기',
    lead: 'GPU가 있는 컴퓨터 한 대가 네트워크의 모든 컴퓨터를 위해 번역합니다. 이 컴퓨터는 llama.cpp의 <code>llama-server</code>로 모델을 실행합니다. 앱은 여기로 텍스트를 보내고, 텍스트는 내 네트워크 안에 머뭅니다.',
    callout:
      '<strong>아직 초기 단계입니다.</strong> 서버 부분은 새로 나온 기능이며 사용자 인터페이스가 아직 준비되지 않았습니다. 지금은 아래 명령으로 설정하며, 앱은 <code>--server</code> 옵션으로 시작할 때만 서버를 사용합니다.',
    model: {
      title: '모델 서버',
      text: '서버로 쓸 컴퓨터에서 LingoSmash를 한 번 실행하면 모델이 <code>~/.local/share/lingosmash/models</code> 폴더에 다운로드됩니다(<code>lingosmash --models</code> 명령으로 목록을 볼 수 있습니다). 그런 다음 이 모델로 llama.cpp의 공식 컨테이너를 시작하세요.',
      note: '<code>-np 4</code>: 번역 네 개를 동시에 처리합니다. GPU를 사용할 때: <code>:server-vulkan</code> 이미지와 <code>--device /dev/dri</code>(Intel, AMD) 또는 <code>:server-cuda</code> 이미지와 <code>--gpus all</code>(NVIDIA)을 사용하고, <code>-ngl 99</code> 옵션을 추가하세요. <code>--api-key</code> 옵션을 쓰면 키를 요구합니다.',
    },
    apps: {
      title: '앱',
      text: '모든 컴퓨터에서 창이나 명령줄을 이 서버에 연결하세요.',
      note: '키가 있는 경우: 환경 변수로 <code>LINGOSMASH_SERVER_KEY=...</code> 값을 설정하세요. 같은 모델이면 컴퓨터에서 직접 실행할 때와 번역이 같습니다.',
    },
    api: {
      title: '필요할 때 쓰는 키와 제한',
      text: 'LingoSmash 서버는 모델 서버 앞에서 API 키, 요청 속도 제한, 상태 확인, 메트릭을 제공하며, 여러 llama-server가 작업을 나누어 처리하게 할 수 있습니다. 앱은 모델 서버에 연결할 때와 같은 방식으로 연결합니다. 직접 만든 프로그램은 gRPC로 번역을 받을 수 있습니다.',
      note: '키가 있는 경우: 위와 같이 <code>LINGOSMASH_SERVER_KEY=...</code> 값을 설정하세요. 번역은 모델 서버의 번역과 같습니다. 설치, 구성, compose 파일: {readme}.',
    },
  },
  download: {
    title: '다운로드',
    lead: '압축을 풀고 실행하세요. 설치 프로그램이 없고 Java를 설치할 필요도 없습니다. 첫 번역 때 먼저 물어본 뒤 모델을 한 번만 다운로드합니다(5.1 GB, 다른 모델은 1.3~7.3 GB). 그 후에는 LingoSmash가 스스로 최신 상태를 유지합니다.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora 등.',
    windows: 'x64. 명령줄은 <code>lingosmash.exe</code>, 창은 <code>lingosmash-ui.exe</code>입니다.',
    macos: 'Apple Silicon, GPU는 Metal로 사용합니다. <code>LingoSmash.app</code>을 여세요.',
    all: '모든 버전과 체크섬: {releases}.',
    releases: 'GitHub 릴리스',
  },
  start: {
    title: '시작하기',
    lead: '터미널을 열고 압축을 푼 폴더에서 실행하세요. Windows에서는 <code>./</code>를 빼고, macOS에서 창을 쓰려면 <code>LingoSmash.app</code>을 여세요.',
    check: '# 여기서 모델이 원활하게 실행될까요?',
    translate: '# 번역',
    window: '# 창',
  },
  support: {
    title: '무료이며, 앞으로도 무료입니다',
    text: 'LingoSmash는 GNU AGPL을 따르는 자유 소프트웨어입니다. 시간을 아끼는 데 도움이 되었다면 커피 한 잔 사주셔도 좋습니다.',
    button: '커피 사주기',
  },
  contact: {
    title: '질문, 아이디어, 버그가 있나요?',
    text: '{email} 주소로 메일을 보내거나 GitHub에 이슈를 등록하세요. LingoSmash는 GNU AGPL을 따르는 자유 소프트웨어입니다.',
    email: '이메일 쓰기',
    issue: '이슈 등록',
  },
  enterprise: {
    meta: {
      title: '기업용 LingoSmash',
      description: '네트워크 밖으로 나가지 않는 번역. 자체 서버 한 대가 모든 컴퓨터를 위해 번역하고, LingoSmash의 작동 방식은 한 번만 설정하면 모든 컴퓨터에 적용됩니다.',
    },
    hero: {
      title: '네트워크 밖으로 나가지 않는 번역',
      lead: '직원은 LingoSmash로 번역하고, 작업은 자체 서버가 처리합니다. 텍스트는 그 서버로만 전송되며 다른 곳으로는 가지 않습니다.',
      write: '메일 보내기',
      how: '작동 방식',
    },
    how: {
      title: '작동 방식',
      steps: [
        '<strong>서버를 운영하세요.</strong> 그래픽 카드가 있는 컴퓨터가 llama.cpp의 <code>llama-server</code>로 모델을 실행하고, 그 앞에서 LingoSmash 서버가 API 키, 요청 속도 제한, 상태 확인, 메트릭을 제공합니다. 둘 다 자유 소프트웨어입니다.',
        '<strong>앱을 설치하세요.</strong> 누구나 받는 것과 같은 다운로드이며 Windows, macOS, Linux를 지원합니다. 계정도 로그인도 없습니다.',
        '<strong>모든 컴퓨터를 한 번에 설정하세요.</strong> Windows에서는 Group Policy나 Intune, macOS에서는 구성 프로파일, Linux에서는 <code>/etc</code> 폴더의 파일로 서버 주소와 앱에 허용할 동작을 지정합니다.',
      ],
      note: '설정한 내용은 창에 표시되며 사용자가 변경할 수 없습니다.',
    },
    settings: {
      title: '설정할 수 있는 항목',
      items: [
        {
          title: '자체 서버',
          text: '모든 컴퓨터가 이 서버로 번역합니다.',
        },
        {
          title: '컴퓨터에 모델 없음',
          text: '컴퓨터에서 모델을 실행하지 않으며, 1.3~7.3 GB를 다운로드하지도 않습니다.',
        },
        {
          title: '모델 다운로드 안 함',
          text: '이미 있는 모델은 실행되지만 새로 다운로드하지는 않습니다.',
        },
        {
          title: '원하는 속도로 업데이트',
          text: '업데이트를 전혀 하지 않거나, 직접 시험해 본 버전으로만 업데이트합니다.',
        },
      ],
    },
    price: {
      title: '무료인 것과 유료인 것',
      free: '앱과 서버는 GNU AGPL을 따르는 자유 소프트웨어이며, 기업에도 똑같이 적용됩니다. 서버를 운영하고 모든 앱을 직접 하나씩 연결한다면 비용이 들지 않습니다.',
      paid: '모든 컴퓨터를 한 번에 설정하는 기능이 유료 부분인 LingoSmash Enterprise이며, 조직 단위 구독으로 제공됩니다. 라이선스는 서버에 두는 텍스트 한 줄이고, 컴퓨터에는 필요하지 않습니다. 소스 코드는 같은 저장소에 있으며 누구나 읽을 수 있습니다.',
      note: '평가판은 30일 동안 유효한 라이선스입니다.',
    },
    limits: {
      title: '하지 않는 일',
      text: 'LingoSmash 안에서는 설정한 방식만 사용할 수 있게 합니다. 다른 번역기를 쓰는 것을 막지 않으며, 무엇을 번역하는지 감시하지 않습니다.',
    },
    contact: {
      title: '평가판 또는 가격 문의',
      text: '{email} 주소로 컴퓨터 대수, 사용하는 시스템, 그래픽 카드가 있는 서버의 유무를 알려 주세요. 제가 직접 답장합니다.',
    },
  },
  footer: {
    runsOn: 'LingoSmash는 {llama}(MIT)로 실행됩니다. 모델: Hy-MT3(Apache-2.0), TranslateGemma(Gemma Terms of Use).',
    licence: '{agpl}을 따르는 자유 소프트웨어',
  },
};

export default ko;
