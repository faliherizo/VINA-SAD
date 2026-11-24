# Cas d'essai — US-436 : la réconciliation des saisies de terrain en conflit

- **Exigence** : Devis 6.9 — synchroniser les saisies faites hors ligne sans écraser l'état du serveur, et
  réconcilier les conflits.
- **Objets essayés** : `ConflitDeTerrain`, `DecisionDeReconciliation` (domaine); `ReconcilierLesSaisies`
  (application) — ADR-0084.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/tournee/reconciliation-des-saisies-de-terrain.feature`.
- **Autres preuves** : `ConflitDeTerrainTest`, `ReconciliationApplicationTest`, `SaisieRejouableTest`,
  `GererLesTachesTest` › achèvement par le geste, `TourneeSurPostgresTest` › réconciliation,
  `DestructionSurPostgresTest`, `ReconciliationsControllerTest`, Karma `reconciliation-de-saisie.spec.ts`, e2e
  `reconciliation-de-saisie.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Confirmation hors ligne en conflit; le service est à la version 1 | L'équipe applique sous la version 1 | Appliquée sous la version 1 | 6.9 : appliquer sous la version courante |
| CE-02 | Même conflit; le service est passé à la version 2 depuis la lecture | L'équipe applique sous la version 1 | Refus : l'état a changé, rien n'est appliqué | Verrou optimiste : rien n'écrase ce que l'équipe n'a pas vu |
| CE-03 | Note hors ligne en conflit | L'équipe applique, quelle que soit la version | Appliquée | Une note ne remplace rien |
| CE-04 | Confirmation en conflit | L'équipe l'écarte sans motif | Refus | Écarter est motivé |
| CE-05 | Confirmation en conflit | L'équipe l'écarte pour « Visite annulée » | Écartée, motif gardé | 6.9 : aucune saisie n'est perdue, la décision est consignée |
| CE-06 | Conflit déjà écarté | L'équipe l'applique | Refus | Une seule décision |
