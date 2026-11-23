# Cas d'essai — US-426 : comparer la route exécutée à la route planifiée, et motiver les écarts

- **Exigence** : Devis 6.6 — conserver la **route planifiée** et la **route exécutée** (arrivées et départs
  réels), et les **motifs des écarts**.
- **Objets essayés** : `RouteExecutee.comparer`, `JustificationDEcart` (domaine); `SuivreLaRouteExecutee`
  (application) — ADR-0070.
- **Fonctionnalités** : `src/bdd/resources/bdd/domaine/route/route-executee.feature` (domaine).
- **Autres preuves** : `RouteExecuteeTest`, `RouteExecuteeApplicationTest`, `RouteExecuteeSurPostgresTest`,
  Karma `routes.spec.ts`, e2e `routes.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite prévue à 09:00, arrivée réelle à 09:10; tolérance 15 min | Comparer | « À l'heure », écart +10 min, rien à justifier | 6.6 : l'écart se mesure, la tolérance de l'établissement s'applique |
| CE-02 | Visite prévue à 09:00, arrivée réelle à 09:40 | Comparer | « Arrivée en retard », écart +40 min, à justifier | 6.6 : un écart hors tolérance se motive |
| CE-03 | Visite prévue à 10:00, arrivée réelle à 09:30 | Comparer | « Arrivée en avance », écart −30 min, à justifier | 6.6 : l'avance est aussi un écart |
| CE-04 | Deux visites prévues 09:00 puis 10:00, faites dans l'ordre inverse | Comparer | Les deux sont hors séquence, à justifier | 6.6 : la séquence exécutée se compare à la séquence planifiée |
| CE-05 | Visite prévue, aucun service rendu confirmé | Comparer | « Non constatée », à justifier | 6.6 : ce qui n'a pas été fait se voit |
| CE-06 | Une justification sans motif | Justifier | Refus : le motif est obligatoire | 6.6 : un écart se motive par une valeur du référentiel |
| CE-07 | Une visite à l'heure et dans l'ordre | Justifier | Refus : « aucun écart à justifier » | 6.6 : on ne motive que les écarts (application) |
| CE-08 | Un retard justifié « Circulation », puis rejustifié « Urgence chez un usager » | Relire la route exécutée | La justification la plus récente fait foi; la première reste conservée | 6.6 : motifs en ajout seul |
