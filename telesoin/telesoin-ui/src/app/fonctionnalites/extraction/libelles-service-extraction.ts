/**
 * Libellés de `service-extraction.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_EXTRACTION = {
  'ecran.service-extraction.jeu-extrait': 'Jeu « {{nomDuJeu}} » extrait.',
  'ecran.service-extraction.les-identifiants-d-usagers-y':
    "Les identifiants d'usagers y sont pseudonymisés de façon stable entre extractions.",
  'ecran.service-extraction.csv-se-recharge-dans-n-importe-quel-outil':
    'CSV — se recharge dans n’importe quel outil',
  'ecran.service-extraction.classeur-porte-ses-types-sans-surprise':
    'Classeur — porte ses types, sans surprise de tableur',
  'ecran.service-extraction.json-se-consomme-par-programme': 'JSON — se consomme par programme',
  'ecran.service-extraction.pdf-piece-a-deposer-non-a-analyser': 'PDF — pièce à déposer, non à analyser',
} as const;
