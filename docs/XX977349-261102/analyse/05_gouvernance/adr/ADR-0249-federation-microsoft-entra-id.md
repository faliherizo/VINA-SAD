# ADR-0249 — Fédération Microsoft Entra ID : certificat du client, locataire vérifié, groupes qui proposent

- **Statut** : Accepté — amendé par ADR-0261 (liaison préparée par l'administration)
- **Date** : 2026-12-13
- **Story** : US-629 (critères 18.1, 18.8, 18.12)
- **S'appuie sur** : ADR-0025 (fédération OIDC par établissement), ADR-0158 (identité stable `iss` + `sub`),
  ADR-0007 et ADR-0082 (rôles dynamiques, séparation des tâches), ADR-0235 (Keycloak de démonstration)
- **Migrations** : Liquibase 384 (PostgreSQL), 385 (SQL Server)
- **Attente externe** : ⛔ essai sur un vrai locataire Entra ID de l'organisme (Tenant ID, consentement
  administrateur, certificat inscrit sur l'inscription d'application de VINA)

## Contexte et problème

ADR-0025 déclare un fournisseur OpenID Connect par établissement. Il est authentifié par secret partagé
(`client_secret_post`). Rien n'y est propre à Entra ID. L'étude [`entra-id.md`](../../entra-id.md), partie A, relève
six manques :

1. Un même locataire Entra peut servir plusieurs établissements, depuis la création de Santé Québec.
2. Microsoft déconseille le secret partagé en production. Il recommande un certificat, dont la clé reste dans Key
   Vault.
3. L'émetteur v2.0 contient le locataire, mais le `tid` du jeton n'est pas vérifié explicitement.
4. Le `tid` et l'`oid` ne sont pas conservés. Ils seraient pourtant utiles pour rapprocher les comptes lors d'un
   provisionnement futur.
5. L'organisme gère ses équipes par groupes Entra, et rien ne les relie aux rôles de Télésoin.
6. Aucun essai de connexion n'est possible avant qu'une personne réelle tente de se connecter.

## Décision

**Authentification du client par certificat (`private_key_jwt`, RFC 7523).**

- `ConfigurationDeFederation.methodeDuClient` vaut `SECRET_PARTAGE` (valeur par défaut, rétrocompatible) ou
  `CERTIFICAT`.
- En mode `CERTIFICAT`, la même `ReferenceDeSecret` (`env:NOM`) désigne le PEM qu'Azure Key Vault rend d'un certificat
  de politique `application/x-pem-file` : la clé privée PKCS #8, puis le certificat. Le pilote CSI du coffre verse ce
  PEM dans l'environnement du processus. Il ne touche ni la base ni le dépôt.
- `AssertionDuClient` signe en RS256 une assertion avec :
  - `iss` = `sub` = identifiant du client ;
  - `aud` = adresse d'échange découverte, et elle seule ;
  - un `jti` tiré par le générateur d'aléa ;
  - une vie de 5 minutes ;
  - les en-têtes `x5t` (exigé par Entra ID) et `x5t#S256`.
- Une clé de moins de 2048 bits, ou un PEM illisible, est refusé à la lecture avec le motif `CERTIFICAT_ILLISIBLE`,
  jamais au milieu d'une signature.
- Le pipeline (`deploiement/pipeline/entra.mjs`, option `authentification: 'certificat'`) crée le certificat dans Key
  Vault, l'attache à l'inscription d'application et rend la variable `OIDC_<CODE>_CERTIFICAT`.

**Locataire vérifié, attributs conservés.**

- `LocataireEntra` est un GUID en minuscules, facultatif.
- S'il est déclaré :
  - l'émetteur dont le premier segment ressemble à un GUID doit le nommer (refus
    `locataire-discordant-emetteur`) ;
  - le `tid` de chaque jeton doit lui être égal (refus `LOCATAIRE_ERRONE`). C'est une défense en profondeur de la
    vérification de `iss`.
- `IdentiteAttestee.AttributsDuLocataire` rend `tid`, `oid` et, si l'établissement l'a demandé, `groups`. Ces valeurs
  sont bornées à 64 caractères, sans doublon.
- La liaison institutionnelle conserve `locataire` et `objet` à sa création. Ces attributs **n'identifient jamais** :
  l'identité reste `iss` + `sub` (ADR-0158).

**Les groupes proposent un rôle, à la première connexion seulement.**

- `lireLesGroupes` exige la référence d'une approbation de l'organisme, comme toute portée de plus (minimisation).
- L'administration de l'établissement déclare des correspondances entre un groupe et un rôle personnalisé
  (`correspondance_groupe_role`). Un rôle de départ est refusé : il s'attribue à l'ouverture du compte.
- Une correspondance se retire, mais ne s'efface jamais.
- Le crochet `PremiereConnexionInstitutionnelle` n'est appelé qu'au moment où le sujet est lié au compte, donc une
  seule fois par compte et par émetteur.
- À ce moment, `ProposerDesRolesParGroupes` inscrit une `PropositionDeRole` par rôle proposé, sauf pour un rôle déjà
  détenu ou déjà proposé.
- **Rien n'est attribué.** L'administration confirme la proposition, ce qui fait passer `GererLesRoles.attribuer` avec
  ses garde-fous (jamais à soi-même, aucun cumul incompatible), ou la refuse.
