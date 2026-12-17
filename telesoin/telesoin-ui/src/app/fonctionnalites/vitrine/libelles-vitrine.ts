/**
 * Libellés de `vitrine.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_VITRINE = {
  'ecran.vitrine.vt': 'VT',
  'ecran.vitrine.vina-telesoin': 'VINA TÉLÉSOIN',
  'ecran.vitrine.soins-virtuels-a-domicile': 'Soins virtuels à domicile',
  'ecran.vitrine.sections-de-la-page': 'Sections de la page',
  'ecran.vitrine.menu': 'Menu',
  'ecran.vitrine.le-produit': 'Le produit',
  'ecran.vitrine.demonstration': 'Démonstration',
  'ecran.vitrine.pour': 'Pour qui',
  'ecran.vitrine.confiance': 'Confiance',
  'ecran.vitrine.ouvrir-l-application': "Ouvrir l'application",
  'ecran.vitrine.se-connecter': 'Se connecter',
  'ecran.vitrine.telesurveillance-et-soins-virtuels': 'Télésurveillance et soins virtuels',
  'ecran.vitrine.suivre-quelqu-un-chez-lui-sans-lui-demander':
    "Suivre quelqu'un chez lui, sans lui demander de devenir informaticien.",
  'ecran.vitrine.les-mesures-arrivent-seules-depuis-ses':
    "Les mesures arrivent seules depuis ses appareils. L'équipe voit ce qui change, et seulement ce qui change. La personne, elle, voit une chose à faire à la fois.",
  'ecran.vitrine.voir-la-demonstration': 'Voir la démonstration',
  'ecran.vitrine.essayer': 'Essayer',
  'ecran.vitrine.ce-que-fait-le-produit': 'Ce que fait le produit',
  'ecran.vitrine.un-suivi-a-domicile-tient-a-trois-choses':
    "Un suivi à domicile tient à trois choses : que les mesures arrivent, que l'écart se voie, et que la conversation reste possible. Le reste est du confort.",
  'ecran.vitrine.la-demonstration': 'La démonstration',
  'ecran.vitrine.demonstration-sur-donnees-d-essai': "Démonstration sur données d'essai",
  'ecran.vitrine.chaque-video-est-l-enregistrement-d-un-cas':
    "Chaque vidéo est l'enregistrement d'un cas d'essai automatisé des exigences fonctionnelles, joué dans le navigateur contre l'interface du produit : les valeurs saisies et les réponses du serveur viennent des fichiers de données de la campagne d'essais. Les vidéos sont muettes, à vitesse réelle, sans montage ni texte dans l'image ; ce que chacune montre est écrit à côté d'elle.",
  'ecran.vitrine.chargement-de-la-demonstration': 'Chargement de la démonstration…',
  'ecran.vitrine.aucune-video-n-est-disponible': "Aucune vidéo n'est disponible sur cet environnement.",
  'ecran.vitrine.elles-sont-produites-par-la-campagne':
    "Les vidéos sont produites par la campagne d'essais des exigences fonctionnelles, puis publiées avec l'interface. La liste des critères paraîtra ici avec elles.",
  'ecran.vitrine.bilan-des-videos':
    '{{reussis}} cas filmés et réussis sur {{applicables}} cas applicables, pour {{criteres}} critères fonctionnels (sections 1 à 12) ; {{nonApplicables}} cas non applicables, listés avec leur motif.',
  'ecran.vitrine.cas-en-echec-exclus':
    "{{echoues}} cas en échec à l'enregistrement : leur vidéo est exclue, et ils sont signalés sous leur critère.",
  'ecran.vitrine.le-film-complet': 'Le film complet',
  'ecran.vitrine.duree': 'Durée : {{duree}}',
  'ecran.vitrine.ce-que-montre-le-film':
    "Ce que montre le film : les {{criteres}} critères filmés, dans l'ordre des sections 1 à 12, chacun par ses cas d'essai réussis mis bout à bout. Chaque cas ouvre une session au profil qu'il éprouve, se rend à l'écran visé, y saisit ses données d'essai et constate ce que l'écran affiche, refus compris. La liste ci-dessous décrit chaque passage, critère par critère.",
  'ecran.vitrine.ce-que-montre-le-film-par-profil':
    "Ce que montre le film : une démonstration en {{actes}} actes, un par profil d'utilisateur, en {{chapitres}} diapositives. Chaque diapositive s'ouvre sur le titre de l'exigence montrée; le profil s'y sert de l'application comme au quotidien, à vitesse réelle, et la voix dit chaque geste au moment où il se fait. La liste ci-dessous donne, acte par acte, le moment où commence chaque diapositive et ce qu'elle montre.",
  'ecran.vitrine.acte-du-film': '{{debut}} — {{titre}} ({{chapitres}} diapositives)',
  'ecran.vitrine.chapitre-du-film': '{{debut}} · {{criteres}} — {{titre}}',
  'ecran.vitrine.les-criteres-section-par-section': 'Les critères, section par section',
  'ecran.vitrine.section-numero': 'Section {{numero}}',
  'ecran.vitrine.conforme': 'Conforme',
  'ecran.vitrine.partiel': 'Partiel',
  'ecran.vitrine.sans-video': 'Sans vidéo',
  'ecran.vitrine.ce-que-montre-la-video': "Ce que montre la vidéo, cas par cas et dans l'ordre :",
  'ecran.vitrine.video-du-cas': 'Vidéo du cas {{id}} seul ({{duree}})',
  'ecran.vitrine.aucune-video-pour-ce-critere':
    "Aucune vidéo pour ce critère : aucun de ses cas n'a été filmé avec succès.",
  'ecran.vitrine.cas-sans-video': 'Cas sans vidéo :',
  'ecran.vitrine.resultat-non-applicable': 'Non applicable :',
  'ecran.vitrine.resultat-echoue': "En échec à l'enregistrement : vidéo exclue.",
  'ecran.vitrine.resultat-non-filme': 'Pas encore filmé.',
  'ecran.vitrine.votre-navigateur-ne-peut-pas-lire-cette-video': 'Votre navigateur ne peut pas lire cette vidéo.',
  'ecran.vitrine.la-telecharger': 'La télécharger',
  'ecran.vitrine.cinq-metiers-cinq-ecrans-differents-personne':
    "Cinq métiers, cinq écrans différents. Personne ne voit l'application d'un autre — et personne ne se voit proposer une action qui lui sera refusée.",
  'ecran.vitrine.ce-qui-fonde-la-confiance': 'Ce qui fonde la confiance',
  'ecran.vitrine.l-environnement-de-demonstration-porte':
    "L'environnement de démonstration porte un compte par métier. Les identifiants sont proposés sur l'écran de connexion.",
  'ecran.vitrine.vina-it-solution-soins-virtuels':
    'VINA IT Solution — soins virtuels et télésurveillance en soutien à domicile.',
  'ecran.vitrine.les-mesures-arrivent-seules': 'Les mesures arrivent seules',
  'ecran.vitrine.balance-oxymetre-tensiometre-glucometre':
    "Balance, oxymètre, tensiomètre, glucomètre : l'appareil transmet, la mesure se range au dossier. La personne n'a rien à recopier, et rien à ouvrir.",
  'ecran.vitrine.seul-l-ecart-remonte': "Seul l'écart remonte",
  'ecran.vitrine.les-seuils-sont-propres-a-chacun-une-alerte':
    "Les seuils sont propres à chacun. Une alerte affiche la valeur et le seuil qui s'appliquait ce jour-là — sans quoi on relit un chiffre sans savoir ce qu'on attendait.",
  'ecran.vitrine.le-silence-est-un-signal': 'Le silence est un signal',
  'ecran.vitrine.la-personne-dont-on-n-entend-plus-parler':
    "La personne dont on n'entend plus parler ne déclenche rien, précisément parce qu'elle ne transmet plus. La cohorte la montre quand même.",
  'ecran.vitrine.des-questions-qui-s-adaptent': 'Des questions qui s’adaptent',
  'ecran.vitrine.la-relance-n-apparait-que-si-la-reponse':
    "La relance n'apparaît que si la réponse l'appelle. Poser vingt questions identiques à tout le monde est le meilleur moyen qu'aucune ne soit remplie.",
  'ecran.vitrine.un-appel-quand-il-faut': 'Un appel, quand il faut',
  'ecran.vitrine.audio-ou-video-entre-l-equipe-la-personne':
    "Audio ou vidéo, entre l'équipe, la personne et ses proches. Aucun appel n'est jamais enregistré : ce n'est pas un réglage, c'est une propriété du produit.",
  'ecran.vitrine.le-reseau-peut-manquer': 'Le réseau peut manquer',
  'ecran.vitrine.une-mesure-prise-sans-couverture-est-gardee':
    'Une mesure prise sans couverture est gardée sur le téléphone et repart plus tard, avec son heure réelle de prise. Sinon un relevé du mardi compterait pour le jeudi.',
  'ecran.vitrine.un-mot-de-passe-ne-suffit-pas': 'Un mot de passe ne suffit pas',
  'ecran.vitrine.un-code-a-six-chiffres-s-ajoute-au-mot':
    "Un code à six chiffres s'ajoute au mot de passe, lu sur le téléphone, sans réseau. Chacun l'inscrit pour lui-même ; une administration ne peut que le retirer, et ce geste est journalisé.",
  'ecran.vitrine.un-guide-qui-refuse-de-deviner': 'Un guide qui refuse de deviner',
  'ecran.vitrine.une-question-sur-l-application-recoit':
    "Une question sur l'application reçoit une réponse tirée du mode d'emploi, avec sa source. Une question de soin reçoit un refus : un mode d’emploi ne donne pas d’avis clinique.",
  'ecran.vitrine.le-modele-reste-dans-le-parc': 'Le modèle reste dans le parc',
  'ecran.vitrine.l-aide-a-l-interpretation-tourne-par-defaut':
    "L'aide à l'interprétation tourne par défaut sur un modèle local : rien ne sort de l'établissement. Un modèle distant se configure, et chaque personne peut encore le refuser pour elle.",
  'ecran.vitrine.la-personne-suivie': 'La personne suivie',
  'ecran.vitrine.qu-est-ce-que-j-ai-a-faire-aujourd-hui': "Qu'est-ce que j'ai à faire aujourd'hui ?",
  'ecran.vitrine.une-action-a-la-fois-en-gros-caracteres-ni':
    "Une action à la fois, en gros caractères. Ni alerte, ni seuil, ni courbe : rien qui inquiète sans l'expliquer.",
  'ecran.vitrine.le-proche-aidant': 'Le proche aidant',
  'ecran.vitrine.est-ce-que-tout-va-bien-chez-elle': 'Est-ce que tout va bien chez elle ?',
  'ecran.vitrine.il-voit-ce-qu-elle-a-autorise-et-rien-de-plus':
    "Il voit ce qu'elle a autorisé, et rien de plus. Elle peut le retirer elle-même, à tout moment.",
  'ecran.vitrine.qui-dois-je-rappeler-d-abord': "Qui dois-je rappeler d'abord ?",
  'ecran.vitrine.sa-file-du-jour-ordonnee-par-ce-qui-presse':
    "Sa file du jour, ordonnée par ce qui presse. Le dossier complet est à un clic, l'intervention se documente sur place.",
  'ecran.vitrine.le-pilote-clinique': 'Le pilote clinique',
  'ecran.vitrine.est-ce-que-ce-protocole-fonctionne': 'Est-ce que ce protocole fonctionne ?',
  'ecran.vitrine.il-regle-les-parametres-suivis-les-seuils':
    'Il règle les paramètres suivis, les seuils, les questionnaires, et lit ce que la plateforme sert réellement à faire.',
  'ecran.vitrine.le-magasinier': 'Le magasinier',
  'ecran.vitrine.ou-est-cet-appareil-et-depuis-quand': 'Où est cet appareil, et depuis quand ?',
  'ecran.vitrine.l-inventaire-les-attributions-la-desinfection':
    "L'inventaire, les attributions, la désinfection. Un appareil ne revient jamais du domicile au stock sans passer par là.",
  'ecran.vitrine.chaque-etablissement-est-chez-lui': 'Chaque établissement est chez lui',
  'ecran.vitrine.les-donnees-d-un-etablissement-ne-sortent-pas':
    "Les données d'un établissement ne sortent pas du sien. L'appartenance vient du compte, jamais de la requête : personne ne choisit son établissement en se connectant.",
  'ecran.vitrine.c-est-la-personne-qui-decide': "C'est la personne qui décide",
  'ecran.vitrine.elle-voit-qui-accede-a-son-dossier':
    'Elle voit qui accède à son dossier et le retire elle-même, avec un motif consigné. Le retrait prend effet à la requête suivante.',
  'ecran.vitrine.rien-ne-disparait-en-silence': 'Rien ne disparaît en silence',
  'ecran.vitrine.une-note-d-intervention-ne-s-efface-pas':
    "Une note d'intervention ne s'efface pas : une correction est une nouvelle ligne qui désigne la précédente. Ce qui était su au moment de la décision reste lisible.",
  'ecran.vitrine.le-produit-est-eprouve-pas-seulement-ecrit': 'Le produit est éprouvé, pas seulement écrit',
  'ecran.vitrine.mille-soixante-seize-essais-automatises-dont':
    "Mille soixante-seize essais automatisés, dont l'accessibilité de chaque écran, sa mise en page à quatre largeurs, et un balayage qui vérifie que rien n’est proposé qui serait refusé.",
} as const;
