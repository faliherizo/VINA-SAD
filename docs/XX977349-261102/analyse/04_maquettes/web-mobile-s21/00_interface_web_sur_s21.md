# Interface web sur téléphone — Samsung Galaxy S21 (6,2–6,4 po)

- **Date** : 2026-12-07
- **Portée** : la coquille de l'interface web (`telesoin-ui` : en-tête, menu, fil d'Ariane), les motifs communs des
  écrans (barres d'outils, puces de filtre, compteurs), l'écran de connexion et le site vitrine (`/`).
- **Décision** : [ADR-0195](../../05_gouvernance/adr/ADR-0195-interface-web-compacte-sur-telephone.md)
- **Exigences** : WCAG 2.2 AA et SGQRI 008 3.0 — 1.4.10 (redistribution), 1.4.11, 2.1.1, 2.1.2, 2.4.3, 2.4.11
  (focus non masqué), 2.5.8 (cibles ≥ 24 px; 44 px retenus ici, personnel en déplacement)

## 1. Constat (captures du 2026-12-07, version 0.0.0-develop.d54b5ce7 sur OVH)

Fenêtre CSS **360 × 800**, densité 3 (1080 × 2400 physiques) : celle du Galaxy S21. Aucun écran ne défile
latéralement — la redistribution (1.4.10) tient — mais la présentation n'est pas celle d'un téléphone :

| # | Défaut | Où | Effet |
|---|---|---|---|
| D1 | L'en-tête enroule ses cinq commandes sur **quatre rangées** (Menu + marque, Rechercher, Tâches / Messages / English, nom de la personne) | toute page connectée | 215 px sur 800 — 27 % de l'écran — avant le premier contenu, à chaque page |
| D2 | Le menu s'ouvre **dans le flux**, en panneau étroit, à côté d'une bande vide | toute page sous 1024 px | le contenu est repoussé; rien n'indique comment refermer; la page derrière reste atteignable |
| D3 | Les groupes de boutons s'enroulent au hasard (Précédent / Aujourd'hui / Suivant; puces de filtre sur deux rangées) | Agenda, Tâches | l'ordre visuel n'est plus celui de l'action |
| D4 | Fil d'Ariane complet + description longue avant le titre utile | toutes | encore 150 px avant les données |
| D5 | Deux marques à la connexion, formulaire dans une carte à marges doubles | Connexion | champs étroits, marque répétée |
| D6 | Site vitrine : cinq liens de rubrique sur **trois rangées**, en-tête encadré avec marges doubles | `/` | ~240 px d'en-tête avant l'accroche |

Captures « avant » : [png/](png/).

## 2. Recherche

