/**
 * Libellés de `export-du-dossier.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_EXPORT_DU_DOSSIER = {
  'ecran.export-du-dossier.format-de-l-export': "Format de l'export",
  'ecran.export-du-dossier.export-en-cours': 'Export en cours…',
  'ecran.export-du-dossier.exporter-le-dossier': 'Exporter le dossier',
  'ecran.export-du-dossier.l-export-du-dossier-a-echoue': "L'export du dossier a échoué : {{raison}}",
  'ecran.export-du-dossier.non-transmise': 'non transmise',
  'ecran.export-du-dossier.dossier-exporte-empreinte-sha-256-du-fichier':
    'Dossier exporté : {{archive}}. Empreinte SHA-256 du fichier : {{empreinte}}.',
  'ecran.export-du-dossier.le-fichier-n-a-pas-pu-etre-enregistre': "le fichier n'a pas pu être enregistré.",
} as const;
