/**
 * Libellés de `regles-de-signature.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGLES_DE_SIGNATURE = {
  'ecran.regles-de-signature.regles-de-signature': 'Règles de signature',
  'ecran.regles-de-signature.ce-que-chaque-type-de-document-exige':
    'La matrice des signatures de l’établissement : pour chaque type de document — et pour chaque type de plan —, la signature de son auteur, puis un circuit d’étapes ordonnées, chacune confiée à un rôle ou à une équipe. Chaque publication ajoute une version datée.',
  'ecran.regles-de-signature.regles-en-vigueur': 'Règles en vigueur',
  'ecran.regles-de-signature.cases-du-type': 'Règles de la matrice — {{type}}',
  'ecran.regles-de-signature.regle-generale': 'Règle générale (tout le type)',
  'ecran.regles-de-signature.case-inactive': '{{libelle}} (type inactif)',
  'ecran.regles-de-signature.sans-regle-propre': 'Aucune règle propre : la règle générale s’applique.',
  'ecran.regles-de-signature.versions-de-la-regle': 'Versions de la règle — {{type}}',
  'ecran.regles-de-signature.version-en-vigueur':
    'Version {{version}}, en vigueur le {{enVigueurLe}} — {{enClair}}',
  'ecran.regles-de-signature.publiee': 'Publiée par {{par}} le {{leLocal}} : {{motif}}',
  'ecran.regles-de-signature.publier-une-version': 'Publier une version',
  'ecran.regles-de-signature.type-de-document': 'Type de document',
  'ecran.regles-de-signature.case-de-la-matrice': 'Règle visée',
  'ecran.regles-de-signature.une-regle-propre-l-emporte':
    'Une règle propre à un type de plan l’emporte sur la règle générale; sans elle, la règle générale s’applique.',
  'ecran.regles-de-signature.date-d-entree-en-vigueur': 'Date d’entrée en vigueur',
  'ecran.regles-de-signature.aujourd-hui-ou-plus-tard-une-regle':
    'Aujourd’hui ou plus tard : une règle ne s’applique pas rétroactivement.',
  'ecran.regles-de-signature.signature-de-l-auteur-requise': 'Signature de l’auteur requise',
  'ecran.regles-de-signature.circuit-de-signatures': 'Circuit de signatures',
  'ecran.regles-de-signature.les-etapes-se-suivent':
    'Les étapes se suivent dans l’ordre : une étape ne s’ouvre que lorsque la précédente a reçu toutes ses signatures, chacune d’une personne distincte. Au plus {{maximum}} étapes.',
  'ecran.regles-de-signature.aucune-etape': 'Aucune étape : la signature de l’auteur suffit.',
  'ecran.regles-de-signature.etape-n': 'Étape {{rang}}',
  'ecran.regles-de-signature.nature-de-l-etape': 'Nature de l’étape',
  'ecran.regles-de-signature.role-ou-equipe': 'Rôle ou équipe',
  'ecran.regles-de-signature.choisir': 'Choisir…',
  'ecran.regles-de-signature.roles': 'Rôles',
  'ecran.regles-de-signature.equipes': 'Équipes',
  'ecran.regles-de-signature.signatures-requises': 'Signatures requises',
  'ecran.regles-de-signature.monter': 'Monter',
  'ecran.regles-de-signature.descendre': 'Descendre',
  'ecran.regles-de-signature.retirer': 'Retirer',
  'ecran.regles-de-signature.monter-l-etape': 'Monter l’étape {{rang}}',
  'ecran.regles-de-signature.descendre-l-etape': 'Descendre l’étape {{rang}}',
  'ecran.regles-de-signature.retirer-l-etape': 'Retirer l’étape {{rang}}',
  'ecran.regles-de-signature.ajouter-une-etape': 'Ajouter une étape',
  'ecran.regles-de-signature.etape-ajoutee': 'Étape {{rang}} ajoutée.',
  'ecran.regles-de-signature.etape-retiree': 'Étape {{rang}} retirée.',
  'ecran.regles-de-signature.etape-deplacee': 'Étape déplacée au rang {{rang}}.',
  'ecran.regles-de-signature.motif-du-changement': 'Motif du changement',
  'ecran.regles-de-signature.publier-la-version': 'Publier la version',
  'ecran.regles-de-signature.les-regles-de-signature-n-ont-pas-pu-etre-lues':
    'Les règles de signature n’ont pas pu être lues.',
  'ecran.regles-de-signature.lecture-des-regles': 'Lecture des règles…',
  'ecran.regles-de-signature.version-publiee-elle-s-appliquera':
    'Version publiée : elle s’appliquera aux documents signés à compter de sa date.',
  'ecran.regles-de-signature.indiquez-la-date-d-entree-en-vigueur': 'Indiquez la date d’entrée en vigueur.',
  'ecran.regles-de-signature.une-cosignature-ou-une-approbation-suit':
    'Une cosignature ou une approbation suit la signature de l’auteur : cochez « Signature de l’auteur requise ».',
  'ecran.regles-de-signature.au-plus-n-etapes': 'Un circuit compte au plus {{maximum}} étapes.',
  'ecran.regles-de-signature.choisissez-le-groupe-de-l-etape': 'Choisissez le rôle ou l’équipe de l’étape {{rang}}.',
  'ecran.regles-de-signature.nombre-de-signatures-de-l-etape':
    'L’étape {{rang}} attend de 1 à {{maximum}} signatures : corrigez le nombre de signatures requises.',
  'ecran.regles-de-signature.indiquez-le-motif-du-changement': 'Indiquez le motif du changement.',
} as const;
