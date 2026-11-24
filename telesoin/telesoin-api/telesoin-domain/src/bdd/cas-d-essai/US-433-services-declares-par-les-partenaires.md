# Cas d'essai — US-433 : les services rendus hors plan, déclarés par les partenaires

- **Exigence** : Devis 8.5 — permettre aux partenaires de confirmer les services dispensés et de signaler les écarts
  ou événements nécessitant un suivi.
- **Objets essayés** : `ServiceDeclareParLePartenaire` (domaine); `ServicesDeclaresParLesPartenaires` (application)
  — ADR-0081.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/services-declares-par-les-partenaires.feature`.
- **Autres preuves** : `ServiceDeclareParLePartenaireTest`, `PartenairesApplicationTest` › services déclarés,
  `ServicesDeclaresSurPostgresTest`, `DestructionSurPostgresTest`, Karma `services-declares.spec.ts`, e2e
  `partenaires.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Mandat en cours, confié le 16 novembre; aujourd'hui le 23 | Déclarer un service rendu le 22 | Service à décider | 8.5 : le partenaire confirme un service non planifié |
| CE-02 | Même mandat | Déclarer un service pour le 24 | Refus | Un service se déclare une fois rendu |
| CE-03 | Même mandat | Déclarer un service rendu le 15 | Refus | Pas avant que le mandat soit confié |
| CE-04 | Service déclaré | L'équipe le reconnaît | Reconnu | 8.5 : l'établissement statue |
| CE-05 | Service déclaré | L'équipe le conteste sans motif | Refus | Une contestation est motivée |
| CE-06 | Service reconnu | L'équipe le conteste | Refus | Une seule décision |
