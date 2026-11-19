# Cas d'essai — US-401 : point d'entrée `/api/demandes` (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 2.1 et 2.2; sécurité : refus par défaut, cloisonnement des établissements
  (FONC-T01, Contrat 10.23).
- **Objet essayé** : `POST /api/demandes`, `GET /api/demandes`, `GET /api/demandes/{id}`,
  `POST /api/demandes/{id}/transitions` (ADR-0029), dans l'application démarrée sur PostgreSQL
  (Testcontainers), filtres de sécurité compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/demandes/point-d-entree-des-demandes.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement neuf, usagère inscrite, équipe Nord | `POST /api/demandes` par l'inscription | 201, état « Reçue » | La réception passe par l'API et la base |
| CE-02 | Une demande reçue | `GET /api/demandes` par l'intervenante | 200, la file compte 1 demande | La file de travail lit ce qui a été reçu |
| CE-03 | Une demande reçue | `POST …/transitions` « PRENDRE_EN_CHARGE » par l'intervenante | 200, état « Prise en charge » | Le cycle de vie s'applique par l'API |
| CE-04 | Une demande reçue | `POST …/transitions` « PRENDRE_EN_CHARGE » par l'inscription | 403 | Refus par défaut sans la permission de la transition |
| CE-05 | Une demande reçue dans un établissement | `GET /api/demandes/{id}` depuis un autre établissement | 404 | Cloisonnement : la demande d'un autre établissement n'existe pas |
