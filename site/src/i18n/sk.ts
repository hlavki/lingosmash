import type { Texts } from './en';

/** The site's texts in Slovak (see en.ts). */
const sk: Texts = {
  meta: {
    title: 'LingoSmash: preklad na počítači, bez komplikácií',
    description:
      'Skopírujte text dvakrát, Ctrl+C+C, v ľubovoľnej aplikácii a pri myši uvidíte preklad. LingoSmash beží offline na vašom počítači a sám sa aktualizuje. Windows, macOS, Linux. Zadarmo, s otvoreným kódom.',
  },
  nav: {
    label: 'Hlavná',
    home: 'Úvodná stránka LingoSmash',
    modes: 'Ako beží',
    features: 'Funkcie',
    server: 'Server',
    download: 'Stiahnuť',
    contact: 'Kontakt',
    coffee: 'Pozvite ma na kávu',
    language: 'Jazyk',
  },
  hero: {
    eyebrow: 'Zadarmo a s otvoreným kódom · Windows · macOS · Linux',
    title: 'Rozbite jazykové bariéry.',
    lead: 'Skopírujte text dvakrát, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, v ľubovoľnej aplikácii a jeho preklad sa objaví pri kurzore myši. LingoSmash beží na vašom vlastnom počítači, sám sa aktualizuje a funguje bez internetu.',
    download: 'Stiahnuť',
    source: 'Zdrojový kód na GitHube',
    alt: 'Okno LingoSmash: anglický text vľavo, jeho slovenský preklad vpravo',
  },
  copy: {
    title: 'Dvakrát skopírujte. Čítajte.',
    steps: [
      '<strong>Skopírujte ľubovoľný text dvakrát.</strong> V prehliadači, v PDF, v e-maile či v chate: stlačte dvakrát <kbd>Ctrl</kbd>+<kbd>C</kbd> (na Macu <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Prečítajte si preklad.</strong> Malé okienko ho ukazuje pri kurzore myši priebežne, ako vzniká, v jazyku, ktorý ste zvolili naposledy.',
      '<strong>Skopírujte ho alebo pokračujte.</strong> Jedno kliknutie ho skopíruje, <em>Otvoriť v okne</em> ho prenesie do okna, <kbd>Esc</kbd> alebo kliknutie inam ho zavrie.',
    ],
    note: 'Netreba nastavovať klávesovú skratku ani nič inštalovať do iných aplikácií. Na Linuxe potrebuje reláciu Wayland a wl-clipboard.',
    alt: 'Okienko Ctrl+C+C: slovenský preklad s tlačidlami Copy a Open in window',
  },
  modes: {
    title: 'Dva spôsoby, ako ho spustiť. Oba bez internetu.',
    lead: 'Po stiahnutí modelu LingoSmash internet nepotrebuje: nič, čo prekladáte, neopustí váš počítač ani vašu sieť.',
    local: {
      title: 'Na vašom počítači',
      text: 'Aplikácia, llama.cpp a model na jednom stroji. Model beží na GPU, a keď ho počítač nemá, na CPU. Odpojte sieť: prekladá ďalej.',
      note: 'Nič netreba nastavovať: spustite <code>lingosmash</code> alebo okno a prvý preklad stiahne model.',
    },
    server: {
      title: 'Na vašom vlastnom serveri',
      text: 'Aplikácia na každom počítači, model na jednom výkonnom stroji vo vašej sieti, v <code>llama-server</code> z llama.cpp. Malé notebooky dostanú preklady veľkého modelu a text zostane vo vašej sieti.',
      note: 'Aplikáciu spustite príkazom <code>lingosmash --server http://your-server:8080</code>. Rovnaký model prekladá rovnako ako priamo na počítači.',
    },
  },
  diagrams: {
    computer: 'Váš počítač',
    app: 'okno · príkazový riadok · llama.cpp vnútri',
    hardware: 'Jeho GPU alebo CPU',
    downloaded: 'model sa stiahne raz',
    server: 'Server vo vašej sieti',
    serverParts: 'llama-server · jeden model pre všetkých',
    gpu: 'Jeho GPU',
    loaded: 'model sa načíta raz',
  },
  features: {
    title: 'Nestojí vám v ceste',
    items: [
      {
        title: 'Sám sa aktualizuje',
        text: 'Ak to povolíte, raz denne skontroluje, či nevyšla nová verzia. Jedným kliknutím ju stiahne, overí podľa podpísaného vydania, nainštaluje a reštartuje sa. Ak sa nová verzia nespustí, vráti sa stará.',
      },
      {
        title: 'Windows, macOS a Linux',
        text: 'Jedna aplikácia pre všetky tri, s ikonou v systémovej lište. Desktopový program, nie webová stránka v okne: nemá v sebe jadro prehliadača. GPU cez Vulkan, na Macu cez Metal.',
      },
      {
        title: 'Číta v súvislostiach',
        text: 'Každý odsek sa prekladá spolu s textom pred ním, takže z anglického „the doctor“ bude lekár alebo lekárka podľa toho, čo hovorí text. Vykanie alebo tykanie, ako chcete (oboje s predvoleným modelom Hy-MT3). Text, ktorý už je vo vašom jazyku, sa preloží do druhého.',
      },
      {
        title: 'Preklad počas písania',
        text: 'Dva panely, vyše sto jazykov a preklad, ktorý sa objavuje, kým píšete. V texte skopírovanom z PDF najprv pospája zalomené riadky.',
      },
      {
        title: 'Váš text zostáva váš',
        text: 'Žiadny účet, žiadny cloud. Model beží na vašom počítači alebo na vašom serveri: to, čo prekladáte, sa nikam inam nedostane.',
      },
      {
        title: 'Otvorené modely',
        text: 'Hy-MT3 od Tencentu (7B, pre slabšie počítače 1.8B) alebo TranslateGemma, oba spúšťa llama.cpp. LingoSmash najprv skontroluje váš počítač a povie, ktorý pobeží dobre.',
      },
    ],
  },
  themes: {
    title: 'Svetlá aj tmavá téma',
    lead: 'Okno sa riadi témou vášho systému.',
    light: 'Okno vo svetlej téme',
    dark: 'Okno v tmavej téme',
  },
  server: {
    title: 'Spustite si vlastný server',
    lead: 'Jeden stroj s GPU prekladá pre všetky počítače vo vašej sieti. Beží na ňom <code>llama-server</code> z llama.cpp s modelom, aplikácie mu posielajú svoje texty a tie zostávajú vo vašej sieti.',
    callout:
      '<strong>Ešte v plienkach.</strong> Serverová časť je nová a jej používateľské rozhranie ešte nie je hotové: zatiaľ sa nastavuje príkazmi nižšie a aplikácie nájdu server, len keď ich spustíte s <code>--server</code>.',
    model: {
      title: 'Server s modelom',
      text: 'Na tom stroji raz spustite LingoSmash: stiahne model do <code>~/.local/share/lingosmash/models</code> (zoznam vypíše <code>lingosmash --models</code>). Potom s ním spustite kontajner priamo od llama.cpp:',
      note: '<code>-np 4</code>: štyri preklady naraz. Na GPU: obraz <code>:server-vulkan</code> s <code>--device /dev/dri</code> (Intel, AMD) alebo <code>:server-cuda</code> s <code>--gpus all</code> (NVIDIA) a <code>-ngl 99</code>. S <code>--api-key</code> si server pýta kľúč.',
    },
    apps: {
      title: 'Aplikácie',
      text: 'Na každom počítači naň nasmerujte okno alebo príkazový riadok:',
      note: 'Kľúč zadajte v premennej prostredia <code>LINGOSMASH_SERVER_KEY=...</code>. Rovnaký model prekladá rovnako ako priamo na počítači.',
    },
    api: {
      title: 'Kľúče a limity, ak ich potrebujete',
      text: 'Server LingoSmash stojí pred serverom s modelom a pridáva API kľúče, limit požiadaviek, kontrolu stavu a metriky. Prácu si za ním môže deliť viac inštancií llama-server. Aplikácie sa k nemu pripájajú rovnako ako k serveru s modelom a vaše vlastné programy od neho dostávajú preklady cez gRPC.',
      note: 'S kľúčom: <code>LINGOSMASH_SERVER_KEY=...</code>, ako vyššie. Preklady sú rovnaké ako zo servera s modelom. Nasadenie, konfigurácia a súbor compose: {readme}.',
    },
  },
  download: {
    title: 'Na stiahnutie',
    lead: 'Rozbaľte a spustite: bez inštalátora, bez inštalácie Javy. Prvý preklad raz stiahne model (5,1 GB, ostatné majú 1,3 až 7,3 GB), no najprv sa opýta. Potom sa už LingoSmash aktualizuje sám.',
    linux: 'x86-64, glibc 2.34 alebo novšia: Ubuntu 22.04, Debian 12, Fedora a ďalšie.',
    windows: 'x64. <code>lingosmash.exe</code> pre príkazový riadok, <code>lingosmash-ui.exe</code> pre okno.',
    macos: 'Apple silicon, GPU cez Metal. Otvorte <code>LingoSmash.app</code>.',
    all: 'Všetky verzie a ich kontrolné súčty: {releases}.',
    releases: 'vydania na GitHube',
  },
  start: {
    title: 'Ako začať',
    lead: 'V termináli, v rozbalenom priečinku. Vo Windows vynechajte <code>./</code>, v macOS otvorte okno cez <code>LingoSmash.app</code>.',
    check: '# pobežia tu modely dobre?',
    translate: '# preklad',
    window: '# okno',
  },
  support: {
    title: 'Zadarmo, a tak to aj zostane',
    text: 'LingoSmash je slobodný softvér pod licenciou GNU AGPL. Ak vám šetrí čas, môžete ma pozvať na kávu.',
    button: 'Pozvite ma na kávu',
  },
  contact: {
    title: 'Otázky, nápady, chyba?',
    text: 'Napíšte mi na {email} alebo založte issue na GitHube. LingoSmash je slobodný softvér pod licenciou GNU AGPL.',
    email: 'Napísať e-mail',
    issue: 'Založiť issue',
  },
  footer: {
    runsOn: 'LingoSmash používa {llama} (MIT). Modely: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Slobodný softvér pod licenciou {agpl}',
  },
};

export default sk;
