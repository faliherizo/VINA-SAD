/**
 * Libellés de `pagination.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PAGINATION = {
  'ecran.pagination.pages-de': 'Pages : {{objet}}',
  'ecran.pagination.lignes': 'Lignes {{premiere}} à {{derniere}} sur {{total}}',
  'ecran.pagination.precedente': 'Précédente',
  'ecran.pagination.suivante': 'Suivante',
  'ecran.pagination.page': 'Page {{numero}}',
} as const;
