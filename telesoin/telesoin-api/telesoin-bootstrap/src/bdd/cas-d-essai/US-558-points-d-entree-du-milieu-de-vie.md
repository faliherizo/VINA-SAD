# Cas d'essai — US-558 : points d'entrée du milieu de vie et du lieu par défaut (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 3.2, 5.2 et 8.3, précisés par l'addenda 1 — Q15 : « Le **milieu de vie** est idéalement
  indiqué au dossier et **considéré dans la planification, notamment comme lieu d'intervention**. » Sécurité : refus
  par défaut, cloisonnement des établissements (FONC-T01, Contrat 10.23).
- **Objet essayé** : `GET|POST /api/registre-usagers/{usager}/milieux-de-vie` (`MilieuDeVieController`),
  `GET /api/planification/usagers/{usager}/lieu-par-defaut` et `POST /api/planification/interventions` sans lieu
  (`PlanificationController`), ADR-0172, dans l'application démarrée sur PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/usager/points-d-entree-du-milieu-de-vie.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'usagère Louise Tremblay inscrite au
  registre; l'équipe « Soutien à domicile ». Les jours sont pris au calendrier de l'établissement.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST …/milieux-de-vie` « Domicile » au 12, rue des Érables, par l'intervenante | 201, le domicile en vigueur | Déclarer (droits de la fiche) |
| CE-02 | Domicile déclaré | `GET …/milieux-de-vie` par le pilotage | 200, « Domicile » et son adresse | Lire (droits de la fiche) |
| CE-03 | — | `POST …/milieux-de-vie`, jour illisible | 400 | Validation du format |
| CE-04 | — | `POST …/milieux-de-vie` par le pilotage | 403 | Refus par défaut : le pilotage ne modifie pas la fiche |
| CE-05 | — | `GET …/milieux-de-vie` d'un usager inconnu | 404 | Existence de l'usager |
| CE-06 | — | `POST …/milieux-de-vie` sans adresse | 422, « Un milieu de vie a une adresse » | Règle métier dite en clair |
| CE-07 | Domicile déclaré | `GET /api/planification/usagers/{usager}/lieu-par-defaut` par le pilotage | 200, l'adresse du domicile | Lieu par défaut (5.2) |
| CE-08 | — | même adresse, `jour=pas-une-date` | 400 | Validation du format |
| CE-09 | — | même adresse par l'intervenante | 403 | Planifier est réservé |
| CE-10 | — | même adresse depuis un autre établissement | 404 | Cloisonnement |
| CE-11 | Domicile déclaré | `POST /api/planification/interventions` pour l'usagère, sans lieu, par le pilotage | 201, l'occurrence au 12, rue des Érables | Le lieu vient du milieu de vie |
