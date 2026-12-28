import type { Texts } from './en';

/** The site's texts in Simplified Chinese (see en.ts); a space between Chinese and Latin letters, as in the window. */
const zh: Texts = {
  meta: {
    title: 'LingoSmash：桌面翻译，简单顺手',
    description:
      '在任意应用中连续复制两次文本（Ctrl+C+C），译文就会出现在鼠标旁。LingoSmash 在你自己的电脑上离线运行，并自动保持最新。支持 Windows、macOS 和 Linux。免费开源。',
  },
  nav: {
    label: '主导航',
    home: 'LingoSmash 首页',
    modes: '运行方式',
    features: '功能',
    server: '服务器',
    companies: '企业使用',
    download: '下载',
    contact: '联系',
    coffee: '请我喝咖啡',
    language: '语言',
  },
  hero: {
    eyebrow: '免费开源 · Windows · macOS · Linux',
    title: '打破语言障碍。',
    lead: '在任意应用中连续复制两次文本（<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>），译文就会出现在鼠标旁。LingoSmash 在你自己的电脑上运行，自动保持最新，无需联网也能使用。',
    download: '下载',
    source: 'GitHub 上的源代码',
    alt: 'LingoSmash 窗口：左侧是英语原文，右侧是斯洛伐克语译文',
  },
  copy: {
    title: '复制两次，即可阅读。',
    steps: [
      '<strong>将任意文本复制两次。</strong>无论在浏览器、PDF、邮件还是聊天中：按两次 <kbd>Ctrl</kbd>+<kbd>C</kbd>（在 Mac 上按 <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>）。',
      '<strong>阅读译文。</strong>鼠标旁会出现一个小弹窗，边翻译边显示译文，语言是你上次选择的语言。',
      '<strong>复制译文，或继续处理。</strong>点击一下即可复制；选择<em>“在窗口中打开”</em>可在窗口中继续；按 <kbd>Esc</kbd> 或点击别处即可关闭。',
    ],
    note: '无需设置快捷键，也无需在其他应用中安装任何东西。',
    alt: 'Ctrl+C+C 弹窗：斯洛伐克语译文，带有 Copy 和 Open in window 按钮',
  },
  modes: {
    title: '两种运行方式，都可离线使用。',
    lead: '模型下载完成后，LingoSmash 就不再需要互联网：你翻译的内容不会离开你的电脑，或你的网络。',
    local: {
      title: '在你的电脑上',
      text: '应用、llama.cpp 和模型都在同一台电脑上。模型在 GPU 上运行，没有 GPU 时则使用 CPU。拔掉网线，翻译照常进行。',
      note: '无需任何设置：启动 <code>lingosmash</code> 或打开窗口，首次翻译时会下载模型。',
    },
    server: {
      title: '在你自己的服务器上',
      text: '每台电脑上安装应用，模型则由网络中一台性能较强的机器通过 llama.cpp 的 <code>llama-server</code> 运行。小型笔记本电脑也能得到大模型的译文，文本始终留在你的网络中。',
      note: '启动命令：<code>lingosmash --server http://your-server:8080</code>。同一个模型给出的译文，与直接在电脑上运行时相同。',
    },
  },
  diagrams: {
    computer: '你的电脑',
    app: '窗口 · 命令行 · 内置 llama.cpp',
    hardware: '电脑的 GPU 或 CPU',
    downloaded: '模型，只需下载一次',
    server: '你网络中的服务器',
    serverParts: 'llama-server · 所有人共用一个模型',
    gpu: '服务器的 GPU',
    loaded: '模型，只需加载一次',
  },
  features: {
    title: '不打扰你的工作',
    items: [
      {
        title: '自动保持最新',
        text: '如果你同意，它每天检查一次新版本。点击一下，即可下载更新、对照已签名的发布版本进行校验、安装并重启。如果新版本无法启动，会恢复旧版本。',
      },
      {
        title: 'Windows、macOS 和 Linux',
        text: '三个系统使用同一款应用，系统托盘中有它的图标。它是桌面程序，不是套在窗口里的网页：内部没有浏览器引擎。通过 Vulkan 使用 GPU，在 Mac 上则通过 Metal。',
      },
      {
        title: '结合上下文',
        text: '翻译每个段落时都会参考前面的文本，因此“the doctor”是男是女，以文中所述为准。称呼用正式还是非正式，由你选择（这两项均需使用默认模型 Hy-MT3）。如果文本已经是你的语言，则会译成第二种语言。',
      },
      {
        title: '边输入边翻译',
        text: '左右两栏，一百多种语言，译文随着你的输入出现。从 PDF 复制的文本，会先把断开的行接好。',
      },
      {
        title: '翻译整个文档',
        text: '将 <code>.docx</code> 或 <code>.odt</code> 文件拖放到窗口中，即可得到翻译后的同一文档，保留样式、表格和图片，并保存在原文件旁边。对于 PDF，则翻译其中的文本并存为 <code>.docx</code>，不含图片和排版。',
      },
      {
        title: '你的文本只属于你',
        text: '没有账号，没有云端。模型在你的电脑或你自己的服务器上运行：除此之外，没有谁能看到你翻译的内容。',
      },
      {
        title: '开放模型',
        text: '可选腾讯的 Hy-MT3（7B，或适合较低配置电脑的 1.8B）或 TranslateGemma，由 llama.cpp 运行。LingoSmash 会先检测你的电脑，告诉你哪个模型运行流畅。',
      },
    ],
  },
  themes: {
    title: '浅色深色，都合适',
    lead: '窗口跟随桌面的主题。',
    light: '浅色主题下的窗口',
    dark: '深色主题下的窗口',
  },
  server: {
    title: '运行你自己的服务器',
    lead: '一台带 GPU 的机器，就能为你网络中的所有电脑翻译。它用 llama.cpp 的 <code>llama-server</code> 运行模型；各台电脑上的应用把文本发送给它，文本始终留在你的网络中。',
    callout:
      '<strong>尚处早期。</strong>服务器部分是新功能，用户界面还没有完成：目前需要用下面的命令进行设置，应用也只有在启动时带上 <code>--server</code> 才会连接服务器。',
    model: {
      title: '模型服务器',
      text: '先在那台机器上运行一次 LingoSmash：它会把模型下载到 <code>~/.local/share/lingosmash/models</code>（用 <code>lingosmash --models</code> 可列出模型）。然后用这个模型启动 llama.cpp 官方的容器：',
      note: '<code>-np 4</code>：同时进行四个翻译。使用 GPU 时：选用镜像 <code>:server-vulkan</code> 并加上 <code>--device /dev/dri</code>（Intel、AMD），或选用 <code>:server-cuda</code> 并加上 <code>--gpus all</code>（NVIDIA），同时加上 <code>-ngl 99</code>。加上 <code>--api-key</code> 后，访问时需要密钥。',
    },
    apps: {
      title: '应用',
      text: '在每台电脑上，让窗口或命令行连接到这台服务器：',
      note: '如有密钥：设置环境变量 <code>LINGOSMASH_SERVER_KEY=...</code>。同一个模型给出的译文，与直接在电脑上运行时相同。',
    },
    api: {
      title: '密钥和限制，按需使用',
      text: 'LingoSmash 服务器位于模型服务器之前，提供 API 密钥、速率限制、健康检查和指标，并可让多个 llama-server 分担工作。应用连接它的方式与连接模型服务器相同；你自己的程序可以通过 gRPC 获取译文。',
      note: '如有密钥：同上，设置 <code>LINGOSMASH_SERVER_KEY=...</code>。译文与模型服务器给出的相同。安装、配置和 compose 文件：{readme}。',
    },
  },
  download: {
    title: '下载',
    lead: '解压即可运行：没有安装程序，也无需安装 Java。首次翻译时，会在询问后下载模型，只需下载一次（5.1 GB；其他模型为 1.3 至 7.3 GB）。此后 LingoSmash 会自动保持最新。',
    linux: 'x86-64：Ubuntu 22.04、Debian 12、Fedora 等。',
    windows: 'x64。命令行使用 <code>lingosmash.exe</code>，窗口使用 <code>lingosmash-ui.exe</code>。',
    macos: 'Apple 芯片，通过 Metal 使用 GPU。打开 <code>LingoSmash.app</code>。',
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
    title: '免费，并且一直免费',
    text: 'LingoSmash 是采用 GNU AGPL 许可证的自由软件。如果它为你节省了时间，可以请我喝杯咖啡。',
    button: '请我喝咖啡',
  },
  contact: {
    title: '有问题、想法，或发现了错误？',
    text: '请写邮件到 {email}，或在 GitHub 上提交 issue。LingoSmash 是采用 GNU AGPL 许可证的自由软件。',
    email: '写邮件',
    issue: '提交 issue',
  },
  enterprise: {
    meta: {
      title: 'LingoSmash 企业使用',
      description: '让翻译留在你的网络中：由你自己的一台服务器为所有电脑翻译，LingoSmash 在这些电脑上如何工作，只需设置一次。',
    },
    hero: {
      title: '让翻译留在你的网络中',
      lead: '你的员工使用 LingoSmash 翻译，工作由你自己的服务器完成。文本只发送到这台服务器，不会去往别处。',
      write: '写邮件给我',
      how: '工作原理',
    },
    how: {
      title: '工作原理',
      steps: [
        '<strong>运行服务器。</strong>一台带显卡的电脑用 llama.cpp 的 <code>llama-server</code> 运行模型，LingoSmash 服务器位于其前，提供 API 密钥、速率限制、健康检查和指标。两者都是自由软件。',
        '<strong>安装应用。</strong>与所有人下载的版本相同，适用于 Windows、macOS 和 Linux。没有账号，无需登录。',
        '<strong>为所有电脑设置一次。</strong>在 Windows 上使用 Group Policy 或 Intune，在 macOS 上使用配置描述文件，在 Linux 上使用 <code>/etc</code> 中的文件：指定服务器的地址，以及应用可以做什么。',
      ],
      note: '窗口会显示你的设置，用户无法更改。',
    },
    settings: {
      title: '你可以设置什么',
      items: [
        {
          title: '你的服务器',
          text: '所有电脑都用它翻译。',
        },
        {
          title: '电脑上不放模型',
          text: '本地不运行模型，也无需下载 1.3 至 7.3 GB 的文件。',
        },
        {
          title: '不下载模型',
          text: '已有的模型可以运行，但不会下载新的模型。',
        },
        {
          title: '更新节奏由你决定',
          text: '完全不更新，或只更新到你试用过的版本。',
        },
      ],
    },
    price: {
      title: '哪些免费，哪些付费',
      free: '应用和服务器都是采用 GNU AGPL 许可证的自由软件，对企业和个人一视同仁：你可以自己运行服务器，并手动让每个应用连接到它，无需付费。',
      paid: '一次为所有电脑完成设置，则属于付费部分 LingoSmash Enterprise：按组织订阅。许可证是放在你服务器上的一行文本，各台电脑无需许可证。它的源代码在同一个仓库中，可供公开阅读。',
      note: '试用方式是一份为期三十天的许可证。',
    },
    limits: {
      title: '它不做什么',
      text: '它让你的设置成为 LingoSmash 中唯一的使用方式。它不会阻止任何人使用其他翻译工具，也不会监视大家翻译的内容。',
    },
    contact: {
      title: '申请试用，或询问价格',
      text: '请写邮件到 {email}，告诉我有多少台电脑、使用哪些系统，以及是否有带显卡的服务器。我会亲自回复。',
    },
  },
  footer: {
    runsOn: 'LingoSmash 基于 {llama}（MIT）运行。模型：Hy-MT3（Apache-2.0）、TranslateGemma（Gemma Terms of Use）。',
    licence: '自由软件，采用 {agpl} 许可证',
  },
};

export default zh;
