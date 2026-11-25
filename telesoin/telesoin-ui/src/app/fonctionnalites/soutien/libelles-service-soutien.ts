/**
 * Libellés de `service-soutien.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_SOUTIEN = {
  'ecran.service-soutien.parametres-en-vigueur-de-l-etablissement': 'Paramètres en vigueur de l’établissement',
  'ecran.service-soutien.journal-d-utilisation-sans-l-usager-concerne':
    'Journal d’utilisation, sans l’usager concerné',
  'ecran.service-soutien.aucune-echeance-tant-que-l-etablissement':
    'Aucune échéance tant que l’établissement n’a pas approuvé.',
  'ecran.service-soutien.h-heure-de-l-etablissement':
    '{{enLettres}}, {{heures}} h {{minutes}} (heure de l’établissement, {{fuseau}})',
} as const;
