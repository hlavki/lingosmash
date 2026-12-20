import type { Texts } from './en';

/** The site's texts in French (see en.ts). */
const fr: Texts = {
  meta: {
    title: 'LingoSmash : la traduction sur ordinateur, sans accroc',
    description:
      'Copiez deux fois un texte, Ctrl+C+C, dans toute application : sa traduction s’affiche près de la souris. LingoSmash tourne en local, hors ligne, et se tient à jour. Windows, macOS, Linux. Libre et gratuit.',
  },
  nav: {
    label: 'Principale',
    home: 'Accueil LingoSmash',
    modes: 'Fonctionnement',
    features: 'Fonctions',
    server: 'Serveur',
    download: 'Télécharger',
    contact: 'Contact',
    coffee: 'Offrez-moi un café',
    language: 'Langue',
  },
  hero: {
    eyebrow: 'Gratuit et open source · Windows · macOS · Linux',
    title: 'Brisez la barrière de la langue.',
    lead: 'Copiez deux fois un texte, <kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>, dans n’importe quelle application, et sa traduction s’affiche près de la souris. LingoSmash tourne sur votre propre ordinateur, se met à jour tout seul et fonctionne sans Internet.',
    download: 'Télécharger',
    source: 'Code source sur GitHub',
    alt: 'La fenêtre de LingoSmash : un texte en anglais à gauche, sa traduction en slovaque à droite',
  },
  copy: {
    title: 'Copiez deux fois. Lisez.',
    steps: [
      '<strong>Copiez deux fois n’importe quel texte.</strong> Dans un navigateur, un PDF, un e-mail, une messagerie : appuyez deux fois sur <kbd>Ctrl</kbd>+<kbd>C</kbd> (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> sur Mac).',
      '<strong>Lisez la traduction.</strong> Une petite fenêtre l’affiche près de la souris, à mesure qu’elle s’écrit, dans la dernière langue que vous avez choisie.',
      '<strong>Copiez-la, ou poursuivez.</strong> Un clic la copie ; <em>Ouvrir dans la fenêtre</em> la reprend dans la fenêtre ; <kbd>Esc</kbd> ou un clic ailleurs la ferme.',
    ],
    note: 'Aucun raccourci à configurer, rien à installer dans les autres applications. Sous Linux, il faut une session Wayland et wl-clipboard.',
    alt: 'La petite fenêtre de Ctrl+C+C : une traduction en slovaque, avec Copy et Open in window',
  },
  modes: {
    title: 'Deux modes de fonctionnement. Tous deux hors ligne.',
    lead: 'Une fois le modèle téléchargé, LingoSmash n’a plus besoin d’Internet : rien de ce que vous traduisez ne quitte votre ordinateur, ni votre réseau.',
    local: {
      title: 'Sur votre ordinateur',
      text: 'L’application, llama.cpp et le modèle sur une seule machine. Le modèle tourne sur son GPU, ou sur le CPU s’il n’y en a pas. Coupez le réseau : la traduction continue.',
      note: 'Rien à configurer : lancez <code>lingosmash</code> ou la fenêtre, et la première traduction télécharge le modèle.',
    },
    server: {
      title: 'Sur votre propre serveur',
      text: 'L’application sur chaque ordinateur, le modèle sur une seule machine puissante de votre réseau, dans le <code>llama-server</code> de llama.cpp. Les petits portables profitent des traductions du grand modèle, et le texte reste dans votre réseau.',
      note: 'Lancez l’application avec <code>lingosmash --server http://your-server:8080</code>. Le même modèle donne les mêmes traductions que sur l’ordinateur lui-même.',
    },
  },
  diagrams: {
    computer: 'Votre ordinateur',
    app: 'fenêtre · ligne de commande · llama.cpp intégré',
    hardware: 'Son GPU ou son CPU',
    downloaded: 'le modèle, téléchargé une seule fois',
    server: 'Un serveur de votre réseau',
    serverParts: 'llama-server · un modèle pour tous',
    gpu: 'Son GPU',
    loaded: 'le modèle, chargé une seule fois',
  },
  features: {
    title: 'Conçu pour se faire oublier',
    items: [
      {
        title: 'Se met à jour tout seul',
        text: 'Une fois par jour, LingoSmash cherche une nouvelle version, si vous le souhaitez. Un clic la télécharge, la vérifie par rapport à la version signée, l’installe et redémarre. Si la nouvelle version ne démarre pas, l’ancienne reprend sa place.',
      },
      {
        title: 'Windows, macOS et Linux',
        text: 'Une seule application pour les trois, avec une icône dans la zone de notification. Un programme de bureau, pas une page web dans une fenêtre : aucun moteur de navigateur à l’intérieur. Le GPU via Vulkan, ou Metal sur Mac.',
      },
      {
        title: 'Tient compte du contexte',
        text: 'Chaque paragraphe est traduit avec le texte qui le précède : « the doctor » devient ainsi « le médecin » ou « la médecin », selon ce que dit le texte. Vouvoiement ou tutoiement, à vous de choisir (les deux avec Hy-MT3, le modèle par défaut). Un texte déjà dans votre langue est traduit vers une deuxième langue.',
      },
      {
        title: 'Traduisez en tapant',
        text: 'Deux panneaux, plus de cent langues, et la traduction qui s’affiche à mesure que vous écrivez. Dans un texte copié d’un PDF, les lignes coupées sont d’abord recollées.',
      },
      {
        title: 'Votre texte reste à vous',
        text: 'Pas de compte, pas de cloud. Le modèle tourne sur votre ordinateur, ou sur un serveur à vous : aucun tiers ne voit ce que vous traduisez.',
      },
      {
        title: 'Modèles ouverts',
        text: 'Hy-MT3 de Tencent (7B, ou 1.8B pour les machines plus modestes) ou TranslateGemma, exécutés par llama.cpp. LingoSmash examine d’abord votre ordinateur et vous indique lequel y tourne bien.',
      },
    ],
  },
  themes: {
    title: 'À l’aise en clair comme en sombre',
    lead: 'La fenêtre suit le thème de votre bureau.',
    light: 'La fenêtre avec le thème clair',
    dark: 'La fenêtre avec le thème sombre',
  },
  server: {
    title: 'Hébergez votre propre serveur',
    lead: 'Une machine avec un GPU traduit pour tous les ordinateurs de votre réseau. Elle fait tourner le <code>llama-server</code> de llama.cpp avec le modèle ; les applications lui envoient leur texte, et le texte reste dans votre réseau.',
    callout:
      '<strong>C’est encore le début.</strong> La partie serveur est nouvelle et son interface n’est pas encore prête : pour l’instant, elle se configure avec les commandes ci-dessous, et les applications ne trouvent un serveur que si on les lance avec <code>--server</code>.',
    model: {
      title: 'Le serveur de modèle',
      text: 'Lancez LingoSmash une fois sur cette machine : il télécharge le modèle dans <code>~/.local/share/lingosmash/models</code> (<code>lingosmash --models</code> les affiche). Démarrez ensuite le conteneur fourni par llama.cpp avec ce modèle :',
      note: '<code>-np 4</code> : quatre traductions en même temps. Sur un GPU : l’image <code>:server-vulkan</code> avec <code>--device /dev/dri</code> (Intel, AMD) ou <code>:server-cuda</code> avec <code>--gpus all</code> (NVIDIA), et <code>-ngl 99</code>. Avec <code>--api-key</code>, il exige une clé.',
    },
    apps: {
      title: 'Les applications',
      text: 'Sur chaque ordinateur, pointez la fenêtre ou la ligne de commande vers ce serveur :',
      note: 'Avec une clé : <code>LINGOSMASH_SERVER_KEY=...</code> dans l’environnement. Le même modèle donne les mêmes traductions que sur l’ordinateur lui-même.',
    },
    api: {
      title: 'Clés et limites, si besoin',
      text: 'Le serveur LingoSmash se place devant le serveur de modèle avec clés d’API, limite de débit, contrôles de santé et métriques, et plusieurs instances de llama-server derrière lui se partagent le travail. Les applications s’y connectent comme au serveur de modèle ; vos propres programmes en reçoivent les traductions via gRPC.',
      note: 'Avec une clé : <code>LINGOSMASH_SERVER_KEY=...</code>, comme plus haut. Les mêmes traductions que depuis le serveur de modèle. Mise en place, configuration et fichier compose : {readme}.',
    },
  },
  download: {
    title: 'Téléchargement',
    lead: 'Décompressez et lancez : ni programme d’installation, ni Java à installer. La première traduction télécharge le modèle (5,1 Go ; 1,3 à 7,3 Go pour les autres) une seule fois, après confirmation. Ensuite, LingoSmash se met à jour tout seul.',
    linux: 'x86-64, glibc 2.34 ou plus récente : Ubuntu 22.04, Debian 12, Fedora et d’autres.',
    windows: 'x64. <code>lingosmash.exe</code> pour la ligne de commande, <code>lingosmash-ui.exe</code> pour la fenêtre.',
    macos: 'Apple silicon, le GPU via Metal. Ouvrez <code>LingoSmash.app</code>.',
    all: 'Toutes les versions, avec leurs sommes de contrôle, sur {releases}.',
    releases: 'GitHub',
  },
  start: {
    title: 'Premiers pas',
    lead: 'Dans un terminal, dans le dossier décompressé. Sous Windows, omettez le <code>./</code> ; sous macOS, ouvrez <code>LingoSmash.app</code> pour la fenêtre.',
    check: '# les modèles tourneront-ils bien ici ?',
    translate: '# traduire',
    window: '# la fenêtre',
  },
  support: {
    title: 'Gratuit, et ça le restera',
    text: 'LingoSmash est un logiciel libre sous licence GNU AGPL. S’il vous fait gagner du temps, vous pouvez m’offrir un café.',
    button: 'Offrez-moi un café',
  },
  contact: {
    title: 'Des questions, des idées, un bug ?',
    text: 'Écrivez-moi à {email}, ou ouvrez un ticket sur GitHub. LingoSmash est un logiciel libre sous licence GNU AGPL.',
    email: 'Écrire un e-mail',
    issue: 'Ouvrir un ticket',
  },
  footer: {
    runsOn: 'LingoSmash repose sur {llama} (MIT). Modèles : Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Logiciel libre sous licence {agpl}',
  },
};

export default fr;
