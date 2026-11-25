/**
 * Libellés de `console-objets.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CONSOLE_OBJETS = {
  'ecran.console-objets.console-d-essai': "Console d'essai",
  'ecran.console-objets.eprouver-un-appareil-sans-toucher-au-dossier':
    "Éprouver un appareil sans toucher au dossier de personne : la charge passe par le décodeur de production, et rien n'est enregistré. La mise en service vient après, si la mesure ressort juste. Le chemin technique complet est décrit dans",
  'ecran.console-objets.connecter-un-appareil': 'Connecter un appareil',
  'ecran.console-objets.1-choisir-le-modele-a-eprouver': '1 · Choisir le modèle à éprouver',
  'ecran.console-objets.modele': 'Modèle',
  'ecran.console-objets.choisir': 'Choisir…',
  'ecran.console-objets.protocole': 'Protocole',
  'ecran.console-objets.format-de-trame': 'Format de trame',
  'ecran.console-objets.passerelle': 'Passerelle',
  'ecran.console-objets.requise': 'Requise',
  'ecran.console-objets.non-requise': 'Non requise',
  'ecran.console-objets.mesures-attendues': 'Mesures attendues',
  'ecran.console-objets.2-emettre-une-trame-et-lire':
    '2 · Émettre une trame et lire ce que la plateforme comprend',
  'ecran.console-objets.valeur-a-simuler': 'Valeur à simuler',
  'ecran.console-objets.emettre-une-trame-simulee': 'Émettre une trame simulée',
  'ecran.console-objets.soumettre-une-charge-relevee-sur-le-terrain':
    'Soumettre une charge relevée sur le terrain',
  'ecran.console-objets.celle-qu-un-fabricant-a-fournie-ou-qu-on':
    "Celle qu'un fabricant a fournie, ou qu'on a captée d'un appareil réel. C'est le même décodeur qui la lit — un banc indulgent ne rassurerait que sur lui-même.",
  'ecran.console-objets.charge-hexadecimale': 'Charge hexadécimale',
  'ecran.console-objets.015e004800ea0708150e1835': '015E004800EA0708150E1835',
  'ecran.console-objets.decoder-cette-charge': 'Décoder cette charge',
  'ecran.console-objets.trame-emise': 'Trame émise',
  'ecran.console-objets.trame-comprise': 'Trame comprise.',
  'ecran.console-objets.decodee-comme': 'Décodée comme « {{libelleFormat}} ».',
  'ecran.console-objets.mesures-extraites-de-la-trame': 'Mesures extraites de la trame',
  'ecran.console-objets.mesure': 'Mesure',
  'ecran.console-objets.valeur': 'Valeur',
  'ecran.console-objets.code-loinc': 'Code LOINC',
  'ecran.console-objets.heure-de-prise': 'Heure de prise',
  'ecran.console-objets.trame-non-comprise': 'Trame non comprise.',
  'ecran.console-objets.rien-n-a-ete-enregistre-verifiez-que-le-modele':
    "Rien n'a été enregistré. Vérifiez que le modèle choisi correspond à l'appareil : c'est lui qui décide du décodeur, et deux modèles d'un même fabricant ne parlent pas toujours le même format.",
  'ecran.console-objets.3-mettre-l-appareil-en-service': "3 · Mettre l'appareil en service",
  'ecran.console-objets.eprouver-un-appareil-et-le-mettre-en-service':
    "Éprouver un appareil et le mettre en service sont deux gestes distincts : le premier ne touche à rien, le second engage l'inventaire. Votre habilitation ouvre le banc d'essai, non la gestion du parc — la mise en service revient à qui gère le parc.",
  'ecran.console-objets.eprouvez-d-abord-une-trame-entrer-au-parc':
    "Éprouvez d'abord une trame. Entrer au parc un appareil dont on n'a pas vu la mesure ressortir revient à le tenir pour bon sans l'avoir vérifié — et le défaut se découvrirait au domicile de quelqu'un.",
  'ecran.console-objets.l-appareil-entre-a-l-inventaire-et-devient':
    "L'appareil entre à l'inventaire et devient disponible pour un appairage. C'est l'appairage, posé plus tard, qui le rattachera à une personne — jamais l'appareil lui-même.",
  'ecran.console-objets.numero-de-serie': 'Numéro de série',
  'ecran.console-objets.oxy-2026-0042': 'OXY-2026-0042',
  'ecran.console-objets.entrer-au-parc': 'Entrer au parc',
  'ecran.console-objets.pret-a-etre-apparie': 'Prêt à être apparié.',
  'ecran.console-objets.l-appairage-a-une-personne-suivie-se-pose':
    "L'appairage à une personne suivie se pose à l'écran",
  'ecran.console-objets.objets-connectes': 'Objets connectés',
  'ecran.console-objets.trame-comprise-mesure-s-extraite': 'Trame comprise : {{lectures}} mesure(s) extraite(s).',
  'ecran.console-objets.trame-non-comprise-2': 'Trame non comprise. {{motifDEchec}}',
} as const;
