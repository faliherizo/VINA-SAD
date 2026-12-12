# Cas d'essai — US-637 : dossier fusionné, redirection ou vue regroupée au choix de l'établissement (application)

- **Exigence** : Devis 19.7 et 3.1 — décision du 2026-12-12 sur 19.7 : après une fusion logique, l'établissement
  choisit par paramètre de **rediriger** vers le dossier conservé ou d'afficher une **vue regroupée**; la redirection
  est le défaut (ADR-0243).
- **Objets essayés** : `ConsulterLaFusionDuDossier` (fusion autour d'un dossier et vue regroupée),
  `PresentationDesFusionsParParametre` (paramètre `presentationDesDossiersFusionnes` du module « usager », en vigueur
  au calendrier de l'établissement), `ReseauDesFusions`, sur doubles en mémoire et sur la vraie chronologie du dossier
  (`DossierChronologiqueDEssai`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/fusion-redirection-ou-vue-regroupee.feature`.
- **Principe** : la fusion n'efface ni ne déplace rien (ADR-0065); les droits ne changent pas — refus par défaut, et
  la vue regroupée se lit sous les droits de chaque dossier.
- **Bout en bout** : le dépôt sur PostgreSQL et SQL Server (`FusionDuDossierSurPostgresTest`,
  `FusionDuDossierSurSqlServerTest`); l'écran par Karma (`fusion-du-dossier.spec.ts`) et e2e (EF-3.1-7, EF-3.1-8).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rien n'est fixé; le dossier B a été versé dans le dossier A | L'inscription ouvre le dossier B | La présentation est « redirection »; le dossier B mène au dossier A | Redirection par défaut |
| CE-02 | Rien n'est fixé; B versé dans A | Le pilotage demande la vue regroupée de A | Refus « n'a pas retenu la vue regroupée » | La vue regroupée n'existe que retenue |
| CE-03 | « vue-regroupee » fixée; B versé dans A; B porte une note et l'identifiant I-CLSC « ICLSC-778 » | Le pilotage demande la vue regroupée de B | La note de B est montrée, en lecture seule, étiquetée du dossier B et de « I-CLSC ICLSC-778 » | Contenu regroupé, source et identifiant source conservés |
| CE-04 | « vue-regroupee » fixée; B versé dans A | L'inscription, sans droit à la chronologie, demande la vue regroupée de A | Refus d'accès | Les droits ne changent pas |
| CE-05 | B versé dans un dossier que la personne ne peut pas lire | L'inscription ouvre le dossier B | Refus « que vous ne pouvez pas consulter » | Refus par défaut |
| CE-06 | B versé dans A, puis la fusion annulée | L'inscription ouvre le dossier B | B n'est versé dans aucun dossier | Une fusion annulée rend les dossiers distincts |
