# Cas d'essai — US-405 : planifier, assigner et consulter l'agenda selon ses droits (application)

- **Exigence** : Devis 5.2 (planification unique ou récurrente), 5.3 (conflits à l'assignation,
  avertissement ou blocage selon la règle configurée) et 5.8 (agenda unifié multimode, participants
  multiples); sécurité : refus par défaut, portée d'équipe (FONC-T01).
- **Objet essayé** : `PlanifierLesInterventions.planifier`, `AssignerLesIntervenants.assigner`,
  `ConsulterLAgenda.monAgenda` et `ConsulterLAgenda.agendaDeLEquipe` (ADR-0040), sur les doubles en
  mémoire, avec la disponibilité calculée par le lot E1.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/planifier-assigner-et-agenda.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Équipe SAD (inf.a, inf.b, pilote); inf.a travaille en semaine de 8 h à 16 h | Le pilotage planifie une visite à domicile le mardi entre 9 h et 11 h | Une occurrence prévue à 9 h | Planification (5.2) |
| CE-02 | Même équipe | Une intervenante planifie | Refus faute de droit | Refus par défaut |
| CE-03 | Visite planifiée | Le pilotage assigne inf.a | Assignée, sans avertissement | Assignation compatible |
| CE-04 | Visite planifiée; inf.b n'a aucun horaire | Le pilotage assigne inf.b sans motif | En attente d'un motif : « INDISPONIBILITE » | Indisponibilité signalée (5.3) |
| CE-05 | Même situation | Le pilotage assigne inf.b avec le motif « Remplacement » | Assignée; le motif et l'avertissement sont consignés | Avertissement accepté consigné |
| CE-06 | Visite qui requiert le permis de conduire, que inf.a n'a pas | Le pilotage assigne inf.a avec un motif | Bloquée : « COMPETENCE_MANQUANTE » | Compétence manquante bloquante |
| CE-07 | Visite assignée à inf.a et inf.b (intervention conjointe) | inf.a lit son agenda de la semaine | La visite y figure, avec ses deux participants | Agenda unifié, participants multiples (5.8) |
| CE-08 | Visite de l'équipe SAD | Un pilote limité à l'équipe Nuit lit l'agenda de l'équipe SAD | Introuvable | Portée d'équipe |
