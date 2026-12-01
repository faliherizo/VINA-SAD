# Cas d'essai — US-556 : points d'entrée du circuit de signatures par groupes ordonnés (démarrage)

- **Exigence** : addenda 1, Q18 — « Approbation configurable selon le type de plan » (PI, PSI, PTI); Q25 — « Une
  matrice pourra être fournie par l'établissement pour les documents à signatures multiples : groupes requis et
  ordre des signatures par groupe ». Devis 4.8 (signature, cosignature, approbation selon les règles configurées)
  et 4.2 (plans d'intervention).
- **Objet essayé** : `POST /api/signatures/regles` avec `declinaison` et `etapes`, `GET /api/signatures/regles`,
  `POST …/cosignature` et `GET /api/signatures/usagers/{usager}/documents/version-de-plan/{document}` (ADR-0173),
  application démarrée sur PostgreSQL; identité par les en-têtes du profil `test-postgres`.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/signature/circuit-de-signatures.feature`.

Situation commune : celle de US-408 — un établissement neuf, un usager, une version de plan rédigée par « inf.bdd »,
d'un type de plan propre à l'établissement. « PILOTAGE » sert de groupe exigé; « pil.a » et « pil.b » le tiennent.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune règle | L'administration publie, pour le type de plan du plan, un circuit de 2 cosignatures par « PILOTAGE » | 201; la case du type de plan a un circuit en vigueur d'une étape | Matrice par type de plan, versionnée |
| CE-02 | Circuit de 2 cosignatures; plan signé | « pil.a » cosigne | 200; « EN_ATTENTE_DE_COSIGNATURE »; étape 1 : 1 sur 2, ouverte | Une étape attend toutes ses signatures |
| CE-03 | « pil.a » a cosigné | « pil.b » cosigne | 200; « SIGNE »; étape 1 : 2 sur 2, faite | Le circuit se complète |
| CE-04 | « pil.a » a cosigné | « pil.a » cosigne encore | 409 | Une même personne ne compte qu'une fois |
| CE-05 | — | Publier une étape qui attend 0 signature | 400 | Validation : 1 à 10 signatures |
| CE-06 | — | Publier une étape confiée au groupe « PERSONNE » | 400 | Validation : rôle ou équipe |
| CE-07 | — | Publier pour un type de plan inconnu de l'établissement | 422 | Déclinaison active exigée (refus sous clé) |
| CE-08 | — | Une intervenante publie un circuit | 403 | Permission de configurer exigée |
| CE-09 | — | Publier un circuit pour un type de document inconnu | 404 | Registre des types signables |
