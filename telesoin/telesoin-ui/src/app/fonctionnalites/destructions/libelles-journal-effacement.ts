/**
 * Libellés de `journal-effacement.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_JOURNAL_EFFACEMENT = {
  'ecran.journal-effacement.executee': 'Exécutée par',
  'ecran.journal-effacement.le-ligne-s-effacee-s-dans-table-s-journal':
    'le {{fin}} — {{lignesEffacees}} ligne(s) effacée(s) dans {{operations}} table(s). Journal conservé jusqu’au {{conserverJusquAu}} au moins.',
  'ecran.journal-effacement.journal-d-effacement': 'Journal d’effacement — {{intitule}}',
  'ecran.journal-effacement.tables-effacees': 'Tables effacées — {{intitule}}',
  'ecran.journal-effacement.table': 'Table',
  'ecran.journal-effacement.lignes-effacees': 'Lignes effacées',
  'ecran.journal-effacement.restantes': 'Restantes',
  'ecran.journal-effacement.empreinte-sha-256': 'Empreinte SHA-256',
  'ecran.journal-effacement.tables-conservees-et-pourquoi': 'Tables conservées, et pourquoi',
  'ecran.journal-effacement.aucune-table-de-la-portee-n-a-ete-conservee':
    'Aucune table de la portée n’a été conservée.',
} as const;
