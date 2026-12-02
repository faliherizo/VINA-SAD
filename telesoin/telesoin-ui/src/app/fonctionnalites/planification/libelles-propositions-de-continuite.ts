/**
 * Libellés de `propositions-de-continuite.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PROPOSITIONS_DE_CONTINUITE = {
  'ecran.propositions-de-continuite.titre': 'Absences de {{intervenant}} et continuité proposée',
  'ecran.propositions-de-continuite.chargement': 'Lecture des absences…',
  'ecran.propositions-de-continuite.illisible': 'Les absences n’ont pas pu être lues.',
  'ecran.propositions-de-continuite.reessayer': 'Réessayer',
  'ecran.propositions-de-continuite.aucune': 'Aucune absence en cours ou à venir d’ici trois mois.',
  'ecran.propositions-de-continuite.absence':
    '{{type}} du {{du}} au {{au}} : {{jours}} jour(s), seuil du type {{seuil}} jour(s)',
  'ecran.propositions-de-continuite.voie-transfert':
    'Au-delà du seuil : transfert temporaire de la charge proposé du {{du}} au {{au}}.',
  'ecran.propositions-de-continuite.voie-reaffectation':
    'Jusqu’au seuil : réaffectation intervention par intervention proposée.',
  'ecran.propositions-de-continuite.aujourd-hui':
    'Aujourd’hui reste traité intervention par intervention.',
  'ecran.propositions-de-continuite.preparer-transfert':
    'Préparer le transfert temporaire de {{intervenant}} du {{du}} au {{au}}',
  'ecran.propositions-de-continuite.reaffecter':
    'Lister les interventions de {{intervenant}} du {{du}} au {{au}}',
  'ecran.propositions-de-continuite.rien-sans-confirmation':
    'Une proposition ne fait rien : vous confirmez le transfert ou chaque remplacement.',
} as const;
