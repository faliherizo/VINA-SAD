# Cas d'essai — critère 23.6 : l'application de l'usager dans les deux orientations

- **Exigence** : Devis 23.6 — l'interface s'adapte aux dimensions, à la résolution et à l'orientation des écrans, sans
  perte des fonctions nécessaires au rôle; WCAG 2.2 1.3.4 (Orientation).
- **Objets essayés** : `disposer`, `planDeLaBarre`, `hauteurDuContenu`, `largeurDUneColonne`
  (`src/mise-en-page/disposition.ts`); `BarreDOnglets`, `Ecran`, `Colonnes` (`src/navigation.tsx`) — ADR-0085.
- **Essais** : `disposition.test.ts`, `ecrans-en-paysage.test.ts` (Node, `npm test`); rendu web d'Expo
  `telesoin-ui/e2e/mobile-natif/orientation-mobile.spec.ts` (Playwright, `playwright.mobile.config.ts`).
- **Hors de portée de ces essais** : la démonstration sur iPhone, iPad et Android réels (encoches, clavier logiciel
  couché, rotation pendant une saisie).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | `app.json` | Lire l'orientation déclarée | `default` | 1.3.4 : aucune orientation imposée |
| CE-02 | Téléphone 390 × 844, usager connecté | Ouvrir l'application | Barre d'onglets en bas, six onglets de 44 points et plus | Témoin portrait |
| CE-03 | Téléphone couché 844 × 390 | Ouvrir chaque onglet | Barre sur le côté droit, six onglets présents, chaque écran s'ouvre sans débordement ni chevauchement | 23.6 : aucune fonction perdue |
| CE-04 | Petit téléphone couché 568 × 320 | Atteindre le sixième onglet | La barre défile; l'onglet reste de 56 points | Aucun onglet rogné sans recours |
| CE-05 | Tablette couchée 1 180 × 820 | Ouvrir « Ma santé » | Allergies et problèmes côte à côte, allergies à gauche | Deux colonnes, ordre de lecture conservé |
| CE-06 | Téléphone couché 844 × 390 | Ouvrir « Ma santé » | Une seule colonne, problèmes sous les allergies | Pas de colonnes trop étroites |
| CE-07 | Tablette debout 820 × 1 180 | Ouvrir un écran | Contenu centré, borné à 720 points | Longueur de ligne lisible |
| CE-08 | Intervenant, deux onglets, toute surface | Ouvrir l'application | Les deux onglets présents, 44 points et plus | Même règle pour la tournée |
| CE-09 | Fenêtre encore nulle au premier rendu | Calculer la disposition | Disposition du portrait, sans erreur | L'application ne blanchit pas à l'ouverture |
| CE-10 | Sources des écrans | Chercher `Dimensions.get`, un écran sans défilement, une taille fixe de plus de 320 points | Aucun | Rien de figé au démarrage; tout contenu défile |
