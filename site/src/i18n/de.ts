import type { Texts } from './en';

/** The site's texts in German (see en.ts). */
const de: Texts = {
  meta: {
    title: 'LingoSmash: Übersetzen am Desktop, ohne Umwege',
    description:
      'Kopiere in jeder App einen Text zweimal, Strg+C+C, und die Übersetzung erscheint am Mauszeiger. Läuft offline auf deinem Computer, hält sich aktuell. Windows, macOS, Linux. Kostenlos und Open Source.',
  },
  nav: {
    label: 'Hauptnavigation',
    home: 'LingoSmash-Startseite',
    modes: 'So läuft es',
    features: 'Funktionen',
    server: 'Server',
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
      '<strong>Kopiere sie oder mach weiter.</strong> Ein Klick kopiert sie; mit <em>Im Fenster öffnen</em> geht es im Fenster weiter; <kbd>Esc</kbd> oder ein Klick daneben schließt das Pop-up.',
    ],
    note: 'Du richtest kein Tastenkürzel ein und installierst nichts in anderen Apps. Unter Linux braucht es eine Wayland-Sitzung und wl-clipboard.',
    alt: 'Das Pop-up von Strg+C+C: eine slowakische Übersetzung mit den Schaltflächen Copy und Open in window',
  },
  modes: {
    title: 'Zwei Betriebsarten. Beide offline.',
    lead: 'Ist das Modell einmal heruntergeladen, braucht LingoSmash kein Internet: Nichts, was du übersetzt, verlässt deinen Computer oder dein Netzwerk.',
    local: {
      title: 'Auf deinem Computer',
      text: 'Die App, llama.cpp und das Modell auf einem Rechner. Das Modell nutzt dessen GPU oder, wenn keine da ist, die CPU. Zieh den Netzwerkstecker – es übersetzt weiter.',
      note: 'Du musst nichts einrichten: Starte <code>lingosmash</code> oder das Fenster, und beim ersten Übersetzen lädt es das Modell herunter.',
    },
    server: {
      title: 'Auf deinem eigenen Server',
      text: 'Die App auf jedem Computer, das Modell auf einem starken Rechner in deinem Netzwerk, im <code>llama-server</code> von llama.cpp. Kleine Laptops bekommen so die Übersetzungen des großen Modells, und der Text bleibt in deinem Netzwerk.',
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
        text: 'Wenn du willst, sucht LingoSmash einmal am Tag nach einer neuen Version. Ein Klick lädt sie herunter, prüft sie anhand des signierten Releases, installiert sie und startet neu. Startet die neue Version nicht, kommt die alte zurück.',
      },
      {
        title: 'Windows, macOS und Linux',
        text: 'Eine App für alle drei, mit einem Symbol in der Systemleiste. Ein Desktop-Programm, keine Webseite im Fenster: Es steckt keine Browser-Engine darin. Die GPU nutzt es über Vulkan, auf dem Mac über Metal.',
      },
      {
        title: 'Liest im Zusammenhang',
        text: 'Jeder Absatz wird zusammen mit dem Text davor übersetzt. So wird aus „the doctor“ ein Arzt oder eine Ärztin, je nachdem, was der Text sagt. Siezen oder duzen, wie du willst (beides mit Hy-MT3, dem Standardmodell). Steht ein Text schon in deiner Sprache, übersetzt LingoSmash ihn in eine zweite.',
      },
      {
        title: 'Übersetzt, während du tippst',
        text: 'Zwei Felder, über hundert Sprachen, und die Übersetzung entsteht, während du schreibst. Bei Text aus einem PDF werden zerrissene Zeilen zuerst wieder zusammengefügt.',
      },
      {
        title: 'Dein Text bleibt bei dir',
        text: 'Kein Konto, keine Cloud. Das Modell läuft auf deinem Computer oder auf deinem eigenen Server: Was du übersetzt, landet nirgendwo sonst.',
      },
      {
        title: 'Offene Modelle',
        text: 'Hy-MT3 von Tencent (7B, oder 1.8B für kleinere Rechner) oder TranslateGemma, ausgeführt von llama.cpp. LingoSmash prüft zuerst deinen Computer und sagt dir, welches davon gut läuft.',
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
      '<strong>Noch ganz am Anfang.</strong> Der Serverteil ist neu und seine Oberfläche noch nicht fertig: Vorerst richtest du ihn mit den Befehlen unten ein, und die Apps finden einen Server nur, wenn sie mit <code>--server</code> gestartet werden.',
    model: {
      title: 'Der Modellserver',
      text: 'Starte LingoSmash einmal auf diesem Rechner: Es lädt das Modell nach <code>~/.local/share/lingosmash/models</code> herunter (<code>lingosmash --models</code> zeigt die Modelle an). Dann starte damit den Container, den llama.cpp selbst bereitstellt:',
      note: '<code>-np 4</code>: vier Übersetzungen gleichzeitig. Auf einer GPU: das Image <code>:server-vulkan</code> mit <code>--device /dev/dri</code> (Intel, AMD) oder <code>:server-cuda</code> mit <code>--gpus all</code> (NVIDIA), dazu <code>-ngl 99</code>. Mit <code>--api-key</code> verlangt der Server einen Schlüssel.',
    },
    apps: {
      title: 'Die Apps',
      text: 'Auf jedem Computer verbindest du das Fenster oder die Kommandozeile damit:',
      note: 'Mit Schlüssel: <code>LINGOSMASH_SERVER_KEY=...</code> als Umgebungsvariable. Dasselbe Modell liefert dieselben Übersetzungen wie direkt auf dem Computer.',
    },
    api: {
      title: 'Schlüssel und Limits, falls du sie brauchst',
      text: 'Der LingoSmash-Server steht vor dem Modellserver, mit API-Schlüsseln, Ratenbegrenzung, Health-Checks und Metriken, und mehrere llama-server-Instanzen dahinter teilen sich die Arbeit. Die Apps verbinden sich mit ihm wie mit dem Modellserver; deine eigenen Programme bekommen seine Übersetzungen über gRPC.',
      note: 'Mit Schlüssel: <code>LINGOSMASH_SERVER_KEY=...</code>, wie oben. Dieselben Übersetzungen wie vom Modellserver. Einrichtung, Konfiguration und eine Compose-Datei: {readme}.',
    },
  },
  download: {
    title: 'Download',
    lead: 'Entpacken und starten: kein Installationsprogramm, kein Java nötig. Beim ersten Übersetzen lädt LingoSmash das Modell einmalig herunter (5,1 GB; die anderen 1,3 bis 7,3 GB), nachdem es dich gefragt hat. Danach hält es sich selbst aktuell.',
    linux: 'x86-64, glibc 2.34 oder neuer: Ubuntu 22.04, Debian 12, Fedora und andere.',
    windows: 'x64. <code>lingosmash.exe</code> für die Kommandozeile, <code>lingosmash-ui.exe</code> für das Fenster.',
    macos: 'Apple silicon, die GPU über Metal. Öffne <code>LingoSmash.app</code>.',
    all: 'Alle Versionen und ihre Prüfsummen: {releases}.',
    releases: 'GitHub-Releases',
  },
  start: {
    title: 'Los geht’s',
    lead: 'Im Terminal, im entpackten Ordner. Unter Windows lässt du das <code>./</code> weg, unter macOS öffnest du für das Fenster <code>LingoSmash.app</code>.',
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
  footer: {
    runsOn: 'LingoSmash läuft mit {llama} (MIT). Modelle: Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Freie Software unter der {agpl}',
  },
};

export default de;
