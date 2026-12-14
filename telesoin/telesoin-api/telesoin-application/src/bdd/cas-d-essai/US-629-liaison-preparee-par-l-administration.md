# Cas d'essai — US-629, suite : liaison institutionnelle préparée par l'administration (application)

- **Exigence** : Devis 18.1 (une personne, un sujet; une affectation par établissement), 18.8 (l'administration de
  l'établissement gère les accès de ses comptes), 18.12 (Microsoft Entra ID); ADR-0261, qui complète ADR-0249; étude
  [`entra-id.md`](../../../../../../docs/XX977349-261102/analyse/entra-id.md) partie A, point 1.
- **Objets essayés** : `PreparerLesLiaisonsInstitutionnelles.preparer` / `revoquer`, puis la décision de première
  connexion (`LiaisonsPreparees.attesteePar`, `LiaisonPreparee.consommer`), sur doubles en mémoire
  (`FederationEnMemoire`, `LiaisonsPrepareesEnMemoire`, `DepotsEnMemoire.Comptes`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/identite/liaison-preparee.feature`.
- **Principe** : une personne qui travaille dans deux établissements du même locataire Entra ID a deux comptes
  Télésoin. Son UPN désigne le premier; pour le second, l'administration de cet établissement indique d'avance
  l'identifiant d'objet Entra ID (`oid`) de la personne. La première connexion qui l'atteste lie le compte, une fois.
- **Bout en bout** : la connexion elle-même, par `SeConnecterParFederationTest` (doubles) et
  `FederationEntraSurPostgresTest` / `FederationEntraSurSqlServerTest` (HTTP, base réelle); l'écran et le simulateur,
  par `e2e/scenarios/connexion-entra-simule.spec.ts` (ES-08) et `e2e/scenarios/entra-id-ecrans.spec.ts` (EI-10 à EI-12).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Abitibi a déclaré le locataire de Santé Québec; « inf.tremblay.at » n'est lié à rien | L'administration prépare l'oid `1111…` pour « inf.tremblay.at »; la personne se connecte avec cet oid | Le compte désigné est « inf.tremblay.at »; la liaison préparée n'attend plus | Une identité, un second compte |
| CE-02 | Même départ | L'administration saisit « julie@sante.quebec » comme oid | Refus « liaison préparée impossible » | Un oid est un GUID |
| CE-03 | « inf.tremblay.at » est déjà lié à une identité du fournisseur | L'administration prépare un oid | Refus « liaison préparée impossible » | Jamais par-dessus une liaison |
| CE-04 | L'oid `1111…` est déjà attendu pour « inf.cote.at » | L'administration le prépare pour « inf.tremblay.at » | Refus « liaison préparée impossible » | Une personne, un compte attendu |
| CE-05 | « inf.tremblay » est un compte de la Capitale-Nationale | L'administration d'Abitibi prépare un oid pour lui | « Compte introuvable » | Cloisonnement |
| CE-06 | La liaison est préparée depuis 31 jours (validité de 30) | La personne se connecte avec cet oid | Aucun compte désigné | Elle expire |
| CE-07 | La liaison est préparée | L'administration la révoque; la personne se connecte | Aucun compte désigné | Révocable |
