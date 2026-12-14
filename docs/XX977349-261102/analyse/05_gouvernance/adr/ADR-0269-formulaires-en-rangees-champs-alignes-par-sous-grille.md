# ADR-0269 — Formulaires en rangées : champs alignés par sous-grille, une colonne sur téléphone

- **Statut** : Accepté
- **Date** : 2026-12-14
- **Exigences** : Devis **23.6** (affichage adapté à chaque format); WCAG 2.2 AA / SGQRI 008 3.0 (1.3.2, 1.4.10,
  2.5.8); demande du 2026-12-14 (« Routes de l'équipe › Équipe et jour : aligner les champs et les adapter à la
  grandeur des écrans, mobile, PC, pareil dans toute l'application »)
- **S'appuie sur** : ADR-0146 (contrôles de mise en page à chaque largeur), ADR-0195 (S21, 360 px), ADR-0200 (jetons
  `--ts-*`)
- **Migration** : aucune; aucun point d'entrée ajouté ni modifié

## Contexte et problème

Chaque écran rangeait ses champs dans sa propre grille (`.grille`, `.formulaire`, `.choix`, `.rangee`…), souvent
alignée **par le bas** (`align-items: end` ou `flex-end`) pour que les boutons tombent au niveau des contrôles. Dès
qu'un champ portait une aide ou une erreur sous lui, c'est le bas de l'aide qui s'alignait : sur « Routes de
l'équipe », le motif flottait **43 px** au-dessus de l'équipe et du jour, et les boutons s'empilaient dans une cellule
étroite. Le contrôle d'alignement existant regroupait les éléments par tranches de 8 px : un écart de 43 px passait
pour une autre rangée, et rien n'échouait.

## Décision

1. **Un composant commun `.ts-formulaire`** (`styles/composants.css`) : grille `repeat(auto-fit, minmax(min(100%,
   14rem), 1fr))` — une colonne sur téléphone, autant que la largeur en admet au-delà; colonne réglable par
   `--ts-formulaire-colonne`.
2. **Chaque `.ts-champ` y est une sous-grille de cinq pistes** (intitulé, contrôle, aide, erreur ou état,
   suggestions d'une autocomplétion). La piste des contrôles est commune à la rangée : les contrôles partagent leur
   haut et leur hauteur, quelle que soit la longueur de l'intitulé ou la présence d'une aide. L'intitulé s'aligne en
   bas de sa piste, au plus près du contrôle.
3. **Tout autre enfant prend la largeur entière** ; les boutons vont dans `.ts-formulaire__actions`, rangée propre
   sous les champs. Un bouton direct garde sa largeur (`justify-self: start`).
4. **Espacement par le bas de chaque enfant**, non par `row-gap` : un écart de grille s'ajouterait entre les pistes
   vides d'un champ sans aide et triplerait l'espace entre deux champs empilés.
5. **Contrôles et largeurs** : `min-width: 0` sur le champ et `width: 100%` sur le contrôle — une option de liste
   longue élargissait sinon la piste, débordait sur téléphone et faisait se chevaucher les intitulés voisins.
6. **Deux portes** :
   - e2e `verifierLesChampsAlignes` (`e2e/librairie/mise-en-page.ts`), appelée à chaque écran et chaque largeur
     par `mise-en-page.spec.ts` (rejouée dans Edge en CI) et par la sonde OVH : deux contrôles côte à côte dont les
     hauts diffèrent de moins que leur hauteur doivent avoir le même haut et la même hauteur à 2 px près; un bouton
     voisin s'aligne sur le haut ou le bas du contrôle. Elle échoue sur l'ancienne version de « Routes » (43 px).
   - statique `outils/verifier-champs-alignes.mjs` : aucun conteneur aligné par le bas ne range deux champs ou un
     champ suivi d'une aide. Elle couvre les formulaires qu'aucun scénario n'ouvre. Seule exception admise : la barre
     de recherche (un champ sans aide et son bouton).

## Options écartées

- **`align-items: start` seul** : aligne tant que les intitulés tiennent sur une ligne; un intitulé qui passe à la
  ligne à 768 px redécale le contrôle. Le défaut ne fait que se déplacer.
- **Hauteur fixe des intitulés et des aides** : tronque ou réserve de l'espace vide; incompatible avec l'agrandissement
  du texte (1.4.4) et l'espacement du texte (1.4.12).
- **Corriger chaque grille locale** : c'est ce qui avait produit 43 variantes; la suivante aurait dérivé de nouveau.
- **Contrôle visuel par capture** : ne dit pas *quoi* est désaligné et échoue sur tout changement de police.

## Conséquences

- Les formulaires en rangées de l'application passent par `.ts-formulaire`; les grilles locales alignées par le bas
  disparaissent. Les boutons d'un formulaire forment leur propre rangée — au lieu de se loger, selon la largeur, à
  côté du dernier champ ou sous lui.
- Les intitulés de ces formulaires prennent le style commun `.ts-champ__intitule`.
- Les sous-grilles exigent Chrome/Edge 117, Firefox 71 et Safari 16 — postes et téléphones visés depuis ADR-0146.
- La sonde OVH efface désormais les témoins entre deux rôles : elle s'arrêtait au premier rôle déjà connecté, et six
  rôles sur dix n'étaient pas balayés.
