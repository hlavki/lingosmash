import type { Texts } from './en';

/** The site's texts in German (see en.ts). */
const de: Texts = {
  meta: {
    title: 'LingoSmash: Übersetzen am Desktop, ohne Umwege',
    description:
      'Kopiere in jeder App einen Text zweimal (Strg+C+C), und die Übersetzung erscheint am Mauszeiger. LingoSmash läuft offline auf deinem Computer und hält sich aktuell. Windows, macOS, Linux. Kostenlos und Open Source.',
  },
  nav: {
    label: 'Hauptnavigation',
    home: 'LingoSmash-Startseite',
    modes: 'So läuft es',
    features: 'Funktionen',
    server: 'Server',
    companies: 'Für Unternehmen',
    download: 'Download',
    contact: 'Kontakt',
    coffee: 'Kaffee spendieren',
    language: 'Sprache',
  },
  hero: {
    eyebrow: 'Kostenlos und Open Source · Windows · macOS · Linux',
    title: 'Sprachbarrieren durchbrechen.',
    lead: 'Kopiere in jeder App einen Text zweimal – <kbd>Strg</kbd>+<kbd>C</kbd>+<kbd>C</kbd> – und die Übersetzung erscheint am Mauszeiger. LingoSmash läuft auf deinem eigenen Computer, hält sich selbst aktuell und funktioniert ohne Internet.',
    download: 'Herunterladen',
    source: 'Quellcode auf GitHub',
    alt: 'Das LingoSmash-Fenster: links ein englischer Text, rechts seine slowakische Übersetzung',
  },
  copy: {
    title: 'Zweimal kopieren. Lesen.',
    steps: [
      '<strong>Kopiere einen beliebigen Text zweimal.</strong> Im Browser, in einem PDF, einer E-Mail oder einem Chat: Drücke zweimal <kbd>Strg</kbd>+<kbd>C</kbd> (auf dem Mac <kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd>).',
      '<strong>Lies die Übersetzung.</strong> Ein kleines Pop-up zeigt sie am Mauszeiger, während sie entsteht – in der Sprache, die du zuletzt gewählt hast.',
      '<strong>Kopiere sie oder mach weiter.</strong> Ein Klick kopiert die Übersetzung. Wähle <em>Im Fenster öffnen</em>, um sie im Hauptfenster anzuzeigen. Mit <kbd>Esc</kbd> oder einem Klick außerhalb schließt du das Pop-up.',
    ],
    note: 'Du musst weder ein Tastenkürzel einrichten noch etwas in anderen Apps installieren.',
    alt: 'Das Pop-up von Strg+C+C: eine slowakische Übersetzung mit den Schaltflächen Copy und Open in window',
  },
  modes: {
    title: 'Zwei Betriebsarten. Beide offline.',
    lead: 'Nach dem Herunterladen des Modells braucht LingoSmash kein Internet mehr. Beim lokalen Übersetzen bleibt dein Text auf deinem Computer. Mit einem eigenen Server bleibt er in deinem Netzwerk.',
    local: {
      title: 'Auf deinem Computer',
      text: 'Die App, llama.cpp und das Modell laufen auf demselben Computer. Das Modell nutzt die GPU oder, falls der Computer keine hat, die CPU. Auch ohne Netzwerkverbindung kannst du weiter übersetzen.',
      note: 'Du musst nichts einrichten. Starte <code>lingosmash</code> oder öffne das Programmfenster. Bei der ersten Übersetzung lädt LingoSmash das Modell herunter.',
    },
    server: {
      title: 'Auf deinem eigenen Server',
      text: 'Die App läuft auf jedem Computer. Auf einem leistungsstarken Computer in deinem Netzwerk läuft das Modell im <code>llama-server</code> von llama.cpp. So kannst du das große Modell auch auf einem kleinen Laptop nutzen. Dein Text bleibt in deinem Netzwerk.',
      note: 'Starte die App mit <code>lingosmash --server http://your-server:8080</code>. Dasselbe Modell liefert dieselben Übersetzungen wie direkt auf dem Computer.',
    },
  },
  diagrams: {
    computer: 'Dein Computer',
    app: 'Fenster · Kommandozeile · llama.cpp eingebaut',
    hardware: 'Seine GPU oder CPU',
    downloaded: 'das Modell, einmal heruntergeladen',
    server: 'Ein Server in deinem Netzwerk',
    serverParts: 'llama-server · ein Modell für alle',
    gpu: 'Seine GPU',
    loaded: 'das Modell, einmal geladen',
  },
  features: {
    title: 'Steht dir nicht im Weg',
    items: [
      {
        title: 'Hält sich selbst aktuell',
        text: 'Wenn du möchtest, sucht LingoSmash einmal täglich nach einer neuen Version. Nach einem Klick lädt LingoSmash das Update herunter, prüft es anhand des signierten Releases, installiert es und startet neu. Falls die neue Version nicht startet, wird die vorherige wiederhergestellt.',
      },
      {
        title: 'Windows, macOS und Linux',
        text: 'Eine App für alle drei, mit einem Symbol in der Systemleiste. Ein Desktop-Programm, keine Webseite im Fenster: Es steckt keine Browser-Engine darin. Die GPU nutzt es über Vulkan, auf dem Mac über Metal.',
      },
      {
        title: 'Berücksichtigt den Kontext',
        text: 'Jeder Absatz wird zusammen mit dem Text davor übersetzt. So wird aus „the doctor“ ein Arzt oder eine Ärztin, je nachdem, was der Text sagt. Siezen oder duzen, wie du willst (beides mit Hy-MT3, dem Standardmodell). Steht ein Text schon in deiner Sprache, übersetzt LingoSmash ihn in eine zweite.',
      },
      {
        title: 'Übersetzt, während du tippst',
        text: 'Zwei Textfelder, über hundert Sprachen. Die Übersetzung erscheint, während du schreibst. Bei kopiertem Text aus einer PDF-Datei entfernt LingoSmash zuerst störende Zeilenumbrüche.',
      },
      {
        title: 'Ganze Dokumente',
        text: 'Zieh eine <code>.docx</code>- oder <code>.odt</code>-Datei auf das Fenster: Du bekommst dasselbe Dokument übersetzt zurück, mit Formatvorlagen, Tabellen und Bildern, gespeichert neben dem Original. Aus einer PDF-Datei übersetzt LingoSmash den Text, in eine <code>.docx</code>-Datei, ohne Bilder und Layout.',
      },
      {
        title: 'Dein Text bleibt bei dir',
        text: 'Kein Konto, keine Cloud. Das Modell läuft auf deinem Computer oder auf deinem eigenen Server: Was du übersetzt, landet nirgendwo sonst.',
      },
      {
        title: 'Offene Modelle',
        text: 'Du hast die Wahl zwischen Hy-MT3 von Tencent (7B oder 1.8B für schwächere Computer) und TranslateGemma. Beide Modelle laufen mit llama.cpp. LingoSmash prüft zuerst deinen Computer und sagt dir, welches Modell darauf gut läuft.',
      },
      {
        title: 'Spricht deine Sprache',
        text: 'Das Fenster gibt es in elf Sprachen: Englisch, Französisch, Deutsch, Slowakisch, Tschechisch, Schwedisch, Dänisch, Norwegisch, vereinfachtes Chinesisch, Japanisch und Koreanisch. Es folgt der Sprache deines Systems, oder du wählst eine in den Einstellungen.',
      },
    ],
  },
  themes: {
    title: 'In Hell und Dunkel zu Hause',
    lead: 'Das Fenster folgt dem Design deines Desktops.',
    light: 'Das Fenster im hellen Design',
    dark: 'Das Fenster im dunklen Design',
  },
  server: {
    title: 'Betreibe deinen eigenen Server',
    lead: 'Ein Rechner mit GPU übersetzt für alle Computer in deinem Netzwerk. Darauf läuft der <code>llama-server</code> von llama.cpp mit dem Modell; die Apps schicken ihm ihren Text, und der Text bleibt in deinem Netzwerk.',
    callout:
      '<strong>Noch ganz am Anfang.</strong> Der Serverteil ist neu und hat noch keine eigene Oberfläche: Du richtest ihn mit den Befehlen unten ein. Die Apps verbindest du in den Einstellungen des Fensters mit dem Server oder beim Start mit <code>--server</code>.',
    model: {
      title: 'Der Modellserver',
      text: 'Übersetze auf diesem Rechner einmal etwas mit LingoSmash. Die erste Übersetzung lädt das Modell in den Ordner <code>~/.local/share/lingosmash/models</code> herunter. Mit <code>lingosmash --models</code> zeigst du die verfügbaren Modelle an. Starte dann den Container von llama.cpp mit dem heruntergeladenen Modell:',
      note: '<code>-np 4</code>: vier Übersetzungen gleichzeitig. Auf einer GPU: das Image <code>:server-vulkan</code> mit <code>--device /dev/dri</code> (Intel, AMD) oder <code>:server-cuda</code> mit <code>--gpus all</code> (NVIDIA), dazu <code>-ngl 99</code>. Mit <code>--api-key</code> verlangt der Server einen Schlüssel.',
    },
    apps: {
      title: 'Die Apps',
      text: 'So verbindest du die grafische Oberfläche oder die Kommandozeile auf jedem Computer mit dem Server:',
      note: 'Mit Schlüssel: <code>LINGOSMASH_SERVER_KEY=...</code> als Umgebungsvariable. Dasselbe Modell liefert dieselben Übersetzungen wie direkt auf dem Computer.',
    },
    api: {
      title: 'Schlüssel und Limits, falls du sie brauchst',
      text: 'Der LingoSmash-Server ist dem Modellserver vorgeschaltet. Er unterstützt API-Schlüssel, begrenzt die Zahl der Anfragen pro Zeiteinheit und bietet Health-Checks und Metriken. Er kann die Arbeit auf mehrere llama-server-Instanzen verteilen. Die Apps verbinden sich mit ihm genauso wie mit dem Modellserver. Deine eigenen Programme rufen Übersetzungen über gRPC ab.',
      note: 'Mit Schlüssel: <code>LINGOSMASH_SERVER_KEY=...</code>, wie oben. Dieselben Übersetzungen wie vom Modellserver. Einrichtung, Konfiguration und eine Compose-Datei: {readme}.',
    },
  },
  download: {
    title: 'Download',
    lead: 'Entpacken und starten. Du brauchst kein Installationsprogramm und musst Java nicht installieren. Bei der ersten Übersetzung fragt dich LingoSmash, ob es das Modell herunterladen soll. Der Download ist nur einmal nötig (5,1 GB, bei den anderen Modellen 1,3 bis 7,3 GB). Danach hält sich LingoSmash selbst aktuell.',
    linux: 'x86-64: Ubuntu 22.04, Debian 12, Fedora und andere.',
    windows: 'x64. <code>lingosmash.exe</code> für die Kommandozeile, <code>lingosmash-ui.exe</code> für das Fenster.',
    macos: 'Apple silicon, die GPU über Metal. Öffne <code>LingoSmash.app</code>.',
    all: 'Alle Versionen und ihre Prüfsummen: {releases}.',
    releases: 'GitHub-Releases',
  },
  start: {
    title: 'Los geht’s',
    lead: 'Öffne ein Terminal im entpackten Ordner. Unter Windows lässt du <code>./</code> weg. Unter macOS startest du die grafische Oberfläche mit <code>LingoSmash.app</code>.',
    check: '# laufen die Modelle hier gut?',
    translate: '# übersetzen',
    window: '# das Fenster',
  },
  support: {
    title: 'Kostenlos, und das bleibt so',
    text: 'LingoSmash ist freie Software unter der GNU AGPL. Wenn es dir Zeit spart, kannst du mir einen Kaffee spendieren.',
    button: 'Spendier mir einen Kaffee',
  },
  contact: {
    title: 'Fragen, Ideen, ein Fehler?',
    text: 'Schreib mir an {email} oder eröffne ein Issue auf GitHub. LingoSmash ist freie Software unter der GNU AGPL.',
    email: 'E-Mail schreiben',
    issue: 'Issue eröffnen',
  },
  enterprise: {
    meta: {
      title: 'LingoSmash für Unternehmen',
      description: 'Übersetzen, ohne dass Texte dein Netzwerk verlassen: Ein eigener Server übersetzt für alle Computer, und du legst einmal fest, wie LingoSmash auf ihnen arbeitet.',
    },
    hero: {
      title: 'Übersetzungen, die in deinem Netzwerk bleiben',
      lead: 'Deine Leute übersetzen mit LingoSmash, die Arbeit macht ein Server, der dir gehört. Die Texte gehen an diesen Server und sonst nirgendwohin.',
      write: 'Schreib mir',
      how: 'So funktioniert es',
    },
    how: {
      title: 'So funktioniert es',
      steps: [
        '<strong>Richte einen Server ein.</strong> Auf einem Computer mit Grafikkarte läuft das Modell im <code>llama-server</code> von llama.cpp. Davor steht der LingoSmash-Server mit API-Schlüsseln, einer Begrenzung der Anfragen, Health-Checks und Metriken. Beides ist freie Software.',
        '<strong>Installiere die App.</strong> Derselbe Download wie für alle, für Windows, macOS und Linux. Kein Konto, keine Anmeldung.',
        '<strong>Stell sie einmal für alle Computer ein.</strong> Unter Windows mit Group Policy oder Intune, unter macOS mit einem Konfigurationsprofil, unter Linux mit einer Datei in <code>/etc</code>: die Adresse deines Servers und was die App darf.',
      ],
      note: 'Das Fenster zeigt, was du festgelegt hast. Die Benutzer können es nicht ändern.',
    },
    settings: {
      title: 'Was du festlegen kannst',
      items: [
        {
          title: 'Dein Server',
          text: 'Alle Computer übersetzen mit ihm.',
        },
        {
          title: 'Keine Modelle auf den Computern',
          text: 'Lokal läuft kein Modell, und es werden keine 1,3 bis 7,3 GB heruntergeladen.',
        },
        {
          title: 'Keine Modell-Downloads',
          text: 'Ein vorhandenes Modell läuft, ein neues wird nicht heruntergeladen.',
        },
        {
          title: 'Updates in deinem Tempo',
          text: 'Gar keine Updates oder nur die Version, die du ausprobiert hast.',
        },
      ],
    },
    price: {
      title: 'Was kostenlos ist und was kostet',
      free: 'Die App und der Server sind freie Software unter der GNU AGPL, für Unternehmen wie für alle anderen: Du kannst einen Server betreiben und jede App von Hand mit ihm verbinden, ohne etwas zu bezahlen.',
      paid: 'Alle Computer auf einmal einzustellen, das ist LingoSmash Enterprise, der kostenpflichtige Teil: ein Abonnement für deine Organisation. Die Lizenz ist eine Zeile Text auf deinem Server, die Computer brauchen keine. Der Quellcode liegt offen lesbar im selben Repository.',
      seller: 'Das Abonnement verkauft MoresApp s.r.o.',
      note: 'Zum Testen gibt es eine Lizenz für dreißig Tage.',
    },
    limits: {
      title: 'Was es nicht tut',
      text: 'In LingoSmash gilt nur noch, was du festgelegt hast. Es hindert niemanden daran, einen anderen Übersetzer zu benutzen, und es überwacht nicht, was die Leute übersetzen.',
    },
    contact: {
      title: 'Frag nach einer Testlizenz oder einem Preis',
      text: 'Schreib mir an {email}: wie viele Computer, welche Systeme und ob du einen Server mit Grafikkarte hast. Ich antworte persönlich.',
    },
  },
  footer: {
    runsOn: 'LingoSmash läuft mit {llama} (MIT). Modelle: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Freie Software unter der {agpl}',
  },
};

export default de;
