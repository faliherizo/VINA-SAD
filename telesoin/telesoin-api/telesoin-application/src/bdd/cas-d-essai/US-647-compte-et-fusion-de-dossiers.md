# Cas d'essai — US-647 : compte de l'usager et fusion de dossiers (application)

- **Exigence** : critère 19.7 (fusion de dossiers) et 3.1 (compte de l'usager) — la fusion de deux dossiers emporte
  les accès de la personne, et son annulation les rend tels qu'avant (ADR-0244, ADR-0028, étude
  `compte-de-l-usager.md` § 1.6).
- **Objets essayés** : `GererLesDoublonsDUsagers`, `ConsequencesDeLaFusionSurLesAcces`, `ComptesALaFusion`,
  `ConsentementsALaFusion`, `DossierEnVigueurParLesFusions`, `ConsulterSesAvis`, avec les dépôts en mémoire
  (`CompteEtFusionEnMemoire`, `DepotsEnMemoire`) et la messagerie de courriel `MessagerieDEssai`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/compte-et-fusion-de-dossiers.feature`.
- **Principe** : la session d'un usager s'ouvre au dernier dossier conservé de la chaîne de fusions; si les deux
  dossiers ont un compte, celui du versé est suspendu pour un motif typé (son titulaire avisé par courriel, sans
  donnée clinique; l'autre avisé à sa connexion); les consentements aux proches du dossier versé sont reportés au
  dossier conservé, où l'usager peut les révoquer; l'annulation lève la suspension, rend la session au dossier versé
  et les consentements qu'il n'a pas révoqués entre-temps, une seule fois.
- **Bout en bout** : voie HTTP sur PostgreSQL et SQL Server (`CompteEtFusionSurPostgresTest`,
  `CompteEtFusionSurSqlServerTest`), dépôts (`DepotsDuCompteALaFusionSur*Test`); écrans par Karma
  (`avis-du-compte.spec.ts`, `doublons-d-usagers.spec.ts`) et e2e (`compte-et-fusion-de-dossiers.cas.md`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Seul le dossier versé de Rita a un compte | La commise fusionne | Effet « REDIRIGE »; la session du compte s'ouvre au dossier conservé; un avis « DOSSIER_REGROUPE » attend le compte | Identité de session = dernier conservé |
| CE-02 | Les deux dossiers ont un compte; la fiche versée porte un courriel | La commise fusionne | Effet « SUSPENDU »; le compte du versé est suspendu (motif FUSION_DE_DOSSIERS); un courriel part, lien de connexion seul; l'autre compte reçoit « AUTRE_COMPTE_SUSPENDU » | Suspension typée, avis sans donnée clinique |
| CE-03 | Fusion CE-02 décidée | La commise annule, deux fois | Le compte du versé est réactivé; chaque compte reçoit un seul « FUSION_ANNULEE » | Annulation qui rétablit, idempotente |
| CE-04 | Le dossier versé a consenti à Paul et Léa; le conservé à Léa | La commise fusionne | Deux consentements reportés; au conservé, Paul et Léa (le sien) actifs; au versé, aucun | Report au conservé, le sien prime (ADR-0028) |
| CE-05 | Fusion CE-04; l'usager révoque Léa au conservé | La commise annule | Au versé, Paul seul revient | La révocation de l'usager est respectée |
| CE-06 | Rita a fusionné A dans B, puis B dans C | La session du compte de A s'ouvre | Au dossier C | Chaîne de fusions |
| CE-07 | Avis « DOSSIER_REGROUPE » au compte de Rita | Rita en prend connaissance | Plus aucun avis non lu; l'avis d'un autre compte reste introuvable | Avis du seul compte de la session |
