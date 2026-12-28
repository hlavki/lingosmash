import type { Texts } from './en';

/** The site's texts in Japanese (see en.ts); no space between Japanese and Latin letters, as in the window. */
const ja: Texts = {
  meta: {
    title: 'LingoSmash：手間のかからないデスクトップ翻訳',
    description:
      'どのアプリでも、テキストを2回続けてコピー（Ctrl+C+C）すると、マウスポインターのそばに訳文が表示されます。LingoSmashはお使いのコンピューターでオフラインでも動作し、更新機能で最新の状態を保てます。Windows、macOS、Linuxに対応。無料で使えるオープンソースの翻訳アプリです。',
  },
  nav: {
    label: 'メインナビゲーション',
    home: 'LingoSmashのホーム',
    modes: '動作モード',
    features: '機能',
    server: 'サーバー',
    companies: '企業の方へ',
    download: 'ダウンロード',
    contact: 'お問い合わせ',
    coffee: 'コーヒーをおごる',
    language: '言語',
  },
  hero: {
    eyebrow: '無料のオープンソース · Windows · macOS · Linux',
    title: '言葉の壁を打ち破る。',
    lead: 'どのアプリでも、テキストを2回続けてコピー（<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）すると、マウスポインターのそばに訳文が表示されます。LingoSmashはお使いのコンピューターで動作し、オフラインでも翻訳できます。更新機能でアプリを最新の状態に保てます。',
    download: 'ダウンロード',
    source: 'GitHubのソースコード',
    alt: 'LingoSmashのウィンドウ：左に英語のテキスト、右にそのスロバキア語訳',
  },
  copy: {
    title: '2回コピーして、訳文を読む。',
    steps: [
      '<strong>テキストを2回コピーします。</strong>ブラウザー、PDF、メール、チャットのどこでも、<kbd>Ctrl</kbd>+<kbd>C</kbd>を2回押します（Macでは<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）。',
      '<strong>訳文を読みます。</strong>マウスポインターのそばに小さなポップアップが開き、前回選んだ言語で訳文が順次表示されます。',
      '<strong>訳文をコピーするか、作業を続けます。</strong>ワンクリックで訳文をコピーできます。<em>「ウィンドウで開く」</em>を選ぶと、アプリのウィンドウで作業を続けられます。<kbd>Esc</kbd>を押すか、ほかの場所をクリックするとポップアップが閉じます。',
    ],
    note: 'ショートカットの設定も、ほかのアプリへのインストールも不要です。',
    alt: 'Ctrl+C+Cのポップアップに表示されたスロバキア語の訳文と「コピー」「ウィンドウで開く」ボタン',
  },
  modes: {
    title: '2つの動作モード。どちらもオフラインで使えます。',
    lead: 'モデルをダウンロードすれば、LingoSmashはインターネット接続なしで使えます。手元で翻訳する場合、テキストはコンピューターの外に出ません。サーバーを使う場合も、ネットワークの外には出ません。',
    local: {
      title: '自分のコンピューターで',
      text: 'アプリ、llama.cpp、モデルが1台のコンピューターで動きます。モデルはGPUで動作し、GPUがなければCPUを使います。ネットワークを切っても、翻訳は続けられます。',
      note: '設定は不要です。<code>lingosmash</code>を実行するか、アプリのウィンドウを開いてください。初めて翻訳するときにモデルをダウンロードします。',
    },
    server: {
      title: '自分のサーバーで',
      text: 'アプリは各コンピューターで実行します。モデルはネットワーク内の高性能なコンピューター1台で、llama.cppの<code>llama-server</code>を使って動かします。性能が限られたノートパソコンでも大規模なモデルで翻訳でき、テキストはネットワークの外に出ません。',
      note: '<code>lingosmash --server http://your-server:8080</code>で起動します。同じモデルなら、翻訳はコンピューター上で直接動かした場合と同じです。',
    },
  },
  diagrams: {
    computer: '自分のコンピューター',
    app: 'ウィンドウ · コマンドライン · llama.cpp内蔵',
    hardware: 'コンピューターのGPUまたはCPU',
    downloaded: 'モデルのダウンロードは1回だけ',
    server: 'ネットワーク内のサーバー',
    serverParts: 'llama-server · 1つのモデルを全員で共有',
    gpu: 'サーバーのGPU',
    loaded: 'モデルの読み込みは1回だけ',
  },
  features: {
    title: '作業の邪魔をしません',
    items: [
      {
        title: '自動で最新の状態に',
        text: '設定を有効にすると、1日1回、新しいバージョンがあるか確認します。ワンクリックで更新ファイルをダウンロードし、署名付きのリリースと照合してからインストールし、アプリを再起動します。新しいバージョンが起動しない場合は、元のバージョンに戻ります。',
      },
      {
        title: 'Windows、macOS、Linux',
        text: '3つのOSで同じアプリを使えます。アイコンはシステムトレイに表示されます。Webページをウィンドウに表示する仕組みではなく、ブラウザーエンジンを内蔵しないデスクトップアプリです。GPUの利用にはVulkanを、MacではMetalを使います。',
      },
      {
        title: '文脈を踏まえて翻訳',
        text: '各段落をそれまでの文脈に沿って翻訳するので、「the doctor」が男性を指すか女性を指すかも、原文の記述に応じて訳し分けます。相手の呼び方は、丁寧な表現とくだけた表現から選べます。どちらの機能もデフォルトのモデルであるHy-MT3で使えます。原文がすでに翻訳先の言語なら、もう一つの言語に翻訳します。',
      },
      {
        title: '入力しながら翻訳',
        text: '左右の欄に原文と訳文が並び、入力に合わせて訳文が表示されます。対応言語は100を超えます。PDFからコピーしたテキストは、途中で改行された行をつないでから翻訳します。',
      },
      {
        title: 'ドキュメントを丸ごと',
        text: '<code>.docx</code>または<code>.odt</code>をウィンドウにドロップすると、スタイル、表、画像を保ったまま翻訳したドキュメントを、元のファイルと同じ場所に保存します。PDFはテキストだけを翻訳して<code>.docx</code>にします。画像とレイアウトは含みません。',
      },
      {
        title: 'テキストは自分だけのもの',
        text: 'アカウントもクラウドも不要です。モデルはお使いのコンピューターか、ご自身のサーバーで動作します。翻訳する内容がそれ以外の場所に送信されることはありません。',
      },
      {
        title: 'オープンなモデル',
        text: 'TencentのHy-MT3（7B、性能の低いコンピューターには1.8B）またはTranslateGemmaを、llama.cppで動かします。LingoSmashは最初にコンピューターを診断し、どのモデルが快適に動作するかをお知らせします。',
      },
      {
        title: 'あなたの言語で使えます',
        text: 'ウィンドウは11の言語に対応しています：英語、フランス語、ドイツ語、スロバキア語、チェコ語、スウェーデン語、デンマーク語、ノルウェー語、簡体字中国語、日本語、韓国語。システムの言語に従い、設定で選ぶこともできます。',
      },
    ],
  },
  themes: {
    title: 'ライトでもダークでも',
    lead: 'ウィンドウの配色はデスクトップのテーマに合わせて切り替わります。',
    light: 'ライトテーマのウィンドウ',
    dark: 'ダークテーマのウィンドウ',
  },
  server: {
    title: '自分のサーバーで翻訳する',
    lead: 'GPU搭載のコンピューター1台で、ネットワーク内の全端末の翻訳を処理します。このコンピューターでllama.cppの<code>llama-server</code>を使ってモデルを動かし、各端末のアプリからテキストを送ります。テキストはネットワークの外に出ません。',
    callout:
      '<strong>開発の初期段階です。</strong>サーバー機能は新しく、専用の操作画面はまだありません。下のコマンドで設定します。アプリからは、ウィンドウの設定でサーバーを指定するか、<code>--server</code>を付けて起動します。',
    model: {
      title: 'モデルサーバー',
      text: 'そのコンピューターでLingoSmashを使って一度翻訳すると、最初の翻訳時にモデルが<code>~/.local/share/lingosmash/models</code>にダウンロードされます（<code>lingosmash --models</code>で一覧を表示できます）。次に、そのモデルを指定してllama.cpp公式のコンテナーを起動します。',
      note: '<code>-np 4</code>を指定すると、4件の翻訳を同時に処理できます。IntelまたはAMDのGPUを使う場合は<code>:server-vulkan</code>イメージに<code>--device /dev/dri</code>を、NVIDIAのGPUを使う場合は<code>:server-cuda</code>イメージに<code>--gpus all</code>を指定します。どちらの場合も<code>-ngl 99</code>を追加します。<code>--api-key</code>を設定すると、接続時にキーが必要です。',
    },
    apps: {
      title: 'アプリ',
      text: '各コンピューターで、ウィンドウまたはコマンドラインの接続先にこのサーバーを指定します。',
      note: 'キーが必要な場合は、環境変数に<code>LINGOSMASH_SERVER_KEY=...</code>を設定します。同じモデルを使えば、手元のコンピューターで翻訳した場合と同じ結果が得られます。',
    },
    api: {
      title: 'キーと制限（必要な場合）',
      text: 'LingoSmashサーバーは、モデルサーバーの前段でAPIキー、レート制限、ヘルスチェック、メトリクスを提供し、複数のllama-serverに処理を分担させることもできます。アプリからの接続方法はモデルサーバーと同じです。自作のプログラムからは、gRPCで翻訳を取得できます。',
      note: 'キーが必要な場合は、上と同じように<code>LINGOSMASH_SERVER_KEY=...</code>を設定します。訳文はモデルサーバーに直接接続した場合と同じです。導入手順、設定方法、Composeファイルは{readme}をご覧ください。',
    },
  },
  download: {
    title: 'ダウンロード',
    lead: '展開すれば、すぐに実行できます。インストーラーはなく、Javaのインストールも不要です。最初の翻訳のとき、確認のうえでモデルを1回だけダウンロードします（5.1 GB、ほかのモデルは1.3～7.3 GB）。その後は、LingoSmashが自動で最新の状態を保ちます。',
    linux: 'x86-64：Ubuntu 22.04、Debian 12、Fedoraなど。',
    windows: 'x64。コマンドラインは<code>lingosmash.exe</code>、ウィンドウは<code>lingosmash-ui.exe</code>です。',
    macos: 'Appleシリコン搭載のMacに対応し、Metal経由でGPUを使います。<code>LingoSmash.app</code>を開いてください。',
    all: 'すべてのバージョンとチェックサム：{releases}。',
    releases: 'GitHubのリリースページ',
  },
  start: {
    title: '使い始める',
    lead: 'ターミナルで、展開したフォルダーに移動して実行します。Windowsでは<code>./</code>を省きます。macOSでウィンドウを使うには、<code>LingoSmash.app</code>を開きます。',
    check: '# このコンピューターでモデルは快適に動作しますか？',
    translate: '# 翻訳',
    window: '# ウィンドウ',
  },
  support: {
    title: 'これからもずっと無料です',
    text: 'LingoSmashは、GNU AGPLに基づくフリーソフトウェアです。時間の節約になったら、コーヒーをおごっていただけるとうれしいです。',
    button: 'コーヒーをおごる',
  },
  contact: {
    title: '質問、アイデア、不具合の報告',
    text: '{email}にメールを送るか、GitHubでissueを作成してください。LingoSmashは、GNU AGPLに基づくフリーソフトウェアです。',
    email: 'メールを書く',
    issue: 'issueを作成',
  },
  enterprise: {
    meta: {
      title: '企業向けのLingoSmash',
      description: '翻訳は社内ネットワークだけで完結します。自社のサーバー1台がすべてのコンピューターからの翻訳依頼を処理します。LingoSmashの設定は一度で全台に適用できます。',
    },
    hero: {
      title: '社内ネットワークだけで完結する翻訳',
      lead: '社員がLingoSmashで翻訳すると、処理は自社のサーバー1台が担当します。テキストはそのサーバーにだけ送信されます。',
      write: 'メールを送る',
      how: 'しくみ',
    },
    how: {
      title: 'しくみ',
      steps: [
        '<strong>サーバーを動かします。</strong>グラフィックスカードを搭載したコンピューターが、llama.cppの<code>llama-server</code>でモデルを動かします。その前段でLingoSmashサーバーが、APIキー、レート制限、ヘルスチェック、メトリクスを提供します。どちらもフリーソフトウェアです。',
        '<strong>アプリをインストールします。</strong>一般向けと同じアプリをダウンロードします。Windows、macOS、Linuxに対応し、アカウントもサインインも不要です。',
        '<strong>すべてのコンピューターに同じ設定を一括で適用します。</strong>WindowsではGroup PolicyまたはIntune、macOSでは構成プロファイル、Linuxでは<code>/etc</code>内のファイルを使って、サーバーのアドレスとアプリに許可する操作を指定します。',
      ],
      note: '設定した内容はウィンドウに表示され、ユーザーは変更できません。',
    },
    settings: {
      title: '設定できること',
      items: [
        {
          title: '自社のサーバー',
          text: 'すべてのコンピューターが、このサーバーで翻訳します。',
        },
        {
          title: 'コンピューターにモデルを置かない',
          text: '各コンピューターでモデルを実行することも、1.3～7.3 GBのモデルファイルをダウンロードすることもありません。',
        },
        {
          title: 'モデルをダウンロードしない',
          text: 'すでにあるモデルは動作しますが、新たにダウンロードはしません。',
        },
        {
          title: '更新は自社のペースで',
          text: '更新を無効にするか、自社で動作を確認したバージョンにだけ更新するかを選べます。',
        },
      ],
    },
    price: {
      title: '無料の部分と有料の部分',
      free: 'アプリとサーバーは、GNU AGPLに基づくフリーソフトウェアです。これは企業でも個人でも変わりません。サーバーを動かし、各アプリの接続先を手作業で設定するなら、費用はかかりません。',
      paid: 'すべてのコンピューターを一度に設定する機能が、有料のLingoSmash Enterpriseです。組織単位のサブスクリプションで提供します。ライセンスはサーバーに置く1行のテキストで、各コンピューターには不要です。ソースコードは同じリポジトリにあり、誰でも読めます。',
      seller: 'サブスクリプションはMoresApp s.r.o.が販売します。',
      note: '試用には、30日間のライセンスを発行します。',
    },
    limits: {
      title: '管理機能の範囲外',
      text: 'LingoSmashの使い方を、設定した方法だけに限定します。ほかの翻訳ツールの使用を妨げることも、翻訳の内容を監視することもありません。',
    },
    contact: {
      title: '試用や価格のお問い合わせ',
      text: 'コンピューターの台数、お使いのOS、グラフィックスカードを搭載したサーバーの有無を{email}までお知らせください。私が直接お返事します。',
    },
  },
  footer: {
    runsOn: 'LingoSmashは{llama}（MIT）で動作しています。モデル：Hy-MT3（Apache-2.0）、TranslateGemma（Gemma Terms of Use）。',
    licence: '{agpl}に基づくフリーソフトウェア',
  },
};

export default ja;
