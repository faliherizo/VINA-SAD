# ADR-0117 — Repousser une anomalie de planification revenue à l'identique

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **6.7**
- **Story** : US-479
- **Révise** : ADR-0109 (option 3 de la veille, alors écartée)
- **Migration** : Liquibase 158

## Contexte et problème

La veille de l'agenda (ADR-0109) n'annonce une anomalie qu'une fois, par son empreinte dans la clé d'idempotence de
la boîte d'envoi. Conséquence déclarée : une intervention assignée puis de nouveau laissée sans intervenant ne
s'annonçait plus jamais. Le responsable la croyait réglée.

## Options considérées

1. **Retenir ce que chaque passage relève, avec un rang d'apparition; le rang entre dans la clé d'idempotence**
   (retenue).
2. Entrer le jour ou l'heure dans la clé : écartée — répète une anomalie qui dure, et tait celle qui revient le
   même jour.
3. Entrer dans l'empreinte l'instant de la dernière assignation : écartée — un chevauchement se résout et revient
   aussi par un déplacement, une absence ou l'autre intervention, sans que l'assignation change.

## Décision

Table `anomalie_relevee` (établissement, équipe, empreinte) : rang, en cours ou résolue et depuis quand, début de
l'intervention. Aucun usager ni renseignement de santé; cloisonnée; une ligne s'efface dès que l'intervention a
commencé. À chaque passage, l'anomalie relevée garde son rang si elle durait, prend le suivant si elle était résolue
(`AnomalieRelevee`). Les annonces se déposent **avant** que le passage ne soit retenu : interrompu, il se reprend avec
le même rang, donc la même clé. Une non assignée que le dernier plan de routes a laissée n'est tue que si ce plan est
postérieur à sa dernière résolution.

## Conséquences

- Positives : une anomalie revenue atteint les responsables, sans répétition tant qu'elle dure; le premier rang garde
  l'ancienne clé, donc rien n'est réannoncé à la mise à niveau.
- Négatives : un état de plus à tenir; l'horizon réduit puis rallongé par l'établissement vaut une résolution puis un
  retour; une anomalie résolue et revenue entre deux passages ne se distingue pas d'une anomalie qui dure.
