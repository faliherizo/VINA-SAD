# ADR-0146 — Espacements, focus et limites des contrôles vérifiés sur chaque écran, dans les deux thèmes

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **23.6**; SGQRI 008 3.0 / WCAG 2.2 AA — **1.4.10** (redistribution), **1.4.11** (contraste du
  non-texte), **1.4.12** (espacement du texte), **2.4.7** (focus visible), **2.4.11** (focus non masqué, minimum),
  **2.5.8** (taille des cibles, minimum); ENF-M04; règle du projet « aucun élément ne recouvre un autre, responsive à
  390, 768, 1280 et 1680 px »
- **S'appuie sur** : ADR-0085 (orientations de l'application mobile), ADR-0132 (hiérarchie Maestro sur appareils)
- **Stories** : US-544 (interface web), US-545 (application mobile)

## Contexte et problème

Les contrôles visuels existants (`e2e/librairie/mise-en-page.ts`) disaient si deux éléments **se recouvrent**, si la
page **déborde** et si une cible a **24 px de haut** (44 px pour le grand public). Ils ne voyaient pas ce que
l'utilisatrice signalait : des boutons et des champs **collés** les uns aux autres, ou au bord de leur boîte — des
boîtes qui se touchent sans se croiser, ce qu'aucun contrôle de recouvrement ne peut relever. Ne se mesuraient pas non
plus : l'anneau de focus (présent? contrasté? rogné par un cadre défilant? caché sous l'en-tête collé?), le contraste
des **limites** des champs et des boutons (1.4.11, qu'axe-core ne calcule pas), le **thème sombre** (toutes les suites
tournaient en thème clair), l'espacement de texte de 1.4.12 et l'exception d'espacement de 2.5.8 (la largeur des
cibles n'était jamais mesurée).

Enfin, la liste des écrans de `mise-en-page.spec.ts` décrivait huit états « dialogue ouvert » par une fonction
`ouvrir` que l'interface `Ecran` ne déclarait pas et que la boucle n'appelait pas : ces dialogues étaient éprouvés
fermés (`tsc` refusait le fichier; Playwright, qui ne vérifie pas les types, l'exécutait).

## Décision

1. **Contrôles généraux**, appliqués à tout élément visible de la page — jamais à une liste de sélecteurs propre à un
   écran (`e2e/librairie/espacements-et-focus.ts`) :
   - **contrôles collés** : deux contrôles voisins (boutons, liens hors phrase, champs, listes, cases, onglets,
     `summary`, rôles ARIA interactifs), non imbriqués, de la même couche de rendu, à moins de **8 px** côte à côte ou
     l'un sous l'autre;
   - **bouton collé** à un libellé, une légende ou un titre (étendue du texte, non boîte du bloc), ou au **bord
     intérieur de sa boîte** (ancêtre à fond distinct ou cadré sur quatre côtés; cellules de tableau exclues) : 8 px.
     Pour un bouton sans fond ni trait, c'est son contenu qui est mesuré — c'est lui que l'œil voit;
   - **2.5.8** : toute cible sous **24 px** (44 px pour les écrans grand public) dispose d'un cercle libre de ce
     diamètre, centré sur elle, qui ne touche aucune autre cible ni le cercle d'une autre petite cible;
   - **1.4.11** : limite des champs (trait ou fond) et des boutons qui tracent un trait à **3:1** contre le fond
     effectif qui les entoure (couches semi-transparentes composées), **calculée**, en thème clair et sombre;
     contrôles inactifs exemptés par la norme; un bouton sans trait n'est pas tenu à une limite (la note de
     compréhension de 1.4.11 l'admet : son texte le désigne);
   - **focus** : chaque contrôle focalisable reçoit le focus en modalité clavier (une tabulation réelle, puis le focus
     par programme qui conserve `:focus-visible`); un indicateur existe (2.4.7), il contraste à **3:1** avec le fond
     qui l'entoure, aucun ancêtre à débordement masqué ne le **rogne** (un dialogue modal, en couche supérieure,
     arrête la recherche), et le centre du contrôle n'est recouvert par **aucune couche fixe ou collante** (2.4.11);
   - **texte espacé** (1.4.12 : interligne 1,5, lettres 0,12 em, mots 0,16 em, paragraphes 2 em) à 320 et 1280 px :
     aucun débordement horizontal, aucun texte recouvert, aucun texte rogné par un `overflow: hidden`; **1.4.10** à
     320 px CSS;
   - **axe-core** avec `wcag22aa` en plus des niveaux A et AA de 2.0 et 2.1, dans les **deux thèmes**, à 1280 px.
2. **Seuils** : 8 px (8 points sur mobile) entre contrôles; 24 px / 44 px pour 2.5.8; 3:1 pour les limites et
   l'anneau; tolérance d'un demi-pixel pour les arrondis.
3. **Exceptions nominatives et justifiées**, dans un fichier de données (`e2e/donnees/exceptions-d-espacement.json`),
   refusées par la suite si la justification manque. Une seule : les onglets d'un `role="tablist"` (web et mobile),
   contrôle composite segmenté du motif ARIA, un seul arrêt de tabulation; l'espacement reste exigé entre la liste et
   ce qui l'entoure. Le vérificateur Maestro, qui ne voit pas les rôles, reconnaît les segments d'une barre
   d'onglets par leur géométrie (frères de même taille, jointifs, sur une rangée ou une colonne).
