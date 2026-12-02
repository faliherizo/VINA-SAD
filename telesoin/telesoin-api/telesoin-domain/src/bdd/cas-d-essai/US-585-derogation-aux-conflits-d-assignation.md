# Cas d'essai — US-585 : dérogation tracée à un conflit d'assignation (domaine)

- **Exigence** : Devis 5.3 — « La SOLUTION détecte les conflits d'horaire, indisponibilités et chevauchements, et
  signale une assignation incompatible avec les qualifications, habilitations, permissions ou compétences
  configurées »; Devis 5.5 — modification d'une assignation tracée. Origine : réponses d'Urgences-santé
  (26-015-DO, addenda 7, Q4 et Q6) — une règle peut être levée par une personne autorisée, avec un motif, au journal.
- **Existant vérifié** : un avertissement s'acceptait déjà avec un motif obligatoire, consigné sur le participant
  (ADR-0040); un conflit bloquant ne se levait jamais. **Manque ajouté** : la dérogation à un conflit bloquant.
- **Objet essayé** : `ControleDeLAssignation.trancherSelon(conflits, AcceptationDesConflits)`, `Participant.estUneDerogation`
  (ADR-0184).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/derogation-aux-conflits.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-585-01 | Un blocage pour compétence manquante; la personne n'a pas la permission de déroger | Trancher en demandant la dérogation, motif « Urgence » | Refus bloqué, **non dérogeable** | Refus par défaut : sans permission, aucune dérogation |
| CE-585-02 | Un blocage; la personne peut déroger | Trancher sans demander la dérogation, motif « Urgence » | Refus bloqué, **dérogeable** | Une dérogation n'est jamais implicite |
| CE-585-03 | Un blocage; la personne peut déroger | Demander la dérogation sans motif | Refus bloqué, dérogeable | Le motif est obligatoire |
| CE-585-04 | Un blocage; la personne peut déroger | Demander la dérogation avec le motif « Seule infirmière de garde » | Le conflit est rendu pour être consigné, **gravité BLOCAGE gardée** | La trace dit qu'on a dérogé à la règle |
| CE-585-05 | Le conflit levé en CE-585-04 | Consigner le participant avec son motif | Le participant est une dérogation | Qui, quand, quoi, pourquoi restent sur l'assignation |
| CE-585-06 | Un avertissement de chevauchement; la personne peut déroger | Demander la dérogation sans motif | Attente de motif, non bloquée | La dérogation ne dispense pas du motif des avertissements |
