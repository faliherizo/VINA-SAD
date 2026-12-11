# ADR-0218 — Avis au partenaire des modifications : sources d'avis inscrites, relues des faits

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **8.6** (« notifie les partenaires des nouvelles demandes, modifications, échéances et actions
  requises »), **8.3** (séparation stricte des données de chaque partenaire)
- **S'appuie sur** : ADR-0047 (portail et avis relus des faits, AD-26), ADR-0059 (invitation par courriel),
  ADR-0080 (pièces partagées), ADR-0081 (services déclarés), ADR-0089 (pièces déposées), ADR-0178 (plans partagés),
  ADR-0028 (consentement par finalité)
- **Story** : US-617 (revue finale du 2026-12-10, critère 8.6)

## Contexte et problème

Le fil des avis du portail (`FilDesAvis`, ADR-0047) se recompose à chaque lecture à partir des faits : orientations,
mandats, messages, prises en charge, échéances et ententes. L'invitation par courriel (ADR-0059) part du même fil.

La revue finale a relevé un écart : les **modifications** n'étaient avisées que par un retrait d'orientation, une fin
de mandat ou un message. Aucun avis ne partait quand l'établissement :

- changeait l'échéance ou la priorité d'une demande confiée;
- partageait une pièce ou la retirait du partage;
- acceptait ou refusait une pièce déposée;
- reconnaissait ou contestait un service déclaré;
- mettait en vigueur une nouvelle version d'un plan partagé.

Chacun de ces gestes est déjà gardé en ajout seul par le module qui le porte : l'historique de la demande, les
partages, les décisions sur les dépôts et les services, les versions du plan. Il fallait décider comment les faire
entrer dans le fil, sans qu'un module lise les tables d'un autre et sans qu'un partenaire apprenne quoi que ce soit
d'un mandat qui n'est pas le sien.

## Options considérées

1. **Ajouter des branches à `AvisDuPortail`**, une par famille de faits, en lui passant les dépôts de chacune.
2. **Une table d'avis alimentée par des événements de domaine** publiés à chaque geste (priorisation, partage,
   décision…) et lue par le portail.
3. **Des sources d'avis inscrites** (`SourceDesAvis`) : chaque famille relit ses faits par le port de son module et
   rend des `ModificationAAviser`; la composition inscrit la liste des sources; le fil refuse toute modification qui
   nomme un autre partenaire.

## Décision

L'option 3 est retenue.

**Domaine.** `ModificationAAviser` (nature, partenaire, référence, instant) est l'objet valeur qu'une source rend.
`FilDesAvis.modification(partenaire, modification)` l'ajoute dans la fenêtre de rappel de 30 jours, mais lève
`AvisEtrangerAuPartenaire` si la modification nomme un autre partenaire. Le cloisonnement ne dépend donc pas de la
justesse de chaque source : c'est un invariant du fil.

`NatureDAvis` gagne neuf natures :

- `PRIORITE_DE_LA_DEMANDE_MODIFIEE` et `ECHEANCE_DE_LA_DEMANDE_MODIFIEE`;
- `PIECE_PARTAGEE` et `PIECE_RETIREE_DU_PARTAGE`;
- `DEPOT_ACCEPTE` et `DEPOT_REFUSE`;
- `SERVICE_DECLARE_RECONNU` et `SERVICE_DECLARE_CONTESTE`;
- `PLAN_PARTAGE_MODIFIE`.

Un dépôt refusé et un service contesté attendent un geste du partenaire, qui doit redéposer ou répondre au motif. Ils
passent donc avant les simples avis.

**Application.** `SourceDesAvis` reçoit un `SuiviDuPartenaire` : le partenaire, ses mandats **en cours dont l'usager
admet le partage**, le prédicat du consentement et l'horloge de l'établissement. Cinq sources sont inscrites :

| Source | Faits relus | Port |
|---|---|---|
| `AvisDesDemandesConfiees` | Lignes `PRIORISATION` et `ECHEANCE` de l'historique, consignées après que le mandat a été confié | `DepotDemandes.historique` |
| `AvisDesPiecesPartagees` | Partage, et son retrait | `DepotPartagesDePieces.desMandats` |
| `AvisDesPiecesDeposees` | Décision sur un dépôt | `DepotPiecesDeposees.desMandats` |
| `AvisDesServicesDeclares` | Décision sur un service déclaré | `DepotServicesDeclares.desMandats` |
| `AvisDesPlansPartages` | Version en vigueur entrée en vigueur après l'accord de l'accès, sur un accès en vigueur et un usager qui admet le partage | `DepotPlansPartages.accesDuPartenaire`, `PlansPourLesPartenaires.enVigueur` |

L'avis désigne le mandat, ou l'accès au plan pour un plan partagé, jamais la pièce, le service ou le plan lui-même.
`PortailDuPartenaire` et `InviterLesPartenaires` reçoivent `SourcesDesAvis`. Le courriel d'invitation signale donc
aussi les modifications, toujours avec son texte fixe.

**Composition.** Chaque source est un composant `SourceDesAvis` de `ConfigurationPartenaires`; le portail et l'invitation
reçoivent la liste que Spring assemble, enveloppée dans `SourcesDesAvis` (un enregistrement : Spring ne pourrait pas l'envelopper d'un aspect s'il en faisait un composant). Une famille nouvelle s'ajoute par un composant de plus, sans toucher ni aux
autres sources ni au fil (OCP).

**Persistance.** Aucune table et aucun changeset Liquibase. Les natures tiennent dans
`invitation_au_portail_avis.nature` (40 caractères), et un essai du domaine le vérifie.

## Conséquences

- Critère 8.6 : chaque modification nommée par la revue finale s'avise au portail et déclenche l'invitation par
  courriel.
- Invariant de sécurité vérifié à trois niveaux :
  - le domaine : `ModificationsAAviserTest`, BDD domaine CE-03;
  - l'application : `AvisDesModificationsApplicationTest` › séparation stricte, dont une source fautive qui arrête le
    portail, BDD application CE-02;
  - PostgreSQL : `PartenairesSurPostgresTest` › `avisDesModifications`, avec deux partenaires.
- Les gestes faits avant le mandat, sur un mandat terminé ou sur un usager qui refuse le partage ne s'avisent pas.
- Chaque lecture du portail interroge cinq sources de plus. Elles lisent par mandats, avec les index existants, et
  la lecture reste bornée par le nombre de mandats en cours du partenaire.
- À l'écran, l'avis d'une modification mène au mandat qu'il désigne (`sections-du-portail.ts`). Celui d'un plan
  partagé n'a pas de bouton : le plan se lit dans la section des plans.

## Options écartées

- **Option 1** : chaque famille nouvelle aurait modifié `AvisDuPortail`, qui aurait accumulé les dépôts de cinq
  modules. C'est une violation de l'OCP et de la responsabilité unique.
- **Option 2** : une table parallèle aux faits contredit AD-26. Le fil se relit des faits, pour qu'un avis ne puisse
  pas diverger de ce qu'il annonce. Il aurait aussi fallu publier un événement dans cinq cas d'utilisation, migrer
  une table et rattraper les gestes passés. Les faits sont déjà gardés en ajout seul : les relire suffit.
