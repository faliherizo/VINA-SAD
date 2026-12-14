# Cas e2e — Paramètres de l'établissement : un paramètre par rangée, champs alignés

- **Exigence** : signalement de l'utilisateur du 2026-12-14 (« Administration › Paramètres : aligner les champs, ils
  sont affichés de haut en bas »); DYN-05 (paramètres datés); règles d'interface de CLAUDE.md (alignement effectif,
  aucun recouvrement, aucun débordement) et SGQRI 008 3.0 / WCAG 2.2 AA.
- **Écran** : `/parametres` (Administration › Paramètres); compte « administration ».
- **Données** : l'API simulée commune (`e2e/librairie/api-simulee.ts`) — modules « identite »
  (`motDePasseLongueurMinimale`, 12 à 64) et « plateforme » (`journalPeriodeParDefautJours`, 1 à 90), chacun avec son
  aide sous la valeur.
- **Cause corrigée** : la grille alignait le bas de chaque colonne; l'aide sous la valeur remontait la valeur de
  27,5 px par rapport à la date et au bouton. Intitulés, contrôles et aide occupent désormais trois rangées communes.
- **Contrôles à chaque largeur de référence** (320 à 1680 px) : axe-core sans violation, aucun débordement, aucun
  recouvrement dans un paramètre, cibles d'au moins 24 px (écran du personnel).

| Cas | Largeur | Attendu |
|---|---|---|
| PM-1 | ≥ 768 px | pour chaque paramètre, la date est à droite de la valeur et le bouton « Fixer » à droite de la date; valeur, date et bouton partagent leur bord haut (± 2 px) |
| PM-1 | < 768 px | une colonne : la date sous la valeur, bord gauche commun (± 2 px) |
