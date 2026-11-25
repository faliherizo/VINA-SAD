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
  'ecran.journal.temoins-externes':
    "Témoins externes",
  'ecran.journal.temoins-explication':
    "Chaque heure, la tête de la chaîne et l'ancre de la dernière épuration sont déposées dans un coffre externe à verrou de conformité, que nul compte de la plateforme ne peut modifier ni effacer. La confrontation trahit une chaîne réécrite ou tronquée, même recalculée.",
  'ecran.journal.confronter-aux-temoins':
    "Confronter aux témoins",
  'ecran.journal.confrontation-en-cours':
    "Confrontation aux témoins en cours…",
  'ecran.journal.temoins-non-configure':
    "Aucun coffre des témoins n'est configuré dans cet environnement : le journal n'est pas attesté hors de la plateforme.",
  'ecran.journal.temoins-injoignable':
    "Le coffre des témoins ne répond pas : rien n'est prouvé. Réessayez, ou signalez-le à l'exploitation.",
  'ecran.journal.temoins-aucun':
    "Aucun témoin n'a encore été déposé pour ce journal.",
  'ecran.journal.temoins-concordants':
    "Concordants",
  'ecran.journal.temoins-concordants-detail':
    "{{tete}} témoin(s) de tête et {{epuration}} d’épuration, jusqu’au rang {{rang}} : le journal concorde avec chacun.",
  'ecran.journal.temoins-discordants':
    "Discordants",
  'ecran.journal.temoins-ecart':
    "Rang {{rang}} : {{libelle}}",
  'ecran.journal.temoins-signaler':
    "Signalez-le sans délai au responsable de la sécurité.",
  'ecran.journal.temoins-indisponible':
    "La confrontation n'a pas pu être faite.",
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
