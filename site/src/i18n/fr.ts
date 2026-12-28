import type { Texts } from './en';

/** The site's texts in French (see en.ts). */
const fr: Texts = {
  meta: {
    title: 'LingoSmash : la traduction sur ordinateur, sans accroc',
    description:
      'Copiez deux fois un texte (Ctrl+C+C) dans toute application : sa traduction s’affiche près du pointeur. LingoSmash tourne hors ligne sur votre ordinateur et se met à jour. Windows, macOS, Linux. Gratuit et open source.',
  },
  nav: {
    label: 'Principale',
    home: 'Accueil LingoSmash',
    modes: 'Fonctionnement',
    features: 'Fonctions',
    server: 'Serveur',
    companies: 'Pour les entreprises',
    download: 'Télécharger',
    contact: 'Contact',
    coffee: 'Offrez-moi un café',
    language: 'Langue',
  },
  hero: {
    eyebrow: 'Gratuit et open source · Windows · macOS · Linux',
    title: 'Brisez la barrière de la langue.',
    lead: 'Dans n’importe quelle application, copiez deux fois un texte (<kbd>Ctrl</kbd>+<kbd>C</kbd>+<kbd>C</kbd>). La traduction s’affiche près du pointeur de la souris. LingoSmash s’exécute sur votre ordinateur, se met à jour tout seul et fonctionne sans Internet.',
    download: 'Télécharger',
    source: 'Code source sur GitHub',
    alt: 'La fenêtre de LingoSmash : un texte en anglais à gauche, sa traduction en slovaque à droite',
  },
  copy: {
    title: 'Copiez deux fois. Lisez.',
    steps: [
      '<strong>Copiez deux fois n’importe quel texte.</strong> Dans un navigateur, un PDF, un e-mail, une messagerie : appuyez deux fois sur <kbd>Ctrl</kbd>+<kbd>C</kbd> (<kbd>Cmd</kbd>+<kbd>C</kbd>+<kbd>C</kbd> sur Mac).',
      '<strong>Lisez la traduction.</strong> Elle s’affiche progressivement dans une petite fenêtre près du pointeur de la souris, dans la dernière langue que vous avez choisie.',
      '<strong>Copiez-la ou continuez.</strong> Un clic suffit pour copier la traduction. Choisissez <em>Ouvrir dans la fenêtre</em> pour l’afficher dans la fenêtre principale. Pour fermer la petite fenêtre, appuyez sur <kbd>Esc</kbd> ou cliquez ailleurs.',
    ],
    note: 'Aucun raccourci à configurer, rien à installer dans les autres applications.',
    alt: 'La petite fenêtre de Ctrl+C+C : une traduction en slovaque, avec Copy et Open in window',
  },
  modes: {
    title: 'Deux modes de fonctionnement. Tous deux hors ligne.',
    lead: 'Une fois le modèle téléchargé, LingoSmash fonctionne sans Internet. En mode local, le texte reste sur votre ordinateur. Si vous utilisez votre propre serveur, le texte reste sur votre réseau.',
    local: {
      title: 'Sur votre ordinateur',
      text: 'L’application, llama.cpp et le modèle s’exécutent sur le même ordinateur. Le modèle utilise le GPU ou, si l’ordinateur n’en a pas, le CPU. Même si vous déconnectez l’ordinateur du réseau, vous pouvez continuer à traduire.',
      note: 'Rien à configurer. Lancez <code>lingosmash</code> ou ouvrez la fenêtre de l’application. LingoSmash télécharge le modèle lors de la première traduction.',
    },
    server: {
      title: 'Sur votre propre serveur',
      text: 'L’application fonctionne sur chaque ordinateur. Sur une seule machine puissante de votre réseau, le serveur <code>llama-server</code> de llama.cpp exécute le modèle. Vous pouvez ainsi utiliser le grand modèle même sur un petit ordinateur portable. Le texte reste sur votre réseau.',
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
        text: 'Si vous le souhaitez, LingoSmash vérifie une fois par jour si une nouvelle version est disponible. Un clic suffit pour lancer la mise à jour. LingoSmash télécharge la nouvelle version, vérifie qu’elle correspond à la version signée, l’installe et redémarre. Si la nouvelle version ne démarre pas, la version précédente est rétablie.',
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
        text: 'Deux volets, plus de cent langues. La traduction s’affiche à mesure que vous écrivez. Si vous copiez du texte depuis un PDF, LingoSmash commence par supprimer les sauts de ligne indésirables.',
      },
      {
        title: 'Des documents entiers',
        text: 'Déposez un <code>.docx</code> ou un <code>.odt</code> sur la fenêtre : vous retrouvez le même document traduit, avec ses styles, ses tableaux et ses images, enregistré à côté de l’original. D’un PDF, LingoSmash traduit le texte, dans un <code>.docx</code>, sans les images ni la mise en page.',
      },
      {
        title: 'Votre texte reste à vous',
        text: 'Pas de compte, pas de cloud. Le modèle tourne sur votre ordinateur, ou sur un serveur à vous : aucun tiers ne voit ce que vous traduisez.',
      },
      {
        title: 'Modèles ouverts',
        text: 'Vous avez le choix entre Hy-MT3 de Tencent (7B ou 1.8B pour les ordinateurs moins puissants) et TranslateGemma. Les deux modèles fonctionnent avec llama.cpp. LingoSmash examine d’abord votre ordinateur et vous indique quel modèle y fonctionnera bien.',
      },
      {
        title: 'Parle votre langue',
        text: 'La fenêtre existe en onze langues : anglais, français, allemand, slovaque, tchèque, suédois, danois, norvégien, chinois simplifié, japonais et coréen. Elle suit la langue de votre système, ou vous en choisissez une dans les paramètres.',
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
    lead: 'Un ordinateur équipé d’un GPU traduit pour tous les ordinateurs de votre réseau. Il exécute le serveur <code>llama-server</code> de llama.cpp avec le modèle. Les applications envoient leur texte au serveur et ce texte reste sur votre réseau.',
    callout:
      '<strong>C’est encore le début.</strong> La partie serveur est nouvelle et n’a pas encore d’interface propre : elle se configure avec les commandes ci-dessous. Les applications se connectent à un serveur depuis les paramètres de la fenêtre, ou au lancement avec <code>--server</code>.',
    model: {
      title: 'Le serveur de modèle',
      text: 'Traduisez une fois quelque chose avec LingoSmash sur cette machine : la première traduction télécharge le modèle dans <code>~/.local/share/lingosmash/models</code>. La commande <code>lingosmash --models</code> affiche la liste des modèles. Démarrez ensuite le conteneur fourni par llama.cpp avec ce modèle :',
      note: '<code>-np 4</code> : quatre traductions en même temps. Sur un GPU : l’image <code>:server-vulkan</code> avec <code>--device /dev/dri</code> (Intel, AMD) ou <code>:server-cuda</code> avec <code>--gpus all</code> (NVIDIA), et <code>-ngl 99</code>. Avec <code>--api-key</code>, il exige une clé.',
    },
    apps: {
      title: 'Les applications',
      text: 'Sur chaque ordinateur, lancez l’application avec l’adresse du serveur, en fenêtre ou en ligne de commande :',
      note: 'Avec une clé : <code>LINGOSMASH_SERVER_KEY=...</code> dans l’environnement. Le même modèle donne les mêmes traductions que sur l’ordinateur lui-même.',
    },
    api: {
      title: 'Clés et limites, si besoin',
      text: 'Le serveur LingoSmash sert d’intermédiaire entre les applications et le serveur de modèle. Il gère les clés d’API, limite le nombre de requêtes par unité de temps et fournit des contrôles d’état et des métriques. Il peut répartir la charge entre plusieurs instances de llama-server. Les applications s’y connectent comme au serveur de modèle. Vos propres programmes récupèrent les traductions via gRPC.',
      note: 'Avec une clé : <code>LINGOSMASH_SERVER_KEY=...</code>, comme plus haut. Les mêmes traductions que depuis le serveur de modèle. Mise en place, configuration et fichier compose : {readme}.',
    },
  },
  download: {
    title: 'Téléchargement',
    lead: 'Décompressez l’archive et lancez l’application. Pas de programme d’installation. Inutile d’installer Java. Lors de la première traduction, LingoSmash vous demande si vous souhaitez télécharger le modèle. Ce téléchargement n’a lieu qu’une fois (5,1 Go pour ce modèle, de 1,3 à 7,3 Go pour les autres). Ensuite, LingoSmash se met à jour tout seul.',
    linux: 'x86-64 : Ubuntu 22.04, Debian 12, Fedora et d’autres.',
    windows: 'x64. <code>lingosmash.exe</code> pour la ligne de commande, <code>lingosmash-ui.exe</code> pour la fenêtre.',
    macos: 'Apple silicon, le GPU via Metal. Ouvrez <code>LingoSmash.app</code>.',
    all: 'Toutes les versions et leurs sommes de contrôle : {releases}.',
    releases: 'Versions sur GitHub',
  },
  start: {
    title: 'Premiers pas',
    lead: 'Ouvrez un terminal dans le dossier décompressé. Sous Windows, omettez <code>./</code>. Sous macOS, lancez <code>LingoSmash.app</code> pour ouvrir la fenêtre de l’application.',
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
  enterprise: {
    meta: {
      title: 'LingoSmash pour les entreprises',
      description: 'La traduction qui reste sur votre réseau : un seul serveur, le vôtre, traduit pour tous les ordinateurs, et vous réglez une seule fois le fonctionnement de LingoSmash sur chacun d’eux.',
    },
    hero: {
      title: 'La traduction qui reste sur votre réseau',
      lead: 'Vos équipes traduisent avec LingoSmash ; un seul serveur, le vôtre, fait le travail. Les textes vont sur ce serveur et nulle part ailleurs.',
      write: 'Écrivez-moi',
      how: 'Comment ça marche',
    },
    how: {
      title: 'Comment ça marche',
      steps: [
        '<strong>Installez un serveur.</strong> Un ordinateur équipé d’une carte graphique exécute le modèle dans le <code>llama-server</code> de llama.cpp. Devant lui, le serveur LingoSmash gère les clés d’API, limite le nombre de requêtes et fournit des contrôles d’état et des métriques. Les deux sont des logiciels libres.',
        '<strong>Installez l’application.</strong> Le même téléchargement que pour tout le monde, pour Windows, macOS et Linux. Pas de compte, aucune connexion à un service.',
        '<strong>Réglez-la une fois pour tous les ordinateurs.</strong> Avec Group Policy ou Intune sous Windows, un profil de configuration sous macOS, un fichier dans <code>/etc</code> sous Linux : l’adresse de votre serveur et ce que l’application a le droit de faire.',
      ],
      note: 'La fenêtre affiche ce que vous avez réglé, et les utilisateurs ne peuvent pas le modifier.',
    },
    settings: {
      title: 'Ce que vous pouvez régler',
      items: [
        {
          title: 'Votre serveur',
          text: 'Tous les ordinateurs traduisent avec lui.',
        },
        {
          title: 'Aucun modèle sur les ordinateurs',
          text: 'Rien ne s’exécute en local, et aucun fichier de 1,3 à 7,3 Go n’est téléchargé.',
        },
        {
          title: 'Aucun téléchargement de modèle',
          text: 'Un modèle déjà présent fonctionne ; aucun autre n’est téléchargé.',
        },
        {
          title: 'Les mises à jour à votre rythme',
          text: 'Aucune mise à jour, ou seulement la version que vous avez testée.',
        },
      ],
    },
    price: {
      title: 'Ce qui est gratuit, ce qui est payant',
      free: 'L’application et le serveur sont des logiciels libres sous licence GNU AGPL, pour une entreprise comme pour tout le monde : vous pouvez installer un serveur et y connecter chaque application à la main, sans rien payer.',
      paid: 'Le réglage de tous les ordinateurs à la fois, c’est LingoSmash Enterprise, la partie payante : un abonnement pour votre organisation. Sa licence est une simple ligne de texte sur votre serveur ; les ordinateurs n’en ont pas besoin. Son code source se trouve dans le même dépôt, et chacun peut le lire.',
      seller: 'L’abonnement est vendu par MoresApp s.r.o.',
      note: 'L’essai est une licence de trente jours.',
    },
    limits: {
      title: 'Ce qu’il ne fait pas',
      text: 'Dans LingoSmash, seul votre réglage s’applique. Il n’empêche personne d’utiliser un autre traducteur, et il ne surveille pas ce que les gens traduisent.',
    },
    contact: {
      title: 'Demandez un essai ou un prix',
      text: 'Écrivez-moi à {email} : combien d’ordinateurs, quels systèmes, et si vous avez un serveur avec une carte graphique. Je réponds moi-même.',
    },
  },
  footer: {
    runsOn: 'LingoSmash repose sur {llama} (MIT). Modèles : Hy-MT3 (Apache-2.0), TranslateGemma (Gemma Terms of Use).',
    licence: 'Logiciel libre sous licence {agpl}',
  },
};

export default fr;
