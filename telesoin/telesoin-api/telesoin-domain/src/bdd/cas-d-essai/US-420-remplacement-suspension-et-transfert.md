# Cas d'essai — US-420 : remplacement, suspension et transfert de charge (domaine)

- **Exigence** : Devis 2.7 — « continuité des suivis lors d'un changement d'intervenant, d'une absence,
  d'un remplacement ou d'un transfert de charge de cas, sans perte des tâches en cours »; 5.5 —
  « transférer ou réassigner une intervention […] avec traçabilité »; 5.11 — « suspendre […] ou reprendre
  les services concernés […] en conservant l'historique, le motif, les dates et les interventions
  touchées »; 5.12 — « transférer en bloc une charge de cas sans perdre […] ».
- **Objet essayé** : `OccurrenceDIntervention.remplacer/suspendre/reprendre`, `SuspensionDesServices`,
  `PerimetreDuTransfert`, `TransfertDeCharge` (ADR-0044), sans E/S, instants fixes.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/continuite/remplacement-suspension-et-transfert.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Occurrence de mardi assignée à inf.a | inf.a remplacée par inf.b, motif « absence » | inf.b participe, le retrait d'inf.a garde son motif | Remplacement tracé (5.5) |
| CE-02 | inf.a déjà remplacée par inf.b | inf.a réassignée à la même occurrence | Refus « retiré » | Un retiré ne revient pas |
| CE-03 | Occurrence suspendue | Remplacement d'inf.a | Refus « suspendue » | Seule une occurrence prévue change |
| CE-04 | Suspension de l'usager du mardi, jusqu'à nouvel ordre | Contrôle de l'occurrence de mardi et de celle d'un autre usager | Seule la sienne est visée | Interventions touchées (5.11) |
| CE-05 | Suspension de mardi, reprise le jeudi | Contrôle des occurrences de mardi et de jeudi | Seule celle de jeudi est rendue | Reprise à compter de son jour |
| CE-06 | Suspension commençant hier | Création | Refus « passé » | Pas de suspension rétroactive |
| CE-07 | Transfert en bloc d'inf.a à inf.b à compter de mercredi | Contrôle des occurrences de mardi et de mercredi | Seule celle de mercredi est visée | Date d'effet (2.7) |
| CE-08 | Transfert dont aucun élément ne passe | Inscription du transfert | Refus « Rien à transférer » | Pas de transfert vide (5.12) |
| CE-09 | Transfert d'une tâche passée et d'une autre laissée en place | Inscription | 1 transférée, 1 laissée en place | Rapport sans perte silencieuse |
