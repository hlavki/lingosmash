import type { Texts } from './en';

/** The site's texts in Swedish (see en.ts). */
const sv: Texts = {
  meta: {
    title: 'LingoSmash: översättning på skrivbordet, utan krångel',
    description:
      'Kopiera två gånger, Ctrl+C+C, i valfri app, så visas översättningen vid muspekaren. LingoSmash körs offline på din dator och uppdaterar sig själv, på Windows, macOS och Linux. Gratis och öppen källkod.',
  },
  nav: {
    label: 'Huvudmeny',
    home: 'Startsida för LingoSmash',
    modes: 'Så körs den',
    features: 'Funktioner',
    server: 'Server',
    download: 'Ladda ner',
    contact: 'Kontakt',
    coffee: 'Bjud på kaffe',
    language: 'Språk',
  },
  hero: {
    eyebrow: 'Gratis och öppen källkod · Windows · macOS · Linux',
    title: 'Krossa språkbarriärerna.',
    lead: 'Kopiera en text två gånger, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, i vilken app som helst, så visas översättningen vid muspekaren. LingoSmash körs på din egen dator, uppdaterar sig själv och fungerar utan internet.',
    download: 'Ladda ner',
    source: 'Källkoden på GitHub',
    alt: 'LingoSmash-fönstret: en engelsk text till vänster, den slovakiska översättningen till höger',
  },
  copy: {
    title: 'Kopiera två gånger. Läs.',
    steps: [
      '<strong>Kopiera valfri text två gånger.</strong> I en webbläsare, en PDF, ett mejl, en chatt: tryck <kbd>Ctrl</kbd>+<kbd>C</kbd> två gånger (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> på Mac).',
      '<strong>Läs översättningen.</strong> Ett litet popupfönster visar den vid muspekaren medan den skrivs fram, på det språk du valde senast.',
      '<strong>Kopiera den, eller gå vidare.</strong> Ett klick kopierar den; <em>Öppna i fönstret</em> tar den vidare; <kbd>Esc</kbd> eller ett klick utanför stänger den.',
    ],
    note: 'Inget kortkommando att ställa in, inget att installera i andra appar. På Linux behövs en Wayland-session och wl-clipboard.',
    alt: 'Popupfönstret för Ctrl+C+C: en slovakisk översättning, med knapparna Copy och Open in window',
  },
  modes: {
    title: 'Två sätt att köra den. Båda offline.',
    lead: 'När modellen väl är nedladdad behöver LingoSmash inget internet: inget du översätter lämnar din dator, eller ditt nätverk.',
    local: {
      title: 'På din dator',
      text: 'Appen, llama.cpp och modellen på en och samma maskin. Modellen körs på maskinens GPU, eller på CPU:n om den saknas. Koppla bort nätverket: den fortsätter översätta.',
      note: 'Inget att ställa in: starta <code>lingosmash</code> eller fönstret, så laddas modellen ner vid första översättningen.',
    },
    server: {
      title: 'På din egen server',
      text: 'Appen på varje dator, modellen på en kraftfull maskin i ditt nätverk, i <code>llama-server</code> från llama.cpp. Små bärbara datorer får den stora modellens översättningar, och texten stannar i ditt nätverk.',
      note: 'Starta den med <code>lingosmash --server http://your-server:8080</code>. Samma modell ger samma översättningar som på datorn själv.',
    },
  },
  diagrams: {
    computer: 'Din dator',
    app: 'fönster · kommandorad · llama.cpp inbyggt',
    hardware: 'Datorns GPU eller CPU',
    downloaded: 'modellen, nedladdad en gång',
    server: 'En server i ditt nätverk',
    serverParts: 'llama-server · en modell för alla',
    gpu: 'Serverns GPU',
    loaded: 'modellen, inläst en gång',
  },
  features: {
    title: 'Gjord för att inte stå i vägen',
    items: [
      {
        title: 'Uppdaterar sig själv',
        text: 'En gång om dagen letar den efter en ny version, om du vill. Ett klick laddar ner den, kontrollerar den mot den signerade utgåvan, installerar den och startar om. Startar den nya versionen inte, kommer den gamla tillbaka.',
      },
      {
        title: 'Windows, macOS och Linux',
        text: 'En och samma app på alla tre, med en ikon i systemfältet. Ett skrivbordsprogram, inte en webbsida i ett fönster: ingen webbläsarmotor inuti. GPU:n via Vulkan, på Mac via Metal.',
      },
      {
        title: 'Läser i sammanhang',
        text: 'Varje stycke översätts med texten före det, så att läkaren blir ”han” eller ”hon” efter vad texten säger. Formellt eller informellt tilltal, du väljer (båda med Hy-MT3, standardmodellen). Text som redan är på ditt språk översätts till ett andra språk.',
      },
      {
        title: 'Översätt medan du skriver',
        text: 'Två rutor, över hundra språk, och översättningen växer fram medan du skriver. I text som kopierats från en PDF fogas avbrutna rader ihop först.',
      },
      {
        title: 'Din text förblir din',
        text: 'Inget konto, inget moln. Modellen körs på din dator, eller på en egen server: inget annat ser vad du översätter.',
      },
      {
        title: 'Öppna modeller',
        text: 'Hy-MT3 från Tencent (7B, eller 1.8B för mindre maskiner) eller TranslateGemma, som körs av llama.cpp. LingoSmash testar först din dator och säger vilken som går bra på den.',
      },
    ],
  },
  themes: {
    title: 'Lika hemma i ljust som i mörkt',
    lead: 'Fönstret följer skrivbordets tema.',
    light: 'Fönstret med ljust tema',
    dark: 'Fönstret med mörkt tema',
  },
  server: {
    title: 'Kör din egen server',
    lead: 'En maskin med GPU översätter åt alla datorer i ditt nätverk. Den kör <code>llama-server</code> från llama.cpp med modellen; apparna skickar sin text dit, och texten stannar i ditt nätverk.',
    callout:
      '<strong>Tidigt skede.</strong> Serverdelen är ny och dess användargränssnitt är inte klart än: tills vidare ställs den in med kommandona nedan, och apparna hittar en server bara när de startas med <code>--server</code>.',
    model: {
      title: 'Modellservern',
      text: 'Kör LingoSmash en gång på den maskinen: den laddar ner modellen till <code>~/.local/share/lingosmash/models</code> (<code>lingosmash --models</code> listar dem). Starta den sedan i llama.cpp:s egen container:',
      note: '<code>-np 4</code>: fyra översättningar samtidigt. På en GPU: avbildningen <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA), och <code>-ngl 99</code>. Med <code>--api-key</code> krävs en nyckel.',
    },
    apps: {
      title: 'Apparna',
      text: 'Peka fönstret eller kommandoraden mot den, på varje dator:',
      note: 'Med en nyckel: <code>LINGOSMASH_SERVER_KEY=...</code> som miljövariabel. Samma modell ger samma översättningar som på datorn själv.',
    },
    api: {
      title: 'Nycklar och gränser, om du behöver dem',
      text: 'LingoSmash-servern står framför modellservern med API-nycklar, anropsbegränsning, hälsokontroller och mätvärden, och flera instanser av llama-server bakom den delar på arbetet. Apparna ansluter till den precis som till modellservern; dina egna program får dess översättningar över gRPC.',
      note: 'Med en nyckel: <code>LINGOSMASH_SERVER_KEY=...</code>, som ovan. Samma översättningar som från modellservern. Installation, konfiguration och en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Ladda ner',
    lead: 'Packa upp och kör: inget installationsprogram, ingen Java att installera. Vid första översättningen frågar LingoSmash och laddar sedan ner modellen (5,1 GB; de andra 1,3–7,3 GB), en gång. Därefter uppdaterar den sig själv.',
    linux: 'x86-64, glibc 2.34 eller nyare: Ubuntu 22.04, Debian 12, Fedora med flera.',
    windows: 'x64. <code>lingosmash.exe</code> för kommandoraden, <code>lingosmash-ui.exe</code> för fönstret.',
    macos: 'Apple silicon, GPU:n via Metal. Öppna <code>LingoSmash.app</code>.',
    all: 'Alla versioner och deras kontrollsummor: {releases}.',
    releases: 'utgåvorna på GitHub',
  },
  start: {
    title: 'Kom igång',
    lead: 'I en terminal, i den uppackade mappen. På Windows utelämnar du <code>./</code>, på macOS öppnar du <code>LingoSmash.app</code> för fönstret.',
    check: '# fungerar modellerna bra här?',
    translate: '# översätt',
    window: '# fönstret',
  },
  support: {
    title: 'Gratis, och så ska det förbli',
    text: 'LingoSmash är fri programvara under GNU AGPL. Om den sparar tid åt dig kan du bjuda mig på en kaffe.',
    button: 'Bjud mig på en kaffe',
  },
  contact: {
    title: 'Frågor, idéer, en bugg?',
    text: 'Skriv till mig på {email}, eller öppna ett ärende på GitHub. LingoSmash är fri programvara under GNU AGPL.',
    email: 'Skicka ett mejl',
    issue: 'Öppna ett ärende',
  },
  footer: {
    runsOn: 'LingoSmash bygger på {llama} (MIT). Modeller: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Fri programvara under {agpl}',
  },
};

export default sv;
