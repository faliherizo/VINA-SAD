/**
 * Libellés de l'écran des rôles passés aux clés, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108) : pour l'heure, le renommage d'un rôle de départ. La valeur ici est la valeur livrée.
 */
export const LIBELLES_DES_ROLES = {
  'ecran.roles.renommer': 'Renommer',
  'ecran.roles.renommer.precision':
    'Seul le libellé change : les permissions d’un rôle de départ restent celles du modèle, que le code d’autorisation désigne encore.',
} as const;
