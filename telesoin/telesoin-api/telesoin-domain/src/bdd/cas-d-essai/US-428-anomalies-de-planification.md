# Cas d'essai — US-428 : signaler aux responsables les anomalies de planification

- **Exigence** : Devis 6.7 — détecter les interventions impossibles à planifier, demeurées non assignées ou avec
  chevauchement impossible, et les signaler aux responsables.
- **Objets essayés** : `AnomaliesDePlanification.detecter` (domaine); `SignalerLesAnomaliesDePlanification`
  (application) — ADR-0072.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/anomalies-de-planification.feature`.
- **Autres preuves** : `AnomaliesDePlanificationTest`, `RoutesApplicationTest` › anomalies, Karma
  `anomalies-de-planification.spec.ts`, e2e `routes.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une intervention prévue sans intervenant | Relever | « Intervention prévue que personne ne tient » | 6.7 : la non-assignée est signalée |
| CE-02 | inf.a tient deux interventions de 09:00 à 10:00 et de 09:30 à 10:30 | Relever | Un chevauchement de inf.a, nommant l'autre intervention | 6.7 : le chevauchement est signalé |
| CE-03 | inf.a tient deux interventions qui se suivent sans se chevaucher | Relever | Aucune anomalie | 6.7 : rien n'est signalé à tort |
| CE-04 | Une intervention sans intervenant, annulée | Relever | Aucune anomalie | 6.7 : seules les prévues comptent |
| CE-05 | Une intervention que le plan de routes du jour n'a pas pu placer | Relever | « Aucune route n'a pu accueillir l'intervention », avec la raison du plan (application) | 6.7 : l'impossible à placer est signalé avec sa raison |
