import type { Texts } from './en';

/** The site's texts in Norwegian Bokmål (see en.ts). */
const no: Texts = {
  meta: {
    title: 'LingoSmash: oversettelse på skrivebordet, uten knot',
    description:
      'Kopier tekst to ganger, Ctrl+C+C, hvor som helst, så vises oversettelsen ved musepekeren. LingoSmash kjører lokalt uten nett og oppdaterer seg selv. Windows, macOS og Linux. Gratis og åpen kildekode.',
  },
  nav: {
    label: 'Hovedmeny',
    home: 'Forsiden til LingoSmash',
    modes: 'Slik kjører den',
    features: 'Funksjoner',
    server: 'Server',
    download: 'Last ned',
    contact: 'Kontakt',
    coffee: 'Spander en kaffe',
    language: 'Språk',
  },
  hero: {
    eyebrow: 'Gratis og åpen kildekode · Windows · macOS · Linux',
    title: 'Knus språkbarrierene.',
    lead: 'Kopier en tekst to ganger, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, i hvilket som helst program, så dukker oversettelsen opp ved musepekeren. LingoSmash kjører på din egen datamaskin, holder seg selv oppdatert og virker uten internett.',
    download: 'Last ned',
    source: 'Kildekoden på GitHub',
    alt: 'LingoSmash-vinduet: en engelsk tekst til venstre, den slovakiske oversettelsen til høyre',
  },
  copy: {
    title: 'Kopier to ganger. Les.',
    steps: [
      '<strong>Kopier hvilken som helst tekst to ganger.</strong> I en nettleser, en PDF, en e-post, en chat: trykk <kbd>Ctrl</kbd>+<kbd>C</kbd> to ganger (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> på Mac).',
      '<strong>Les oversettelsen.</strong> Et lite sprettoppvindu viser den ved musepekeren mens den skrives, på språket du valgte sist.',
      '<strong>Kopier den, eller fortsett.</strong> Ett klikk kopierer den; <em>Åpne i vinduet</em> tar den videre; <kbd>Esc</kbd> eller et klikk et annet sted lukker den.',
    ],
    note: 'Ingen hurtigtast å sette opp, ingenting å installere i andre programmer. På Linux trenger den en Wayland-økt og wl-clipboard.',
    alt: 'Sprettoppvinduet til Ctrl+C+C: en slovakisk oversettelse, med knappene Copy og Open in window',
  },
  modes: {
    title: 'To måter å kjøre den på. Begge uten nett.',
    lead: 'Når modellen er lastet ned, trenger ikke LingoSmash internett: ingenting du oversetter, forlater datamaskinen din eller nettverket ditt.',
    local: {
      title: 'På datamaskinen din',
      text: 'Appen, llama.cpp og modellen på én maskin. Modellen kjører på maskinens GPU, eller på CPU-en hvis den ikke har noen. Koble fra nettet: den oversetter videre.',
      note: 'Ingenting å sette opp: start <code>lingosmash</code> eller vinduet, så laster den første oversettelsen ned modellen.',
    },
    server: {
      title: 'På din egen server',
      text: 'Appen på hver datamaskin, modellen på én kraftig maskin i nettverket ditt, i <code>llama-server</code> fra llama.cpp. Små bærbare får den store modellens oversettelser, og teksten blir i nettverket ditt.',
      note: 'Start den med <code>lingosmash --server http://your-server:8080</code>. Den samme modellen gir de samme oversettelsene som på datamaskinen selv.',
    },
  },
  diagrams: {
    computer: 'Datamaskinen din',
    app: 'vindu · kommandolinje · llama.cpp innebygd',
    hardware: 'Maskinens GPU eller CPU',
    downloaded: 'modellen, lastet ned én gang',
    server: 'En server i nettverket ditt',
    serverParts: 'llama-server · én modell for alle',
    gpu: 'Serverens GPU',
    loaded: 'modellen, lastet inn én gang',
  },
  features: {
    title: 'Laget for ikke å stå i veien',
    items: [
      {
        title: 'Holder seg selv oppdatert',
        text: 'Én gang om dagen ser den etter en ny versjon, hvis du vil. Ett klikk laster den ned, kontrollerer den mot den signerte utgivelsen, installerer den og starter på nytt. Hvis den nye versjonen ikke starter, kommer den gamle tilbake.',
      },
      {
        title: 'Windows, macOS og Linux',
        text: 'Én app på alle tre, med et ikon i systemkurven. Et skrivebordsprogram, ikke en nettside i et vindu: ingen nettlesermotor inni. GPU-en via Vulkan, eller Metal på Mac.',
      },
      {
        title: 'Leser i sammenheng',
        text: 'Hvert avsnitt oversettes sammen med teksten foran, så legen omtales som «han» eller «hun», slik teksten sier. Du velger formell eller uformell tiltale (begge deler med Hy-MT3, standardmodellen). Er teksten allerede på ditt språk, oversettes den til ditt andre språk.',
      },
      {
        title: 'Oversett mens du skriver',
        text: 'To felt, over hundre språk, og oversettelsen dukker opp mens du skriver. I tekst kopiert fra en PDF settes brutte linjer sammen først.',
      },
      {
        title: 'Teksten din forblir din',
        text: 'Ingen konto, ingen sky. Modellen kjører på datamaskinen din eller på din egen server: ingenting annet ser hva du oversetter.',
      },
      {
        title: 'Åpne modeller',
        text: 'Tencents Hy-MT3 (7B, eller 1.8B for mindre maskiner) eller TranslateGemma, kjørt med llama.cpp. LingoSmash sjekker datamaskinen din først og forteller hvilken som kjører godt.',
      },
    ],
  },
  themes: {
    title: 'Like hjemme i lyst og mørkt',
    lead: 'Vinduet følger temaet på skrivebordet ditt.',
    light: 'Vinduet i lyst tema',
    dark: 'Vinduet i mørkt tema',
  },
  server: {
    title: 'Kjør din egen server',
    lead: 'Én maskin med GPU oversetter for alle datamaskinene i nettverket ditt. Den kjører <code>llama-server</code> fra llama.cpp med modellen; appene sender den teksten sin, og teksten blir i nettverket ditt.',
    callout:
      '<strong>Tidlig fase.</strong> Serverdelen er ny, og brukergrensesnittet er ikke klart ennå: foreløpig settes den opp med kommandoene nedenfor, og appene finner en server bare når de startes med <code>--server</code>.',
    model: {
      title: 'Modellserveren',
      text: 'Kjør LingoSmash én gang på den maskinen: den laster ned modellen til <code>~/.local/share/lingosmash/models</code> (<code>lingosmash --models</code> viser dem). Start så llama.cpp-prosjektets egen container med modellen:',
      note: '<code>-np 4</code>: fire oversettelser samtidig. På en GPU: bruk <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA), og <code>-ngl 99</code>. Med <code>--api-key</code> krever den en nøkkel.',
    },
    apps: {
      title: 'Appene',
      text: 'Pek vinduet eller kommandolinjen mot den, på hver datamaskin:',
      note: 'Med nøkkel: <code>LINGOSMASH_SERVER_KEY=...</code> som miljøvariabel. Den samme modellen gir de samme oversettelsene som på datamaskinen selv.',
    },
    api: {
      title: 'Nøkler og grenser, om du trenger dem',
      text: 'LingoSmash-serveren står foran modellserveren med API-nøkler, hastighetsbegrensning, helsesjekker og målinger, og flere instanser av llama-server bak den deler på arbeidet. Appene kobler seg til den på samme måte som til modellserveren; dine egne programmer får oversettelsene dens over gRPC.',
      note: 'Med nøkkel: <code>LINGOSMASH_SERVER_KEY=...</code>, som over. De samme oversettelsene som fra modellserveren. Oppsett, konfigurasjon og en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Last ned',
    lead: 'Pakk ut og kjør: ingen installasjonsprogram, ingen Java å installere. Den første oversettelsen laster ned modellen (5,1 GB; 1,3–7,3 GB for de andre) én gang, etter å ha spurt deg. Deretter holder LingoSmash seg selv oppdatert.',
    linux: 'x86-64, glibc 2.34 eller nyere: Ubuntu 22.04, Debian 12, Fedora og andre.',
    windows: 'x64. <code>lingosmash.exe</code> for kommandolinjen, <code>lingosmash-ui.exe</code> for vinduet.',
    macos: 'Apple silicon, GPU-en via Metal. Åpne <code>LingoSmash.app</code>.',
    all: 'Alle versjoner og sjekksummene deres: {releases}.',
    releases: 'utgivelser på GitHub',
  },
  start: {
    title: 'Kom i gang',
    lead: 'I en terminal, i den utpakkede mappen. På Windows sløyfer du <code>./</code>, og på macOS åpner du <code>LingoSmash.app</code> for vinduet.',
    check: '# kjører modellene godt her?',
    translate: '# oversett',
    window: '# vinduet',
  },
  support: {
    title: 'Gratis, og den forblir gratis',
    text: 'LingoSmash er fri programvare under GNU AGPL. Sparer den deg for tid, kan du spandere en kaffe på meg.',
    button: 'Spander en kaffe på meg',
  },
  contact: {
    title: 'Spørsmål, ideer, en feil?',
    text: 'Skriv til meg på {email}, eller opprett en sak på GitHub. LingoSmash er fri programvare under GNU AGPL.',
    email: 'Skriv en e-post',
    issue: 'Opprett en sak',
  },
  footer: {
    runsOn: 'LingoSmash kjører på {llama} (MIT). Modeller: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Fri programvare under {agpl}',
  },
};

export default no;
