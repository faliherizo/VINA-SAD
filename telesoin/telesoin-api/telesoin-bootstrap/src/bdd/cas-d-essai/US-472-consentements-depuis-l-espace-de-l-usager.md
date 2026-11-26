# Cas d'essai — US-472 : l'usager consigne et révoque lui-même ses consentements, depuis son espace

- **Exigence** : Devis 16.18 — consentements de l'usager, finalités, révocation et preuve.
- **Objets essayés** : `GET`/`POST /api/registre-usagers/{usager}/mes-consentements`
  (`GererLesConsentementsParFinalite.consulterPourSoi`, `declarerPourSoi`), Liquibase 154; application démarrée
  sur PostgreSQL, filtres de sécurité compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/consentement/consentements-depuis-l-espace.feature`.
- **Autres preuves** : `GererLesConsentementsParFinaliteTest` (US-472), Karma `mes-consentements.spec.ts`, e2e
  `espace-usager-consentements.spec.ts`.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Usager inscrit, connecté | `GET …/mes-consentements` par lui | 200; les finalités, « Recherche » non déclarée | Il voit sa position |
| CE-02 | CE-01 | `POST …/mes-consentements` accord à « Recherche » | 201; état ACCORDE; preuve : lui, moyen « Par l'usager, depuis son espace », texte de l'espace | Consignation par l'usager |
| CE-03 | CE-02 | `POST` révocation | 201; état REVOQUE; deux déclarations | Révocation en ajout seul |
| CE-04 | CE-02 | Lecture du journal en base | Acte `DECLARER_CONSENTEMENT_A_UNE_FINALITE` de l'usager, sur lui | Tracé |
| CE-05 | Un autre usager connecté | `POST …/{usager}/mes-consentements` | 403 | Pour soi seulement |
| CE-06 | Une intervenante | `GET …/mes-consentements` | 403 | Voie de l'usager seulement |
| CE-07 | Usager connecté | `POST` sans finalité | 400 | Validation |
