/**
 * Libellés de `file-interpretation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_FILE_INTERPRETATION = {
  'ecran.file-interpretation.lectures-en-attente-de-revue': 'Lectures en attente de revue',
  'ecran.file-interpretation.chaque-lecture-attend-qu-une-personne':
    "Chaque lecture attend qu'une personne soignante la valide, la corrige ou l'écarte. Tant qu'elle ne l'est pas, elle ne fonde aucune décision et n'ouvre aucune tâche.",
  'ecran.file-interpretation.actualiser': 'Actualiser',
  'ecran.file-interpretation.aucune-lecture-en-attente': 'Aucune lecture en attente',
  'ecran.file-interpretation.toutes-les-lectures-produites-ont-ete-relues-c':
    "Toutes les lectures produites ont été relues. C'est l'état normal d'un service qui se sert de cette aide.",
  'ecran.file-interpretation.lecture-ancienne': '· lecture ancienne',
  'ecran.file-interpretation.ouvrir-le-dossier-pour-relire': 'Ouvrir le dossier pour relire',
  'ecran.file-interpretation.valider-sans-commentaire': 'Valider sans commentaire',
  'ecran.file-interpretation.redigee-par-donnee-s-lue':
    'Rédigée par {{signature}} · {{sourcesLues}} donnée(s) lue(s)',
  'ecran.file-interpretation.lecture-s-en-attente-de-revue': '{{file}} lecture(s) en attente de revue.',
  'ecran.file-interpretation.lecture-validee-elle-quitte-la-file': 'Lecture validée ; elle quitte la file.',
} as const;
