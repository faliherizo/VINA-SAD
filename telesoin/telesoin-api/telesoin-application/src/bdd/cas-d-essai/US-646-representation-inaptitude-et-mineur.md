# Cas d'essai — US-646 : représentation, inaptitude et mineur (application)

- **Exigence** : Devis 18.6 (accès du proche aidant et du représentant, dans la portée consentie) et 16.18 (le
  représentant de l'usager inapte ou mineur agit pour lui); ADR-0263, avenant d'ADR-0244 et d'ADR-0028; étude
  `compte-de-l-usager.md`, § 3.2.
- **Objets essayés** : `DesignerUnRepresentant`, `TenirLaRepresentation`, `ConsignerLInaptitude`,
  `TraiterLesRepresentations`, `InviterAuPortail` (garde de la situation de l'usager), `OuvrirLeCompteInvite`
  (liaison du représentant à l'activation) et la règle `AccesAuDossier`, sur le banc `PortailDeLUsagerDEssai`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/representation-inaptitude-et-mineur.feature`.
- **Principe** : le représentant (tuteur, mandataire, autorité parentale, proche aidant — référentiel
  `qualite-du-representant`) est désigné avec la pièce que sa qualité exige et une échéance de revue (12 mois proposés,
  DYN-05); sa désignation accorde un consentement de portée « représentation ». L'inaptitude consignée à la fiche
  ferme l'invitation de l'usager et suspend son compte; levée, elle les rouvre. Sous le seuil d'âge (14 ans, CCQ
  art. 14, DYN-05), l'usager n'a pas son propre compte. Au seuil, l'équipe est avisée par une tâche; l'accès du parent
  est maintenu par défaut jusqu'à sa décision. La revue échue met fin à la représentation (par défaut) et avise
  l'équipe. Les valeurs par défaut attendent les réponses Q-638b et Q-638c de l'organisme (⛔).
- **Bout en bout** : voie HTTP par `RepresentationDeLUsagerControllerTest`; dépôts sur PostgreSQL et SQL Server
  (`DepotDesRepresentationsJpaSurPostgresTest`, `DepotDesRepresentationsJpaSurSqlServerTest`); écran par Karma
  (`representation-de-l-usager.spec.ts`) et e2e (`representation-de-l-usager.spec.ts`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rita, majeure; Marc a un compte de proche | L'infirmière désigne Marc tuteur, jugement à l'appui | Consentement de représentation; Marc saisit une mesure; revue dans 12 mois | Désignation par le compte, échéance proposée |
| CE-02 | Rita; Marc a un compte de proche | L'infirmière désigne Marc mandataire sans pièce | Refus « PieceJustificativeExigee »; rien n'est retenu | La qualité exige sa pièce |
| CE-03 | Rita | L'infirmière invite Paul Roy mandataire; Paul active son invitation | La représentation attend, puis est liée au compte ouvert et en vigueur | L'invitation du proche liée au consentement de représentation |
| CE-04 | Rita a un compte | L'infirmière consigne l'inaptitude de Rita | Le compte de Rita est suspendu (INAPTITUDE); l'inviter est refusé « UsagerInapte » | L'inaptitude bloque l'invitation de l'usager |
| CE-05 | Rita, inapte, a un compte suspendu | L'infirmière lève l'inaptitude | Le compte de Rita est actif de nouveau | La levée rouvre le compte |
| CE-06 | Léo a 10 ans | L'infirmière invite Léo | Refus « UsagerSousLeSeuilDAge »; Marc, autorité parentale, est désigné | Le mineur sous le seuil n'a pas son compte |
| CE-07 | Léo a 13 ans; l'établissement a fixé le seuil à 12 ans | L'infirmière invite Léo | L'invitation est émise | Le seuil est un paramètre |
| CE-08 | Léo aura 14 ans dans 3 jours; Marc le représente au titre de l'autorité parentale | Trois jours passent, le traitement quotidien passe | L'équipe est avisée (SEUIL_D_AGE_ATTEINT); Marc accède toujours | Avis à l'anniversaire, accès maintenu par défaut |
| CE-09 | Marc représente Rita depuis 366 jours, sans revue | Le traitement quotidien passe | La représentation prend fin (ECHEANCE_DE_REVUE_DEPASSEE); l'équipe est avisée; Marc n'accède plus | Retrait à l'échéance, par défaut |