- **Classes de fenêtre (Material Design 3)** : *compacte* sous 600 dp (téléphone en portrait), *moyenne* de 600 à
  840, *étendue* au-delà; la largeur décide ([Android — window size classes](https://developer.android.com/develop/adaptive-apps/guides/use-window-size-classes)).
  En compacte : **barre d'application d'une rangée** et **tiroir de navigation modal** quand les destinations sont
  nombreuses (plus de cinq) — c'est le cas ici (10 à 25 écrans selon le rôle); la barre de navigation du bas ne
  convient qu'à trois à cinq destinations ([SAP Fiori for Android — navigation drawer](https://www.sap.com/design-system/fiori-design-android/v26-4/components/m3-standard-components/navigation-drawer/usage),
  [Android — adaptive layout codelab](https://developer.android.com/codelabs/adaptive-material-guidance)).
- **Fenêtre du S21** : 360 × 800 CSS, densité 3 ([screensizechecker — Android viewport sizes](https://screensizechecker.com/devices/android-viewport-sizes));
  la barre d'adresse de Chrome réduit la hauteur utile : unités `dvh`, jamais `vh`, pour un tiroir pleine hauteur.
- **Tiroir accessible** : le contenu derrière devient **`inert`** pendant l'ouverture (ni focus ni lecteur d'écran
  n'y vont), le focus entre dans le tiroir et revient au bouton qui l'a ouvert, Échap et le voile referment
  ([drawer : focus trap, inert et verrou du défilement](https://dev.to/wdsega/component-deep-dive-38-drawer-focus-trap-inert-and-body-scroll-lock-4p8b),
  [USWDS #3527 — VoiceOver atteignait le contenu derrière le menu](https://github.com/uswds/uswds/issues/3527)).
  Un bouton « Fermer » visible reste dû : 2.1.2 (pas de piège au clavier).
- **Focus non masqué (2.4.11)** : une barre collée de **56 px** se réserve par `scroll-padding-top` (déjà mesuré par
  la coquille : `--ts-hauteur-entete`). L'ADR-0146 avait décollé l'en-tête sous 1024 px parce qu'il faisait
  jusqu'à 215 px; d'une rangée, il redevient collable sans masquer le focus.

## 3. Maquettes

| Maquette | Ce qui change | Repères |
|---|---|---|
| [W01 — Tableau de coordination](svg/W01-coordination.svg) | barre d'application d'une rangée (56 px) : ☰, sigle, recherche, tâches et messages en icônes à pastille, compte en initiales; fil d'Ariane réduit au parent (« ‹ Coordination ») | ① barre · ② compteurs 2 × 2 |
| [W02 — Menu en tiroir](svg/W02-menu-en-tiroir.svg) | tiroir modal pleine hauteur (min(20 rem, 85 %)), voile, « Fermer » visible, page derrière `inert`; la langue et le compte passent en pied du tiroir | ③ fermer · ④ pied |
| [W03 — Agenda](svg/W03-agenda.svg) | action principale pleine largeur; bascule Jour/Semaine et « Agenda de » sur une rangée; « ‹ Aujourd'hui › » en un groupe | ⑤ navigation de période |
| [W04 — Tâches](svg/W04-taches.svg) | compteurs en bande de trois; filtres en **puces défilant horizontalement** (une rangée); « Ouvrir une tâche » en bas, pleine largeur | ⑥ puces · ⑦ action |
| [W05 — Connexion](svg/W05-connexion.svg) | une seule marque; formulaire pleine largeur sans carte | ⑧ |
| [W06 — Site vitrine](svg/W06-site-vitrine.svg) | en-tête d'une rangée : marque, « Se connecter », ☰ qui déplie les rubriques; pleine largeur sans encadré; appel à l'action pleine largeur | ⑨ en-tête · ⑩ action |

Les SVG se régénèrent par `outils/generer.py`; teintes des jetons du thème clair.

## 4. Règles d'intégration (compacte : moins de 600 px)

1. **Barre d'application** : une rangée, `nowrap`, 56 px, collée; le libellé « Menu », les noms « Tâches »,
   « Messages », le nom de la personne et la marque longue deviennent **visuellement masqués** mais restent le nom
   accessible (2.5.3 : aucun libellé visible n'est retiré d'un nom qui le contiendrait); cibles 44 × 44.
2. **Langue** : hors de la barre, en pied du tiroir.
3. **Tiroir** sous 1024 px (compacte et moyenne) : superposé, `inert` sur l'en-tête et le contenu, voile cliquable,
   bouton « Fermer le menu », Échap, focus rendu au bouton ☰; le défilement de la page est bloqué pendant l'ouverture.
4. **Fil d'Ariane** : réduit au lien vers le parent, précédé de « ‹ ».
5. **Barres d'outils et puces** : une rangée qui défile horizontalement plutôt que de s'enrouler, sans barre de
   défilement visible, avec un focus qui ramène chaque puce dans la vue.
6. **Site vitrine** : en-tête d'une rangée; rubriques dans un panneau dépliant sous l'en-tête (« Menu »,
   `aria-expanded`); bordure et marges latérales retirées sous 600 px.

## 5. Validation

Ajout de la largeur **360 × 800** (S21) et de **800 × 360** (S21 couché) aux vérifications de bout en bout :
aucun débordement, aucun recouvrement, cibles ≥ 44 px dans la barre et le tiroir, axe-core sans violation, tiroir
ouvert et fermé; captures « après » consignées à côté des « avant ».

## 6. Résultat (captures du 2026-12-07, interface locale contre l'API OVH)

| Défaut | Après | Capture |
|---|---|---|
| D1 | barre d'une rangée de 56 px : ☰, sigle, recherche, tâches et messages à pastille, initiales | [accueil](png/apres-dr.gagnon-accueil.png) |
| D2 | tiroir superposé avec voile, marque et « Fermer le menu »; page derrière `inert`; Échap rend le focus à ☰ | [menu ouvert](png/apres-dr.gagnon-menu-ouvert.png) |
| D3 | « ‹ Aujourd'hui › » en un groupe; compteurs en bande de trois, puces sur une rangée défilante | [agenda](png/apres-dr.gagnon-agenda.png), [tâches](png/apres-dr.gagnon-taches.png) |
| D4 | fil d'Ariane réduit à « ‹ parent »; marges de carte ramenées à 16 px | idem |
| D5 | une seule marque, champs pleine largeur (328 px) | [connexion](png/apres-connexion.png) |
| D6 | en-tête d'une rangée, rubriques derrière « Menu », accroche avant l'aperçu | [vitrine](png/apres-vitrine-haut.png), [rubriques](png/apres-vitrine-menu-ouvert.png) |

Aucun des 19 écrans capturés ne défile latéralement. Essais : `e2e/scenarios/interface-compacte.spec.ts` (cas
`interface-compacte.cas.md`, données `e2e/donnees/interface-compacte.json`), et les formats « S21 » et « S21 paysage »
ajoutés à `LARGEURS` / `FORMATS_EN_PAYSAGE` de la suite de mise en page.
