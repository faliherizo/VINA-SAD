# Cas d'essai — US-584 : points d'entrée du seuil par type d'absence (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 2.7, 5.5, 5.11 et 5.12; sécurité : refus par défaut (FONC-T01, Contrat 10.23).
- **Objet essayé** : `GET /api/planification/intervenants/{intervenant}/propositions-de-continuite`, le transfert
  temporaire (`jusquAu` de `POST /api/planification/transferts`) et `POST /api/planification/transferts/{transfert}/retour`
  (ADR-0186), dans l'application démarrée sur PostgreSQL (Testcontainers), Liquibase 230 compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/continuite/points-d-entree-du-seuil-par-type-d-absence.feature`.
- **Prérequis** : un démon Docker.
- **Situation de départ commune** : celle d'US-420 — un établissement neuf; l'intervenante `essai.role_ts_intervenant`
  porte une visite chez Louise une semaine après aujourd'hui (`{jour}`); les types d'absence portent le seuil semé
  (5 jours).

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'intervenante en maladie 2 jours dès `{jour}` | `GET …/propositions-de-continuite` par le pilotage | 200, `REAFFECTATION_A_L_OCCURRENCE`, seuil 5 | En deçà du seuil (5.5) |
| CE-02 | L'intervenante en vacances 10 jours dès `{jour}` | même adresse | 200, `TRANSFERT_TEMPORAIRE` dès `{jour}` | Au-delà du seuil (5.12) |
| CE-03 | — | même adresse par l'intervenante | 403 | Refus par défaut |
| CE-04 | — | même adresse pour un intervenant inconnu | 404 | Intervenant inconnu |
| CE-05 | — | `POST …/transferts` avec `jusquAu` = `{jour}` | 201, la visite passe, `jusquAu` dit | Transfert borné à l'absence |
| CE-06 | — | même requête, `jusquAu` avant la date d'effet | 422 | Période cohérente |
| CE-07 | Un plan de Louise confié à une sortante, transféré temporairement à une entrante | `POST …/transferts/{temporaire}/retour` | 201, le plan revient, `retourDe` nomme le transfert; la liste le dit `rendu` | Retour sans perte (2.7) |
| CE-08 | CE-07 rendu | second retour | 422 « déjà rendu » | Un retour, une fois (contrainte unique en base) |
| CE-09 | — | retour d'un transfert inconnu | 404 | Existence |
| CE-10 | Transfert temporaire | retour par l'intervenante | 403 | Refus par défaut |
| CE-11 | Transfert temporaire | retour au corps illisible | 400 | Validation du format |
