/**
 * Libellés de `pieces-deposees.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PIECES_DEPOSEES = {
  'ecran.pieces-deposees.pieces-deposees-par-le-partenaire': 'Pièces déposées par le partenaire',
  'ecran.pieces-deposees.deposee': '— {{nomDuFichier}} · {{taille}} · déposée le {{slice}} ({{etat}}',
  'ecran.pieces-deposees.telecharger-la-piece-deposee': 'Télécharger la pièce déposée {{un}}',
  'ecran.pieces-deposees.telecharger': 'Télécharger',
  'ecran.pieces-deposees.accepter-la-piece-deposee': 'Accepter la pièce déposée {{un}}',
  'ecran.pieces-deposees.accepter': 'Accepter',
  'ecran.pieces-deposees.refuser-la-piece-deposee': 'Refuser la pièce déposée {{un}}',
  'ecran.pieces-deposees.refuser': 'Refuser',
  'ecran.pieces-deposees.cette-piece-n-a-pas-ete-analysee':
    "Cette pièce n'a pas été analysée par un antivirus : son acceptation sera consignée avec cet état.",
  'ecran.pieces-deposees.categorie-au-dossier': 'Catégorie au dossier',
  'ecran.pieces-deposees.choisir-une-categorie': 'Choisir une catégorie',
  'ecran.pieces-deposees.verser-au-dossier': 'Verser au dossier',
  'ecran.pieces-deposees.motif-du-refus': 'Motif du refus',
  'ecran.pieces-deposees.refuser-la-piece': 'Refuser la pièce',
  'ecran.pieces-deposees.aucune-piece-deposee-par-le-partenaire': 'Aucune pièce déposée par le partenaire.',
  'ecran.pieces-deposees.titre-de-la-piece': 'Titre de la pièce',
  'ecran.pieces-deposees.fichier-a-deposer': 'Fichier à déposer',
  'ecran.pieces-deposees.pdf-jpeg-ou-png-8-mo-au-plus-la-piece-attend':
    "PDF, JPEG ou PNG; 8 Mo au plus. La pièce attend en quarantaine que l'établissement l'accepte.",
  'ecran.pieces-deposees.deposer-la-piece': 'Déposer la pièce',
  'ecran.pieces-deposees.ko': '{{max}} Ko',
  'ecran.pieces-deposees.mo': '{{octets}} Mo',
  'ecran.pieces-deposees.piece-deposee': 'Pièce déposée',
  'ecran.pieces-deposees.attend-que-l-etablissement-l-accepte':
    '« {{trim}} » attend que l’établissement l’accepte.',
  'ecran.pieces-deposees.piece-versee-au-dossier': 'Pièce versée au dossier',
  'ecran.pieces-deposees.est-jointe-au-dossier-de-l-usager': '« {{un}} » est jointe au dossier de l’usager.',
  'ecran.pieces-deposees.piece-refusee': 'Pièce refusée',
  'ecran.pieces-deposees.le-partenaire-lira-le-motif-du-refus':
    'Le partenaire lira le motif du refus de « {{un}} ».',
  'ecran.pieces-deposees.en-quarantaine': 'en quarantaine',
  'ecran.pieces-deposees.acceptee-et-versee-au-dossier': 'acceptée et versée au dossier',
  'ecran.pieces-deposees.refusee': 'refusée',
} as const;
