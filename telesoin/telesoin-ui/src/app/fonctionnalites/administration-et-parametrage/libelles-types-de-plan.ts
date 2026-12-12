/**
 * Libellés de la page « Types et gabarits de plan » (`types-de-plan.ts`; US-579, maquette E15), par clé du fichier de
 * référence `i18n/interface_fr.properties` (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant
 * que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_TYPES_DE_PLAN = {
  'ecran.types-de-plan.titre': 'Types et gabarits de plan',
  'ecran.types-de-plan.precision':
    'À qui chaque type de plan est proposé à la création d’un plan, et les gabarits qui en structurent les sections.',
  'ecran.types-de-plan.non-offerte': "La configuration des types de plan est réservée au pilotage clinique et à l'administration de l'établissement.",
  'ecran.types-de-plan.retour': 'Retour à l’administration',
} as const;
