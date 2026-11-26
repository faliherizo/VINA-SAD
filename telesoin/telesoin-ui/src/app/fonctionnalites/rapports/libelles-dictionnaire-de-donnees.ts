/**
 * Libellés de `dictionnaire-de-donnees.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_DICTIONNAIRE_DE_DONNEES = {
  'ecran.dictionnaire-de-donnees.dictionnaire-de-donnees': 'Dictionnaire de données',
  'ecran.dictionnaire-de-donnees.chaque-table-des-donnees-de-l-etablissement':
    "Chaque table des données de l'établissement, ses colonnes et ce qu'elles signifient — le même dictionnaire que celui remis avec l'export complet. Il ne contient aucune donnée.",
  'ecran.dictionnaire-de-donnees.telecharger-le-dictionnaire-csv': 'Télécharger le dictionnaire (CSV)',
  'ecran.dictionnaire-de-donnees.tables': 'Tables ({{tables}} sur {{tables2}})',
  'ecran.dictionnaire-de-donnees.version-du-schema': 'Version du schéma : {{versionDuSchema}}',
  'ecran.dictionnaire-de-donnees.chercher-une-table-une-colonne-ou-un-mot':
    'Chercher une table, une colonne ou un mot',
  'ecran.dictionnaire-de-donnees.tables-decrites': 'Tables décrites',
  'ecran.dictionnaire-de-donnees.sans-description': 'Sans description',
  'ecran.dictionnaire-de-donnees.fichier-portee-colonne':
    'Fichier {{fichier}} · portée : {{portee}} · {{colonnes}} colonne(s)',
  'ecran.dictionnaire-de-donnees.obligatoire': ', obligatoire',
  'ecran.dictionnaire-de-donnees.aucune-table-ne-correspond': 'Aucune table ne correspond à « {{terme}} ».',
  'ecran.dictionnaire-de-donnees.ce-que-l-export-laisse': "Ce que l'export laisse",
  'ecran.dictionnaire-de-donnees.dictionnaire-indisponible': 'Dictionnaire indisponible',
  'ecran.dictionnaire-de-donnees.le-dictionnaire-n-a-pas-pu-etre-lu': "Le dictionnaire n'a pas pu être lu.",
  'ecran.dictionnaire-de-donnees.table-s-correspondent': '{{tables}} table(s) correspondent.',
  'ecran.dictionnaire-de-donnees.portee.etablissement': 'établissement',
  'ecran.dictionnaire-de-donnees.portee.commune': 'commune',
  'ecran.dictionnaire-de-donnees.portee.etablissement-ou-commune': 'établissement ou commune',
  'ecran.dictionnaire-de-donnees.portee.vue-analytique-pseudonymisee': 'vue analytique pseudonymisée',
  'ecran.dictionnaire-de-donnees.type.texte': 'texte',
  'ecran.dictionnaire-de-donnees.type.nombre': 'nombre',
  'ecran.dictionnaire-de-donnees.type.date': 'date',
  'ecran.dictionnaire-de-donnees.type.instant-utc': 'instant (UTC)',
  'ecran.dictionnaire-de-donnees.type.booleen': 'booléen',
  'ecran.dictionnaire-de-donnees.descriptions-en-francais':
    "Les descriptions des tables et des colonnes, et les motifs de ce que l'export laisse, sont rédigés en français : ce sont les commentaires de la base, remis tels quels avec l'export.",
} as const;
