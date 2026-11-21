# Cas d'essai — US-411 (lot E5) : point d'entrée du suivi des interventions (démarrage, PostgreSQL)

- **Exigences** : Devis 5.6 (suivre les interventions planifiées, réalisées, partiellement réalisées, refusées,
  reportées, annulées et non assignées) — voir ADR-0051.
- **Objet essayé** : `SuiviDesInterventionsController` sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/servicerendu/points-d-entree-du-suivi-des-interventions.feature`.
- **Repères** : ceux des points d'entrée des services rendus (US-422) — `{equipe}`, `{hier}`, `{inconnue}`,
  `{realise}`, `{occurrence}` (visite d'hier assignée à l'intervenante).

| Cas | Appel | Acteur | Réponse attendue |
|---|---|---|---|
| CE-01 | `GET /api/services-rendus/suivi-des-interventions?equipe={equipe}&du={hier}&au={hier}` | pilotage | 200, la visite « Planifiée », décompte présent |
| CE-02 | Même appel, après la confirmation « réalisée » de la visite | pilotage | 200, la visite « Réalisée » |
| CE-03 | `GET …?etat=PAS_UN_ETAT` | pilotage | 422 |
| CE-04 | `GET …?equipe={inconnue}` | pilotage | 404 |
| CE-05 | `GET …?equipe=pas-un-identifiant` | pilotage | 400 |
| CE-06 | `GET /api/services-rendus/suivi-des-interventions` | intervenante | 403 |
| CE-07 | `GET …?equipe={equipe}` | pilotage d'un autre établissement | 404 |
| CE-08 | `GET …?du={hier}&au=2099-12-31` | pilotage | 422 (92 jours au plus) |
