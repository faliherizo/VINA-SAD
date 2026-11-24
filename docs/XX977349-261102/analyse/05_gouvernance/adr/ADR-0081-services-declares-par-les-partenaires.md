# ADR-0081 — Les services rendus hors plan, déclarés par les partenaires

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **8.5** (les partenaires confirment les services dispensés et signalent les écarts) et **7.6**
  (plusieurs mécanismes de confirmation selon les profils)
- **S'appuie sur** : ADR-0043 (mécanismes de confirmation), ADR-0047 (partenaires, portail, mandats)
- **Migration** : Liquibase 122

## Contexte et problème

Le partenaire confirmait déjà, depuis son portail, les visites que l'établissement planifie sur la demande mandatée
(`ModeDeConfirmation.PAR_LE_PARTENAIRE`, ADR-0047). Un service qu'il rendait sans que personne l'ait planifié — une
visite supplémentaire, un appel imprévu — ne pouvait pas se confirmer, et l'établissement n'en avait aucune trace.

## Décision

Le partenaire **déclare** depuis son portail, sur un mandat en cours, un service rendu hors plan : le jour (entre le
jour où le mandat a été confié et aujourd'hui, au calendrier de l'établissement), la durée (1 à 720 minutes) et ce
qui a été fait. L'équipe qui suit le mandat le **reconnaît**, ou le **conteste** avec un motif, une seule fois. Le
partenaire voit l'état et le motif. Déclarations et décisions sont en ajout seul (`service_declare_partenaire`,
`decision_service_declare`), journalisées, et effacées avec l'usager ou l'établissement par les destructions
consignées.

Le service déclaré ne crée pas d'occurrence ni de service rendu : il reste une **déclaration** à côté du plan, ce
qui laisse intactes la planification, la facturation des prestataires et les indicateurs (aucun service n'y entre
sans décision de l'établissement sur la façon de l'y verser).

Adresses : `GET /api/portail-partenaire/services-declares`, `POST /api/portail-partenaire/mandats/{mandat}/services-declares`,
`GET /api/mandats-partenaires/{mandat}/services-declares`, `POST /api/mandats-partenaires/{mandat}/services-declares/{service}/decision`.

## Options écartées

- Créer une occurrence « réalisée » dès la déclaration : le partenaire écrirait dans le plan de l'établissement sans
  contrôle.
- Verser le service reconnu comme service rendu et le facturer : dépend de la liste des mécanismes attendus
  (question 7.6) et des règles de facturation des ententes; à ajouter derrière la décision « reconnu ».

## Conséquences

- Positives : aucun service du partenaire n'échappe à l'établissement, et chacun reçoit une décision motivée
  (`ServiceDeclareParLePartenaireTest`, `PartenairesApplicationTest` › services déclarés, `ServicesDeclaresSurPostgresTest`,
  `DestructionSurPostgresTest`, BDD US-433, Karma `services-declares.spec.ts`, e2e `partenaires.spec.ts`).
- Négatives : un service reconnu n'entre pas encore dans les services rendus ni dans la facturation.
