import type { Texts } from './en';

/** The site's texts in Simplified Chinese (see en.ts); a space between Chinese and Latin letters, as in the window. */
const zh: Texts = {
  meta: {
    title: 'LingoSmash：桌面翻译，简单顺手',
    description:
      '在任何应用中连续两次复制同一段文本（Ctrl+C+C），译文就会显示在鼠标指针旁。LingoSmash 能在你的电脑上离线运行，并可在应用内更新到最新版本。支持 Windows、macOS 和 Linux，免费开源。',
  },
  nav: {
    label: '主导航',
    home: 'LingoSmash 首页',
    modes: '运行方式',
    features: '功能',
    server: '服务器',
    companies: '面向企业',
    download: '下载',
    contact: '联系我',
    coffee: '请我喝咖啡',
    language: '语言',
  },
  hero: {
    eyebrow: '免费开源 · Windows · macOS · Linux',
    title: '打破语言障碍。',
    lead: '在任何应用中连续两次复制同一段文本（<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>），译文就会显示在鼠标指针旁。LingoSmash 在你的电脑上运行，无需联网也能翻译，还可以在应用内更新到最新版本。',
    download: '下载',
    source: 'GitHub 上的源代码',
    alt: 'LingoSmash 窗口：左侧是英语原文，右侧是斯洛伐克语译文',
  },
  copy: {
    title: '复制两次，就能读到译文。',
    steps: [
      '<strong>任选一段文本，连续复制两次。</strong>在浏览器、PDF、电子邮件或聊天窗口中，按两次 <kbd>Ctrl</kbd>+<kbd>C</kbd>（Mac 上按 <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）。',
      '<strong>阅读译文。</strong>鼠标指针旁会出现一个小弹窗。译文会以你上次选择的语言逐步显示出来。',
      '<strong>复制译文，或继续手头的工作。</strong>单击即可复制译文。选择<em>“在窗口中打开”</em>可在应用窗口中继续操作。按 <kbd>Esc</kbd> 或点击其他地方即可关闭弹窗。',
    ],
    note: '无需设置快捷键，也无需在其他应用中安装任何东西。',
    alt: 'Ctrl+C+C 弹窗中的斯洛伐克语译文，以及“复制”和“在窗口中打开”按钮',
  },
  modes: {
    title: '两种运行方式，都可离线使用。',
    lead: '下载模型后，LingoSmash 无需联网即可翻译。在本机上翻译时，文本不会离开你的电脑。使用自己的服务器时，文本不会离开你的网络。',
    local: {
      title: '在你的电脑上',
      text: '应用、llama.cpp 和模型都在同一台电脑上。模型在 GPU 上运行，没有 GPU 时则使用 CPU。拔掉网线，翻译照常进行。',
      note: '无需任何设置：启动 <code>lingosmash</code> 或打开窗口，首次翻译时会下载模型。',
    },
    server: {
      title: '在你自己的服务器上',
      text: '每台电脑都运行应用，模型则通过 llama.cpp 的 <code>llama-server</code> 在同一网络内的一台高性能电脑上运行。这样，配置较低的笔记本电脑也能用大模型翻译，文本始终留在你的网络内。',
      note: '用 <code>lingosmash --server http://your-server:8080</code> 启动应用。只要模型相同，译文就和在本机上运行时一样。',
    },
  },
  diagrams: {
    computer: '你的电脑',
    app: '窗口 · 命令行 · 内置 llama.cpp',
    hardware: '电脑的 GPU 或 CPU',
    downloaded: '模型，只需下载一次',
    server: '你所在网络中的服务器',
    serverParts: 'llama-server · 所有人共用一个模型',
    gpu: '服务器的 GPU',
    loaded: '模型，只需加载一次',
  },
  features: {
    title: '不打扰你的工作',
    items: [
      {
        title: '让应用保持最新版本',
        text: '如果你启用更新检查，应用每天会检查一次新版本。只需点击一次，应用就会下载更新，对照已签名的发布版本进行校验，然后安装更新并重启。如果新版本无法启动，应用会恢复到旧版本。',
      },
      {
        title: 'Windows、macOS 和 Linux',
        text: '三种操作系统上都能用同一款应用，图标会显示在系统托盘中。这是一款桌面应用，界面不是在窗口中打开的网页，也没有内置浏览器引擎。应用通过 Vulkan 调用 GPU，在 Mac 上则使用 Metal。',
      },
      {
        title: '结合上下文翻译',
        text: '翻译每个段落时，应用都会参考前文。比如，应用会根据原文判断“the doctor”指的是男性还是女性。你还可以选择正式称呼或非正式称呼。默认模型 Hy-MT3 支持这两项功能。如果原文已经是你的目标语言，应用会改译为第二种语言。',
      },
      {
        title: '边输入边翻译',
        text: '原文和译文分列左右两栏，边输入边显示译文，支持 100 多种语言。翻译从 PDF 复制的文本前，应用会先把断开的行接起来。',
      },
      {
        title: '翻译整个文档',
        text: '将 <code>.docx</code> 或 <code>.odt</code> 文件拖放到窗口中，应用就会将翻译后的文档保存在原文件所在的文件夹中，并保留样式、表格和图片。对于 PDF，应用只翻译文本，将译文保存为 <code>.docx</code> 文件，不保留图片和版式。',
      },
      {
        title: '你的文本只属于你',
        text: '无需账号，也无需使用云服务。模型在你的电脑或你自己的服务器上运行，翻译的内容不会发送到其他地方。',
      },
      {
        title: '开放模型',
        text: '你可以选择 Tencent 的 Hy-MT3（7B，配置较低的电脑可选 1.8B）或 TranslateGemma。这些模型均由 llama.cpp 运行。LingoSmash 会先检测你的电脑，告诉你哪些模型能流畅运行。',
      },
      {
        title: '说你的语言',
        text: '窗口界面有十一种语言：英语、法语、德语、斯洛伐克语、捷克语、瑞典语、丹麦语、挪威语、简体中文、日语和韩语。界面默认跟随系统语言，也可以在设置中选择。',
      },
    ],
  },
  themes: {
    title: '浅色和深色主题都适用',
    lead: '窗口会跟随桌面主题自动切换。',
    light: '浅色主题下的窗口',
    dark: '深色主题下的窗口',
  },
  server: {
    title: '自建翻译服务器',
    lead: '一台配备 GPU 的电脑就能为同一网络中的所有电脑提供翻译服务。它通过 llama.cpp 的 <code>llama-server</code> 运行模型。各台电脑上的应用将文本发送到这台服务器，文本始终留在你的网络中。',
    callout:
      '<strong>这项功能还处于早期阶段。</strong>服务器功能刚推出，还没有自己的用户界面，需要用下面的命令进行设置。应用可以在窗口的设置中指定服务器，也可以在启动时加上 <code>--server</code> 参数。',
    model: {
      title: '模型服务器',
      text: '先在那台机器上用 LingoSmash 翻译一次：第一次翻译会把模型下载到 <code>~/.local/share/lingosmash/models</code>（用 <code>lingosmash --models</code> 可列出模型）。然后用这个模型启动 llama.cpp 官方的容器：',
      note: '指定 <code>-np 4</code> 可同时处理 4 个翻译请求。使用 Intel 或 AMD GPU 时，请选用 <code>:server-vulkan</code> 镜像并加上 <code>--device /dev/dri</code>。使用 NVIDIA GPU 时，请选用 <code>:server-cuda</code> 镜像并加上 <code>--gpus all</code>。两种情况下都要加上 <code>-ngl 99</code>。设置 <code>--api-key</code> 后，连接时需要提供密钥。',
    },
    apps: {
      title: '应用',
      text: '在每台电脑上，通过应用窗口或命令行指定要连接的服务器：',
      note: '如果需要密钥，请设置环境变量 <code>LINGOSMASH_SERVER_KEY=...</code>。只要模型相同，译文就和在本机上运行时一样。',
    },
    api: {
      title: '密钥和限制，按需使用',
      text: 'LingoSmash 服务器部署在应用与模型服务器之间，提供 API 密钥、请求速率限制、健康检查和监控指标，还能将翻译任务分配给多个 llama-server 实例。应用连接 LingoSmash 服务器的方式与连接模型服务器相同。你自己的程序可以通过 gRPC 获取译文。',
      note: '如果需要密钥，请按上文所述设置 <code>LINGOSMASH_SERVER_KEY=...</code>。译文与直接连接模型服务器时相同。安装和配置说明以及 Compose 文件见 {readme}。',
    },
  },
  download: {
    title: '下载',
    lead: '解压即可运行，无需安装程序，也不用安装 Java。首次翻译时，LingoSmash 会征得你的同意，然后下载模型（5.1 GB，其他模型为 1.3 至 7.3 GB）。模型只需下载一次。此后你可以直接在 LingoSmash 中更新到最新版本。',
    linux: 'x86-64：Ubuntu 22.04、Debian 12、Fedora 等。',
    windows: 'x64。命令行使用 <code>lingosmash.exe</code>，窗口使用 <code>lingosmash-ui.exe</code>。',
    macos: '适用于搭载 Apple 芯片的 Mac，通过 Metal 调用 GPU。请打开 <code>LingoSmash.app</code>。',
    all: '所有版本及其校验和：{releases}。',
    releases: 'GitHub 发布页面',
  },
  start: {
    title: '开始使用',
    lead: '在终端中进入解压后的文件夹。在 Windows 上省略 <code>./</code>；在 macOS 上打开 <code>LingoSmash.app</code> 即可使用窗口。',
    check: '# 模型在这台电脑上能流畅运行吗？',
    translate: '# 翻译',
    window: '# 窗口',
  },
  support: {
    title: '现在免费，以后也免费',
    text: 'LingoSmash 是采用 GNU AGPL 许可证的自由软件。如果它为你节省了时间，可以请我喝杯咖啡。',
    button: '请我喝咖啡',
  },
  contact: {
    title: '有疑问或建议？发现了程序错误？',
    text: '请写邮件到 {email}，或在 GitHub 上提交 issue。LingoSmash 是采用 GNU AGPL 许可证的自由软件。',
    email: '写邮件',
    issue: '提交 issue',
  },
  enterprise: {
    meta: {
      title: '面向企业的 LingoSmash',
      description: '翻译在企业内网中完成。你只需一台自有服务器，就能为所有电脑提供翻译服务。LingoSmash 只需配置一次，设置即可应用到所有电脑。',
    },
    hero: {
      title: '在企业内网中完成翻译',
      lead: '员工使用 LingoSmash 翻译时，所有翻译任务都由企业自有的一台服务器处理。文本只会发送到这台服务器。',
      write: '写邮件给我',
      how: '工作原理',
    },
    how: {
      title: '工作原理',
      steps: [
        '<strong>运行服务器。</strong>在一台配备显卡的电脑上，通过 llama.cpp 的 <code>llama-server</code> 运行模型。将 LingoSmash 服务器部署在应用与模型服务器之间，用于提供 API 密钥、请求速率限制、健康检查和监控指标。两者都是自由软件。',
        '<strong>安装应用。</strong>下载的应用与个人用户使用的版本相同，支持 Windows、macOS 和 Linux。无需账号，也不用登录。',
        '<strong>一次配置，应用到所有电脑。</strong>你可以指定服务器地址和应用获准执行的操作。Windows 使用 Group Policy 或 Intune，macOS 使用配置描述文件，Linux 使用 <code>/etc</code> 目录中的配置文件。',
      ],
      note: '窗口会显示你的设置，用户无法更改。',
    },
    settings: {
      title: '可配置的选项',
      items: [
        {
          title: '你的服务器',
          text: '所有电脑都通过这台服务器翻译。',
        },
        {
          title: '不在电脑上部署模型',
          text: '电脑不会在本地运行模型，也不会下载 1.3 至 7.3 GB 的模型文件。',
        },
        {
          title: '不下载模型',
          text: '已有的模型可以运行，但不会下载新的模型。',
        },
        {
          title: '由你决定何时更新',
          text: '你可以完全禁用更新，也可以只允许更新到你测试过的版本。',
        },
      ],
    },
    price: {
      title: '哪些免费，哪些付费',
      free: '应用和服务器都是遵循 GNU AGPL 的自由软件。企业和个人一样，都可以免费运行服务器，并手动将每台电脑上的应用连接到这台服务器。',
      paid: '要一次性配置所有电脑，需要订阅 LingoSmash Enterprise。订阅费用按组织收取。你只需在服务器上保存一行文本作为许可证，各台电脑无需单独的许可证。你可以在同一个代码仓库中查看 LingoSmash Enterprise 的源代码。',
      seller: '订阅由 MoresApp s.r.o. 销售。',
      note: '试用许可证的有效期为 30 天。',
    },
    limits: {
      title: '管理功能不涉及哪些操作？',
      text: '员工在 LingoSmash 中只能按你指定的方式翻译。LingoSmash 不会阻止员工使用其他翻译工具，也不会监控员工翻译的内容。',
    },
    contact: {
      title: '申请试用，或询问价格',
      text: '请发邮件到 {email}，告诉我电脑的数量、使用的操作系统，以及是否有配备显卡的服务器。我会亲自回复。',
    },
  },
  footer: {
    runsOn: 'LingoSmash 基于 {llama}（MIT）运行。模型：Hy-MT3（Apache-2.0）、TranslateGemma（Gemma Terms of Use）。',
    licence: '自由软件，采用 {agpl} 许可证',
  },
};

export default zh;
