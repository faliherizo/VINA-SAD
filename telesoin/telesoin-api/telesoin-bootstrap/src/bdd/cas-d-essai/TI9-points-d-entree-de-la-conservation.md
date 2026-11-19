# Cas d'essai — Lot TI 9 : points d'entrée `/api/conservation` (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 16.19 et 16.14; sécurité : refus par défaut, cloisonnement des établissements,
  séparation des tâches (l'approbation d'une épuration revient à une autre personne que celle qui
  l'a proposée).
- **Objet essayé** : `GET`/`POST /api/conservation/calendrier`, `GET`/`POST /api/conservation/gels`,
  `POST /api/conservation/gels/{id}/levee`, `GET`/`POST /api/conservation/epurations`,
  `GET /api/conservation/epurations/{id}`, `POST /api/conservation/epurations/{id}/approbation`,
  `POST /api/conservation/epurations/{id}/refus` (ADR-0036), application démarrée sur PostgreSQL
  (Testcontainers), filtres de sécurité compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/conservation/points-d-entree-de-la-conservation.feature`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement neuf | `GET /calendrier` par l'administration | 200; « Dossier de l'usager » et « Journal d'utilisation », durée à fixer | Semences sans durée inventée |
| CE-02 | Établissement neuf | `GET /calendrier` par une intervenante | 403 | Refus par défaut |
| CE-03 | Établissement neuf | `POST /calendrier` 24 mois après l'inscription | 201; version 1 en vigueur | Calendrier daté et versionné |
| CE-04 | Établissement neuf | `POST /calendrier` sans référence d'approbation | 400 | Validation à la frontière |
| CE-05 | Établissement neuf | `POST /calendrier` journal à 6 mois | 422 | Journal ≥ 12 mois |
| CE-06 | Établissement neuf | `POST /calendrier` par une intervenante | 403 | Refus par défaut |
| CE-07 | Usager inscrit | `POST /gels` sur l'usager, motif et autorité | 201; `GET /gels` le montre actif | Gel posé avec motif et autorité |
| CE-08 | Établissement neuf | `POST /gels` sur un usager inconnu | 404 | L'usager doit être de l'établissement |
| CE-09 | Établissement neuf | `POST /gels` sans motif | 400 | Validation |
| CE-10 | Gel actif | `POST /gels/{id}/levee` | 200; le gel n'est plus actif | Levée motivée |
| CE-11 | Gel d'un autre établissement | `POST /gels/{id}/levee` | 404 | Cloisonnement |
| CE-12 | Établissement neuf, rien d'échu | `POST /epurations` | 422 | Rien à proposer |
| CE-13 | Règle échue pour un usager inscrit il y a 3 ans | `POST /epurations` par « admin.a » | 201; un élément | Repérage de l'échu |
| CE-14 | Proposition de « admin.a » | `POST …/approbation` par « admin.a » | 403 | Séparation des tâches |
| CE-15 | Proposition de « admin.a » | `POST …/approbation` par « admin.b » | 200; rapport « 1 détruit »; l'usager n'existe plus; instruction de destruction inscrite | Réutilise le moteur de destruction, rapport conservé |
| CE-16 | Proposition de « admin.a » | `POST …/refus` sans motif | 400 | Validation |
| CE-17 | Proposition de « admin.a » | `POST …/refus` par « admin.b » avec motif | 200; situation « Refusée » | Rien n'est détruit sans approbation |
| CE-18 | Proposition d'un autre établissement | `GET /epurations/{id}` | 404 | Cloisonnement |
| CE-19 | Établissement neuf | `GET /epurations` par une intervenante | 403 | Refus par défaut |
