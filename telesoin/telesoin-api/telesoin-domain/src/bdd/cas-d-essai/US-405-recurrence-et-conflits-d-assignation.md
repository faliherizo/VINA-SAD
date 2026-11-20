# Cas d'essai — US-405 : récurrence bornée et conflits d'assignation (domaine)

- **Exigence** : Devis 5.2 — « La SOLUTION permet la planification des interventions uniques ou
  récurrentes avec le service, la durée, la fenêtre horaire, la priorité, le lieu et les compétences
  requises »; Devis 5.3 — « La SOLUTION détecte les conflits d'horaire, indisponibilités et
  chevauchements, et signale une assignation incompatible avec les qualifications, habilitations,
  permissions ou compétences configurées ».
- **Objet essayé** : `RegleDeRecurrence.jours`, `InterventionPlanifiee.occurrences`,
  `ControleDeLAssignation.controler` et `ControleDeLAssignation.trancher` (ADR-0040).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/planification/recurrence-et-conflits.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Visite de 45 min, fenêtre 9 h – 11 h, chaque semaine le mardi et le vendredi, 4 occurrences, à compter du mardi 24 novembre 2026 | Matérialiser les occurrences au fuseau America/Toronto | 4 occurrences : 24 et 27 novembre, 1er et 4 décembre, chacune à 9 h | Récurrence hebdomadaire bornée par un nombre; heure locale de l'établissement |
| CE-02 | Règle quotidienne sans date de fin ni nombre | Construire la règle | Refus : « bornée par une date de fin ou par un nombre » | Une récurrence est toujours bornée |
| CE-03 | Règle quotidienne jusqu'à 400 jours après le premier jour | Matérialiser | Refus : « d'un an au plus » | Horizon d'un an |
| CE-04 | Intervenante disponible, compétente, autorisée, libre | Contrôler l'assignation | Aucun conflit | Assignation compatible |
| CE-05 | Intervenante déjà assignée à une visite qui chevauche | Contrôler | Un conflit CHEVAUCHEMENT, avertissement | Chevauchement détecté |
| CE-06 | Visite hors des heures disponibles | Contrôler | Un conflit INDISPONIBILITE, avertissement | Indisponibilité (horaire, pause, absence) |
| CE-07 | Compétence requise non détenue | Contrôler | Un conflit COMPETENCE_MANQUANTE, blocage | Compétence manquante bloquante par défaut |
| CE-08 | Permission de réaliser absente des rôles connus | Contrôler | Un conflit PERMISSION_MANQUANTE, avertissement | Permission manquante signalée |
| CE-09 | Règle de l'établissement : chevauchement bloquant | Contrôler un chevauchement | Gravité BLOCAGE | La gravité suit la règle configurée |
| CE-10 | Un avertissement, sans motif | Trancher | Refus en attente de motif, non bloqué | Un avertissement s'accepte avec un motif |
| CE-11 | Un avertissement, avec le motif « Seule disponible » | Trancher | L'avertissement est rendu pour être consigné | Avertissement accepté consigné |
| CE-12 | Un blocage, avec un motif | Trancher | Refus bloqué | Un blocage ne s'accepte pas |
