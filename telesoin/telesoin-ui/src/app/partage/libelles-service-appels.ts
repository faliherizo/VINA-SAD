/**
 * Libellés de `service-appels.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_APPELS = {
  'ecran.service-appels.appel-sans-image': 'Appel sans image',
  'ecran.service-appels.votre-camera-n-a-pas-pu-etre-activee-l-appel':
    "Votre caméra n'a pas pu être activée. L'appel continue en audio : vous entendez votre équipe et elle vous entend.",
  'ecran.service-appels.appel-impossible': 'Appel impossible',
  'ecran.service-appels.votre-correspondant-a-refuse-l-appel': "Votre correspondant a refusé l'appel.",
  'ecran.service-appels.l-appel-est-termine': "L'appel est terminé.",
  'ecran.service-appels.l-appel-n-a-pas-pu-etre-ouvert': "L'appel n'a pas pu être ouvert.",
  'ecran.service-appels.l-acces-au-microphone-a-ete-refuse-autorisez':
    "L'accès au microphone a été refusé. Autorisez-le dans la barre d'adresse du navigateur, à gauche, puis réessayez.",
  'ecran.service-appels.aucun-microphone-n-a-ete-detecte-branchez':
    "Aucun microphone n'a été détecté. Branchez un casque ou un microphone, puis réessayez.",
  'ecran.service-appels.votre-microphone-est-utilise-par-une-autre':
    'Votre microphone est utilisé par une autre application. Fermez-la, puis réessayez.',
  'ecran.service-appels.la-liaison-avec-le-serveur-d-appel-n-a-pas-pu':
    "La liaison avec le serveur d'appel n'a pas pu être établie. Réessayez dans un instant ; si cela persiste, prévenez votre équipe de soins.",
} as const;
