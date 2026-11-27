# Cas d'essai — US-537 : gabarits de plan, de bout en bout (PostgreSQL réel)

- **Exigence** : Devis 4.2, point ambigu 4.2 — l'organisme adopte les gabarits normés (PTI de l'OIIQ, PII et PSI du
  cadre ministériel) sans développement : il importe un gabarit de départ du dépôt, le relit, l'active pour un type de
  plan, et les plans de ce type s'ouvrent selon ses rubriques.
- **Objet essayé** (ADR-0142), application démarrée sur PostgreSQL (Testcontainers), sécurité au niveau des lignes et
  filtres de sécurité compris; l'identité passe par les en-têtes du profil `test-postgres` :
  - nouvelles : `GET /api/plans-d-intervention/gabarits`, `POST …/gabarits/apercu`, `POST …/gabarits`,
    `PUT …/gabarits/activations/{type}`, `GET …/types/{type}/gabarit`;
  - modifiées : `POST /api/plans-d-intervention/usagers/{usager}` et `…/{plan}/versions` (inscriptions),
    `GET …/usagers/{usager}/{plan}` (gabarit suivi, inscriptions).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plans/gabarits-de-plan.feature`.
- **Données** : le fichier `telesoin/gabarits-de-plan/pti-oiiq.json`, tel que livré dans le dépôt.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement neuf | Aucun import | `GET …/gabarits` 200, aucune version; le PTI n'a aucun gabarit | Rien n'est semé |
| CE-02 | — | Aperçu puis import de `pti-oiiq.json` par le pilotage | 200 puis 201; version 1, « à confirmer » | Import sans développement, aperçu sans écriture |
| CE-03 | Gabarit importé | Activation pour le PTI, puis ouverture d'un PTI avec un constat | 200; 201; le plan relu suit « pti-oiiq » v1, constat n° 1 | Le gabarit s'applique à la création |
| CE-04 | Gabarit activé | Ouverture d'un PTI sans constat | 422 « Constats de l'évaluation » obligatoire | Le gabarit s'applique à la validation |
| CE-05 | — | Import d'un fichier d'un autre format | 400 | Frontière |
| CE-06 | — | `GET …/gabarits` par une intervenante | 403 | Permission de configurer les plans |
| CE-07 | — | Activation d'une version jamais importée | 404 | Version existante dans l'établissement |