- Chaque décision est signée et journalisée (`ADMINISTRER_UN_ROLE`).
- Au-delà de 200 groupes, Entra ID remplace `groups` par `_claim_names`. Aucun groupe n'est alors lu, et l'organisme
  restreint les groupes émis à ceux affectés à l'application.

**Écran et essai.** L'écran « fournisseur d'identités » d'un établissement :

- préremplit l'émetteur `https://login.microsoftonline.com/<tid>/v2.0` à partir du Tenant ID ;
- signale un certificat à moins de 30 jours de son échéance (`CertificatsDuClient.PREAVIS`) ;
- propose un essai (`GET /api/exploitation/etablissements/{code}/federation/essai`).

L'essai passe par les mêmes chemins que la connexion, cache ignoré. Il vérifie dans l'ordre :

1. la découverte ;
2. les clés publiées ;
3. le locataire nommé par l'émetteur découvert ;
4. le secret ou le certificat présent au coffre ;
5. l'échéance du certificat.

Un échec n'interrompt pas les vérifications suivantes.

**Un locataire, plusieurs établissements.**

- Plusieurs établissements peuvent déclarer le même émetteur. Chaque établissement lie ses propres comptes : la
  liaison est unique par (établissement, émetteur, sujet), et un fournisseur n'ouvre jamais le compte d'un autre
  établissement (`SeConnecterParFederationTest`, ADR-0249).
- **Limite connue.** L'identifiant de connexion est unique sur toute la plateforme (Liquibase 021, ADR-0244). Une même
  personne qui travaille dans deux établissements a donc deux comptes, d'identifiants distincts. La première connexion
  rattache le compte par la revendication configurée (l'UPN, par exemple), qui ne peut désigner qu'un seul de ces
  comptes.
- La personne est liée sans difficulté dans l'établissement où son identifiant égale son UPN. Dans le second, il faut
  une revendication de rattachement différente, ou une liaison préparée par l'administration. Cette seconde voie est
  réalisée par [ADR-0261](ADR-0261-liaison-entra-preparee-par-l-administration.md) : l'administration du second
  établissement saisit l'`oid` attendu, et la première connexion confirme la liaison.

**Simulateur.** `bac-a-sable/entra-simule` est le « VINA Annuaire simulé ». Il émet des jetons v2.0 (`tid`, `oid`,
`groups`, `amr`), connaît un locataire discordant, et accepte `client_secret_post` comme `private_key_jwt`. Il porte
la marque VINA et dit en tête qu'il n'est pas Entra ID. Il sert aux scénarios de bout en bout
(`connexion-entra-simule.spec.ts`). Le double Java `FournisseurOidcSimule` reprend la même forme pour les essais de
l'infrastructure.

## Options écartées

- **Provisionner à la volée depuis Entra ID (comptes et rôles tirés du jeton)** : ouvrirait Télésoin à tout l'annuaire
  (stagiaires, comptes de service). Cela contredit ADR-0025 : les rôles ne viennent jamais du jeton.
- **Recalculer les rôles depuis `groups` à chaque connexion** : l'organisme deviendrait administrateur des droits
  cliniques par un canal non journalisé dans Télésoin. Un retrait de groupe mal propagé retirerait aussi un rôle en
  pleine intervention, et la séparation des tâches (ADR-0082) serait contournée.
- **Identifier par `oid` plutôt que `sub`** : l'`oid` est stable dans le locataire, mais le couple `iss` + `sub` est le
  seul identifiant garanti par la norme, et il est déjà en place (ADR-0158). L'`oid` est conservé comme attribut.
- **Garder le secret partagé seul** : déconseillé par Microsoft en production. Il est gardé comme valeur par défaut,
  pour les fournisseurs génériques (Keycloak de démonstration, ADR-0235).
- **Lire la clé du certificat depuis un fichier monté ou un magasin PKCS #12** : une forme de plus à exploiter. Le PEM
  versé dans l'environnement réutilise `CoffreDeSecrets` sans adaptateur nouveau.
- **Relire les groupes par Microsoft Graph** : exigerait une permission Graph, que la minimisation de l'étude exclut.
- **Rattachement de la seconde affectation par un identifiant suffixé (`upn@etablissement`)** : convention inventée,
  invisible pour l'organisme, qui ferait d'un identifiant une donnée de routage. Écartée au profit d'une liaison
  préparée explicitement (suite proposée).

## Conséquences

- Liquibase 384/385 :
  - `federation_etablissement` gagne `methode_client`, `locataire` et `lire_groupes`, avec deux contraintes :
    méthode connue, et groupes seulement avec approbation ;
  - `liaison_institutionnelle` gagne `locataire` et `objet` ;
  - deux tables cloisonnées : `correspondance_groupe_role` et `proposition_de_role`.
- Six nouvelles opérations sous `/api/administration/roles` (groupes du fournisseur, propositions) et une sous
  `/api/exploitation` (essai). Toutes sont authentifiées, et appelées par l'interface.
- La configuration existante ne change pas : `SECRET_PARTAGE`, sans locataire ni groupes.
- **Suite réalisée** ([ADR-0261](ADR-0261-liaison-entra-preparee-par-l-administration.md), Liquibase 392/397) :
  liaison préparée par l'administration pour une personne affectée à plusieurs établissements du même locataire. La
  première connexion la confirme au lieu de la chercher par la revendication.
- ⛔ L'essai sur un vrai locataire reste à faire à l'implantation (`e2e/scenarios/connexion-entra-reelle.spec.ts`).
  Il exige le Tenant ID, le consentement administrateur et le certificat inscrit.
