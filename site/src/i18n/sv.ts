import type { Texts } from './en';

/** The site's texts in Swedish (see en.ts). */
const sv: Texts = {
  meta: {
    title: 'LingoSmash: översätt på datorn utan krångel',
    description:
      'Kopiera text två gånger (Ctrl+C+C) i valfri app så visas översättningen vid muspekaren. LingoSmash körs offline på din dator och uppdaterar sig själv. Windows, macOS, Linux. Gratis med öppen källkod.',
  },
  nav: {
    label: 'Huvudmeny',
    home: 'Startsida för LingoSmash',
    modes: 'Så fungerar det',
    features: 'Funktioner',
    server: 'Server',
    download: 'Ladda ner',
    contact: 'Kontakt',
    coffee: 'Bjud på kaffe',
    language: 'Språk',
  },
  hero: {
    eyebrow: 'Gratis med öppen källkod · Windows · macOS · Linux',
    title: 'Krossa språkbarriärerna.',
    lead: 'Kopiera en text två gånger (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>) i valfri app så visas översättningen vid muspekaren. LingoSmash körs på din egen dator, uppdaterar sig själv och fungerar utan internet.',
    download: 'Ladda ner',
    source: 'Källkoden på GitHub',
    alt: 'LingoSmash-fönstret: en engelsk text till vänster, den slovakiska översättningen till höger',
  },
  copy: {
    title: 'Kopiera två gånger. Läs.',
    steps: [
      '<strong>Kopiera valfri text två gånger.</strong> I en webbläsare, en PDF, ett mejl, en chatt: tryck <kbd>Ctrl</kbd>+<kbd>C</kbd> två gånger (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> på Mac).',
      '<strong>Läs översättningen.</strong> I ett litet popupfönster vid muspekaren ser du översättningen växa fram på det språk du valde senast.',
      '<strong>Kopiera den eller gå vidare.</strong> Du kopierar översättningen med ett klick. Välj <em>Öppna i fönstret</em> för att visa den i huvudfönstret. Stäng popupfönstret med <kbd>Esc</kbd> eller genom att klicka utanför det.',
    ],
    note: 'Inget kortkommando att ställa in, inget att installera i andra appar. På Linux behövs en Wayland-session och wl-clipboard.',
    alt: 'Popupfönstret för Ctrl+C+C: en slovakisk översättning, med knapparna Copy och Open in window',
  },
  modes: {
    title: 'Två sätt att köra den. Båda offline.',
    lead: 'När du har laddat ner modellen behöver LingoSmash ingen internetanslutning. När du översätter lokalt stannar texten på din dator. Använder du en egen server stannar texten i ditt nätverk.',
    local: {
      title: 'På din dator',
      text: 'Appen, llama.cpp och modellen körs på samma dator. Modellen använder datorns GPU. Om datorn saknar GPU används CPU:n i stället. Du kan fortsätta översätta även om du kopplar bort datorn från nätverket.',
      note: 'Du behöver inte göra några inställningar. Kör <code>lingosmash</code> eller öppna appens fönster. Modellen laddas ner när du översätter för första gången.',
    },
    server: {
      title: 'På din egen server',
      text: 'Appen körs på varje dator. Modellen körs i <code>llama-server</code> från llama.cpp på en enda kraftfull dator i ditt nätverk. Då kan du använda den stora modellen även på en liten bärbar dator. Texten stannar i ditt nätverk.',
      note: 'Starta appen med <code>lingosmash --server http://your-server:8080</code>. Samma modell ger samma översättningar som när du kör den lokalt.',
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
        text: 'Om du vill söker LingoSmash efter en ny version en gång om dagen. Med ett klick får du LingoSmash att ladda ner den, kontrollera den mot den signerade utgåvan, installera den och starta om. Om den nya versionen inte startar återställs den gamla.',
      },
      {
        title: 'Windows, macOS och Linux',
        text: 'En och samma app på alla tre, med en ikon i systemfältet. Ett skrivbordsprogram, inte en webbsida i ett fönster: ingen webbläsarmotor inuti. GPU:n via Vulkan, på Mac via Metal.',
      },
      {
        title: 'Tar hänsyn till sammanhanget',
        text: 'När LingoSmash översätter ett stycke tar appen hänsyn till den föregående texten. Sammanhanget avgör till exempel om ”the doctor” syftar på en man eller en kvinna. Du kan också välja formellt eller informellt tilltal. Både sammanhanget och tilltalet kräver standardmodellen Hy-MT3. Text som redan är på ditt språk översätts till ett annat språk.',
      },
      {
        title: 'Översätt medan du skriver',
        text: 'Två rutor, över hundra språk, och översättningen växer fram medan du skriver. I text som kopierats från en PDF fogas avbrutna rader ihop först.',
      },
      {
        title: 'Hela dokument',
        text: 'Dra en <code>.docx</code> eller <code>.odt</code> till fönstret: du får tillbaka samma dokument översatt, med formatmallar, tabeller och bilder, sparat bredvid originalet. Ur en PDF översätts texten, till en <code>.docx</code>, utan bilder och layout.',
      },
      {
        title: 'Din text förblir din',
        text: 'Inget konto, inget moln. Modellen körs på din dator eller på din egen server. Det du översätter skickas ingen annanstans.',
      },
      {
        title: 'Öppna modeller',
        text: 'Du kan välja mellan Hy-MT3 från Tencent (7B eller 1.8B för mindre kraftfulla datorer) och TranslateGemma. Båda modellerna körs med llama.cpp. LingoSmash testar först din dator och visar vilken modell som fungerar bra på den.',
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
      text: 'Kör LingoSmash en gång på den datorn. Programmet laddar ner modellen till <code>~/.local/share/lingosmash/models</code>. Kommandot <code>lingosmash --models</code> visar en lista över modellerna. Starta sedan llama.cpp:s egen container med den nedladdade modellen:',
      note: '<code>-np 4</code>: fyra översättningar samtidigt. På en GPU: avbildningen <code>:server-vulkan</code> med <code>--device /dev/dri</code> (Intel, AMD) eller <code>:server-cuda</code> med <code>--gpus all</code> (NVIDIA), och <code>-ngl 99</code>. Med <code>--api-key</code> krävs en nyckel.',
    },
    apps: {
      title: 'Apparna',
      text: 'Starta appen med serverns adress på varje dator, som fönster eller på kommandoraden:',
      note: 'Om servern kräver en nyckel anger du den med miljövariabeln <code>LINGOSMASH_SERVER_KEY=...</code>. Samma modell ger samma översättningar som när du kör den lokalt.',
    },
    api: {
      title: 'Nycklar och gränser, om du behöver dem',
      text: 'LingoSmash-servern kopplar samman apparna och modellservern. Den hanterar API-nycklar, begränsar antalet anrop per tidsenhet och erbjuder hälsokontroller och mätvärden. Den kan fördela arbetet mellan flera instanser av llama-server. Apparna ansluter till den på samma sätt som till modellservern. Dina egna program kan hämta översättningar från den via gRPC.',
      note: 'Med en nyckel: <code>LINGOSMASH_SERVER_KEY=...</code>, som ovan. Samma översättningar som från modellservern. Installation, konfiguration och en compose-fil: {readme}.',
    },
  },
  download: {
    title: 'Ladda ner',
    lead: 'Packa upp och kör. Du behöver inget installationsprogram och behöver inte installera Java. Första gången du översätter frågar LingoSmash om du vill ladda ner modellen. Den laddas bara ner en gång (5,1 GB för standardmodellen, 1,3–7,3 GB för de andra). Därefter uppdaterar sig LingoSmash själv.',
    linux: 'x86-64, glibc 2.34 eller nyare: Ubuntu 22.04, Debian 12, Fedora med flera.',
    windows: 'x64. <code>lingosmash.exe</code> för kommandoraden, <code>lingosmash-ui.exe</code> för fönstret.',
    macos: 'Apple silicon, GPU:n via Metal. Öppna <code>LingoSmash.app</code>.',
    all: 'Alla versioner och deras kontrollsummor: {releases}.',
    releases: 'utgåvorna på GitHub',
  },
  start: {
    title: 'Kom igång',
    lead: 'Öppna en terminal i den uppackade mappen. I Windows utelämnar du <code>./</code>. I macOS öppnar du <code>LingoSmash.app</code> för att visa programmets fönster.',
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
