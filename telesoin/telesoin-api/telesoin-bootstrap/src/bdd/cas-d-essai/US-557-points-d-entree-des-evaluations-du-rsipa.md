# Cas d'essai — US-557 : points d'entrée de l'import des évaluations du RSIPA (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 4.4 et 3.2, précisés par l'addenda 1 — Q13 : « L'OEMC et le calcul des profils ISO-SMAF restent
  saisis dans le RSIPA. La solution doit récupérer les informations pertinentes du RSIPA à partir d'un fichier CSV,
  pour éviter la double saisie. » Sécurité : refus par défaut, cloisonnement des établissements (FONC-T01,
  Contrat 10.23), validation aux frontières.
- **Objet essayé** : `GET|POST /api/registre-usagers/rsipa/format`, `POST /api/registre-usagers/rsipa/essais`,
  `POST /api/registre-usagers/rsipa/versements` (`ImportRsipaController`), `GET
  /api/registre-usagers/{usager}/evaluations-rsipa` (`EvaluationsRsipaController`), ADR-0177, dans l'application
  démarrée sur PostgreSQL (Testcontainers).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/usager/points-d-entree-des-evaluations-du-rsipa.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Données d'essai** : fictives; un fichier au gabarit d'hypothèse (⛔ à confirmer sur un export réel du RSIPA).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'usagère Louise Tremblay et l'usager
  Marc Gagnon inscrits au registre, chacun avec son identifiant RSIPA (R-1001, R-1002) à la fiche.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `POST …/rsipa/essais` d'une ligne sûre pour Louise, par l'inscription | 200, une ligne « A_VERSER », rien de versé | Essai à blanc |
| CE-02 | — | `POST …/rsipa/versements` de la même ligne, puis `GET …/evaluations-rsipa` de Louise par l'intervenante | 201 puis 200 : profil 7, provenance « RSIPA », fichier et ligne 2 | Versement avec provenance, lu sous les droits de la fiche |
| CE-03 | Ligne déjà versée | `POST …/rsipa/versements` du même fichier | 201, « dejaVersees » 1, « versees » 0 | Ré-import idempotent |
| CE-04 | — | `POST …/rsipa/versements` d'une ligne au NAM de Louise et à l'identifiant de Marc, tranchée pour Marc | 201, l'évaluation à la fiche de Marc | Ambiguïté tranchée par une personne |
| CE-05 | — | `POST …/rsipa/essais` par l'intervenante | 403 | Refus par défaut : permission dédiée |
| CE-06 | — | `POST …/rsipa/essais` d'un fichier vide | 422, « Le fichier est vide. » | Validation à la frontière, dite en clair |
| CE-07 | Évaluation versée à Louise | `GET …/evaluations-rsipa` de Louise depuis un autre établissement | 404 | Cloisonnement |
| CE-08 | — | `POST …/rsipa/format` d'une version au séparateur virgule | 201, version 1 en vigueur | Format paramétrable par l'établissement |
