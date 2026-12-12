/**
 * Libellés de `echanges.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ECHANGES = {
  'ecran.echanges.rappels-de-prise-de-mesure': 'Rappels de prise de mesure',
  'ecran.echanges.rappels': 'Rappels',
  'ecran.echanges.en-retard': '{{rappelsEnRetard}} en retard',
  'ecran.echanges.aucune-mesure-attendue-dans-les-prochaines':
    'Aucune mesure attendue dans les prochaines heures.',
  'ecran.echanges.attendue': 'Attendue le',
  'ecran.echanges.prevue': 'Prévue le',
  'ecran.echanges.appel': 'Appel',
  'ecran.echanges.appel-audio-et-video': 'Appel audio et vidéo',
  'ecran.echanges.messagerie': 'Messagerie',
  'ecran.echanges.non-lu': '{{nonLus}} non lu(s)',
  'ecran.echanges.les-messages-restent-dans-la-plateforme-aucun':
    'Les messages restent dans la plateforme. Aucun contenu clinique ne part par courriel ni par message texte.',
  'ecran.echanges.la-liaison-instantanee-n-a-pas-pu-s-etablir':
    "La liaison instantanée n'a pas pu s'établir — votre réseau la bloque peut-être. Les messages continuent d'arriver, mais à l'ouverture de l'écran plutôt qu'aussitôt.",
  'ecran.echanges.les-mises-a-jour-en-direct-de-ce-dossier':
    "Les mises à jour en direct de ce dossier sont interrompues, car votre accès a changé. Les nouveaux messages ne s'afficheront plus d'eux-mêmes.",
  'ecran.echanges.aucun-message-pour-l-instant': "Aucun message pour l'instant.",
  'ecran.echanges.marquer-comme-lu': 'Marquer comme lu',
  'ecran.echanges.lu-par-l-autre-cote': 'Lu',
  'ecran.echanges.envoye-pas-encore-lu': 'Envoyé — pas encore lu',
  'ecran.echanges.message': '— message du {{envoyeA}}',
  'ecran.echanges.votre-habilitation-vous-permet-de-lire-ces':
    "Votre habilitation vous permet de lire ces échanges, non d'y écrire. La messagerie est réservée à l'équipe clinique, à l'usager et à ses proches autorisés.",
  'ecran.echanges.nouveau-message': 'Nouveau message',
  'ecran.echanges.un-message-envoye-ne-peut-etre-ni-modifie-ni':
    'Un message envoyé ne peut être ni modifié ni supprimé — il fait partie du dossier.',
  'ecran.echanges.envoyer-le-message': 'Envoyer le message',
  'ecran.echanges.message-non-transmis': 'Message non transmis',
} as const;
