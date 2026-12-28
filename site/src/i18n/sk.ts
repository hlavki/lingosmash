import type { Texts } from './en';

/** The site's texts in Slovak (see en.ts). */
const sk: Texts = {
  meta: {
    title: 'LingoSmash: preklad na počítači, bez komplikácií',
    description:
      'V ľubovoľnej aplikácii dvakrát skopírujte text (Ctrl+C+C). Pri kurzore myši uvidíte preklad. LingoSmash beží offline na vašom počítači a sám sa aktualizuje. Windows, macOS, Linux. Zadarmo. Otvorený kód.',
  },
  nav: {
    label: 'Hlavná',
    home: 'Úvodná stránka LingoSmash',
    modes: 'Ako funguje',
    features: 'Funkcie',
    server: 'Server',
    companies: 'Pre firmy',
    download: 'Stiahnuť',
    contact: 'Kontakt',
    coffee: 'Pozvite ma na kávu',
    language: 'Jazyk',
  },
  hero: {
    eyebrow: 'Zadarmo a s otvoreným kódom · Windows · macOS · Linux',
    title: 'Rozbite jazykové bariéry.',
    lead: 'V ľubovoľnej aplikácii dvakrát skopírujte text (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>). Pri kurzore myši sa zobrazí preklad. LingoSmash beží na vašom počítači, sám sa aktualizuje a funguje bez internetu.',
    download: 'Stiahnuť',
    source: 'Zdrojový kód na GitHube',
    alt: 'Okno LingoSmash: anglický text vľavo, jeho slovenský preklad vpravo',
  },
  copy: {
    title: 'Dvakrát skopírujte. Čítajte.',
    steps: [
      '<strong>Skopírujte ľubovoľný text dvakrát.</strong> V prehliadači, v PDF, v e-maile či v chate: stlačte dvakrát <kbd>Ctrl</kbd>+<kbd>C</kbd> (na Macu <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Prečítajte si preklad.</strong> Preklad sa postupne zobrazuje v malom okienku pri kurzore myši. Je v jazyku, ktorý ste si vybrali naposledy.',
      '<strong>Skopírujte ho alebo pokračujte.</strong> Preklad skopírujete jedným kliknutím. Tlačidlom <em>Otvoriť v okne</em> ho zobrazíte v hlavnom okne. Okienko zavriete klávesom <kbd>Esc</kbd> alebo kliknutím mimo neho.',
    ],
    note: 'Netreba nastavovať klávesovú skratku ani nič inštalovať do iných aplikácií.',
    alt: 'Okienko Ctrl+C+C: slovenský preklad s tlačidlami Copy a Open in window',
  },
  modes: {
    title: 'Dva spôsoby, ako ho spustiť. Oba bez internetu.',
    lead: 'Po stiahnutí modelu už LingoSmash nepotrebuje internet. Pri lokálnom preklade zostáva text vo vašom počítači. Ak používate vlastný server, text zostáva vo vašej sieti.',
    local: {
      title: 'Na vašom počítači',
      text: 'Aplikácia, llama.cpp aj model sú na jednom počítači. Model využíva GPU. Ak počítač GPU nemá, model využíva CPU. Aj po odpojení počítača od siete môžete ďalej prekladať.',
      note: 'Nič netreba nastavovať. Spustite <code>lingosmash</code> alebo otvorte okno aplikácie. Pri prvom preklade sa stiahne model.',
    },
    server: {
      title: 'Na vašom vlastnom serveri',
      text: 'Aplikácia beží na každom počítači. Na jednom výkonnom počítači vo vašej sieti beží <code>llama-server</code> z llama.cpp s modelom. Aj na malom notebooku tak môžete používať veľký model a text zostane vo vašej sieti.',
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
        text: 'Ak to povolíte, LingoSmash raz denne skontroluje, či nevyšla nová verzia. Stačí jedno kliknutie a LingoSmash ju stiahne, overí, či zodpovedá podpísanému vydaniu, nainštaluje ju a reštartuje sa. Ak sa nová verzia nespustí, obnoví sa predchádzajúca.',
      },
      {
        title: 'Windows, macOS a Linux',
        text: 'Jedna aplikácia pre všetky tri, s ikonou v systémovej lište. Desktopový program, nie webová stránka v okne: nemá v sebe jadro prehliadača. GPU cez Vulkan, na Macu cez Metal.',
      },
      {
        title: 'Prekladá podľa kontextu',
        text: 'Pri preklade každého odseku berie LingoSmash do úvahy aj predchádzajúci text. Podľa kontextu tak preloží „the doctor“ ako „lekár“ alebo „lekárka“. Môžete si vybrať aj medzi vykaním a tykaním. Kontext aj forma oslovenia fungujú s predvoleným modelom Hy-MT3. Text, ktorý už je vo vašom jazyku, preloží do druhého jazyka.',
      },
      {
        title: 'Preklad počas písania',
        text: 'Dva panely, vyše sto jazykov a preklad, ktorý sa objavuje, kým píšete. V texte skopírovanom z PDF najprv pospája zalomené riadky.',
      },
      {
        title: 'Celé dokumenty',
        text: 'Presuňte <code>.docx</code> alebo <code>.odt</code> do okna: vráti sa ten istý dokument v preklade, so štýlmi, tabuľkami a obrázkami, uložený vedľa originálu. Z PDF preloží text, do <code>.docx</code>, bez obrázkov a rozloženia.',
      },
      {
        title: 'Váš text zostáva váš',
        text: 'Žiadny účet, žiadny cloud. Model beží na vašom počítači alebo na vašom serveri: to, čo prekladáte, sa nikam inam nedostane.',
      },
      {
        title: 'Otvorené modely',
        text: 'Na výber máte Hy-MT3 od Tencentu (7B, pre slabšie počítače 1.8B) a TranslateGemma. Oba modely spúšťa llama.cpp. LingoSmash najprv skontroluje váš počítač a ukáže vám, ktorý model na ňom pobeží dobre.',
      },
      {
        title: 'Hovorí vaším jazykom',
        text: 'Okno je v jedenástich jazykoch: angličtina, francúzština, nemčina, slovenčina, čeština, švédčina, dánčina, nórčina, zjednodušená čínština, japončina a kórejčina. Riadi sa jazykom systému, alebo si jazyk vyberiete v nastaveniach.',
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
      '<strong>Ešte v plienkach.</strong> Serverová časť je nová a vlastné používateľské rozhranie ešte nemá: nastavuje sa príkazmi nižšie. Aplikácie na server nasmerujete v nastaveniach okna alebo pri spustení cez <code>--server</code>.',
    model: {
      title: 'Server s modelom',
      text: 'Na tom stroji raz niečo preložte s LingoSmash: prvý preklad stiahne model do <code>~/.local/share/lingosmash/models</code> (zoznam vypíše <code>lingosmash --models</code>). Potom s ním spustite kontajner priamo od llama.cpp:',
      note: '<code>-np 4</code>: štyri preklady naraz. Na GPU: obraz <code>:server-vulkan</code> s <code>--device /dev/dri</code> (Intel, AMD) alebo <code>:server-cuda</code> s <code>--gpus all</code> (NVIDIA) a <code>-ngl 99</code>. S <code>--api-key</code> si server pýta kľúč.',
    },
    apps: {
      title: 'Aplikácie',
      text: 'Na každom počítači spustite aplikáciu s adresou servera, v okne alebo v príkazovom riadku:',
      note: 'Ak server vyžaduje kľúč, nastavte premennú prostredia <code>LINGOSMASH_SERVER_KEY=...</code>. Ten istý model poskytne rovnaké preklady ako pri spustení priamo na počítači.',
    },
    api: {
      title: 'Kľúče a limity, ak ich potrebujete',
      text: 'Server LingoSmash sprostredkúva pripojenie k serveru s modelom. Podporuje kľúče API, obmedzenie počtu požiadaviek za časovú jednotku, kontroly stavu a metriky. Môže rozdeliť prácu medzi viacero inštancií llama-server. Aplikácie sa k nemu pripájajú rovnako ako k serveru s modelom. Vaše vlastné programy od neho získavajú preklady cez gRPC.',
      note: 'S kľúčom: <code>LINGOSMASH_SERVER_KEY=...</code>, ako vyššie. Preklady sú rovnaké ako zo servera s modelom. Nasadenie, konfigurácia a súbor compose: {readme}.',
    },
  },
  download: {
    title: 'Na stiahnutie',
    lead: 'Rozbaľte a spustite bez inštalátora. Javu nemusíte inštalovať. Pri prvom preklade sa vás LingoSmash opýta, či má stiahnuť model. Model sa sťahuje iba raz (5,1 GB, ostatné modely majú 1,3 až 7,3 GB). Potom sa už LingoSmash aktualizuje sám.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora a ďalšie.',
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
    text: 'Napíšte mi na {email} alebo vytvorte hlásenie na GitHube. LingoSmash je slobodný softvér pod licenciou GNU AGPL.',
    email: 'Napísať e-mail',
    issue: 'Vytvoriť hlásenie',
  },
  enterprise: {
    meta: {
      title: 'LingoSmash pre firmy',
      description: 'Preklad, ktorý zostáva vo vašej sieti: jeden váš server prekladá pre všetky počítače a vy raz nastavíte, ako na nich LingoSmash funguje.',
    },
    hero: {
      title: 'Preklad, ktorý zostáva vo vašej sieti',
      lead: 'Vaši ľudia prekladajú v LingoSmash, prácu robí jeden váš server. Texty idú na tento server a nikam inam.',
      write: 'Napíšte mi',
      how: 'Ako to funguje',
    },
    how: {
      title: 'Ako to funguje',
      steps: [
        '<strong>Spustite server.</strong> Na počítači s grafickou kartou beží model v <code>llama-server</code> z llama.cpp. Pred ním stojí server LingoSmash s kľúčmi API, obmedzením počtu požiadaviek, kontrolami stavu a metrikami. Oba sú slobodný softvér.',
        '<strong>Nainštalujte aplikáciu.</strong> Sťahuje sa tá istá ako pre všetkých, pre Windows, macOS a Linux. Žiadny účet, žiadne prihlasovanie.',
        '<strong>Nastavte ju raz pre všetky počítače.</strong> Vo Windows cez Group Policy alebo Intune, v macOS konfiguračným profilom, v Linuxe súborom v <code>/etc</code>: adresu vášho servera a to, čo aplikácia smie.',
      ],
      note: 'Okno ukazuje, čo ste nastavili, a používatelia to nemôžu zmeniť.',
    },
    settings: {
      title: 'Čo môžete nastaviť',
      items: [
        {
          title: 'Váš server',
          text: 'Prekladajú s ním všetky počítače.',
        },
        {
          title: 'Žiadne modely v počítačoch',
          text: 'Lokálne nebeží žiadny model a nesťahuje sa nič s veľkosťou 1,3 až 7,3 GB.',
        },
        {
          title: 'Žiadne sťahovanie modelov',
          text: 'Model, ktorý v počítači je, funguje. Ďalší sa nestiahne.',
        },
        {
          title: 'Aktualizácie vaším tempom',
          text: 'Žiadne aktualizácie alebo iba verzia, ktorú ste vyskúšali.',
        },
      ],
    },
    price: {
      title: 'Čo je zadarmo a čo sa platí',
      free: 'Aplikácia aj server sú slobodný softvér pod licenciou GNU AGPL, pre firmu rovnako ako pre kohokoľvek iného: môžete si spustiť server a ručne naň nasmerovať každú aplikáciu, bez poplatkov.',
      paid: 'Nastavenie všetkých počítačov naraz je LingoSmash Enterprise, platená časť: predplatné pre vašu organizáciu. Licencia je jeden riadok textu na vašom serveri, počítače žiadnu nepotrebujú. Zdrojový kód je v tom istom repozitári a môže si ho prečítať každý.',
      seller: 'Predplatné predáva MoresApp s.r.o.',
      note: 'Na vyskúšanie je licencia na tridsať dní.',
    },
    limits: {
      title: 'Čo nerobí',
      text: 'V LingoSmash platí iba to, čo ste nastavili. Nikomu nebráni používať iný prekladač a nesleduje, čo ľudia prekladajú.',
    },
    contact: {
      title: 'Vyžiadajte si skúšobnú licenciu alebo cenu',
      text: 'Napíšte mi na {email}, koľko máte počítačov, aké systémy a či máte server s grafickou kartou. Odpovedám osobne.',
    },
  },
  footer: {
    runsOn: 'LingoSmash používa {llama} (MIT). Modely: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Slobodný softvér pod licenciou {agpl}',
  },
};

export default sk;
