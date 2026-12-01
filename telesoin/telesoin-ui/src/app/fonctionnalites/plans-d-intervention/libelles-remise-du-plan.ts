/**
 * Libellés de `remise-du-plan.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_REMISE_DU_PLAN = {
  'ecran.remise-du-plan.titre': "Remettre le plan à l'usager",
  'ecran.remise-du-plan.explication':
    "La version {{numero}}, telle qu'elle est affichée, en PDF : il se lit à l'écran, s'envoie ou s'imprime tel quel.",
  'ecran.remise-du-plan.langue': 'Langue du document',
  'ecran.remise-du-plan.produire': 'Produire le PDF à remettre',
  'ecran.remise-du-plan.en-cours': 'Production en cours…',
  'ecran.remise-du-plan.produit': 'Plan produit : {{nom}}. Ouvrez-le pour l’imprimer ou le transmettre à l’usager.',
  'ecran.remise-du-plan.echec': 'Le plan n’a pas été produit : {{raison}}',
  'ecran.remise-du-plan.non-enregistre': 'Le fichier n’a pas pu être enregistré par le navigateur.',
} as const;
