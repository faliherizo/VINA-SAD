# Cas d'essai — US-405 : points d'entrée `/api/planification` (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 5.2, 5.3 et 5.8; sécurité : refus par défaut, cloisonnement des établissements
  (FONC-T01, Contrat 10.23).
- **Objet essayé** : les dix adresses de `PlanificationController` (ADR-0040), dans l'application
  démarrée sur PostgreSQL (Testcontainers), filtres de sécurité compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/planification/points-d-entree-de-la-planification.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'équipe « Soutien à
  domicile » compte l'intervenante `essai.role_ts_intervenant` et `essai.inf.b`; aucune n'a d'horaire.
  Le pilotage est `essai.role_ts_pilotage`. Les jours sont pris une semaine après aujourd'hui.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST /api/planification/interventions` par le pilotage | 201, une occurrence | Planifier (5.2) |
| CE-02 | — | même requête, premier jour illisible | 400 | Validation du format |
| CE-03 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-04 | — | même requête pour une équipe inconnue | 404 | Portée et existence de l'équipe |
| CE-05 | — | même requête sans fenêtre horaire | 422 | Règle métier dite en clair |
| CE-06 | Rencontre planifiée, assignée à l'intervenante | `GET /api/planification/agenda` par l'intervenante | 200, la rencontre figure | Son agenda (5.8) |
| CE-07 | — | `GET …/agenda?jour=pas-une-date` | 400 | Validation du format |
| CE-08 | — | `GET …/agenda` par l'inscription | 403 | Refus par défaut |
| CE-09 | — | `GET …/agenda?intervenant=inconnu` par le pilotage | 404 | Intervenant inconnu de l'organisation |
| CE-10 | — | `GET /api/planification/equipes` par le pilotage | 200, l'équipe et ses membres | Équipes visibles |
| CE-11 | — | `GET …/equipes` par l'intervenante | 403 | Vue d'équipe réservée |
| CE-12 | Rencontre planifiée | `GET /api/planification/equipes/{equipe}/agenda` par le pilotage | 200, la rencontre figure non assignée | Agenda d'équipe (5.8) |
| CE-13 | — | même adresse, identifiant d'équipe illisible | 400 | Validation du format |
| CE-14 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-15 | — | même adresse depuis un autre établissement | 404 | Cloisonnement |
| CE-16 | Rencontre planifiée | `POST /api/planification/occurrences/{id}/assignation` de `essai.inf.b` avec un motif | 200, avertissements acceptés | Avertissement accepté consigné (5.3) |
| CE-17 | Rencontre planifiée | même requête, corps illisible | 400 | Validation du format |
| CE-18 | Rencontre planifiée | même requête par l'intervenante | 403 | Refus par défaut |
| CE-19 | — | même requête sur une occurrence inconnue | 404 | Existence |
| CE-20 | Rencontre planifiée | assignation de `essai.inf.b` sans motif | 409, conflit INDISPONIBILITE | Avertissement à accepter (5.3) |
| CE-21 | Rencontre qui requiert le permis de conduire | assignation de `essai.inf.b` avec un motif | 422, conflit COMPETENCE_MANQUANTE | Blocage selon la règle (5.3) |
| CE-22 | Rencontre planifiée | `POST …/occurrences/{id}/deplacement` le lendemain à 10 h | 200, statut DEPLACEE | Exception sur une occurrence |
| CE-23 | Rencontre planifiée | même requête, début illisible | 400 | Validation du format |
| CE-24 | Rencontre planifiée | même requête par l'intervenante | 403 | Refus par défaut |
| CE-25 | — | même requête sur une occurrence inconnue | 404 | Existence |
| CE-26 | Rencontre planifiée | `POST …/occurrences/{id}/annulation` avec motif | 200, statut ANNULEE | Annulation motivée |
| CE-27 | Rencontre planifiée | même requête, corps illisible | 400 | Validation du format |
| CE-28 | Rencontre planifiée | même requête par l'intervenante | 403 | Refus par défaut |
| CE-29 | — | même requête sur une occurrence inconnue | 404 | Existence |
| CE-30 | Rencontre annulée | même requête une seconde fois | 422 | Une seule annulation |
| CE-31 | — | `GET /api/planification/intervenants/{i}/competences` par le pilotage | 200 | Compétences d'un intervenant |
| CE-32 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-33 | — | même adresse pour un intervenant inconnu | 404 | Existence |
| CE-34 | — | `POST …/competences` le permis de conduire | 201, la compétence est reconnue | Compétence administrée |
| CE-35 | — | même requête, compétence illisible | 400 | Validation du format |
| CE-36 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-37 | — | même requête pour un intervenant inconnu | 404 | Existence |
| CE-38 | Permis reconnu à `essai.inf.b` | `DELETE …/competences/{competence}` | 200, plus aucune compétence | Retrait |
| CE-39 | Permis reconnu | même requête par l'intervenante | 403 | Refus par défaut |
| CE-40 | — | retrait d'une compétence non détenue | 404 | Existence |
