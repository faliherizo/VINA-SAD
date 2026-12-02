# Cas d'essai — US-575 : une occurrence de l'agenda lue par son identifiant (application)

- **Exigence** : Devis 5.2, 5.3, 5.5, 5.8 et 5.11 (agenda, planification, réassignation, annulation et report d'une
  occurrence); maquette de la refonte, écran E09, question Q-E01-2 : « « Régler » une anomalie ouvre l'agenda sur
  l'occurrence — l'agenda accepte `?occurrence=` ». ADR-0181, note 8.
- **Objet essayé** : `LireUneOccurrence.lire` (couche application), annoté `@Journalise(CONSULTER_L_AGENDA)`, sur
  le port existant `SourcesDeLaPlanification` (la vue rendue est le DTO `VueOccurrence` de l'agenda, jamais
  l'entité); sur double (`PlanificationApplicationTest$UneOccurrence`) et sur PostgreSQL réel, journal compris
  (`OccurrenceDeLAgendaSurPostgresTest`).
- **Point d'entrée** : `GET /api/planification/occurrences/{occurrence}` → la `VueOccurrence` de l'agenda (jour,
  heures locales, mode, service, priorité, lieu, usager, équipe, participants, compétences, statut en mots,
  récurrence, consignes de sécurité).
- **Fonctionnalité** : à écrire en Gherkin à la passe des scénarios BDD, sous
  `src/bdd/resources/bdd/application/planification/une-occurrence-de-l-agenda.feature`, à partir de ce tableau.

Situation commune : à l'établissement SQ-CN, l'équipe fictive « Équipe SAD » (inf.a, inf.b, pilote) et l'équipe
« Nuit » (inf.c); une visite de l'usagère fictive « Tremblay, Louise » planifiée le mardi 24 novembre 2026 de 9 h à
11 h pour l'Équipe SAD.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | inf.a assignée à la visite | inf.a lit l'occurrence | la même vue que dans son agenda du jour (jour, 09:00, équipe, consigne de Louise) | La participante la lit par son agenda |
| CE-02 | inf.b, rôle intervenant, non assignée | inf.b lit l'occurrence | Introuvable (404) | Hors de son agenda, son existence ne se devine pas |
| CE-03 | Visite non assignée | La coordination (pilotage) lit l'occurrence | la vue, sans participant | La vue d'équipe couvre les occurrences à assigner |
| CE-04 | Vue d'équipe limitée à ses équipes (pilote, membre de l'Équipe SAD); occurrence de l'équipe « Nuit » sans participant | Lire l'occurrence | Introuvable (404) | Ni son équipe, ni un membre de ses équipes |
| CE-05 | Même occurrence, inf.a (Équipe SAD) assignée en renfort | Lire l'occurrence | la vue, inf.a parmi les participants | Comme l'agenda d'une équipe : un membre participe |
| CE-06 | Rôle intervenant portant seulement `planification.agenda.consulter`, non participant | Lire l'occurrence | Introuvable (404) | Sans vue d'équipe, seulement son agenda |
| CE-07 | Rôle parc, sans permission d'agenda | Lire l'occurrence | Accès refusé (403) | Refus par défaut |
| CE-08 | Identifiant malformé, identifiant inconnu | Lire l'occurrence | Introuvable (404) | Identifiant validé à la frontière |
| CE-09 | La même personne, en session dans un autre établissement | Lire l'occurrence | Introuvable (404) | Cloisonnement par établissement |
| CE-10 | Lectures réussies (CE-01, CE-03) et refusée (CE-07) | Lecture du journal d'utilisation | des entrées `CONSULTER_L_AGENDA`, tentatives comprises | La lecture est journalisée comme une consultation de l'agenda |
