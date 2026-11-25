/**
 * Libellés de `journal.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_JOURNAL = {
  'ecran.journal.journal-des-acces': 'Journal des accès',
  'ecran.journal.chaque-acte-journalise-de-l-etablissement':
    "Chaque acte journalisé de l'établissement : sa date, son auteur, le dossier visé et son issue. Consulter ce journal y laisse aussi une trace.",
  'ecran.journal.periode': 'Période',
  'ecran.journal.du': 'Du',
  'ecran.journal.au-inclus': 'Au (inclus)',
  'ecran.journal.afficher': 'Afficher',
  'ecran.journal.export-en-cours': 'Export en cours…',
  'ecran.journal.exporter-la-periode-csv': 'Exporter la période (CSV)',
  'ecran.journal.sans-date-les-sept-derniers-jours-au-plus-400':
    "Sans date : les sept derniers jours. Au plus 400 jours par consultation. L'export reprend exactement la période affichée, à remettre à l'organisme sur demande; il est lui-même journalisé.",
  'ecran.journal.integrite-du-journal': 'Intégrité du journal',
  'ecran.journal.verification-de-la-chaine-d-empreintes': "Vérification de la chaîne d'empreintes en cours…",
  'ecran.journal.la-verification-n-a-pas-pu-etre-faite':
    "La vérification n'a pas pu être faite. Réessayez dans un moment.",
  'ecran.journal.verifiee': 'Vérifiée',
  'ecran.journal.entree-s-scellee-s-verifiee-s-aucune-n-a-ete':
    "{{entreesVerifiees}} entrée(s) scellée(s) vérifiée(s) : aucune n'a été modifiée, retirée ni intercalée.",
  'ecran.journal.rompue': 'Rompue',
  'ecran.journal.du-2': ', du {{survenuA}}',
  'ecran.journal.rompue-a-l-entree-n-les-entree':
    "Rompue à l'entrée n° {{rang}}{{survenuA}}. {{libelleMotif}} Les {{entreesVerifiees}} entrée(s) qui la précèdent sont intactes. Signalez-le au responsable de la sécurité.",
  'ecran.journal.entree-s-anterieure-s-au-scellement-presentes':
    '{{entreesAnterieures}} entrée(s) antérieure(s) au scellement : présentes et exportables, mais non vérifiables.',
  'ecran.journal.empreinte-de-tete-a-noter-hors':
    "Empreinte de tête, à noter hors de la plateforme pour attester l'état du journal à cette date :",
  'ecran.journal.verifier-de-nouveau': 'Vérifier de nouveau',
  'ecran.journal.actes': 'Actes',
  'ecran.journal.aucun-acte-sur-cette-periode': 'Aucun acte sur cette période.',
  'ecran.journal.actes-journalises-page': 'Actes journalisés, page {{numeroPage}}',
  'ecran.journal.date': 'Date',
  'ecran.journal.auteur': 'Auteur',
  'ecran.journal.acte': 'Acte',
  'ecran.journal.dossier': 'Dossier',
  'ecran.journal.issue': 'Issue',
  'ecran.journal.plateforme': 'Plateforme',
  'ecran.journal.accorde': 'Accordé',
  'ecran.journal.refuse': 'Refusé',
  'ecran.journal.plateforme-acte-de-l-exploitation':
    "« Plateforme » : acte de l'exploitation de la plateforme sur cet établissement.",
  'ecran.journal.pages-du-journal': 'Pages du journal',
  'ecran.journal.page-precedente': 'Page précédente',
  'ecran.journal.page-acte': 'Page {{numeroPage}} — {{total}} acte(s)',
  'ecran.journal.page-suivante': 'Page suivante',
  'ecran.journal.journal-exporte': 'Journal exporté : {{nomDuFichier}}.',
  'ecran.journal.journal-exporte-2': 'Journal exporté.',
  'ecran.journal.le-fichier-reprend-la-periode-choisie-l-export':
    "Le fichier reprend la période choisie; l'export figure lui-même au journal.",
  'ecran.journal.acte-s-journalise-s-sur-la-periode': '{{total}} acte(s) journalisé(s) sur la période.',
} as const;
