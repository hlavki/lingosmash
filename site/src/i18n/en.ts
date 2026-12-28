/**
 * The site's texts in English: the source every other language translates, and the shape they all have (the build
 * fails on a missing or extra text, see index.ts). A text may hold inline HTML (kbd, code, strong, em) and
 * placeholders in braces, {email}, that the page fills with a link; a translation keeps both as they are.
 */
const en = {
  meta: {
    title: 'LingoSmash: desktop translation, without the friction',
    description:
      'Copy a text twice, Ctrl+C+C, in any app, and its translation appears by your mouse. LingoSmash runs on your own computer, offline, keeps itself up to date, on Windows, macOS and Linux. Free and open source.',
  },
  nav: {
    label: 'Main',
    home: 'LingoSmash home',
    modes: 'How it runs',
    features: 'Features',
    server: 'Server',
    companies: 'For companies',
    download: 'Download',
    contact: 'Contact',
    coffee: 'Buy me a coffee',
    language: 'Language',
  },
  hero: {
    eyebrow: 'Free and open source · Windows · macOS · Linux',
    title: 'Smash language barriers.',
    lead: 'Copy a text twice, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, in any app, and its translation appears by your mouse. LingoSmash runs on your own computer, keeps itself up to date and works without the internet.',
    download: 'Download',
    source: 'Source on GitHub',
    alt: 'The LingoSmash window: an English text on the left, its Slovak translation on the right',
  },
  copy: {
    title: 'Copy twice. Read.',
    steps: [
      '<strong>Copy any text twice.</strong> In a browser, a PDF, an email, a chat: press <kbd>Ctrl</kbd>+<kbd>C</kbd> twice (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> on a Mac).',
      '<strong>Read the translation.</strong> A small popup shows it by your mouse, as it is written, in the language you chose last.',
      '<strong>Copy it, or keep going.</strong> One click copies it; <em>Open in window</em> takes it further; <kbd>Esc</kbd> or a click elsewhere closes it.',
    ],
    note: 'No shortcut to set up, nothing to install in other apps.',
    alt: 'The popup of Ctrl+C+C: a Slovak translation, with Copy and Open in window',
  },
  modes: {
    title: 'Two ways to run it. Both offline.',
    lead: 'Once the model is downloaded, LingoSmash needs no internet: nothing you translate leaves your computer, or your network.',
    local: {
      title: 'On your computer',
      text: 'The app, llama.cpp and the model on one machine. The model runs on its GPU, or on the CPU when there is none. Unplug the network: it keeps translating.',
      note: 'Nothing to set up: start <code>lingosmash</code> or the window, and the first translation downloads the model.',
    },
    server: {
      title: 'On your own server',
      text: "The app on every computer, the model on one strong machine in your network, in llama.cpp's <code>llama-server</code>. Small laptops get the big model's translations, and the text stays in your network.",
      note: 'Start it with <code>lingosmash --server http://your-server:8080</code>. The same model gives the same translations as on the computer itself.',
    },
  },
  diagrams: {
    computer: 'Your computer',
    app: 'window · command line · llama.cpp inside',
    hardware: 'Its GPU or CPU',
    downloaded: 'the model, downloaded once',
    server: 'A server in your network',
    serverParts: 'llama-server · one model for everyone',
    gpu: 'Its GPU',
    loaded: 'the model, loaded once',
  },
  features: {
    title: 'Made to stay out of your way',
    items: [
      {
        title: 'Keeps itself up to date',
        text: 'Once a day it looks for a new version, if you say so. One click downloads it, verifies it against the signed release, installs it and restarts. If the new version does not start, the old one comes back.',
      },
      {
        title: 'Windows, macOS and Linux',
        text: 'One app on all three, with an icon in the system tray. A desktop program, not a web page in a window: no browser engine inside. The GPU through Vulkan, or Metal on a Mac.',
      },
      {
        title: 'Reads in context',
        text: 'Each paragraph is translated with the text before it, so “the doctor” is a man or a woman as the text says. Formal or informal address, your choice (both with Hy-MT3, the default model). Text already in your language goes into a second one.',
      },
      {
        title: 'Translate while you type',
        text: 'Two panes, over a hundred languages, the translation appearing as you write. Text copied from a PDF has its broken lines joined first.',
      },
      {
        title: 'Whole documents',
        text: 'Drop a <code>.docx</code> or <code>.odt</code> on the window: the same document comes back translated, with its styles, tables and pictures, saved next to the original. Of a PDF it translates the text, into a <code>.docx</code>, without the pictures and layout.',
      },
      {
        title: 'Your text stays yours',
        text: 'No account, no cloud. The model runs on your computer, or on a server of yours: nothing else sees what you translate.',
      },
      {
        title: 'Open models',
        text: 'Tencent’s Hy-MT3 (7B, or 1.8B for smaller machines) or TranslateGemma, run by llama.cpp. LingoSmash checks your computer first and says which runs well.',
      },
      {
        title: 'Speaks your language',
        text: 'The window comes in eleven languages: English, French, German, Slovak, Czech, Swedish, Danish, Norwegian, Simplified Chinese, Japanese and Korean. It follows your system’s language, or you choose one in the settings.',
      },
    ],
  },
  themes: {
    title: 'At home in light and dark',
    lead: "The window follows your desktop's theme.",
    light: 'The window in the light theme',
    dark: 'The window in the dark theme',
  },
  server: {
    title: 'Run your own server',
    lead: "One machine with a GPU translates for every computer in your network. It runs llama.cpp's <code>llama-server</code> with the model; the apps send it their text, and the text stays in your network.",
    callout:
      '<strong>Early days.</strong> The server part is new and has no user interface of its own yet: it is set up with the commands below. The apps are pointed at it in the window\'s settings, or with <code>--server</code> when they are started.',
    model: {
      title: 'The model server',
      text: "Translate something with LingoSmash once on that machine: the first translation downloads the model into <code>~/.local/share/lingosmash/models</code> (<code>lingosmash --models</code> lists them). Then start llama.cpp's own container with it:",
      note: '<code>-np 4</code>: four translations at the same time. On a GPU: the image <code>:server-vulkan</code> with <code>--device /dev/dri</code> (Intel, AMD) or <code>:server-cuda</code> with <code>--gpus all</code> (NVIDIA), and <code>-ngl 99</code>. Its <code>--api-key</code> asks for a key.',
    },
    apps: {
      title: 'The apps',
      text: 'Point the window or the command line at it, on every computer:',
      note: 'With a key: <code>LINGOSMASH_SERVER_KEY=...</code> in the environment. The same model gives the same translations as on the computer itself.',
    },
    api: {
      title: 'Keys and limits, if you need them',
      text: 'The LingoSmash server stands in front of the model server with API keys, a rate limit, health checks and metrics, and lets several llama-servers share the work. The apps connect to it as they connect to the model server; your own programs get its translations over gRPC.',
      note: 'With a key: <code>LINGOSMASH_SERVER_KEY=...</code>, as above. The same translations as from the model server. Setup, configuration and a compose file: {readme}.',
    },
  },
  download: {
    title: 'Download',
    lead: 'Unpack and run: no installer, no Java to install. The first translation downloads the model (5.1 GB; 1.3 to 7.3 GB for the others) once, after asking. From then on LingoSmash keeps itself up to date.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora and others.',
    windows: 'x64. <code>lingosmash.exe</code> for the command line, <code>lingosmash-ui.exe</code> for the window.',
    macos: 'Apple silicon, the GPU through Metal. Open <code>LingoSmash.app</code>.',
    all: 'All versions and their checksums: {releases}.',
    releases: 'GitHub releases',
  },
  start: {
    title: 'Get started',
    lead: 'In a terminal, in the unpacked folder. On Windows leave out the <code>./</code>, on macOS open <code>LingoSmash.app</code> for the window.',
    check: '# will the models run well here?',
    translate: '# translate',
    window: '# the window',
  },
  support: {
    title: 'Free, and staying free',
    text: 'LingoSmash is free software under the GNU AGPL. If it saves you time, you can buy me a coffee.',
    button: 'Buy me a coffee',
  },
  contact: {
    title: 'Questions, ideas, a bug?',
    text: 'Write to me at {email}, or open an issue on GitHub. LingoSmash is free software under the GNU AGPL.',
    email: 'Write an email',
    issue: 'Open an issue',
  },
  enterprise: {
    meta: {
      title: 'LingoSmash for companies',
      description: 'Translation that stays in your network: one server of yours translates for every computer, and you set once how LingoSmash works on all of them.',
    },
    hero: {
      title: 'Translation that stays in your network',
      lead: 'Your people translate with LingoSmash; one server of yours does the work. The texts go to that server and nowhere else.',
      write: 'Write to me',
      how: 'How it works',
    },
    how: {
      title: 'How it works',
      steps: [
        '<strong>Run a server.</strong> A computer with a graphics card runs the model in llama.cpp’s <code>llama-server</code>, and the LingoSmash server stands in front of it with API keys, a rate limit, health checks and metrics. Both are free software.',
        '<strong>Install the app.</strong> The same download as everyone’s, for Windows, macOS and Linux. No account, nothing to sign in to.',
        '<strong>Set it once for every computer.</strong> With Group Policy or Intune on Windows, a configuration profile on macOS, a file in <code>/etc</code> on Linux: the address of your server, and what the app may do.',
      ],
      note: 'The window shows what you have set, and users cannot change it.',
    },
    settings: {
      title: 'What you can set',
      items: [
        {
          title: 'Your server',
          text: 'Every computer translates with it.',
        },
        {
          title: 'No models on the computers',
          text: 'Nothing runs locally, and nothing of 1.3 to 7.3 GB is downloaded.',
        },
        {
          title: 'No downloads of models',
          text: 'A model that is there runs; none is fetched.',
        },
        {
          title: 'Your own pace of updates',
          text: 'No updates at all, or only the version you have tried.',
        },
      ],
    },
    price: {
      title: 'Free, and what is paid',
      free: 'The app and the server are free software under the GNU AGPL, for a company as for anyone: you can run a server and point every app at it by hand, at no cost.',
      paid: 'Setting it for all computers at once is LingoSmash Enterprise, the paid part: a subscription for your organisation. Its licence is one line of text on your server; the computers need none. The source of it is in the same repository, open to read.',
      seller: 'MoresApp s.r.o. sells the subscription.',
      note: 'A trial is a licence for thirty days.',
    },
    limits: {
      title: 'What it does not do',
      text: 'It makes your way the only one in LingoSmash. It does not stop anyone from using another translator, and it does not watch what people translate.',
    },
    contact: {
      title: 'Ask for a trial, or a price',
      text: 'Write to me at {email}: how many computers, which systems, and whether you have a server with a graphics card. I answer myself.',
    },
  },
  footer: {
    runsOn: 'LingoSmash runs on {llama} (MIT). Models: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Free software under the {agpl}',
  },
};

export type Texts = typeof en;
export default en;
