# Cas d'essai — US-650 : demande d'accès au portail par l'usager (application)

- **Exigence** : Devis 18.13 et 16.15 — l'usager qui n'a pas reçu d'invitation demande lui-même l'accès au portail;
  le formulaire public ne révèle jamais si une fiche existe (ADR-0244, étude `compte-de-l-usager.md` § 1.3).
- **Objets essayés** : `DeposerUneDemandeDAcces`, `TraiterLesDemandesDAcces`, `GererLesDemandesDAcces`,
  `AccorderLAccesDeLaDemande`, `DemandeDAccesAuPortail`, sur le banc `DemandesDAccesDEssai` (file en mémoire, banc du
  portail `PortailDeLUsagerDEssai` : registres, messageries et horloge).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/demande-d-acces-au-portail.feature`.
- **Principe** : le dépôt ne fait qu'entrer la demande dans la file de l'établissement choisi; l'examen, hors de la
  requête, accepte la seule concordance unique — prénom, nom et date de naissance normalisés **et** courriel égal à
  celui de la fiche — : l'accord « portail » est consigné (moyen « par la demande d'accès de l'usager »), et le lien
  seul part au courriel **de la fiche**, sans code de remise; l'activation exige la date de naissance et impose le
  second facteur. Toute autre demande attend une intervenante, qui la rapproche d'une fiche ou la rejette avec un
  motif, sous la permission d'inviter. Au bout du délai de l'établissement (DYN-05, 30 jours), la demande s'épure.
- **Bout en bout** : voie HTTP sur PostgreSQL et SQL Server (`DemandesDAccesSurPostgresTest`,
  `DemandesDAccesSurSqlServerTest` : accusé identique, frein, file, cloisonnement, épuration); défi anti-robot
  (`DefiAntiRobotTest`); écrans par Karma (`demande-d-acces.component.spec.ts`, `demandes-d-acces.component.spec.ts`)
  et e2e (`demande-d-acces.spec.ts`, `demandes-d-acces-au-portail.spec.ts`); énumération (`telesoin-pentest`,
  `11-enumeration.test.mjs`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | La fiche de Rita porte « rita@exemple.invalid » | Rita demande l'accès, nom en majuscules, même courriel; l'examen passe | Accord « portail » consigné par le système; un seul courriel, à l'adresse de la fiche, ne portant que le lien de la demande; la demande est acceptée | Concordance unique, courriel de la fiche, aucun code |
| CE-02 | La fiche de Rita porte un autre courriel | Rita demande l'accès; l'examen passe | Aucun envoi, aucun accord; la demande attend en file | Le courriel saisi doit égaler celui de la fiche |
| CE-03 | Deux fiches « Paul Gagnon » nées le même jour | Paul demande l'accès; l'examen passe | Aucun envoi; la demande attend | Homonymes : jamais de choix automatique |
| CE-04 | Aucune fiche à ce nom | Ana demande l'accès; l'examen passe | Aucun envoi; la demande attend | Rien ne se crée d'une demande |
| CE-05 | CE-01 accepté | Rita ouvre le lien sans code, avec sa date de naissance | Compte ouvert, second facteur imposé | Le lien de la demande s'active sans code de remise |
| CE-06 | La demande de CE-02 attend | L'intervenante la rapproche de la fiche de Rita | Un courriel du lien à l'adresse de la fiche, jamais à celle saisie; la demande quitte la file | Rapprochement par le personnel |
| CE-07 | Une demande attend | L'intervenante la rejette sans motif, puis avec un motif | Refus « motif »; puis la demande est rejetée et quitte la file | Motif de rejet exigé |
| CE-08 | Une demande attend | Une personne sans la permission d'inviter consulte la file | Accès refusé | Refus par défaut |
| CE-09 | Une demande attend depuis 30 jours | L'examen passe | La demande est épurée | Délai de l'établissement (DYN-05) |
