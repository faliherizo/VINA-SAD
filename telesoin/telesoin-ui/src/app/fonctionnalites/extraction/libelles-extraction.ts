/**
 * Libellés de `extraction.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_EXTRACTION = {
  'ecran.extraction.extraction-des-donnees-d-evaluation': "Extraction des données d'évaluation",
  'ecran.extraction.format-ouvert-colonnes-documentees':
    "Format ouvert, colonnes documentées, identifiants pseudonymisés de façon stable d'une extraction à l'autre.",
  'ecran.extraction.periode-d-extraction': "Période d'extraction",
  'ecran.extraction.debut': 'Début',
  'ecran.extraction.fin': 'Fin',
  'ecran.extraction.la-periode-doit-etre-renseignee-ordonnee':
    'La période doit être renseignée, ordonnée, et ne pas dépasser quinze mois.',
  'ecran.extraction.dictionnaire-indisponible': 'Dictionnaire indisponible',
  'ecran.extraction.l-extraction-est-reservee-aux-profils': "L'extraction est réservée aux profils d'évaluation.",
  'ecran.extraction.jeux-de-donnees-disponibles': 'Jeux de données disponibles',
  'ecran.extraction.format': 'Format',
  'ecran.extraction.extraction': 'Extraction…',
  'ecran.extraction.extraire': 'Extraire',
  'ecran.extraction.colonnes-documentees': '{{colonnes}} colonnes documentées',
  'ecran.extraction.colonnes-du-jeu': 'Colonnes du jeu {{jeu}}',
  'ecran.extraction.colonne': 'Colonne',
  'ecran.extraction.type': 'Type',
  'ecran.extraction.description': 'Description',
} as const;
