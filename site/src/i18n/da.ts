import type { Texts } from './en';

/** The site's texts in Danish (see en.ts). */
const da: Texts = {
  meta: {
    title: 'LingoSmash: oversæt på computeren uden besvær',
    description:
      'Kopiér tekst to gange (Ctrl+C+C) i ethvert program. Se oversættelsen ved musemarkøren. LingoSmash kører offline på din computer og holder sig selv opdateret. Windows, macOS, Linux. Gratis og open source.',
  },
  nav: {
    label: 'Hovedmenu',
    home: 'LingoSmash-forsiden',
    modes: 'Sådan kører det',
    features: 'Funktioner',
    server: 'Server',
    companies: 'Til virksomheder',
    download: 'Hent',
    contact: 'Kontakt',
    coffee: 'Spendér en kaffe',
    language: 'Sprog',
  },
  hero: {
    eyebrow: 'Gratis og open source · Windows · macOS · Linux',
    title: 'Smadr sprogbarrieren.',
    lead: 'Kopiér en tekst to gange (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>) i et hvilket som helst program, og se oversættelsen ved musemarkøren. LingoSmash kører på din egen computer, holder sig selv opdateret og virker uden internet.',
    download: 'Hent',
    source: 'Kildekoden på GitHub',
    alt: 'LingoSmash-vinduet: en engelsk tekst til venstre, dens slovakiske oversættelse til højre',
  },
  copy: {
    title: 'Kopiér to gange. Læs.',
    steps: [
      '<strong>Kopiér en hvilken som helst tekst to gange.</strong> I en browser, en PDF, en e-mail eller en chat skal du trykke to gange på <kbd>Ctrl</kbd>+<kbd>C</kbd> (på en Mac <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Læs oversættelsen.</strong> Oversættelsen vises løbende i et lille pop op-vindue ved musemarkøren. Den er på det sprog, du sidst valgte.',
      '<strong>Kopiér den, eller arbejd videre.</strong> Du kopierer oversættelsen med ét klik. Vælg <em>Åbn i vinduet</em> for at se den i hovedvinduet. Luk pop op-vinduet med <kbd>Esc</kbd> eller ved at klikke uden for det.',
    ],
    note: 'Ingen genvej at sætte op, intet at installere i andre programmer.',
    alt: 'Pop op-vinduet til Ctrl+C+C: en slovakisk oversættelse med Copy og Open in window',
  },
  modes: {
    title: 'To måder at køre det på. Begge offline.',
    lead: 'Når du har hentet modellen, behøver LingoSmash ingen internetforbindelse. Når du oversætter lokalt, bliver teksten på din computer. Bruger du din egen server, bliver teksten på dit netværk.',
    local: {
      title: 'På din computer',
      text: 'Programmet, llama.cpp og modellen kører på samme computer. Modellen bruger computerens GPU. Hvis computeren ikke har en GPU, bruger modellen CPU’en. Du kan fortsætte med at oversætte, selv om du kobler computeren fra netværket.',
      note: 'Du behøver ikke at konfigurere noget. Start <code>lingosmash</code>, eller åbn programmets vindue. LingoSmash henter modellen, første gang du oversætter.',
    },
    server: {
      title: 'På din egen server',
      text: 'Programmet kører på hver computer. Modellen kører i <code>llama-server</code> fra llama.cpp på én kraftig computer på dit netværk. Så kan du bruge den store model selv på en lille bærbar computer. Teksten bliver på dit netværk.',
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
        text: 'Hvis du vil, søger LingoSmash efter en ny version én gang om dagen. Med ét klik får du LingoSmash til at hente den nye version, kontrollere den mod den signerede udgivelse, installere den og genstarte. Hvis den nye version ikke starter, gendannes den gamle.',
      },
      {
        title: 'Windows, macOS og Linux',
        text: 'Ét program på alle tre, med et ikon i systembakken. Et skrivebordsprogram, ikke en webside i et vindue: ingen browsermotor indeni. GPU’en via Vulkan, eller Metal på en Mac.',
      },
      {
        title: 'Tager højde for konteksten',
        text: 'Når LingoSmash oversætter et afsnit, tager programmet højde for teksten før afsnittet. Det fremgår for eksempel af sammenhængen, om »the doctor« er en mand eller en kvinde. Du kan også vælge mellem formel og uformel tiltale. Både konteksten og tiltalen kræver standardmodellen Hy-MT3. Tekst, der allerede er på dit sprog, oversættes til et andet sprog.',
      },
      {
        title: 'Oversæt, mens du skriver',
        text: 'To ruder, over hundrede sprog, og oversættelsen kommer frem, mens du skriver. I tekst kopieret fra en PDF samles de afbrudte linjer først.',
      },
      {
        title: 'Hele dokumenter',
        text: 'Træk en <code>.docx</code> eller <code>.odt</code> ind på vinduet: du får det samme dokument tilbage oversat, med typografier, tabeller og billeder, gemt ved siden af originalen. Fra en PDF oversættes teksten, til en <code>.docx</code>, uden billeder og layout.',
      },
      {
        title: 'Din tekst bliver hos dig',
        text: 'Ingen konto, ingen cloudtjeneste. Modellen kører på din computer eller på din egen server. Det, du oversætter, sendes ikke andre steder hen.',
      },
      {
        title: 'Åbne modeller',
        text: 'Du kan vælge mellem Hy-MT3 fra Tencent (7B eller 1.8B til mindre kraftige computere) og TranslateGemma. Begge modeller kører med llama.cpp. LingoSmash tjekker først din computer og viser, hvilken model der fungerer godt på den.',
      },
      {
        title: 'Taler dit sprog',
        text: 'Vinduet findes på elleve sprog: engelsk, fransk, tysk, slovakisk, tjekkisk, svensk, dansk, norsk, forenklet kinesisk, japansk og koreansk. Det følger systemets sprog, eller du vælger et i indstillingerne.',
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
    lead: 'Én computer med en GPU oversætter for alle computere på dit netværk. Den kører <code>llama-server</code> fra llama.cpp med modellen. Programmerne sender teksten til serveren, og teksten bliver på dit netværk.',
    callout:
      '<strong>Stadig i støbeskeen.</strong> Serverdelen er ny og har endnu ingen brugerflade selv. Du konfigurerer den med kommandoerne nedenfor. Programmerne peger du på serveren i vinduets indstillinger, eller med <code>--server</code>, når du starter dem.',
    model: {
      title: 'Modelserveren',
      text: 'Oversæt noget med LingoSmash én gang på den computer. Den første oversættelse henter modellen til <code>~/.local/share/lingosmash/models</code>. Kommandoen <code>lingosmash --models</code> viser listen over modeller. Start derefter containeren fra llama.cpp med den hentede model:',
      note: '<code>-np 4</code>: fire oversættelser ad gangen. På en GPU: imaget <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA) og <code>-ngl 99</code>. Med <code>--api-key</code> kræver serveren en nøgle.',
    },
    apps: {
      title: 'Programmerne',
      text: 'Start programmet med serverens adresse på hver computer, som vindue eller på kommandolinjen:',
      note: 'Med en nøgle: <code>LINGOSMASH_SERVER_KEY=...</code> som miljøvariabel. Den samme model giver de samme oversættelser som på selve computeren.',
    },
    api: {
      title: 'Nøgler og grænser, hvis du har brug for dem',
      text: 'LingoSmash-serveren fungerer som mellemled mellem programmerne og modelserveren. Den håndterer API-nøgler, begrænser antallet af forespørgsler pr. tidsenhed og tilbyder statuskontroller og målinger. Den kan fordele arbejdet mellem flere instanser af llama-server. Programmerne opretter forbindelse til den på samme måde som til modelserveren. Dine egne programmer kan hente oversættelser fra den via gRPC.',
      note: 'Med en nøgle: <code>LINGOSMASH_SERVER_KEY=...</code>, som ovenfor. De samme oversættelser som fra modelserveren. Opsætning, konfiguration og en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Hent LingoSmash',
    lead: 'Pak ud og kør. Du behøver hverken et installationsprogram eller en separat installation af Java. Første gang du oversætter, spørger LingoSmash, om du vil hente modellen. Den hentes kun én gang (5,1 GB for standardmodellen, 1,3–7,3 GB for de andre). Derefter holder LingoSmash sig selv opdateret.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora og andre.',
    windows: 'x64. <code>lingosmash.exe</code> til kommandolinjen, <code>lingosmash-ui.exe</code> til vinduet.',
    macos: 'Apple silicon, GPU’en via Metal. Åbn <code>LingoSmash.app</code>.',
    all: 'Alle versioner og deres kontrolsummer: {releases}.',
    releases: 'Udgivelser på GitHub',
  },
  start: {
    title: 'Kom i gang',
    lead: 'Åbn en terminal i den udpakkede mappe. I Windows udelader du <code>./</code>. I macOS åbner du <code>LingoSmash.app</code> for at få vist programmets vindue.',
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
  enterprise: {
    meta: {
      title: 'LingoSmash til virksomheder',
      description: 'Oversættelse, der bliver på dit netværk: din egen server oversætter for alle computere, og du indstiller én gang, hvordan LingoSmash fungerer på dem.',
    },
    hero: {
      title: 'Oversættelse, der bliver på dit netværk',
      lead: 'Dine medarbejdere oversætter med LingoSmash, og din egen server gør arbejdet. Teksterne sendes til den server og ikke andre steder hen.',
      write: 'Skriv til mig',
      how: 'Sådan fungerer det',
    },
    how: {
      title: 'Sådan fungerer det',
      steps: [
        '<strong>Kør en server.</strong> En computer med et grafikkort kører modellen i <code>llama-server</code> fra llama.cpp. Foran den står LingoSmash-serveren med API-nøgler, en grænse for antallet af forespørgsler, statuskontroller og målinger. Begge er fri software.',
        '<strong>Installér programmet.</strong> Det er den samme download som til alle andre, til Windows, macOS og Linux. Ingen konto, intet login.',
        '<strong>Indstil det én gang for alle computere.</strong> Med Group Policy eller Intune i Windows, en konfigurationsprofil i macOS, en fil i <code>/etc</code> på Linux: adressen på din server, og hvad programmet må.',
      ],
      note: 'Vinduet viser, hvad du har indstillet, og brugerne kan ikke ændre det.',
    },
    settings: {
      title: 'Det kan du indstille',
      items: [
        {
          title: 'Din server',
          text: 'Alle computere oversætter med den.',
        },
        {
          title: 'Ingen modeller på computerne',
          text: 'Ingen model kører lokalt, og intet på 1,3–7,3 GB bliver hentet.',
        },
        {
          title: 'Ingen hentning af modeller',
          text: 'En model, der allerede er der, kører. Der hentes ingen nye.',
        },
        {
          title: 'Opdateringer i dit eget tempo',
          text: 'Slet ingen opdateringer, eller kun den version, du har prøvet.',
        },
      ],
    },
    price: {
      title: 'Hvad er gratis, og hvad koster penge',
      free: 'Programmet og serveren er fri software under GNU AGPL, for en virksomhed som for alle andre: du kan køre en server og selv forbinde hvert program til den, uden at det koster noget.',
      paid: 'At indstille alle computere på én gang er LingoSmash Enterprise, den betalte del: et abonnement til din organisation. Licensen er én linje tekst på din server, og computerne behøver ingen. Kildekoden ligger i det samme repository, så alle kan læse den.',
      seller: 'Abonnementet sælges af MoresApp s.r.o.',
      note: 'Vil du prøve det, får du en licens på tredive dage.',
    },
    limits: {
      title: 'Hvad det ikke gør',
      text: 'I LingoSmash gælder kun det, du har indstillet. Det forhindrer ingen i at bruge et andet oversættelsesprogram, og det overvåger ikke, hvad folk oversætter.',
    },
    contact: {
      title: 'Bed om en prøvelicens eller en pris',
      text: 'Skriv til mig på {email}: hvor mange computere, hvilke systemer, og om du har en server med et grafikkort. Jeg svarer selv.',
    },
  },
  footer: {
    runsOn: 'LingoSmash kører på {llama} (MIT). Modeller: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Fri software under {agpl}',
  },
};

export default da;
