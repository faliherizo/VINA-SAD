/**
 * Libellés de `service-export-du-dossier.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_EXPORT_DU_DOSSIER = {
  'ecran.service-export-du-dossier.archive-zip-pdf-lisible-json-manifeste':
    'Archive ZIP (PDF lisible, JSON, manifeste)',
  'ecran.service-export-du-dossier.fhir-r4-json': 'FHIR R4 (JSON)',
  'ecran.service-export-du-dossier.l-export-du-dossier-a-echoue-reessayez-si':
    "L'export du dossier a échoué. Réessayez; si l'échec persiste, signalez-le au soutien.",
  'ecran.service-export-du-dossier.le-service-est-injoignable-verifiez-votre':
    'Le service est injoignable. Vérifiez votre connexion, puis réessayez.',
  'ecran.service-export-du-dossier.vous-n-avez-pas-la-permission-d-exporter':
    "Vous n'avez pas la permission d'exporter ce dossier, ou cet usager n'est pas suivi par vos équipes. Adressez-vous à l'administration de votre établissement.",
  'ecran.service-export-du-dossier.cet-usager-est-introuvable-dans-votre':
    'Cet usager est introuvable dans votre établissement.',
} as const;
