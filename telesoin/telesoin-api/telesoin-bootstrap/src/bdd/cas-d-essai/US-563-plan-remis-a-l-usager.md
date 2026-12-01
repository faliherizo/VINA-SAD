# Cas d'essai — US-563 : le plan remis à l'usager (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 4.2, précisé par l'addenda 1 — Q19 : « Plan remis à l'usager en **format électronique ou
  imprimable**. Un espace usager n'est pas exigé. » Sécurité : refus par défaut, cloisonnement des établissements
  (FONC-T01), lecture journalisée.
- **Objet essayé** : `GET /api/plans-d-intervention/usagers/{usager}/{plan}/remise?version=&langue=`
  (`PlanRemisController`, `RemettreLePlanALUsager`, `PlanRemisEnPdf`), ADR-0179, dans l'application démarrée sur
  PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plans/plan-remis-a-l-usager.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf; l'usagère Louise Tremblay inscrite; son PTI ouvert il y a
  dix jours (version 1), révisé aujourd'hui (version 2, objectif « Cicatrisation complète »).

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | remise par l'intervenante, sans version ni langue | 200, un PDF « plan-d-intervention-v2.pdf », non mis en cache, l'objectif de la version 2; la remise journalisée, Louise nommée | Par défaut, la version en vigueur, en français (Q19) |
| CE-02 | — | remise de la version 1, en anglais, par le pilotage | 200, « Intervention plan handed to the user », la version 1 dite remplacée | Version désignée, situation dite, langue choisie |
| CE-03 | — | remise en « de » | 422, « Le plan ne se remet pas en « de » » | Seules les langues rédigées sont offertes |
| CE-04 | — | remise de la version 9 | 404 | Une version absente ne se remet pas |
| CE-05 | — | remise de la version 0 | 400 | Validation du format |
| CE-06 | — | remise par un compte d'usager | 403 | Refus par défaut |
| CE-07 | — | remise depuis un autre établissement | 404 | Cloisonnement, sans dire que le plan existe |
