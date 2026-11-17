/**
 * Jetons de conception, alignés sur ceux de l'interface web (`src/styles/jetons.css`).
 *
 * <p>Mêmes couleurs, mêmes espacements, mêmes tailles : un usager qui passe du téléphone au web
 * doit reconnaître la même application. Les valeurs de texte respectent les mêmes rapports de
 * contraste, vérifiés côté web par les contrôles d'accessibilité automatisés.
 */
export const theme = {
  fond: '#f5f7f9',
  surface: '#ffffff',
  /** Séparateurs et contours de cartes — décoratifs, non soumis au seuil des composants. */
  bordure: '#b3c2cd',
  /**
   * Contour des contrôles : boutons et champs de saisie.
   *
   * <p>Distinct du précédent parce que la WCAG 2.1 impose 3:1 à la limite d'un composant (1.4.11)
   * et rien au trait qui sépare deux blocs. La couleur des cartes donnait 1,8:1 : un champ dont on
   * ne distingue pas le bord ne dit pas où écrire. Celle-ci donne 3,5:1 sur la surface.
   */
  bordureControle: '#7b8c99',
  texte: '#16242e',
  texteAttenue: '#4d626f',
  texteDiscret: '#546874',
  texteInverse: '#ffffff',
  accent: '#0d6270',
  accentFort: '#094c57',
  vigilance: '#8a5a00',
  vigilanceFond: '#fdf1dc',
  succes: '#14634a',
  /*
   * Ajouts pour « Ma santé ».
   *
   * Ces trois couleurs ne servent qu'à des liserés et à des fonds, jamais à porter seules une
   * information : la criticité d'une allergie est toujours écrite en toutes lettres à côté. Les
   * teintes reprennent celles du web, où leur contraste sur `surface` est calculé et vérifié.
   */
  urgente: '#a8331a',
  critique: '#8c1d13',
  succesFond: '#e3f3ec',
  surfaceAttenuee: '#eef2f5',

  espace1: 4,
  espace2: 8,
  espace3: 12,
  espace4: 16,
  espace5: 24,
  espace6: 32,

  rayon: 8,

  /** Cible confortable : au-delà du minimum réglementaire, comme dans l'espace usager web. */
  cibleMinimale: 56,

  tailleTexte: 18,
  tailleTitre: 28,
  tailleValeur: 34,
} as const;
