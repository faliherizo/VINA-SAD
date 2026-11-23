# ADR-0069 — Appliquer le plan de routes aux assignations et aviser les intervenants touchés

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **6.5** (réaffectation rapide d'une route ou d'interventions en cas d'absence, d'urgence ou
  d'imprévu)
- **Story** : US-423 (lot H, partie H2)
- **S'appuie sur** : ADR-0062 (plans de routes versionnés), ADR-0040 (assignations et contrôles, critère 5.3),
  ADR-0044 (retrait motivé d'un intervenant)
- **Migration** : Liquibase 113

## Contexte et problème

Le plan de routes (ADR-0062) proposait des routes sans toucher aux assignations : la réaffectation restait à refaire
à la main, intervention par intervention, et personne n'était prévenu. Le critère 6.5 demande une réaffectation
**rapide** — le plan doit devenir l'assignation, et les intervenants touchés doivent le savoir.

## Options considérées

1. **Appliquer la dernière version du plan en un geste, sous les contrôles d'assignation, et remettre un avis à
   chaque intervenant touché, affiché à son agenda** (retenue).
2. Appliquer automatiquement chaque nouvelle version : écartée, le répartiteur doit pouvoir relancer et comparer
   avant d'engager les équipes.
3. Aviser par une tâche ou par courriel : écartée — la tâche exige un usager et un épisode de suivi, et le courriel
   fait sortir de la plateforme l'horaire d'un usager.

## Décision

Option 1.

- **Domaine** (`D/route/`) : `ApplicationDuPlan.calculer` (pur) — chaque étape d'une route confie son intervention à
  l'intervenant de la route; une intervention introuvable, annulée ou suspendue, déjà commencée ou **conjointe**
  (plusieurs intervenants) reste telle quelle, avec sa raison; ce qui ne change pas n'est pas appliqué.
  `AvisDAffectation` (confiée ou retirée, motif en clair, prise de connaissance unique); port `DepotAvisDAffectation`.
- **Application** : `AppliquerLePlanDeRoutes` — permission de planifier, motif obligatoire (référentiel
  `motif-de-transfert`), contrôles d'assignation par intervention (compétences, disponibilité, chevauchements) et
  décision unique : un conflit bloquant refuse le tout, des avertissements exigent un motif d'acceptation; l'intervenant
  sortant est retiré (`Retrait`, ADR-0044); écritures et avis en **une transaction**. `ConsulterMesAvisDAffectation` —
  l'intervenant connecté lit ses avis de trente jours et en prend connaissance; l'avis d'un autre est introuvable.
- **Infrastructure** : tables `avis_d_affectation` et `prise_de_connaissance_d_avis`, en ajout seul;
  `POST /api/planification/equipes/{equipe}/routes/application`, `GET /api/planification/mes-avis-d-affectation`,
  `POST …/{identifiant}/prise-de-connaissance`; écran des routes (« Appliquer aux assignations ») et encart
  « Changements à mes interventions » à l'agenda.

## Conséquences

- Positives : la réaffectation est un geste, contrôlé, motivé et tracé; chaque intervenant touché est avisé dans la
  plateforme (`ApplicationDuPlanTest`, `RoutesApplicationTest`, `ApplicationDuPlanSurPostgresTest`, BDD US-423, e2e
  `routes.spec.ts`).
- Négatives : l'avis n'est pas poussé hors de l'application (aucune notification mobile ni courriel); une
  intervention conjointe se réaffecte à la main; le plan lui-même vient de l'optimiseur sur bac à sable (ADR-0062).

## Décisions à faire valider

1. Une notification poussée à l'application mobile de l'intervenant (canal et contenu sans renseignement de santé).
2. La durée de visibilité des avis (trente jours) et leur conservation.
