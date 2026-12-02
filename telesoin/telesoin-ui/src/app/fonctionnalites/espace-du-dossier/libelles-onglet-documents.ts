/**
 * Libellés de `onglet-documents.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ONGLET_DOCUMENTS = {
  'ecran.onglet-documents.documents': 'Documents',
  'ecran.onglet-documents.precision':
    "Les documents, photos et médias joints au dossier, et l'export complet du dossier selon vos droits.",
  'ecran.onglet-documents.export-du-dossier': 'Export du dossier',
  'ecran.onglet-documents.contenu-de-l-archive': 'L’archive réunit ce que vos droits permettent de lire au dossier :',
  'ecran.onglet-documents.contenu-document': 'un document PDF lisible, rubrique par rubrique;',
  'ecran.onglet-documents.contenu-structure': 'le contenu structuré de chaque rubrique, en JSON;',
  'ecran.onglet-documents.contenu-pieces': 'les pièces jointes, chacune selon ses propres droits;',
  'ecran.onglet-documents.contenu-manifeste': 'un manifeste des empreintes, qui nomme aussi les rubriques exclues faute de droit.',
  'ecran.onglet-documents.export-fhir-et-journal': 'Le format FHIR R4 livre plutôt le dossier en un Bundle de type document. Chaque export est consigné au journal des accès.',
} as const;
