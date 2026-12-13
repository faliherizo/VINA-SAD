# Cas e2e — Type de suivi court ou long terme (US-630)

- **Exigence** : bordereau de prix, items 11 et 12 (addenda no 3); ADR-0250 — le type de suivi de l'épisode ouvert
  est ce que la facturation des usagers lit : la fin prévue le déduit (trois mois au plus : court terme), une
  intervenante peut l'imposer, motif à l'appui. Sans déclaration, le suivi compte au long terme.
- **Écran** : `/usagers/{usager}/notes-et-formulaires`, bloc « Type de suivi : court ou long terme » de la conduite
  du suivi; permission `prise-en-charge.suivis.gerer`.
- **Données** : `e2e/donnees/facturation-des-usagers.json` (`typeDeSuivi`, `declaration`). Double :
  `e2e/librairie/facturation-des-usagers-simulee.ts`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence, aucun débordement ni
  recouvrement, cibles d'au moins 24 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CF-1 | Aucun type déclaré | Ouvrir le dossier | « Type en vigueur : Long terme — aucun type déclaré » |
| CF-2 | Suivi post-opératoire | Fin prévue, « Court terme », motif, « Déclarer » | `PUT …/type-de-suivi {finPrevue, type, motif}`; « Type de suivi déclaré »; la déclaration est listée |
