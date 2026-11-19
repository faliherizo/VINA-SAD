# Cas d'essai — Lot TI 16 : note de version publiée avant la mise à jour (domaine)

- **Exigence** : Devis 15.3 — « Pour toute mise à jour ayant une incidence sur les utilisateurs sans
  nécessiter une activité de formation, le SOUMISSIONNAIRE doit fournir, préalablement à son
  déploiement en production, une documentation en français présentant les nouveautés,
  modifications, impacts connus et, lorsque requis, les actions attendues des utilisateurs ou
  administrateurs. »
- **Objet essayé** : `NoteDeVersion`, `ContenuDeLaNote`, `ElementDeNote` (ADR-0038).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/plateforme/note-de-version-prealable.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Note 2.4.0 : parution le 1er décembre, effet le 8 | Rédiger avec une nouveauté pour les utilisateurs et une action attendue des administrateurs | Brouillon; deux éléments, rubriques et publics gardés; invisible à l'écran | Les quatre rubriques, par public; un brouillon ne paraît pas |
| CE-02 | Contenu dont la parution est le jour de l'effet | Rédiger | Refusé : la note paraît avant la date d'effet | Publication préalable au déploiement |
| CE-03 | Brouillon avec une nouveauté | Publier le 25 novembre | Publiée; paraît le 1er décembre, pas le 30 novembre; « à venir » le 7, « en vigueur » le 8 | Lisible avant la date d'effet, date d'effet distincte |
| CE-04 | Brouillon avec une nouveauté | Publier le 8 décembre | Refusé | Publiée le jour de l'effet, elle ne serait plus préalable |
| CE-05 | Brouillon avec seulement une action attendue | Publier le 25 novembre | Refusé | Une note publiée annonce une nouveauté ou une modification |
| CE-06 | Note publiée | Modifier, puis republier | Deux refus | Une note publiée est figée |
