# Cas d'essai — US-422 : points d'entrée des services rendus (démarrage, PostgreSQL)

- **Exigences** : Devis 7.1 à 7.6 et 9.1 (rapprochement), 2.3 (première intervention) — voir ADR-0043.
- **Objet essayé** : `ServicesRendusController` sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/servicerendu/points-d-entree-des-services-rendus.feature`.
- **Repères** : `{occurrence}` (visite d'hier assignée à l'intervenante), `{equipe}`, `{hier}`,
  `{inconnue}`, `{realise}`, `{non-realise}`, `{absent}`, `{service}` (service rendu, une fois confirmé).

| Cas | Appel | Acteur | Réponse attendue |
|---|---|---|---|
| CE-01 | `GET /api/services-rendus/occurrences/{occurrence}` | intervenante assignée | 200, mécanisme `PAR_L_INTERVENANT` |
| CE-02 | `GET /api/services-rendus/occurrences/pas-un-identifiant` | intervenante | 404 |
| CE-03 | `GET /api/services-rendus/occurrences/{occurrence}` | inscription | 403 |
| CE-04 | `GET /api/services-rendus/occurrences/{occurrence}` | pilotage d'un autre établissement | 404 |
| CE-05 | `POST /api/services-rendus/occurrences/{occurrence}` (réalisé) | intervenante | 201 |
| CE-06 | `POST /api/services-rendus/occurrences/{occurrence}` (corps illisible) | intervenante | 400 |
| CE-07 | `POST /api/services-rendus/occurrences/{occurrence}` (non réalisé, sans motif) | intervenante | 422 |
| CE-08 | `POST /api/services-rendus/{service}/corrections` (non réalisé, usager absent) | intervenante | 201 |
| CE-09 | `GET /api/services-rendus/corrections` | pilotage | 200 |
| CE-10 | `GET /api/services-rendus/corrections` | intervenante | 403 |
| CE-11 | `POST /api/services-rendus/{service}/corrections/2/decision` | pilotage | 200 |
| CE-12 | `POST /api/services-rendus/{service}/corrections/2/decision` | intervenante | 403 |
| CE-13 | `GET /api/services-rendus/ecarts?du={hier}&au={hier}&equipe={equipe}` | pilotage | 200 |
| CE-14 | `GET /api/services-rendus/ecarts?du={hier}&au={hier}&equipe={inconnue}` | pilotage | 404 |
| CE-15 | `GET /api/services-rendus/ecarts?du=2027-01-10&au=2027-01-01` | pilotage | 422 |
| CE-16 | `GET /api/services-rendus/ecarts` | intervenante | 403 |
