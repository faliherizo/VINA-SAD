# Cas d'essai — US-641 : le compte d'un usager ne s'ouvre pas à l'écran des comptes (application)

- **Exigence** : Devis 18.6 (identifiant unique, aucun compte partagé) et 18.11 (aucun secret connu d'un tiers),
  ADR-0244 (compte de l'usager par invitation à usage unique), étude [`compte-de-l-usager.md`](../../../../../../docs/XX977349-261102/analyse/compte-de-l-usager.md) § 6, écarts E1 et E2.
- **Objets essayés** : `GererLesComptes.creer`, `Role.sObtientParInvitation`, refus `CompteDUsagerParInvitation`, sur
  doubles en mémoire (`DepotsEnMemoire.Comptes`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/identite/compte-d-usager-hors-ecran-des-comptes.feature`.
- **Principe** : l'usager est reconnu titulaire de son dossier par l'UUID de sa fiche (`AccesAuDossier`), que l'écran des
  comptes ne connaît pas. Un compte d'usager ouvert à l'écran se connecterait sans atteindre aucun dossier : il est
  refusé, et s'ouvrira par l'activation d'une invitation (US-642, US-643). Le proche aidant, dont le compte est
  l'identité, reste ouvert par l'administration.
- **Bout en bout** : le refus par HTTP (422, clé de refus, aucune ligne enregistrée) s'éprouve sur PostgreSQL
  (`CompteDUsagerHorsEcranSurPostgresTest`) et sur SQL Server (`CompteDUsagerHorsEcranSurSqlServerTest`); la seule
  ouverture de compte permise hors de l'écran est vérifiée par `OuvertureDesComptesArchitectureTest`; l'écran est
  vérifié par Karma (`administration.spec.ts` : le rôle d'usager n'est pas offert, la note sur l'invitation est annoncée avec les habilitations).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'administration de la Capitale-Nationale | Elle ouvre un compte « louise.ecran » au rôle d'usager | Refus « il s'ouvre par une invitation à usage unique »; aucun compte « louise.ecran » | Le rôle d'usager ne s'accorde pas à l'écran |
| CE-02 | Même situation | Elle ouvre un compte aux rôles de proche et d'usager | Même refus; aucun compte enregistré | Glissé parmi d'autres rôles, le refus tient |
| CE-03 | Même situation | Elle ouvre un compte « proche.gagnon » au rôle de proche aidant | Le compte est ouvert; son identité métier est son identifiant de connexion | Le proche, dont le compte est l'identité, reste ouvert ici |
| CE-04 | Même situation | Elle ouvre un compte « inf.nouvelle » au rôle d'intervenant | Le compte est ouvert | Les rôles professionnels restent accordables |
