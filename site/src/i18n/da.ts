import type { Texts } from './en';

/** The site's texts in Danish (see en.ts). */
const da: Texts = {
  meta: {
    title: 'LingoSmash: oversættelse på skrivebordet, uden besvær',
    description:
      'Kopiér en tekst to gange, Ctrl+C+C, i ethvert program, og oversættelsen vises ved musen. LingoSmash kører offline på din computer og opdaterer sig selv. Windows, macOS og Linux. Gratis og open source.',
  },
  nav: {
    label: 'Hovedmenu',
    home: 'LingoSmash-forsiden',
    modes: 'Sådan kører det',
    features: 'Funktioner',
    server: 'Server',
    download: 'Hent',
    contact: 'Kontakt',
    coffee: 'Spendér en kaffe',
    language: 'Sprog',
  },
  hero: {
    eyebrow: 'Gratis og open source · Windows · macOS · Linux',
    title: 'Smadr sprogbarrieren.',
    lead: 'Kopiér en tekst to gange, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, i ethvert program, og oversættelsen dukker op ved musen. LingoSmash kører på din egen computer, holder sig selv opdateret og virker uden internet.',
    download: 'Hent',
    source: 'Kildekoden på GitHub',
    alt: 'LingoSmash-vinduet: en engelsk tekst til venstre, dens slovakiske oversættelse til højre',
  },
  copy: {
    title: 'Kopiér to gange. Læs.',
    steps: [
      '<strong>Kopiér hvilken som helst tekst to gange.</strong> I en browser, en PDF, en e-mail, en chat: tryk <kbd>Ctrl</kbd>+<kbd>C</kbd> to gange (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> på en Mac).',
      '<strong>Læs oversættelsen.</strong> Et lille pop op-vindue ved musen viser den på det sprog, du valgte sidst, efterhånden som den bliver skrevet.',
      '<strong>Kopiér den, eller arbejd videre.</strong> Ét klik kopierer den; <em>Åbn i vinduet</em> tager den videre; <kbd>Esc</kbd> eller et klik et andet sted lukker den.',
    ],
    note: 'Ingen genvej at sætte op, intet at installere i andre programmer. På Linux kræver det en Wayland-session og wl-clipboard.',
    alt: 'Pop op-vinduet til Ctrl+C+C: en slovakisk oversættelse med Copy og Open in window',
  },
  modes: {
    title: 'To måder at køre det på. Begge offline.',
    lead: 'Når modellen først er hentet, har LingoSmash ikke brug for internettet: intet, du oversætter, forlader din computer eller dit netværk.',
    local: {
      title: 'På din computer',
      text: 'Programmet, llama.cpp og modellen på én maskine. Modellen kører på maskinens GPU, eller på CPU’en, hvis der ikke er nogen. Træk netværksstikket ud, og den oversætter stadig.',
      note: 'Intet at sætte op: start <code>lingosmash</code> eller vinduet, og den første oversættelse henter modellen.',
    },
    server: {
      title: 'På din egen server',
      text: 'Programmet på hver computer, modellen på én kraftig maskine i dit netværk, i <code>llama-server</code> fra llama.cpp. Små bærbare får oversættelser fra den store model, og teksten bliver i dit netværk.',
      note: 'Start programmet med <code>lingosmash --server http://your-server:8080</code>. Den samme model giver de samme oversættelser som på selve computeren.',
    },
  },
  diagrams: {
    computer: 'Din computer',
    app: 'vindue · kommandolinje · llama.cpp indbygget',
    hardware: 'Dens GPU eller CPU',
    downloaded: 'modellen, hentet én gang',
    server: 'En server i dit netværk',
    serverParts: 'llama-server · én model til alle',
    gpu: 'Dens GPU',
    loaded: 'modellen, indlæst én gang',
  },
  features: {
    title: 'Lavet til ikke at stå i vejen',
    items: [
      {
        title: 'Holder sig selv opdateret',
        text: 'Én gang om dagen ser LingoSmash efter en ny version, hvis du vil. Ét klik henter den, kontrollerer den mod den signerede udgivelse, installerer den og genstarter. Starter den nye version ikke, kommer den gamle tilbage.',
      },
      {
        title: 'Windows, macOS og Linux',
        text: 'Ét program på alle tre, med et ikon i systembakken. Et skrivebordsprogram, ikke en webside i et vindue: ingen browsermotor indeni. GPU’en via Vulkan, eller Metal på en Mac.',
      },
      {
        title: 'Læser i sammenhæng',
        text: 'Hvert afsnit oversættes sammen med teksten før det, så lægen bliver »han« eller »hun«, som teksten siger. Formel eller uformel tiltale, du vælger (begge dele med Hy-MT3, standardmodellen). Tekst, der allerede er på dit sprog, oversættes til et andet.',
      },
      {
        title: 'Oversæt, mens du skriver',
        text: 'To ruder, over hundrede sprog, og oversættelsen kommer frem, mens du skriver. I tekst kopieret fra en PDF samles de afbrudte linjer først.',
      },
      {
        title: 'Din tekst bliver hos dig',
        text: 'Ingen konto, ingen sky. Modellen kører på din computer eller på din egen server: intet andet ser, hvad du oversætter.',
      },
      {
        title: 'Åbne modeller',
        text: 'Hy-MT3 fra Tencent (7B, eller 1.8B til mindre maskiner) eller TranslateGemma, kørt af llama.cpp. LingoSmash tjekker først din computer og fortæller, hvilken der kører godt.',
      },
    ],
  },
  themes: {
    title: 'Hjemme i både lyst og mørkt',
    lead: 'Vinduet følger temaet på dit skrivebord.',
    light: 'Vinduet i det lyse tema',
    dark: 'Vinduet i det mørke tema',
  },
  server: {
    title: 'Kør din egen server',
    lead: 'Én maskine med en GPU oversætter for alle computere i dit netværk. Den kører <code>llama-server</code> fra llama.cpp med modellen; programmerne sender den deres tekst, og teksten bliver i dit netværk.',
    callout:
      '<strong>Stadig i støbeskeen.</strong> Serverdelen er ny, og dens brugerflade er ikke klar endnu: indtil videre sættes den op med kommandoerne nedenfor, og programmerne finder kun en server, når de startes med <code>--server</code>.',
    model: {
      title: 'Modelserveren',
      text: 'Kør LingoSmash én gang på den maskine: det henter modellen til <code>~/.local/share/lingosmash/models</code> (<code>lingosmash --models</code> viser modellerne). Start derefter containeren fra llama.cpp med den:',
      note: '<code>-np 4</code>: fire oversættelser ad gangen. På en GPU: imaget <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA) og <code>-ngl 99</code>. Med <code>--api-key</code> kræver serveren en nøgle.',
    },
    apps: {
      title: 'Programmerne',
      text: 'Peg vinduet eller kommandolinjen mod den, på hver computer:',
      note: 'Med en nøgle: <code>LINGOSMASH_SERVER_KEY=...</code> som miljøvariabel. Den samme model giver de samme oversættelser som på selve computeren.',
    },
    api: {
      title: 'Nøgler og grænser, hvis du har brug for dem',
      text: 'LingoSmash-serveren står foran modelserveren med API-nøgler, hastighedsbegrænsning, sundhedstjek og målinger, og flere llama-servere bag den deler arbejdet. Programmerne forbinder sig til den, som de forbinder sig til modelserveren; dine egne programmer får dens oversættelser over gRPC.',
      note: 'Med en nøgle: <code>LINGOSMASH_SERVER_KEY=...</code>, som ovenfor. De samme oversættelser som fra modelserveren. Opsætning, konfiguration og en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Hent LingoSmash',
    lead: 'Pak ud og kør: intet installationsprogram, ingen Java at installere. Den første oversættelse henter modellen (5,1 GB; 1,3–7,3 GB for de andre) én gang, når du har sagt ja. Derefter holder LingoSmash sig selv opdateret.',
    linux: 'x86-64, glibc 2.34 eller nyere: Ubuntu 22.04, Debian 12, Fedora og andre.',
    windows: 'x64. <code>lingosmash.exe</code> til kommandolinjen, <code>lingosmash-ui.exe</code> til vinduet.',
    macos: 'Apple silicon, GPU’en via Metal. Åbn <code>LingoSmash.app</code>.',
    all: 'Alle versioner og deres kontrolsummer: {releases}.',
    releases: 'Udgivelser på GitHub',
  },
  start: {
    title: 'Kom i gang',
    lead: 'I en terminal, i den udpakkede mappe. På Windows udelader du <code>./</code>, på macOS åbner du <code>LingoSmash.app</code> for at få vinduet.',
    check: '# kører modellerne godt her?',
    translate: '# oversæt',
    window: '# vinduet',
  },
  support: {
    title: 'Gratis, nu og fremover',
    text: 'LingoSmash er fri software under GNU AGPL. Sparer det dig tid, kan du spendere en kop kaffe på mig.',
    button: 'Spendér en kaffe',
  },
  contact: {
    title: 'Spørgsmål, idéer, en fejl?',
    text: 'Skriv til mig på {email}, eller opret et issue på GitHub. LingoSmash er fri software under GNU AGPL.',
    email: 'Skriv en e-mail',
    issue: 'Opret et issue',
  },
  footer: {
    runsOn: 'LingoSmash kører på {llama} (MIT). Modeller: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Fri software under {agpl}',
  },
};

export default da;
