import type { Texts } from './en';

/** The site's texts in Norwegian Bokmål (see en.ts). */
const no: Texts = {
  meta: {
    title: 'LingoSmash: oversett på datamaskinen uten knot',
    description:
      'Kopier tekst to ganger (Ctrl+C+C) i valgfri app. Se oversettelsen ved musepekeren. LingoSmash kjører lokalt uten internett og oppdaterer seg selv. Windows, macOS, Linux. Gratis med åpen kildekode.',
  },
  nav: {
    label: 'Hovedmeny',
    home: 'Forsiden til LingoSmash',
    modes: 'Slik fungerer det',
    features: 'Funksjoner',
    server: 'Server',
    download: 'Last ned',
    contact: 'Kontakt',
    coffee: 'Spander en kaffe',
    language: 'Språk',
  },
  hero: {
    eyebrow: 'Gratis med åpen kildekode · Windows · macOS · Linux',
    title: 'Knus språkbarrierene.',
    lead: 'Kopier en tekst to ganger (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>) i et hvilket som helst program, så vises oversettelsen ved musepekeren. LingoSmash kjører på din egen datamaskin, holder seg oppdatert og fungerer uten internett.',
    download: 'Last ned',
    source: 'Kildekoden på GitHub',
    alt: 'LingoSmash-vinduet: en engelsk tekst til venstre, den slovakiske oversettelsen til høyre',
  },
  copy: {
    title: 'Kopier to ganger. Les.',
    steps: [
      '<strong>Kopier en hvilken som helst tekst to ganger.</strong> I en nettleser, en PDF, en e-post eller en chat trykker du på <kbd>Ctrl</kbd>+<kbd>C</kbd> to ganger (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> på Mac).',
      '<strong>Les oversettelsen.</strong> Et lite sprettoppvindu viser den ved musepekeren mens den skrives, på språket du valgte sist.',
      '<strong>Kopier den eller fortsett.</strong> Du kopierer oversettelsen med ett klikk. Velg <em>Åpne i vinduet</em> for å vise den i hovedvinduet. Lukk sprettoppvinduet med <kbd>Esc</kbd> eller ved å klikke utenfor det.',
    ],
    note: 'Du trenger ikke å konfigurere en hurtigtast eller installere noe i andre programmer. På Linux trenger du en Wayland-økt og wl-clipboard.',
    alt: 'Sprettoppvinduet til Ctrl+C+C: en slovakisk oversettelse, med knappene Copy og Open in window',
  },
  modes: {
    title: 'To måter å kjøre appen på. Begge uten internett.',
    lead: 'Når du har lastet ned modellen, trenger ikke LingoSmash internett. Ved lokal oversettelse blir teksten på datamaskinen din. Bruker du din egen server, blir teksten i nettverket ditt.',
    local: {
      title: 'På datamaskinen din',
      text: 'Appen, llama.cpp og modellen kjører på samme datamaskin. Modellen bruker maskinens GPU. Hvis maskinen ikke har en GPU, bruker modellen CPU-en. Du kan fortsette å oversette selv om du kobler datamaskinen fra nettverket.',
      note: 'Du trenger ikke å konfigurere noe. Kjør <code>lingosmash</code> eller åpne appvinduet. LingoSmash laster ned modellen første gang du oversetter.',
    },
    server: {
      title: 'På din egen server',
      text: 'Appen kjører på hver datamaskin. Modellen kjører i <code>llama-server</code> fra llama.cpp på én kraftig maskin i nettverket ditt. Dermed kan du bruke den store modellen selv på en liten bærbar datamaskin. Teksten blir i nettverket ditt.',
      note: 'Start appen med <code>lingosmash --server http://your-server:8080</code>. Samme modell gir de samme oversettelsene som når du kjører den lokalt.',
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
        text: 'Hvis du vil, ser LingoSmash etter en ny versjon én gang om dagen. Med ett klikk får du LingoSmash til å laste ned den nye versjonen, kontrollere den mot den signerte utgivelsen, installere den og starte på nytt. Hvis den nye versjonen ikke starter, gjenopprettes den gamle.',
      },
      {
        title: 'Windows, macOS og Linux',
        text: 'Én app for alle tre systemene, med et ikon i systemstatusfeltet. Et skrivebordsprogram uten innebygd nettlesermotor, ikke en nettside i et vindu. Appen bruker GPU-en via Vulkan eller via Metal på Mac.',
      },
      {
        title: 'Tar hensyn til konteksten',
        text: 'Når LingoSmash oversetter et avsnitt, tar appen hensyn til teksten som står foran. Sammenhengen avgjør for eksempel om «the doctor» viser til en mann eller en kvinne. Du kan også velge formell eller uformell tiltale. Både konteksten og tiltalen krever standardmodellen Hy-MT3. Tekst som allerede er på ditt språk, oversettes til et annet språk.',
      },
      {
        title: 'Oversett mens du skriver',
        text: 'To felt, over hundre språk, og oversettelsen dukker opp mens du skriver. I tekst kopiert fra en PDF settes brutte linjer sammen først.',
      },
      {
        title: 'Hele dokumenter',
        text: 'Dra en <code>.docx</code> eller <code>.odt</code> inn i vinduet: du får det samme dokumentet tilbake oversatt, med stiler, tabeller og bilder, lagret ved siden av originalen. Fra en PDF oversettes teksten, til en <code>.docx</code>, uten bilder og layout.',
      },
      {
        title: 'Teksten din forblir din',
        text: 'Ingen konto, ingen skytjeneste. Modellen kjører på datamaskinen din eller på din egen server. Det du oversetter, sendes ikke andre steder.',
      },
      {
        title: 'Åpne modeller',
        text: 'Du kan velge mellom Hy-MT3 fra Tencent (7B eller 1.8B for mindre kraftige maskiner) og TranslateGemma. Begge modellene kjører med llama.cpp. LingoSmash sjekker først datamaskinen din og viser hvilken modell som fungerer godt på den.',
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
    lead: 'Én maskin med GPU oversetter for alle datamaskinene i nettverket ditt. Den kjører <code>llama-server</code> fra llama.cpp med modellen. Appene sender teksten til serveren, og teksten blir i nettverket ditt.',
    callout:
      '<strong>Tidlig fase.</strong> Serverdelen er ny, og brukergrensesnittet er ikke klart ennå. Inntil videre setter du opp serverdelen med kommandoene nedenfor. Appene finner bare en server hvis du starter dem med <code>--server</code>.',
    model: {
      title: 'Modellserveren',
      text: 'Kjør LingoSmash én gang på den maskinen. Appen laster ned modellen til <code>~/.local/share/lingosmash/models</code>. Kommandoen <code>lingosmash --models</code> viser en liste over modellene. Start så llama.cpp-prosjektets egen container med modellen:',
      note: '<code>-np 4</code> gir fire oversettelser samtidig. Hvis du bruker GPU, velger du <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA). Legg til <code>-ngl 99</code> i begge tilfeller. Med <code>--api-key</code> krever serveren en nøkkel.',
    },
    apps: {
      title: 'Appene',
      text: 'Start appen med serverens adresse på hver datamaskin, som vindu eller på kommandolinjen:',
      note: 'Hvis serveren krever en nøkkel, angir du den med miljøvariabelen <code>LINGOSMASH_SERVER_KEY=...</code>. Samme modell gir de samme oversettelsene som når du kjører den lokalt.',
    },
    api: {
      title: 'Nøkler og grenser, om du trenger dem',
      text: 'LingoSmash-serveren er et mellomledd mellom appene og modellserveren. Den håndterer API-nøkler, begrenser antall forespørsler per tidsenhet og tilbyr helsesjekker og målinger. Den kan fordele arbeidet på flere instanser av llama-server. Appene kobler seg til den på samme måte som til modellserveren. Dine egne programmer kan hente oversettelser fra den via gRPC.',
      note: 'Med nøkkel: <code>LINGOSMASH_SERVER_KEY=...</code>, som over. De samme oversettelsene som fra modellserveren. Oppsett, konfigurasjon og en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Last ned',
    lead: 'Pakk ut og kjør. Du trenger ikke noe installasjonsprogram, og du trenger ikke å installere Java. Første gang du oversetter, spør LingoSmash om du vil laste ned modellen. Den lastes bare ned én gang (5,1 GB for standardmodellen, 1,3–7,3 GB for de andre). Deretter holder LingoSmash seg oppdatert.',
    linux: 'x86-64, glibc 2.34 eller nyere: Ubuntu 22.04, Debian 12, Fedora og andre.',
    windows: 'x64. <code>lingosmash.exe</code> for kommandolinjen, <code>lingosmash-ui.exe</code> for vinduet.',
    macos: 'Apple silicon, GPU-en via Metal. Åpne <code>LingoSmash.app</code>.',
    all: 'Alle versjoner og sjekksummene deres: {releases}.',
    releases: 'utgivelser på GitHub',
  },
  start: {
    title: 'Kom i gang',
    lead: 'Åpne en terminal i den utpakkede mappen. I Windows utelater du <code>./</code>. I macOS åpner du <code>LingoSmash.app</code> for å vise appvinduet.',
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
