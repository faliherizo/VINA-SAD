# Cas d'essai — US-550 : préparation d'un établissement avant sa mise en service (points d'entrée)

- **Exigences** : DYN-SA-01 à DYN-SA-05 (inscription, cycle de vie, premier administrateur, modules), critère 18.1
  (fournisseur d'identités de l'organisme). Grille : besoins T-02, T-10.
- **Décision** : ADR-0148 (liste qui informe, ne bloque pas : option de blocage écartée et motivée).
  **Application démarrée, PostgreSQL réel**.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/preparation-de-l-etablissement.feature`.
- **Autres preuves** : `PreparationDeLEtablissementTest` (domaine, 100 %), `ConsulterLaPreparationTest`
  (application), e2e `espace-d-exploitation.spec.ts` (CE-E3).

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `GET /api/exploitation/etablissements/{code}/preparation` | Établissement inscrit en préparation, rien d'autre | 200; `prete` faux, `attendLaMiseEnService` vrai; manquent contrat, administrateur, contacts |
| CE-02 | idem | Contrat saisi, premier administrateur ouvert, un contact déclaré | 200; `prete` vrai; aucun manquant |
| CE-03 | idem, code inconnu | — | 404 |
| CE-04 | idem | L'administration d'un établissement | 403 |