4. **Tous les écrans de la navigation** : la liste des écrans sort de `mise-en-page.spec.ts` vers
   `e2e/librairie/ecrans-de-la-navigation.ts`, partagée par les deux suites; `ouvrir` et des données propres à l'état
   (`api`) y sont déclarés et **appelés**. États éprouvés : écran nu (dont l'état vide : file de tâches vide), menus
   déployés (1280 et 390 px), dialogues ouverts (huit), saisie entamée, **erreur affichée** (période inversée de la
   chronologie). Un scénario par écran (`espacements-et-focus.spec.ts`) le charge une fois, le redimensionne aux
   quatre largeurs et bascule les deux thèmes (`prefers-color-scheme`) : recharger pour chaque combinaison
   multipliait la durée par huit sans rien vérifier de plus.
5. **Mobile** : les mêmes contrôles d'espacement et le cercle de 44 px sur le rendu web d'Expo
   (`e2e/mobile-natif/mise-en-page-mobile.spec.ts` : connexion, second facteur, barre d'onglets, « Mon compte »,
   rédaction des questions); le vérificateur de hiérarchie Maestro (`outils/verifier-hierarchie-maestro.mjs`) exige
   en plus 8 points entre touchables voisins, éprouvé par six essais (`outils/essais/`, branchés sur
   `npm run verifier`).
6. **Corrections dans les styles**, par jetons et classes existants, jamais par exception : voir Conséquences.

## Options écartées

- **Contrôles par écran, par sélecteurs déclarés** (comme `verifierAucuneCollision`) : c'est ce qui laissait passer
  les défauts — l'écran suivant n'en héritait pas, et la barre de navigation n'appartenait à aucun écran.
- **Exception par classe générique** (`.filtres`, `.actions`, `.ts-bouton--compact`) : elle aurait absous les
  prochains écrans sans relecture. Les bandeaux de filtres segmentés ont été **corrigés** (8 px), non exemptés.
- **Exiger 3:1 du simple fond pâle d'un bouton** : contraire à la note de compréhension de 1.4.11, et aurait imposé
  un cadre à chaque bouton de menu sans gain pour qui que ce soit.
- **Garder l'en-tête collé sur téléphone et réserver sa hauteur par `scroll-padding`** : la navigation y passe en
  colonne et l'en-tête occupait jusqu'à la moitié de la fenêtre; c'est la place du contenu qui manquait, pas une marge.
- **Mesurer à chaque transition** : on mesure l'état atteint (transitions neutralisées pendant la mesure), sinon le
  lien d'évitement focalisé était mesuré encore hors de l'écran.
- **Capture d'écran comparée** : ne dit pas *pourquoi* une image change, et ne connaît ni le focus ni les contrastes.

## Conséquences

- Positives — défauts trouvés et corrigés (inventaire `ESPACEMENTS_INVENTAIRE`, doublons de largeur et de thème
  fusionnés) :
  - **communs à tous les écrans** : menus de la navigation à 4 px (`app.ts`, 8 px); entrées des menus à 2 px (8 px);
    en-tête collé qui masquait le contrôle focalisé sur téléphone et tablette debout (2.4.11) — il défile désormais
    avec la page sous 48 rem, et le document réserve 9 rem au défilement au-delà (`base.css`); anneau de focus coupé
    au bord des conteneurs défilants — marge de défilement de 8 px (`:where(*)`, sans poids); cellules de tableau
    sans style à 1 px de marge (boutons de deux rangées à 4 px, anneau rogné) — 8 × 12 px par défaut; bouton
    « danger » illisible en thème sombre (blanc sur `#f28090`, 2,4:1, relevé par axe-core) — texte inverse; onglet
    actif à 1,7:1 (`.ts-onglet--actif`, dossier de santé) — contour d'accent; tableau réservé aux lecteurs d'écran qui
    faisait défiler une page de 320 px sous l'espacement de texte;
  - **par écran** : page du produit (liens de navigation à 4 px; 108 boutons de chapitre des films à 1,37:1 — un seul trait de style), dossier de santé,
    tableau de bord (bandeau de filtres à 4 px du bord; sélecteur du dialogue de fermeture qui débordait de 27 px — il
    héritait de la classe du lien d'alerte), registre des établissements et comptes de l'établissement (tableaux),
    messagerie, organisation, notes de version, accès de soutien, cohorte, utilisation, rapports, questionnaires,
    registre, formulaires cliniques, sélecteur d'usager (dialogue d'attribution du parc).
  - Les décomptes par règle et par écran figurent au journal de réalisation du lot (rapport d'intégration).
- Négatives : la suite ajoute un scénario par écran (environ 30 minutes à trois exécutants sur un poste chargé); les
  mesures de focus et de contraste sont faites dans Chromium (`chrome`) — Edge est le même moteur, mais Firefox et
  Safari ne sont pas éprouvés; le contraste d'un fond en dégradé ou en image n'est pas calculé (fond retenu : la
  dernière couleur unie); « masqué » s'entend du centre du contrôle (2.4.11, niveau AA : non entièrement masqué), non
  de chacun de ses pixels (2.4.12, AAA). Le mobile natif n'est mesuré que sur les hiérarchies Maestro existantes
  (Android 14; 26 hiérarchies, aucun écart); l'émulateur n'a pas été relancé pour ce lot.
