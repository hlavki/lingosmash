import type { Texts } from './en';

/** The site's texts in Czech (see en.ts). */
const cs: Texts = {
  meta: {
    title: 'LingoSmash: překládání na počítači, bez zádrhelů',
    description:
      'V jakékoli aplikaci dvakrát zkopírujte text (Ctrl+C+C). U kurzoru myši se zobrazí překlad. LingoSmash běží offline na vašem počítači a sám se aktualizuje. Windows, macOS i Linux. Zdarma a open source.',
  },
  nav: {
    label: 'Hlavní',
    home: 'Úvodní stránka LingoSmash',
    modes: 'Kde běží',
    features: 'Funkce',
    server: 'Server',
    companies: 'Pro firmy',
    download: 'Stáhnout',
    contact: 'Kontakt',
    coffee: 'Kupte mi kávu',
    language: 'Jazyk',
  },
  hero: {
    eyebrow: 'Zdarma a open source · Windows · macOS · Linux',
    title: 'Rozbijte jazykové bariéry.',
    lead: 'V jakékoli aplikaci dvakrát zkopírujte text (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>). U kurzoru myši se zobrazí překlad. LingoSmash běží na vašem počítači, sám se aktualizuje a funguje bez internetu.',
    download: 'Stáhnout',
    source: 'Zdrojový kód na GitHubu',
    alt: 'Okno LingoSmash: vlevo anglický text, vpravo jeho slovenský překlad',
  },
  copy: {
    title: 'Zkopírujte dvakrát. Čtěte.',
    steps: [
      '<strong>Zkopírujte jakýkoli text dvakrát.</strong> V prohlížeči, v PDF, v e-mailu, v chatu: stiskněte dvakrát <kbd>Ctrl</kbd>+<kbd>C</kbd> (na Macu <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Přečtěte si překlad.</strong> Překlad se postupně zobrazuje v malém okénku u kurzoru myši. Je v jazyce, který jste vybrali naposledy.',
      '<strong>Zkopírujte ho nebo pokračujte.</strong> Překlad zkopírujete jedním kliknutím. Tlačítkem <em>Otevřít v okně</em> ho zobrazíte v hlavním okně. Okénko zavřete klávesou <kbd>Esc</kbd> nebo kliknutím mimo něj.',
    ],
    note: 'Nemusíte nastavovat žádnou klávesovou zkratku ani nic instalovat do jiných aplikací.',
    alt: 'Okénko Ctrl+C+C: slovenský překlad s tlačítky Copy a Open in window',
  },
  modes: {
    title: 'Dva způsoby, jak ho spustit. Oba offline.',
    lead: 'Po stažení modelu už LingoSmash nepotřebuje internet. Při lokálním překladu zůstává text ve vašem počítači. Pokud používáte vlastní server, text zůstává ve vaší síti.',
    local: {
      title: 'Na vašem počítači',
      text: 'Aplikace, llama.cpp i model jsou na jednom počítači. Model využívá GPU. Pokud počítač GPU nemá, model využívá CPU. Překládat můžete dál, i když počítač odpojíte od sítě.',
      note: 'Nemusíte nic nastavovat. Spusťte <code>lingosmash</code> nebo otevřete okno aplikace. Při prvním překladu se stáhne model.',
    },
    server: {
      title: 'Na vlastním serveru',
      text: 'Aplikace běží na každém počítači. Na jednom výkonném počítači ve vaší síti běží <code>llama-server</code> z llama.cpp s modelem. Velký model tak můžete používat i na malém notebooku a text zůstane ve vaší síti.',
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
        text: 'Pokud to povolíte, LingoSmash jednou denně zkontroluje, jestli je k dispozici nová verze. Stačí jedno kliknutí a LingoSmash ji stáhne, ověří, že odpovídá podepsanému vydání, nainstaluje ji a restartuje se. Pokud se nová verze nespustí, obnoví se předchozí.',
      },
      {
        title: 'Windows, macOS a Linux',
        text: 'Jedna aplikace na všech třech, s ikonou v systémové liště. Klasický program pro počítač, ne webová stránka v okně: nemá v sobě žádné jádro prohlížeče. GPU přes Vulkan, na Macu přes Metal.',
      },
      {
        title: 'Překládá podle kontextu',
        text: 'Každý odstavec překládá i s textem před ním, takže z „the doctor“ je lékař nebo lékařka podle toho, co říká text. Vykání nebo tykání, jak chcete (obojí s výchozím modelem Hy-MT3). Text, který už je ve vašem jazyce, přeloží do druhého jazyka.',
      },
      {
        title: 'Překlad během psaní',
        text: 'Dva panely, přes sto jazyků a překlad, který se zobrazuje už při psaní. V textu zkopírovaném z PDF nejdřív spojí zalomené řádky.',
      },
      {
        title: 'Celé dokumenty',
        text: 'Přetáhněte <code>.docx</code> nebo <code>.odt</code> do okna: vrátí se tentýž dokument v překladu, se styly, tabulkami a obrázky, uložený vedle originálu. Z PDF přeloží text, do <code>.docx</code>, bez obrázků a rozvržení.',
      },
      {
        title: 'Váš text patří vám',
        text: 'Žádný účet, žádný cloud. Model běží na vašem počítači nebo na vašem vlastním serveru: nikdo jiný nevidí, co překládáte.',
      },
      {
        title: 'Otevřené modely',
        text: 'Na výběr máte Hy-MT3 od společnosti Tencent (7B, pro méně výkonné počítače 1.8B) a TranslateGemma. Oba modely spouští llama.cpp. LingoSmash nejdřív prověří váš počítač a řekne, který model na něm poběží dobře.',
      },
      {
        title: 'Mluví vaším jazykem',
        text: 'Okno je v jedenácti jazycích: angličtina, francouzština, němčina, slovenština, čeština, švédština, dánština, norština, zjednodušená čínština, japonština a korejština. Řídí se jazykem systému, nebo si jazyk vyberete v nastavení.',
      },
    ],
  },
  themes: {
    title: 'Světlý i tmavý motiv',
    lead: 'Okno se řídí motivem vašeho systému.',
    light: 'Okno ve světlém motivu',
    dark: 'Okno v tmavém motivu',
  },
  server: {
    title: 'Provozujte vlastní server',
    lead: 'Jeden stroj s GPU překládá pro všechny počítače ve vaší síti. Běží na něm server <code>llama-server</code> z llama.cpp s modelem; aplikace mu posílají text a ten zůstává ve vaší síti.',
    callout:
      '<strong>Teprve začínáme.</strong> Serverová část je nová a vlastní uživatelské rozhraní ještě nemá: nastavuje se příkazy níže. Aplikace na server nasměrujete v nastavení okna nebo při spuštění pomocí <code>--server</code>.',
    model: {
      title: 'Server s modelem',
      text: 'Na tom stroji jednou něco přeložte s LingoSmash: první překlad stáhne model do <code>~/.local/share/lingosmash/models</code> (seznam vypíše <code>lingosmash --models</code>). Pak s ním spusťte kontejner přímo od llama.cpp:',
      note: '<code>-np 4</code>: čtyři překlady najednou. Na GPU: obraz <code>:server-vulkan</code> s <code>--device /dev/dri</code> (Intel, AMD) nebo <code>:server-cuda</code> s <code>--gpus all</code> (NVIDIA) a k tomu <code>-ngl 99</code>. S <code>--api-key</code> server vyžaduje klíč.',
    },
    apps: {
      title: 'Aplikace',
      text: 'Na každém počítači spusťte aplikaci s adresou serveru, v okně nebo v příkazovém řádku:',
      note: 'S klíčem: <code>LINGOSMASH_SERVER_KEY=...</code> v proměnných prostředí. Stejný model dává stejné překlady jako přímo na počítači.',
    },
    api: {
      title: 'Klíče a limity, pokud je potřebujete',
      text: 'Server LingoSmash zprostředkovává připojení k serveru s modelem. Podporuje klíče API, omezení počtu požadavků za jednotku času, kontroly stavu a metriky. Může rozdělit práci mezi několik instancí llama-server. Aplikace se k němu připojují stejně jako k serveru s modelem. Vaše vlastní programy od něj získávají překlady přes gRPC.',
      note: 'S klíčem: <code>LINGOSMASH_SERVER_KEY=...</code>, jako výše. Překlady jsou stejné jako ze serveru s modelem. Zprovoznění, konfigurace a soubor compose: {readme}.',
    },
  },
  download: {
    title: 'Ke stažení',
    lead: 'Rozbalte a spusťte bez instalátoru. Javu nemusíte instalovat. Při prvním překladu se vás LingoSmash zeptá, jestli má stáhnout model. Model se stahuje jen jednou (5,1 GB, ostatní modely mají 1,3 až 7,3 GB). Pak se už LingoSmash aktualizuje sám.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora a další.',
    windows: 'x64. <code>lingosmash.exe</code> pro příkazový řádek, <code>lingosmash-ui.exe</code> pro okno.',
    macos: 'Apple silicon, GPU přes Metal. Otevřete <code>LingoSmash.app</code>.',
    all: 'Všechny verze a jejich kontrolní součty: {releases}.',
    releases: 'vydání na GitHubu',
  },
  start: {
    title: 'Začínáme',
    lead: 'Otevřete terminál v rozbalené složce. Ve Windows vynechte <code>./</code>. V macOS otevřete okno aplikace spuštěním <code>LingoSmash.app</code>.',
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
    text: 'Napište mi na {email} nebo vytvořte hlášení na GitHubu. LingoSmash je svobodný software pod licencí GNU AGPL.',
    email: 'Napsat e-mail',
    issue: 'Vytvořit hlášení',
  },
  enterprise: {
    meta: {
      title: 'LingoSmash pro firmy',
      description: 'Překlad, který zůstává ve vaší síti: jeden váš server překládá pro všechny počítače a vy jednou nastavíte, jak na nich LingoSmash funguje.',
    },
    hero: {
      title: 'Překlad, který zůstává ve vaší síti',
      lead: 'Vaši lidé překládají v LingoSmash, práci dělá jeden váš server. Texty jdou na tento server a nikam jinam.',
      write: 'Napište mi',
      how: 'Jak to funguje',
    },
    how: {
      title: 'Jak to funguje',
      steps: [
        '<strong>Spusťte server.</strong> Na počítači s grafickou kartou běží model v <code>llama-server</code> z llama.cpp. Před ním stojí server LingoSmash s klíči API, omezením počtu požadavků, kontrolami stavu a metrikami. Obojí je svobodný software.',
        '<strong>Nainstalujte aplikaci.</strong> Stahuje se tatáž jako pro všechny, pro Windows, macOS a Linux. Žádný účet, žádné přihlašování.',
        '<strong>Nastavte ji jednou pro všechny počítače.</strong> Ve Windows přes Group Policy nebo Intune, v macOS konfiguračním profilem, v Linuxu souborem v <code>/etc</code>: adresu vašeho serveru a to, co aplikace smí.',
      ],
      note: 'Okno ukazuje, co jste nastavili, a uživatelé to nemohou změnit.',
    },
    settings: {
      title: 'Co můžete nastavit',
      items: [
        {
          title: 'Váš server',
          text: 'Překládají s ním všechny počítače.',
        },
        {
          title: 'Žádné modely v počítačích',
          text: 'Lokálně neběží žádný model a nestahuje se nic o velikosti 1,3 až 7,3 GB.',
        },
        {
          title: 'Žádné stahování modelů',
          text: 'Model, který v počítači je, funguje. Další se nestáhne.',
        },
        {
          title: 'Aktualizace vaším tempem',
          text: 'Žádné aktualizace, nebo jen verze, kterou jste vyzkoušeli.',
        },
      ],
    },
    price: {
      title: 'Co je zdarma a co se platí',
      free: 'Aplikace i server jsou svobodný software pod licencí GNU AGPL, pro firmu stejně jako pro kohokoli jiného: můžete si spustit server a ručně na něj nasměrovat každou aplikaci, bez poplatků.',
      paid: 'Nastavení všech počítačů najednou je LingoSmash Enterprise, placená část: předplatné pro vaši organizaci. Licence je jeden řádek textu na vašem serveru, počítače žádnou nepotřebují. Zdrojový kód je ve stejném repozitáři a může si ho přečíst každý.',
      seller: 'Předplatné prodává MoresApp s.r.o.',
      note: 'Na vyzkoušení je licence na třicet dní.',
    },
    limits: {
      title: 'Co nedělá',
      text: 'V LingoSmash platí jen to, co jste nastavili. Nikomu nebrání používat jiný překladač a nesleduje, co lidé překládají.',
    },
    contact: {
      title: 'Řekněte si o zkušební licenci nebo o cenu',
      text: 'Napište mi na {email}, kolik máte počítačů, jaké systémy a jestli máte server s grafickou kartou. Odpovídám osobně.',
    },
  },
  footer: {
    runsOn: 'LingoSmash běží na {llama} (MIT). Modely: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Svobodný software pod licencí {agpl}',
  },
};

export default cs;
