/**
 * Libellés de `panneau-de-signature.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PANNEAU_DE_SIGNATURE = {
  'ecran.panneau-de-signature.signature': 'Signature',
  'ecran.panneau-de-signature.le-contenu-relu-n-a-plus-l-empreinte-signee':
    'Le contenu relu n’a plus l’empreinte signée : aucune décision ne peut s’y ajouter.',
  'ecran.panneau-de-signature.empreinte-sha-256-du-contenu-signe':
    'Empreinte SHA-256 du contenu signé : {{empreinte}}',
  'ecran.panneau-de-signature.refuser-la-cosignature': 'Refuser la cosignature',
  'ecran.panneau-de-signature.refuser-l-approbation': 'Refuser l’approbation',
  'ecran.panneau-de-signature.motif-du-refus': 'Motif du refus',
  'ecran.panneau-de-signature.confirmer-le-refus': 'Confirmer le refus',
  'ecran.panneau-de-signature.annuler': 'Annuler',
  'ecran.panneau-de-signature.l-etat-de-signature-de-ce-document-n-a-pas-pu':
    'L’état de signature de ce document n’a pas pu être lu.',
  'ecran.panneau-de-signature.lecture-de-l-etat-de-signature': 'Lecture de l’état de signature…',
  'ecran.panneau-de-signature.refusee': 'refusée',
  'ecran.panneau-de-signature.faite': 'faite',
  'ecran.panneau-de-signature.motif': '— motif : {{motif}}',
  'ecran.panneau-de-signature.par-le-heure-de-l-etablissement':
    '{{etape}} {{issue}} par {{acte}} ({{qualite}}{{profession}}), le {{leLocal}} (heure de l’établissement){{motif}}',
  'ecran.panneau-de-signature.signer-le-document': 'Signer le document',
  'ecran.panneau-de-signature.cosigner': 'Cosigner',
  'ecran.panneau-de-signature.approuver': 'Approuver',
  'ecran.panneau-de-signature.indiquez-le-motif-du-refus-il-dit-a-l-auteur':
    'Indiquez le motif du refus : il dit à l’auteur quoi corriger.',
  'ecran.panneau-de-signature.refus-consigne-l-auteur-corrigera-son-document':
    'Refus consigné : l’auteur corrigera son document par ajout.',
  'ecran.panneau-de-signature.document-signe-son-contenu-est-fige': 'Document signé : son contenu est figé.',
  'ecran.panneau-de-signature.document-cosigne': 'Document cosigné.',
  'ecran.panneau-de-signature.document-approuve': 'Document approuvé.',
  'ecran.panneau-de-signature.circuit-de-signatures': 'Circuit de signatures',
  'ecran.panneau-de-signature.etape-du-circuit': '{{etape}} : {{obtenues}} signature(s) sur {{requises}} — {{etat}}',
  'ecran.panneau-de-signature.etape-faite': 'faite',
  'ecran.panneau-de-signature.etape-ouverte': 'ouverte, en attente',
  'ecran.panneau-de-signature.etape-a-venir': 'à venir',
  'ecran.panneau-de-signature.etape-interrompue': 'interrompue',
  'ecran.panneau-de-signature.version-remplacee-circuit-interrompu':
    'Version remplacée par une plus récente : son circuit est interrompu, et c’est la nouvelle version qui se signe, depuis la première étape.',
  'ecran.panneau-de-signature.a-l-etape-du-circuit': '(étape {{rang}} du circuit)',
} as const;
