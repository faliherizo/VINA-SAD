/**
 * Libellés de `type-de-suivi.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_TYPE_DE_SUIVI = {
  'ecran.type-de-suivi.titre': 'Type de suivi : court ou long terme',
  'ecran.type-de-suivi.precision':
    'La fin prévue le déduit : trois mois au plus, court terme; au-delà ou sans fin prévue, long terme. Imposer un autre type demande un motif.',
  'ecran.type-de-suivi.en-vigueur': 'Type en vigueur : {{type}}',
  'ecran.type-de-suivi.par-defaut': 'aucun type déclaré, le suivi compte au long terme',
  'ecran.type-de-suivi.fin-prevue-le': 'Fin prévue le {{finPrevue}}',
  'ecran.type-de-suivi.court-terme': 'Court terme',
  'ecran.type-de-suivi.long-terme': 'Long terme',
  'ecran.type-de-suivi.fin-prevue': 'Fin prévue (facultatif)',
  'ecran.type-de-suivi.type': 'Type imposé',
  'ecran.type-de-suivi.deduit': 'Déduit de la fin prévue',
  'ecran.type-de-suivi.motif': 'Motif (obligatoire si le type change ou contredit la fin prévue)',
  'ecran.type-de-suivi.declarer': 'Déclarer',
  'ecran.type-de-suivi.declare': 'Type de suivi déclaré',
  'ecran.type-de-suivi.declare-detail': 'Le suivi compte désormais au {{type}}.',
  'ecran.type-de-suivi.historique': 'Déclarations',
  'ecran.type-de-suivi.legende-historique': 'Déclarations du type de suivi, de la première à la dernière',
  'ecran.type-de-suivi.decidee-le': 'Décidée le',
  'ecran.type-de-suivi.auteur': 'Par',
  'ecran.type-de-suivi.indisponible': 'Aucun épisode de suivi ouvert : le type se déclare sur un suivi en cours.',
} as const;
