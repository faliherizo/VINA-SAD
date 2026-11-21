# Cas d'essai — US-413 : points d'entrée des charges de travail et de cas (démarrage, PostgreSQL)

- **Exigences** : Devis 5.9 (charge de travail planifiée et réalisée) et 5.10 (charges de cas) — voir ADR-0045.
- **Objet essayé** : `ChargesController` sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/charge/points-d-entree-des-charges.feature`.
- **Repères** : `{equipe}` (équipe de l'intervenante et du pilotage), `{usager}` (Louise, inscrite),
  `{pivot}` (rôle « Intervenant pivot »), `{inconnu}`, `{attribution}` (une fois Louise attribuée).

| Cas | Appel | Acteur | Réponse attendue |
|---|---|---|---|
| CE-01 | `GET /api/charges/travail?equipe={equipe}` | pilotage | 200, l'intervenante a sa ligne |
| CE-02 | `GET /api/charges/travail?equipe=pas-un-identifiant` | pilotage | 400 |
| CE-03 | `GET /api/charges/travail` | intervenante | 403 |
| CE-04 | `GET /api/charges/travail?equipe={inconnu}` | pilotage | 404 |
| CE-05 | `GET /api/charges/travail?du=2027-01-10&au=2027-01-01` | pilotage | 422 |
| CE-06 | `GET /api/charges/cas` | pilotage | 200 |
| CE-07 | `GET /api/charges/cas` | intervenante | 403 |
| CE-08 | `POST /api/charges/cas/attributions` (Louise, intervenante, pivot) | pilotage | 201 |
| CE-09 | `POST /api/charges/cas/attributions` (corps illisible) | pilotage | 400 |
| CE-10 | `POST /api/charges/cas/attributions` | intervenante | 403 |
| CE-11 | `POST /api/charges/cas/attributions` (usager inconnu) | pilotage | 404 |
| CE-12 | `POST /api/charges/cas/attributions` (second pivot) | pilotage | 422 |
| CE-13 | `GET /api/charges/cas/usagers/{usager}` | pilotage | 200, l'attribution y paraît |
| CE-14 | `GET /api/charges/cas/usagers/{usager}` | pilotage d'un autre établissement | 404 |
| CE-15 | `POST /api/charges/cas/attributions/{attribution}/fin` (sans motif) | pilotage | 422 |
| CE-16 | `POST /api/charges/cas/attributions/{attribution}/fin` (« Réorientation ») | pilotage | 200 |
| CE-17 | `POST /api/charges/cas/attributions/{inconnu}/fin` | pilotage | 404 |
