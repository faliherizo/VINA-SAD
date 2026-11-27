# Cas e2e — espacements, focus, limites et texte espacé de chaque écran (ADR-0146, US-544, US-545)

- **Spécification** : `e2e/scenarios/espacements-et-focus.spec.ts` (projet `chrome`); application mobile :
  `e2e/mobile-natif/mise-en-page-mobile.spec.ts` (rendu web d'Expo) et `telesoin-mobile/outils/verifier-hierarchie-maestro.mjs`
  (hiérarchie native lue par Maestro).
- **Contrôles** : `e2e/librairie/espacements-et-focus.ts`; écrans : `e2e/librairie/ecrans-de-la-navigation.ts` (liste
  partagée avec `mise-en-page.spec.ts`).
- **Données** : `e2e/donnees/exceptions-d-espacement.json` — exceptions nominatives et justifiées (une seule : les
  onglets d'un `role="tablist"`).
- **Inventaire** : `ESPACEMENTS_INVENTAIRE=<fichier>` écrit une ligne JSON par constat (règle, écran, largeur, thème).
- **Normes** : SGQRI 008 3.0 / WCAG 2.2 AA; règle « aucun élément ne recouvre un autre », responsive 390/768/1280/1680.

Chaque écran de la liste est chargé dans son état (dialogue ouvert, saisie entamée lorsque la liste le décrit), puis
éprouvé à 390, 768, 1280 et 1680 px, en thème clair puis sombre (`prefers-color-scheme`), menus de la navigation
déployés à 1280 et 390 px, puis rechargé sous l'espacement de texte de 1.4.12 à 320 et 1280 px.

| Cas | Règle | Seuil | Attendu |
|---|---|---|---|
| EF-01 | Contrôles collés : deux contrôles voisins (boutons, liens hors phrase, champs, listes, cases, onglets), non imbriqués, de la même couche | 8 px, côte à côte ou l'un sous l'autre | Aucun couple sous le seuil (les onglets d'une même `tablist` exceptés) |
| EF-02 | Bouton collé à un libellé, une légende ou un titre (étendue du texte) | 8 px | Aucun |
| EF-03 | Bouton collé au bord intérieur de sa boîte (ancêtre à fond distinct ou cadré sur quatre côtés; cellules de tableau exclues) | 8 px; boîte vue du bouton (contenu seul si sans fond ni trait) | Aucun |
| EF-04 | WCAG 2.5.8, exception d'espacement : cible sous le diamètre, cercle centré | 24 px; 44 px pour les écrans grand public (`cibleMinimale`) | Le cercle ne touche aucune autre cible ni le cercle d'une autre petite cible |
| EF-05 | WCAG 1.4.11 : limite des champs (trait ou fond) et des boutons qui tracent un trait | 3:1 contre le fond effectif qui les entoure, calculé, clair et sombre | Aucun sous 3:1 (contrôles inactifs exemptés par la norme) |
| EF-06 | WCAG 2.4.7 : un indicateur de focus existe au focus clavier | `outline` ≥ 1 px ou `box-shadow` | Chaque contrôle focalisable |
| EF-07 | WCAG 1.4.11 : l'anneau de focus contraste | 3:1 contre le fond qui l'entoure | Aucun sous 3:1 |
| EF-08 | WCAG 2.4.11 / 2.4.7 : anneau non rogné | Aucun ancêtre à débordement masqué ne coupe l'anneau | Aucun |
| EF-09 | WCAG 2.4.11 : contrôle non masqué au focus | Le centre du contrôle n'est recouvert par aucune couche fixe ou collante | Aucun |
| EF-10 | axe-core `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa`, dans les deux thèmes (à 1280 px) | Zéro violation | Le contraste du texte du thème sombre n'était contrôlé nulle part |
| EF-11 | WCAG 1.4.12 : espacement de texte imposé (interligne 1,5; lettres 0,12 em; mots 0,16 em; paragraphes 2 em) | À 320 et 1280 px | Aucun débordement horizontal, aucun texte recouvert, aucun texte rogné par un `overflow: hidden` |
| EF-12 | WCAG 1.4.10 : redistribution à 320 px CSS | Largeur de 320 px | Aucun défilement horizontal de la page (les tableaux défilent dans leur cadre) |
| EF-M1 | Mobile (rendu web d'Expo) : EF-01 à EF-04 sur connexion, second facteur, barre d'onglets, « Mon compte », rédaction des questions | 8 px; cercle de 44 px | Aucun |
| EF-M2 | Mobile natif (hiérarchie Maestro) : touchables voisins | 8 pt (segments jointifs d'une barre d'onglets exceptés) | Aucun écart; essais `outils/essais/verifier-hierarchie-maestro.test.mjs` |
