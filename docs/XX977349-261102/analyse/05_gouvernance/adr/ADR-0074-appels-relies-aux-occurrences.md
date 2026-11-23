# ADR-0074 — Relier un appel à l'occurrence planifiée qu'il réalise

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **5.8** (planifier et suivre, dans un même agenda, visites, appels, téléconsultations,
  rencontres, interventions conjointes et activités de coordination)
- **Story** : US-430 (lot E, partie E8)
- **S'appuie sur** : ADR-0040 (agenda unifié), ADR-0043 (services rendus), appels audio et vidéo (section 10.6)
- **Migration** : Liquibase 116

## Contexte et problème

Un appel ou une téléconsultation se planifiaient à l'agenda et leur service rendu se confirmait comme celui d'une
visite (ADR-0043), mais l'appel réellement tenu dans la plateforme (`/api/appels`) ne rejoignait pas l'occurrence : le
suivi du réalisé reposait sur une saisie de mémoire.

## Options considérées

1. **Relier, depuis l'écran du service rendu, un appel tenu avec l'usager le jour de l'occurrence; ses heures de
   conversation se reprennent dans le constat** (retenue).
2. Ajouter l'occurrence à l'ouverture de l'appel : écartée pour l'instant — elle change le parcours d'appel et ses
   écrans, et l'appel immédiat (rappel de l'usager) n'a souvent pas d'occurrence.
3. Confirmer d'office le service rendu à la fin de l'appel : écartée — le constat (statut, tâches, lieu) reste un
   jugement de l'intervenant.

## Décision

Option 1.

- **Domaine** (`D/servicerendu/`) : `AppelTenu` (ouverture, conversation si l'appel a abouti); `LienDAppel` et sa
  règle : même usager, même jour; ports `AppelsTenus` et `DepotLiensDAppel`.
- **Application** : `RelierLesAppels` — les appels du jour avec l'usager, reliés ou à relier; relier exige la
  permission de confirmer l'occurrence; relier deux fois ne relie qu'une fois.
- **Infrastructure** : table `lien_appel_occurrence` en ajout seul; `AppelsDesOccurrencesJdbc` lit `session_appel`;
  `GET/POST /api/services-rendus/occurrences/{occurrence}/appels`; encart « Appels avec l'usager ce jour-là » et
  « Reprendre ces heures » sur l'écran du service rendu.

## Conséquences

- Positives : l'appel planifié se suit jusqu'au réalisé, avec des heures mesurées (`AppelsDesOccurrencesTest`,
  `ServicesRendusApplicationTest` › appels, `AppelsDesOccurrencesSurPostgresTest`, BDD US-430, Karma, e2e).
- Négatives : un appel tenu hors de la plateforme (téléphone ordinaire) reste à saisir; les consultations consignées
  au dossier de santé ne sont pas encore reliées.
