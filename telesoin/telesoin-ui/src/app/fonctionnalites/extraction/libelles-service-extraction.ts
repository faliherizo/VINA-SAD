/**
 * Libellés de `service-extraction.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_EXTRACTION = {
  'ecran.service-extraction.jeu-extrait': 'Jeu « {{nomDuJeu}} » extrait.',
  'ecran.service-extraction.les-identifiants-d-usagers-y':
    "Les identifiants d'usagers y sont pseudonymisés de façon stable entre extractions.",
} as const;
