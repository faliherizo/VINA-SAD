# Cas d'essai — US-555 : point d'entrée de la note signée hors ligne (démarrage, PostgreSQL)

- **Exigences** : addenda 1, Q24 (note documentée et signée hors ligne, identification du signataire, intégrité,
  traçabilité); Devis 4.8, 6.8, 6.9 — voir ADR-0171.
- **Objet essayé** : `POST /api/terrain/synchronisations` (`TerrainController`) sur la vraie base, chaîne de sécurité
  comprise : la note porte sa `signature` (`signataire`, `signeeA`, `empreinte`).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/tournee/points-d-entree-de-la-note-signee-hors-ligne.feature`.
- **Repères** : ceux de US-406, plus `{note-signee}` (lot d'une note de la visite d'hier, signée par l'intervenante
  dix minutes plus tôt, intacte) et `{note-alteree}` (même lot, texte changé après la signature). L'empreinte est
  calculée par le scénario comme l'appareil la calcule (forme `telesoin/note-hors-ligne/v1`).

| Cas | Appel | Acteur | Réponse attendue |
|---|---|---|---|
| CE-01 | `POST /api/terrain/synchronisations` `{note-signee}` | intervenante signataire | 200, `APPLIQUEE`; la note est au dossier et son attestation la désigne |
| CE-02 | `POST /api/terrain/synchronisations` `{note-alteree}` | intervenante signataire | 422 « modifiée après sa signature »; aucune note consignée |
| CE-03 | `POST /api/terrain/synchronisations` `{note-signee}` | collègue intervenante | 422 « seule cette personne peut la transmettre »; aucune note consignée |
| CE-04 | `POST /api/terrain/synchronisations`, `signeeA` illisible | intervenante | 400 |
| CE-05 | `POST /api/terrain/synchronisations` `{note-signee}` | inscription | 403 |
| CE-06 | `POST /api/terrain/synchronisations` | intervenante d'un établissement sans le module « terrain » | 404 |
