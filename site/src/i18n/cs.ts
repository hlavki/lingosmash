import type { Texts } from './en';

/** The site's texts in Czech (see en.ts). */
const cs: Texts = {
  meta: {
    title: 'LingoSmash: překládání na počítači, bez zádrhelů',
    description:
      'Zkopírujte text dvakrát, Ctrl+C+C, v jakékoli aplikaci a u kurzoru se objeví překlad. LingoSmash běží offline na vašem počítači a sám se aktualizuje. Pro Windows, macOS i Linux, zdarma a open source.',
  },
  nav: {
    label: 'Hlavní',
    home: 'Úvodní stránka LingoSmash',
    modes: 'Kde běží',
    features: 'Funkce',
    server: 'Server',
    download: 'Stáhnout',
    contact: 'Kontakt',
    coffee: 'Kupte mi kávu',
    language: 'Jazyk',
  },
  hero: {
    eyebrow: 'Zdarma a open source · Windows · macOS · Linux',
    title: 'Rozbijte jazykové bariéry.',
    lead: 'Zkopírujte text dvakrát, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, v jakékoli aplikaci a u kurzoru myši se objeví jeho překlad. LingoSmash běží na vašem vlastním počítači, sám se aktualizuje a funguje bez internetu.',
    download: 'Stáhnout',
    source: 'Zdrojový kód na GitHubu',
    alt: 'Okno LingoSmash: vlevo anglický text, vpravo jeho slovenský překlad',
  },
  copy: {
    title: 'Zkopírujte dvakrát. Čtěte.',
    steps: [
      '<strong>Zkopírujte jakýkoli text dvakrát.</strong> V prohlížeči, v PDF, v e-mailu, v chatu: stiskněte dvakrát <kbd>Ctrl</kbd>+<kbd>C</kbd> (na Macu <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Přečtěte si překlad.</strong> Malé okénko u kurzoru myši ho ukazuje průběžně, jak vzniká, v jazyce, který jste zvolili naposledy.',
      '<strong>Zkopírujte ho nebo pokračujte.</strong> Jedním kliknutím ho zkopírujete; <em>Otevřít v okně</em> ho přenese do okna; <kbd>Esc</kbd> nebo kliknutí jinam ho zavře.',
    ],
    note: 'Žádnou zkratku nenastavujete, do jiných aplikací nic neinstalujete. Na Linuxu potřebuje relaci Wayland a wl-clipboard.',
    alt: 'Okénko Ctrl+C+C: slovenský překlad s tlačítky Copy a Open in window',
  },
  modes: {
    title: 'Dva způsoby, jak ho spustit. Oba offline.',
    lead: 'Jakmile je model stažený, LingoSmash internet nepotřebuje: nic z toho, co překládáte, neopustí váš počítač ani vaši síť.',
    local: {
      title: 'Na vašem počítači',
      text: 'Aplikace, llama.cpp a model na jednom stroji. Model běží na jeho GPU, a pokud tam GPU není, tak na CPU. Odpojte síť: překládá dál.',
      note: 'Není co nastavovat: spusťte <code>lingosmash</code> nebo okno a první překlad stáhne model.',
    },
    server: {
      title: 'Na vlastním serveru',
      text: 'Aplikace na každém počítači, model na jednom výkonném stroji ve vaší síti, v serveru <code>llama-server</code> z llama.cpp. I malé notebooky tak dostanou překlady velkého modelu a text zůstane ve vaší síti.',
      note: 'Aplikaci spustíte příkazem <code>lingosmash --server http://your-server:8080</code>. Stejný model dává stejné překlady jako přímo na počítači.',
    },
  },
  diagrams: {
    computer: 'Váš počítač',
    app: 'okno · příkazový řádek · uvnitř llama.cpp',
    hardware: 'Jeho GPU nebo CPU',
    downloaded: 'model stažený jen jednou',
    server: 'Server ve vaší síti',
    serverParts: 'llama-server · jeden model pro všechny',
    gpu: 'Jeho GPU',
    loaded: 'model načtený jen jednou',
  },
  features: {
    title: 'Navržený tak, aby vám nepřekážel',
    items: [
      {
        title: 'Aktualizuje se sám',
        text: 'Jednou denně hledá novou verzi, pokud to povolíte. Jedním kliknutím ji stáhne, ověří, že odpovídá podepsanému vydání, nainstaluje ji a restartuje se. Pokud se nová verze nespustí, vrátí se ta stará.',
      },
      {
        title: 'Windows, macOS a Linux',
        text: 'Jedna aplikace na všech třech, s ikonou v systémové liště. Klasický program pro počítač, ne webová stránka v okně: nemá v sobě žádné jádro prohlížeče. GPU přes Vulkan, na Macu přes Metal.',
      },
      {
        title: 'Čte v souvislostech',
        text: 'Každý odstavec překládá i s textem před ním, takže z „the doctor“ je lékař nebo lékařka podle toho, co říká text. Vykání nebo tykání, jak chcete (obojí s výchozím modelem Hy-MT3). Text, který už je ve vašem jazyce, přeloží do druhého jazyka.',
      },
      {
        title: 'Překlad během psaní',
        text: 'Dva panely, přes sto jazyků a překlad, který se objevuje, jak píšete. V textu zkopírovaném z PDF nejdřív spojí zalomené řádky.',
      },
      {
        title: 'Váš text patří vám',
        text: 'Žádný účet, žádný cloud. Model běží na vašem počítači nebo na vašem vlastním serveru: nikdo jiný nevidí, co překládáte.',
      },
      {
        title: 'Otevřené modely',
        text: 'Hy-MT3 od společnosti Tencent (7B, pro menší stroje 1.8B) nebo TranslateGemma; spouští je llama.cpp. LingoSmash nejdřív prověří váš počítač a řekne, který model na něm poběží dobře.',
      },
    ],
  },
  themes: {
    title: 'Jako doma ve světle i ve tmě',
    lead: 'Okno se řídí motivem vašeho systému.',
    light: 'Okno ve světlém motivu',
    dark: 'Okno v tmavém motivu',
  },
  server: {
    title: 'Provozujte vlastní server',
    lead: 'Jeden stroj s GPU překládá pro všechny počítače ve vaší síti. Běží na něm server <code>llama-server</code> z llama.cpp s modelem; aplikace mu posílají text a ten zůstává ve vaší síti.',
    callout:
      '<strong>Teprve začínáme.</strong> Serverová část je nová a její uživatelské rozhraní ještě není hotové: zatím se nastavuje příkazy níže a aplikace server najdou, jen když je spustíte s <code>--server</code>.',
    model: {
      title: 'Server s modelem',
      text: 'Na tom stroji jednou spusťte LingoSmash: stáhne model do <code>~/.local/share/lingosmash/models</code> (seznam vypíše <code>lingosmash --models</code>). Pak s ním spusťte kontejner přímo od llama.cpp:',
      note: '<code>-np 4</code>: čtyři překlady najednou. Na GPU: obraz <code>:server-vulkan</code> s <code>--device /dev/dri</code> (Intel, AMD) nebo <code>:server-cuda</code> s <code>--gpus all</code> (NVIDIA) a k tomu <code>-ngl 99</code>. S <code>--api-key</code> server vyžaduje klíč.',
    },
    apps: {
      title: 'Aplikace',
      text: 'Na každém počítači na něj nasměrujte okno nebo příkazový řádek:',
      note: 'S klíčem: <code>LINGOSMASH_SERVER_KEY=...</code> v proměnných prostředí. Stejný model dává stejné překlady jako přímo na počítači.',
    },
    api: {
      title: 'Klíče a limity, pokud je potřebujete',
      text: 'Server LingoSmash stojí před serverem s modelem a přidává API klíče, limit požadavků, kontroly stavu a metriky; několik instancí llama-server za ním si dělí práci. Aplikace se k němu připojují stejně jako k serveru s modelem a vaše vlastní programy od něj dostávají překlady přes gRPC.',
      note: 'S klíčem: <code>LINGOSMASH_SERVER_KEY=...</code>, jako výše. Překlady jsou stejné jako ze serveru s modelem. Zprovoznění, konfigurace a soubor compose: {readme}.',
    },
  },
  download: {
    title: 'Ke stažení',
    lead: 'Rozbalte a spusťte: bez instalátoru, bez instalace Javy. Model (5,1 GB; ostatní 1,3 až 7,3 GB) se stáhne jednou, při prvním překladu, a to až po dotazu. Od té doby se LingoSmash aktualizuje sám.',
    linux: 'x86-64, glibc 2.34 nebo novější: Ubuntu 22.04, Debian 12, Fedora a další.',
    windows: 'x64. <code>lingosmash.exe</code> pro příkazový řádek, <code>lingosmash-ui.exe</code> pro okno.',
    macos: 'Apple silicon, GPU přes Metal. Otevřete <code>LingoSmash.app</code>.',
    all: 'Všechny verze a jejich kontrolní součty: {releases}.',
    releases: 'vydání na GitHubu',
  },
  start: {
    title: 'Začínáme',
    lead: 'V terminálu, v rozbalené složce. Ve Windows vynechte <code>./</code>, v macOS otevřete pro okno <code>LingoSmash.app</code>.',
    check: '# poběží tu modely dobře?',
    translate: '# překlad',
    window: '# okno',
  },
  support: {
    title: 'Zdarma a zůstane zdarma',
    text: 'LingoSmash je svobodný software pod licencí GNU AGPL. Pokud vám šetří čas, můžete mi koupit kávu.',
    button: 'Kupte mi kávu',
  },
  contact: {
    title: 'Dotazy, nápady, chyba?',
    text: 'Napište mi na {email} nebo založte issue na GitHubu. LingoSmash je svobodný software pod licencí GNU AGPL.',
    email: 'Napsat e-mail',
    issue: 'Založit issue',
  },
  footer: {
    runsOn: 'LingoSmash běží na {llama} (MIT). Modely: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Svobodný software pod licencí {agpl}',
  },
};

export default cs;
