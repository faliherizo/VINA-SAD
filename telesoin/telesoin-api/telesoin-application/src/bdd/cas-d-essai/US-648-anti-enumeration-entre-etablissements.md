# Cas d'essai — US-648 : anti-énumération entre établissements (application)

- **Exigence** : Devis 18.14 (force brute, bourrage, pulvérisation — et l'énumération qui les prépare) et 16.2 (tests
  d'intrusion), ADR-0244, étude [`compte-de-l-usager.md`](../../../../../../docs/XX977349-261102/analyse/compte-de-l-usager.md)
  § 4, écart E10.
- **Objets essayés** : `GererLesComptes.creer`, `OuvrirUnAdministrateurDEtablissement.executer`, refus
  `IdentifiantIndisponible`, sur doubles en mémoire (`DepotsEnMemoire.Comptes`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/identite/anti-enumeration-entre-etablissements.feature`.
- **Principe** : l'identifiant de connexion est unique sur **toute** la plateforme (clé globale, Liquibase 021). Un
  refus « L'identifiant « x » est déjà pris » apprenait à l'établissement B qu'un compte porte cet identifiant dans un
  établissement qu'il ne voit pas. Le refus devient neutre — « Identifiant indisponible » —, le même que le doublon soit
  ici ou ailleurs, sans écho de la valeur; une seule lecture d'unicité, la même pour tous les cas, garde le délai
  indistinct.
- **Bout en bout** : le même refus octet pour octet (statut, corps, fr-CA et en-CA) et la parité de la connexion
  (inconnu ou mot de passe faux) s'éprouvent par HTTP sur PostgreSQL (`IdentifiantIndisponibleSurPostgresTest`) et sur
  SQL Server (`IdentifiantIndisponibleSurSqlServerTest`); le même travail d'empreinte à la connexion, par
  `IdentiteTest` et `EmpreinteBCryptTest`; l'énumération par la création, l'activation et le délai de réponse, par
  `telesoin-pentest/tests/11-enumeration.test.mjs` contre la pile locale.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | « inf.abitibi » existe en Abitibi-Témiscamingue; l'administration de la Capitale-Nationale ne le voit pas | Elle ouvre un compte « inf.abitibi » | Refus « Identifiant indisponible », qui ne cite pas « inf.abitibi »; le compte d'Abitibi est intact | Pris ailleurs : refus neutre, sans écho |
| CE-02 | « inf.tremblay » existe à la Capitale-Nationale | Elle ouvre un compte « inf.tremblay » | Exactement le même refus que CE-01 | Pris ici ou ailleurs : rien ne les distingue |
| CE-03 | Même situation que CE-01 | Elle ouvre « INF.ABITIBI », en majuscules | Le même refus | La casse ne contourne ni l'unicité ni la neutralité |
| CE-04 | Même situation | Elle ouvre un compte « inf.libre » | Le compte est ouvert à la Capitale-Nationale | Un identifiant libre s'ouvre toujours |
| CE-05 | « inf.abitibi » existe en Abitibi-Témiscamingue | L'exploitation ouvre un administrateur « inf.abitibi » pour un établissement | Le même refus neutre | Une seule règle, une seule réponse, aussi chez l'exploitant |
