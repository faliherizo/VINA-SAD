# Cas d'essai — US-423 : appliquer le plan de routes aux assignations et aviser les intervenants touchés

- **Exigence** : Devis 6.5 — « réaffectation rapide d'une route ou d'interventions en cas d'absence, d'urgence ou
  d'imprévu ».
- **Objets essayés** : `ApplicationDuPlan.calculer`, `AvisDAffectation` (domaine); `PlanifierLesRoutes.appliquer`,
  `ConsulterMesAvisDAffectation` (application) — ADR-0069.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/route/application-du-plan.feature` (CE-01 à CE-04, CE-10).
  Les cas qui passent par l'application (CE-05 à CE-09 : contrôles d'assignation, plan absent, motif, avis et
  prise de connaissance, vie privée) sont éprouvés par `RoutesApplicationTest` (classe imbriquée « Application ») et,
  de l'API à PostgreSQL, par `ApplicationDuPlanSurPostgresTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite chez Louise non assignée; le plan la met sur la route de inf.a | Appliquer le plan | inf.a assignée; un avis « ajoutée » pour inf.a | 6.5 : le plan devient l'assignation |
| CE-02 | Visite assignée à inf.b (absente); le plan la met chez inf.a | Appliquer le plan avec le motif « Absence » | inf.b remplacée par inf.a, retrait motivé; avis « retirée » pour inf.b, « ajoutée » pour inf.a | 6.5 : réaffectation motivée, intervenants avisés |
| CE-03 | Visite déjà assignée à inf.a; le plan la laisse chez inf.a | Appliquer | Rien ne change, aucun avis | 6.5 : seul ce qui change est appliqué |
| CE-04 | Intervention conjointe (inf.a et inf.b); le plan la met chez inf.c | Appliquer | Laissée telle quelle et nommée « conjointe, à réaffecter à la main » | 6.5 : rien n'est deviné pour une intervention conjointe |
| CE-05 | Le plan met une visite chez inf.a, qui n'a pas la compétence requise | Appliquer sans motif d'acceptation | Refus : le conflit est dit, rien n'est écrit | 5.3 : les contrôles d'assignation valent aussi pour le plan |
| CE-06 | Aucun plan de routes pour l'équipe ce jour-là | Appliquer | Refus : « optimisez d'abord les routes » | 6.5 : on n'applique qu'un plan qui existe |
| CE-07 | Une réaffectation sans motif | Appliquer | Refus : « choisissez un motif » | 6.5 : une réaffectation dit pourquoi |
| CE-08 | inf.a a deux avis non lus | Consulter ses avis, puis prendre connaissance du premier | Deux avis, du plus récent au plus ancien; le premier marqué lu, l'autre non | 6.5 : l'intervenant touché est avisé et en prend connaissance |
| CE-09 | Un avis de inf.a | inf.b tente d'en prendre connaissance | Refus : avis introuvable | Vie privée : chacun ne voit que ses avis |
| CE-10 | Visite déjà commencée | Appliquer un plan qui la déplace | Laissée telle quelle (« déjà commencée ») | 6.5 : on ne réaffecte pas ce qui a lieu |
