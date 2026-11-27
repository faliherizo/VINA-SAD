# Cas d'essai — US-406 et US-407 : points d'entrée de la tournée hors ligne (démarrage, PostgreSQL)

- **Exigences** : Devis 6.4 (horaire et renseignements de chaque intervention), 6.8 (hors ligne sécurisé),
  6.9 (synchronisation avec gestion des conflits, sans perte), 16.11 (minimisation) — voir ADR-0050.
- **Objet essayé** : `TerrainController` sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/tournee/points-d-entree-de-la-tournee.feature`.
- **Repères** : `{aujourdhui}` (visite du jour chez Louise), `{hier}` (visite d'hier chez Louise), `{jour-hier}`,
  `{realise}`, `{client}` (identifiant client tiré par le scénario), `{inconnue}`, `{maintenant}`.

| Cas | Appel | Acteur | Réponse attendue |
|---|---|---|---|
| CE-01 | `GET /api/terrain/tournee` | intervenante assignée | 200, la visite du jour et le dossier de Louise, sans NAM |
| CE-02 | `GET /api/terrain/tournee` | inscription | 403 |
| CE-03 | `GET /api/terrain/tournee` | intervenante d'un établissement où le module « terrain » est éteint | 404 |
| CE-04 | `POST /api/terrain/synchronisations` (confirmation à jour de la visite d'hier) | intervenante | 200, `APPLIQUEE` |
| CE-05 | même lot renvoyé | intervenante | 200, `dejaRecue` vrai |
| CE-06 | `POST /api/terrain/synchronisations` (confirmation devancée) | intervenante | 200, `EN_CONFLIT` et tâche de réconciliation |
| CE-07 | `POST /api/terrain/synchronisations` (occurrence inconnue) | intervenante | 200, `REFUSEE` |
| CE-08 | `POST /api/terrain/synchronisations` (corps illisible) | intervenante | 400 |
| CE-09 | `POST /api/terrain/synchronisations` | inscription | 403 |
| CE-10 | `POST /api/terrain/synchronisations` (identifiant reçu, autre occurrence) | intervenante | 409 |
| CE-11 | `POST /api/terrain/synchronisations` (lot vide) | intervenante | 422 |
| CE-12 | `GET /api/terrain/tournee?langage=1` (US-532, ADR-0140) | intervenante | 200, le paquet porte le fuseau de l'établissement |
