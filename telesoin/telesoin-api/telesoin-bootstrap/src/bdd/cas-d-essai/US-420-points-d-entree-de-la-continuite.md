# Cas d'essai — US-420 : points d'entrée de la continuité (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 2.7, 5.5, 5.11 et 5.12; sécurité : refus par défaut, cloisonnement des
  établissements (FONC-T01, Contrat 10.23).
- **Objet essayé** : les neuf adresses de `ContinuiteController` (ADR-0044), dans l'application démarrée
  sur PostgreSQL (Testcontainers), filtres de sécurité compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/continuite/points-d-entree-de-la-continuite.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'équipe « Soutien à
  domicile » compte l'intervenante `essai.role_ts_intervenant` et `essai.inf.b`, sans horaire; Louise est
  inscrite; une visite chez elle, une semaine après aujourd'hui à 10 h, est assignée à l'intervenante
  (avertissements acceptés). Le pilotage est `essai.role_ts_pilotage`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET …/intervenants/{intervenante}/occurrences-a-remplacer` par le pilotage | 200, la visite figure | Interventions d'un absent (2.7) |
| CE-02 | — | même adresse, `du` illisible | 400 | Validation du format |
| CE-03 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-04 | — | même adresse pour un intervenant inconnu | 404 | Intervenant inconnu de l'organisation |
| CE-05 | — | même adresse sur 120 jours | 422 | Période bornée à un trimestre |
| CE-06 | — | `GET …/occurrences/{visite}/remplacants?sortant=…` par le pilotage | 200, `essai.inf.b` proposée | Remplaçants contrôlés (2.7, 5.3) |
| CE-48 | — | même adresse par le pilotage | 200, chaque remplaçant porte `memeTerritoire` (et `trajetMinutes` si le trajet est connu) | Proximité du remplaçant (US-598; 6.5; addenda 2, Q11) |
| CE-07 | — | même adresse sans `sortant` | 400 | Paramètre obligatoire |
| CE-08 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-09 | — | même adresse, occurrence inconnue | 404 | Existence |
| CE-10 | — | même adresse, `sortant` qui ne participe pas | 422 | Règle dite en clair |
| CE-11 | — | `POST …/occurrences/{visite}/remplacement` avec motif et motif d'acceptation | 200, `essai.inf.b` participe, remplacement motivé | Réassignation tracée (5.5) |
| CE-12 | — | même requête, corps illisible | 400 | Validation du format |
| CE-13 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-14 | — | même requête, occurrence inconnue | 404 | Existence |
| CE-15 | — | même requête sans motif de transfert | 422 | Motif obligatoire |
| CE-16 | — | même requête sans motif d'acceptation | 409, conflit INDISPONIBILITE | Avertissement à accepter |
| CE-17 | — | `POST …/usagers/{louise}/suspensions` (hospitalisation, dès la visite) | 201, une intervention touchée | Suspension (5.11) |
| CE-18 | — | même requête, `du` illisible | 400 | Validation du format |
| CE-19 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-20 | — | même requête pour un usager inconnu | 404 | Existence et portée |
| CE-21 | — | même requête qui commence hier | 422 | Pas de suspension rétroactive |
| CE-22 | Services suspendus | `GET …/usagers/{louise}/suspensions` par le pilotage | 200, « Hospitalisation » | Historique des suspensions |
| CE-23 | — | même adresse, usager illisible | 400 | Validation du format |
| CE-24 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-25 | — | même adresse depuis un autre établissement | 404 | Cloisonnement |
| CE-26 | Services suspendus | `POST …/suspensions/{suspension}/reprise` le jour de la visite | 200, la visite est rendue | Reprise (5.11) |
| CE-27 | Services suspendus | même requête, jour illisible | 400 | Validation du format |
| CE-28 | Services suspendus | même requête par l'intervenante | 403 | Refus par défaut |
| CE-29 | — | même requête, suspension inconnue | 404 | Existence |
| CE-30 | Services suspendus | reprise hier | 422 | Reprise jamais dans le passé |
| CE-31 | — | `POST …/transferts/apercu` en bloc de l'intervenante à `essai.inf.b` | 200, la visite transférable | Aperçu (5.12) |
| CE-32 | — | même requête, date d'effet illisible | 400 | Validation du format |
| CE-33 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-34 | — | même requête vers un intervenant inconnu | 404 | Intervenant inconnu |
| CE-35 | — | même requête vers elle-même | 422 | D'un intervenant à un autre |
| CE-36 | — | `POST …/transferts` en bloc avec motif d'acceptation | 201, un élément transféré | Transfert tracé (2.7, 5.12) |
| CE-37 | — | même requête, corps illisible | 400 | Validation du format |
| CE-38 | — | même requête par l'intervenante | 403 | Refus par défaut |
| CE-39 | — | même requête pour un usager inconnu | 404 | Existence et portée |
| CE-40 | — | transfert de `essai.inf.b`, qui ne porte rien | 422 | Rien à transférer |
| CE-41 | — | transfert en bloc sans motif d'acceptation | 409 | Avertissement à accepter |
| CE-42 | Transfert exécuté | `GET …/transferts?usager={louise}` par le pilotage | 200, « Départ de l'intervenant » | Historique des transferts |
| CE-43 | — | même adresse, usager illisible | 400 | Validation du format |
| CE-44 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-45 | — | même adresse pour un usager inconnu | 404 | Existence |
| CE-46 | Un plan de Louise confie un élément actif à une intervenante qui part; Louise suivie par l'équipe de celle-ci; celle qui reçoit est d'une autre équipe | `POST …/transferts/apercu` en bloc, de celle qui part à celle qui reçoit | 200, le plan nommé (nature `PLAN`), aucun épisode | Plans dans le transfert en bloc (5.12, ADR-0058) |
| CE-47 | Même situation | `POST …/transferts` du suivi de Louise | 201, deux éléments transférés; le plan a une version 2 qui nomme celle qui reçoit; l'épisode passe à son équipe, motif à l'historique | Plans et suivis associés, sans perte (5.12, ADR-0058) |
