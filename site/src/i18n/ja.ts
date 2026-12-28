import type { Texts } from './en';

/** The site's texts in Japanese (see en.ts); no space between Japanese and Latin letters, as in the window. */
const ja: Texts = {
  meta: {
    title: 'LingoSmash：手間のかからないデスクトップ翻訳',
    description:
      'どのアプリでも、テキストを2回続けてコピー（Ctrl+C+C）すると、マウスのそばに翻訳が表示されます。LingoSmashは自分のコンピューターでオフラインで動作し、自動で最新の状態を保ちます。Windows、macOS、Linuxに対応。無料のオープンソースです。',
  },
  nav: {
    label: 'メインナビゲーション',
    home: 'LingoSmashのホーム',
    modes: '動かし方',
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
    lead: 'どのアプリでも、テキストを2回続けてコピー（<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）すると、マウスのそばに翻訳が表示されます。LingoSmashは自分のコンピューターで動作し、自動で最新の状態を保ち、インターネットなしで使えます。',
    download: 'ダウンロード',
    source: 'GitHubのソースコード',
    alt: 'LingoSmashのウィンドウ：左に英語のテキスト、右にそのスロバキア語訳',
  },
  copy: {
    title: '2回コピーして、読む。',
    steps: [
      '<strong>テキストを2回コピーします。</strong>ブラウザー、PDF、メール、チャットのどこでも、<kbd>Ctrl</kbd>+<kbd>C</kbd>を2回押します（Macでは<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）。',
      '<strong>翻訳を読みます。</strong>マウスのそばの小さなポップアップに、前回選んだ言語の翻訳が、訳されるそばから表示されます。',
      '<strong>コピーするか、作業を続けます。</strong>1回のクリックでコピーできます。<em>「ウィンドウで開く」</em>を選ぶと、ウィンドウで続きの作業ができます。<kbd>Esc</kbd>を押すか、ほかの場所をクリックすると閉じます。',
    ],
    note: 'ショートカットの設定も、ほかのアプリへのインストールも不要です。',
    alt: 'Ctrl+C+Cのポップアップ：スロバキア語の翻訳と、CopyとOpen in windowのボタン',
  },
  modes: {
    title: '2通りの動かし方、どちらもオフライン',
    lead: 'モデルをダウンロードした後は、LingoSmashにインターネットは不要です。翻訳する内容が、自分のコンピューターやネットワークの外に出ることはありません。',
    local: {
      title: '自分のコンピューターで',
      text: 'アプリ、llama.cpp、モデルが1台のコンピューターで動きます。モデルはGPUで動作し、GPUがなければCPUを使います。ネットワークを切っても、翻訳は続けられます。',
      note: '設定は不要です。<code>lingosmash</code>またはウィンドウを起動すると、最初の翻訳のときにモデルをダウンロードします。',
    },
    server: {
      title: '自分のサーバーで',
      text: 'アプリは各コンピューターで、モデルはネットワーク内の高性能な1台で、llama.cppの<code>llama-server</code>を使って動かします。小さなノートパソコンでも大きなモデルの翻訳を使え、テキストはネットワークの中にとどまります。',
      note: '<code>lingosmash --server http://your-server:8080</code>で起動します。同じモデルなら、翻訳はコンピューター上で直接動かした場合と同じです。',
    },
  },
  diagrams: {
    computer: '自分のコンピューター',
    app: 'ウィンドウ · コマンドライン · llama.cpp内蔵',
    hardware: 'そのGPUまたはCPU',
    downloaded: 'モデルのダウンロードは1回だけ',
    server: 'ネットワーク内のサーバー',
    serverParts: 'llama-server · 全員で1つのモデル',
    gpu: 'そのGPU',
    loaded: 'モデルの読み込みは1回だけ',
  },
  features: {
    title: '作業の邪魔をしません',
    items: [
      {
        title: '自動で最新の状態に',
        text: '希望すれば、1日1回、新しいバージョンを確認します。1回のクリックで、ダウンロードし、署名付きのリリースと照合して検証し、インストールして再起動します。新しいバージョンが起動しなければ、元のバージョンに戻ります。',
      },
      {
        title: 'Windows、macOS、Linux',
        text: '3つのシステムで同じアプリを使え、システムトレイにアイコンが表示されます。ウィンドウに入れたWebページではなく、デスクトップのプログラムです。ブラウザーエンジンは含みません。GPUはVulkan、MacではMetalで使います。',
      },
      {
        title: '文脈を踏まえて翻訳',
        text: '各段落を、その前のテキストと合わせて翻訳します。そのため「the doctor」が男性か女性かも、文中の記述に従います。敬称と親称のどちらを使うかも選べます（どちらもデフォルトのモデルHy-MT3の場合）。すでに自分の言語で書かれたテキストは、2つ目の言語に翻訳します。',
      },
      {
        title: '入力しながら翻訳',
        text: '2つの入力欄と100以上の言語。書いているそばから翻訳が表示されます。PDFからコピーしたテキストは、途中で切れた行を先につなぎます。',
      },
      {
        title: 'ドキュメントを丸ごと',
        text: '<code>.docx</code>または<code>.odt</code>をウィンドウにドロップすると、スタイル、表、画像を保ったまま翻訳したドキュメントを、元のファイルと同じ場所に保存します。PDFはテキストだけを翻訳して<code>.docx</code>にします。画像とレイアウトは含みません。',
      },
      {
        title: 'テキストは自分だけのもの',
        text: 'アカウントもクラウドもありません。モデルは自分のコンピューターか、自分のサーバーで動作します。翻訳する内容がほかに知られることはありません。',
      },
      {
        title: 'オープンなモデル',
        text: 'TencentのHy-MT3（7B、性能の低いコンピューターには1.8B）またはTranslateGemmaを、llama.cppで動かします。LingoSmashは最初にコンピューターを診断し、どのモデルが快適に動作するかをお知らせします。',
      },
    ],
  },
  themes: {
    title: 'ライトでもダークでも',
    lead: 'ウィンドウはデスクトップのテーマに合わせます。',
    light: 'ライトテーマのウィンドウ',
    dark: 'ダークテーマのウィンドウ',
  },
  server: {
    title: '自分のサーバーを動かす',
    lead: 'GPUを搭載した1台が、ネットワーク内のすべてのコンピューターのために翻訳します。llama.cppの<code>llama-server</code>でモデルを動かし、アプリはそこにテキストを送ります。テキストはネットワークの中にとどまります。',
    callout:
      '<strong>まだ初期段階です。</strong>サーバー部分は新しく、ユーザーインターフェイスはまだできていません。今のところ、下のコマンドで設定します。アプリがサーバーを使うのは、<code>--server</code>を付けて起動したときだけです。',
    model: {
      title: 'モデルサーバー',
      text: 'そのコンピューターでLingoSmashを一度実行すると、モデルが<code>~/.local/share/lingosmash/models</code>にダウンロードされます（<code>lingosmash --models</code>で一覧を表示できます）。次に、そのモデルを指定してllama.cpp公式のコンテナーを起動します。',
      note: '<code>-np 4</code>：4件の翻訳を同時に処理します。GPUを使う場合：イメージ<code>:server-vulkan</code>と<code>--device /dev/dri</code>（Intel、AMD）、または<code>:server-cuda</code>と<code>--gpus all</code>（NVIDIA）を使い、<code>-ngl 99</code>を加えます。<code>--api-key</code>を付けると、キーが必要になります。',
    },
    apps: {
      title: 'アプリ',
      text: '各コンピューターで、ウィンドウまたはコマンドラインの接続先にこのサーバーを指定します。',
      note: 'キーがある場合：環境変数に<code>LINGOSMASH_SERVER_KEY=...</code>を設定します。同じモデルなら、翻訳はコンピューター上で直接動かした場合と同じです。',
    },
    api: {
      title: 'キーと制限（必要な場合）',
      text: 'LingoSmashサーバーは、モデルサーバーの前段でAPIキー、レート制限、ヘルスチェック、メトリクスを提供し、複数のllama-serverに処理を分担させることもできます。アプリからの接続方法はモデルサーバーと同じです。自作のプログラムからは、gRPCで翻訳を取得できます。',
      note: 'キーがある場合：上と同じく<code>LINGOSMASH_SERVER_KEY=...</code>を設定します。翻訳はモデルサーバーと同じです。セットアップ、設定、composeファイル：{readme}。',
    },
  },
  download: {
    title: 'ダウンロード',
    lead: '展開すれば、すぐに実行できます。インストーラーはなく、Javaのインストールも不要です。最初の翻訳のとき、確認のうえでモデルを1回だけダウンロードします（5.1 GB、ほかのモデルは1.3～7.3 GB）。その後は、LingoSmashが自動で最新の状態を保ちます。',
    linux: 'x86-64：Ubuntu 22.04、Debian 12、Fedoraなど。',
    windows: 'x64。コマンドラインは<code>lingosmash.exe</code>、ウィンドウは<code>lingosmash-ui.exe</code>です。',
    macos: 'Appleシリコン。GPUはMetalで使います。<code>LingoSmash.app</code>を開いてください。',
    all: 'すべてのバージョンとチェックサム：{releases}。',
    releases: 'GitHubの公開ページ',
  },
  start: {
    title: '使い始める',
    lead: 'ターミナルで、展開したフォルダーに移動して実行します。Windowsでは<code>./</code>を省きます。macOSでウィンドウを使うには、<code>LingoSmash.app</code>を開きます。',
    check: '# モデルはここで快適に動作する？',
    translate: '# 翻訳',
    window: '# ウィンドウ',
  },
  support: {
    title: '無料です。これからも',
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
      description: 'ネットワークの外に出ない翻訳。自社のサーバー1台がすべてのコンピューターのために翻訳し、LingoSmashの動作は一度の設定で全台に適用できます。',
    },
    hero: {
      title: 'ネットワークの外に出ない翻訳',
      lead: '社員はLingoSmashで翻訳し、処理は自社のサーバーが行います。テキストの送信先はそのサーバーだけです。',
      write: 'メールを送る',
      how: 'しくみ',
    },
    how: {
      title: 'しくみ',
      steps: [
        '<strong>サーバーを動かします。</strong>グラフィックスカードを搭載したコンピューターが、llama.cppの<code>llama-server</code>でモデルを動かします。その前段でLingoSmashサーバーが、APIキー、レート制限、ヘルスチェック、メトリクスを提供します。どちらもフリーソフトウェアです。',
        '<strong>アプリをインストールします。</strong>一般に公開しているものと同じダウンロードで、Windows、macOS、Linuxに対応しています。アカウントもサインインも不要です。',
        '<strong>すべてのコンピューターを一度に設定します。</strong>WindowsではGroup PolicyまたはIntune、macOSでは構成プロファイル、Linuxでは<code>/etc</code>のファイルを使い、サーバーのアドレスと、アプリに許可する動作を指定します。',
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
          text: 'モデルを手元で動かすことも、1.3～7.3 GBをダウンロードすることもありません。',
        },
        {
          title: 'モデルをダウンロードしない',
          text: 'すでにあるモデルは動作しますが、新たにダウンロードはしません。',
        },
        {
          title: '更新は自社のペースで',
          text: '更新を一切しない、または試したバージョンにだけ更新する、のどちらかを選べます。',
        },
      ],
    },
    price: {
      title: '無料の部分と有料の部分',
      free: 'アプリとサーバーは、GNU AGPLに基づくフリーソフトウェアです。これは企業でも個人でも変わりません。サーバーを動かし、各アプリの接続先を手作業で設定するなら、費用はかかりません。',
      paid: 'すべてのコンピューターを一度に設定する機能が、有料のLingoSmash Enterpriseです。組織単位のサブスクリプションで提供します。ライセンスはサーバーに置く1行のテキストで、各コンピューターには不要です。ソースコードは同じリポジトリにあり、誰でも読めます。',
      note: '試用には、30日間のライセンスを発行します。',
    },
    limits: {
      title: 'しないこと',
      text: 'LingoSmashの使い方を、設定した方法だけに限定します。ほかの翻訳ツールの使用を妨げることも、翻訳の内容を監視することもありません。',
    },
    contact: {
      title: '試用や価格のお問い合わせ',
      text: 'コンピューターの台数、使用しているシステム、グラフィックスカードを搭載したサーバーの有無を、{email}までお知らせください。私が直接お返事します。',
    },
  },
  footer: {
    runsOn: 'LingoSmashは{llama}（MIT）で動作しています。モデル：Hy-MT3（Apache-2.0）、TranslateGemma（Gemma Terms of Use）。',
    licence: '{agpl}に基づくフリーソフトウェア',
  },
};

export default ja;
