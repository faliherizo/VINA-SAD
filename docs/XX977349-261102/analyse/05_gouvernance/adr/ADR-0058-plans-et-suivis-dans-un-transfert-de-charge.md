# ADR-0058 — Plans d'intervention et épisodes de suivi dans un transfert de charge

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **5.12** (transférer en bloc une charge de cas sans perdre les tâches, rendez-vous,
  plans et suivis associés)
- **Story** : US-512 (lot E3, suite)
- **Modifie** : ADR-0044 (continuité, remplacements, suspensions et transferts de charge), décision à faire
  valider n° 2 (« les plans d'intervention restent hors du transfert automatique »)
- **Migration** : Liquibase 102

## Contexte et problème

Le lot E3 (ADR-0044) transfère les interventions planifiées (rendez-vous compris), les tâches ouvertes et les
demandes de services, chacune par l'adaptateur `ChargeDUnAutreModule` de son module. Deux natures manquaient
à la ligne 5.12 :

- un **plan d'intervention** dont un élément actif nomme l'intervenant qui part comme responsable continuait
  de le nommer : l'intervenant qui reçoit n'y figurait pas, et rien ne signalait l'écart;
- l'**épisode de suivi** de l'usager reste tenu par son équipe; si l'intervenant qui reçoit n'est pas membre
  de cette équipe, la portée d'équipe lui cache le suivi qu'on vient de lui confier.

ADR-0044 avait écarté la réécriture des plans : « une version de plan est un acte clinique de son auteur ».

## Facteurs de décision

- Aucune perte : ce qui ne passe pas est nommé, avec sa raison, à l'aperçu comme au rapport.
- Un plan est en ajout seul (Liquibase 077) : ce qui a été écrit ne se réécrit pas.
- Chaque module garde ses droits, sa portée, son historique et son journal (ADR-0044) : le transfert ne lit
  ni n'écrit les tables d'un autre module.
- Ajouter une nature = ajouter un adaptateur, sans modifier `TransfererLaCharge`.

## Options considérées

1. **Plan — nouvelle version motivée** (retenue) : la dernière version confie-t-elle un élément actif à
   l'intervenant qui part? Le plan reçoit une version où l'intervenant qui reçoit le remplace sur ces seuls
   éléments (s'il y figurait déjà, l'intervenant qui part se retire simplement), datée du jour d'effet, motivée
   « Transfert de charge à … : <motif> ». Les éléments atteints ou cessés gardent qui les portait.
2. Plan — signalement seul « à réviser » (ADR-0044) : écartée; le rapport dirait qu'un plan est perdu de vue
   sans rien faire pour l'éviter, ce que 5.12 exclut.
3. Plan — modification en place des responsables : écartée; contraire à l'ajout seul et à la lecture des
   versions (critère 4.11).
4. **Épisode — passe à l'équipe de l'intervenant qui reçoit** (retenue), dans le transfert du suivi d'un
   usager, quand il n'en est pas membre et que son équipe est **sans ambiguïté** (une seule équipe active);
   sinon il reste en place, avec la raison.
5. Épisode — déplacé aussi dans un transfert en bloc : écartée; un épisode est tenu par une équipe, non par
   l'intervenant qui part, et un départ ne change pas l'équipe des usagers de ses collègues.

## Décision

Options 1 et 4.

- **Domaine** : `ElementDuPlan.estConfieA` / `confier`, `PlanDIntervention.estConfieA` / `confier(type,
  Passation, Auteur)`, qui passe par `reviser` (version lue = dernière, continuité, conformité du type);
  `EpisodeSuivi.reattribuer(equipe, motif, auteur, instant)` inscrit la réattribution motivée à l'historique.
- **Application** : `ConfierLesPlans` (permission `dossier-sante.plans.confier`, portée de l'usager; un plan
  hors de la portée de la personne est nommé avec son empêchement) et `ConfierLesSuivis` (permission
  `telesurveillance.suivis.reattribuer`; acte `REATTRIBUER_SUIVI`). Le port `DepotPlansDIntervention` gagne
  `usagersConfiesA(etablissement, compte)`, pour qu'un transfert en bloc ne relise que les plans utiles.
- **Infrastructure** : adaptateurs `ChargeDesPlans` (module `dossier-sante`) et `ChargeDesSuivis` (module
  `telesurveillance`); natures `PLAN` et `SUIVI` admises au rapport (Liquibase 102).

**Qui enregistre la version?** La personne qui transfère, en son nom. Elle tient une permission **propre**,
`dossier-sante.plans.confier`, distincte de la rédaction (`dossier-sante.plans.rediger`) : elle ne permet que
de changer qui porte les éléments actifs, sans rien changer à ce que le plan dit (problématique, objectif,
moyens, échéance, résultats, état). De même, `telesurveillance.suivis.reattribuer` ne permet que de changer
l'équipe d'un épisode, non de le suspendre ou de le clore (`telesurveillance.suivis.gerer`). Le modèle de rôle
« Pilotage clinique », qui transfère les charges (`planification.continuite.gerer`), reçoit les deux; une
personne qui ne les a pas voit « Plan d'intervention » ou « Épisode de suivi » parmi les natures non offertes,
comme pour les autres modules. Option écartée : accorder au pilotage la rédaction des plans, droit clinique
plus large que le geste.

## Conséquences

- Positives : 5.12 couvre les cinq natures nommées par le Devis; l'historique du plan dit qui portait quoi et
  depuis quand; l'intervenant qui reçoit voit le suivi qu'on lui confie.
- Négatives : un transfert en bloc ajoute une version à chaque plan concerné (une par plan, pas par élément);
  le motif de la version est abrégé au-delà de 500 caractères (le rapport du transfert garde le texte entier).
- Hors portée : choix de l'équipe quand l'intervenant qui reçoit en a plusieurs (l'épisode reste en place et
  l'aperçu le dit); cosignature requise par une règle de signature (ADR-0041) : la nouvelle version suit le
  circuit habituel.

## Décisions à faire valider

1. La version de plan créée par un transfert est-elle acceptable sous le nom de la personne qui transfère, au
   titre de la seule permission `dossier-sante.plans.confier`?
2. Quand l'intervenant qui reçoit est membre de plusieurs équipes, faut-il proposer le choix à l'aperçu?
