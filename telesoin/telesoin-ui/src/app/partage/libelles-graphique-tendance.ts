/**
 * Libellés de `graphique-tendance.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_GRAPHIQUE_TENDANCE = {
  'ecran.graphique-tendance.valeurs-relevees': '{{libelle}} — valeurs relevées',
  'ecran.graphique-tendance.aucune-mesure': '{{libelle}} : aucune mesure.',
  'ecran.graphique-tendance.dont-hors-des-seuils': ', dont {{horsSeuil}} hors des seuils.',
  'ecran.graphique-tendance.mesure-s-derniere-valeur':
    '{{libelle}} : {{valeurs}} mesure(s), dernière valeur {{valeur}} {{unite}}{{horsSeuil}}',
} as const;
