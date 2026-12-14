# ADR-0264 — Identité numérique gouvernementale (SQIN) en option pour les usagers et les proches

- **Statut** : Accepté (démonstration); la mise en production attend l'entente
- **Date** : 2026-12-14
- **Story** : US-649 (critères 18.1, 18.2, 18.4, 18.12); US-651, étape 2 (doublure SQIN)
- **Complète** : ADR-0244 (compte de l'usager par invitation à usage unique), option B de
  [`compte-de-l-usager.md`](../../compte-de-l-usager.md) § 5
- **S'appuie sur** : ADR-0025 (fédération OIDC par établissement), ADR-0158 (identité stable `iss` + `sub`),
  ADR-0235 (doublures), ADR-0007 (paramètres dynamiques)
- **Migrations** : Liquibase 396 (PostgreSQL), 398 (SQL Server), 406 (Oracle)
- **Attente externe** : ⛔ entente avec le ministère de la Cybersécurité et du Numérique (MCN), admissibilité de
  l'organisme, protocole et attributs transmis par le SQIN, valeurs réelles des niveaux de garantie

## Contexte et problème

L'étude US-638 a retenu l'invitation à usage unique pour ouvrir le compte d'un usager ou d'un proche (ADR-0244). Elle
a gardé en option une connexion par l'identité numérique gouvernementale, le Service québécois d'identité numérique
(SQIN). Le devis demande une fédération par établissement (18.2), une identité unique (18.1), un second facteur ou
son équivalent (18.4) et des fournisseurs d'identité externes (18.12).

La fédération existante (ADR-0025, ADR-0249) sert le **personnel**. Elle ouvre une session de personnel et retrouve
le compte par une revendication (UPN, courriel). Rien de cela ne convient à un citoyen :

- un citoyen n'a pas de compte préparé par l'administration, et son courriel ne prouve pas son lien avec la fiche;
- la connexion ne doit pas pouvoir ouvrir un compte du personnel;
- le SQIN atteste un **niveau de garantie**, et non une liste de méthodes (`amr`).

L'entente avec le MCN manque. Le protocole exact et les attributs restent à confirmer. US-651 exige malgré tout que la
fonction soit démontrable, derrière son port, contre une doublure.

## Décision

**Un second public de fédération, distinct, par établissement.** L'agrégat `FederationCitoyenne` (domaine) déclare,
pour un établissement : l'émetteur OIDC, le client, la **référence** du secret (`env:…`, jamais le secret), les portées,
l'échelle ordonnée des niveaux de garantie (`EchelleDeGarantie`, 1 à 8 niveaux distincts) et le minimum exigé. Il est
**désactivé par défaut** (DYN-05). Il vit dans ses propres tables (`federation_citoyenne`,
`liaison_identite_numerique`), cloisonnées par établissement comme les autres (RLS PostgreSQL, Security Policy SQL
Server). La porte du personnel ne voit ni ces configurations ni ces liaisons. Le protocole citoyen n'est pas exposé
comme le `ProtocoleDeFederation` du personnel : il est injecté sous son propre porteur
(`ConfigurationIdentiteNumerique.ProtocoleCitoyen`).

**La liaison `iss` + `sub` se fait à l'activation, jamais à la volée.** L'écran d'activation propose deux voies, le
mot de passe ou l'identité numérique. La seconde exige la même preuve que la première : jeton de l'invitation, code
de remise et date de naissance. `ActiverParIdentiteNumerique.commencer` vérifie cette preuve sans rien consommer, puis
renvoie vers le fournisseur citoyen (PKCE S256, `state`, `nonce`). Au retour, et seulement si la garantie atteint le
minimum, une seule unité de travail :

1. ouvre le compte (ou reprend celui d'une invitation réémise, US-645), avec un mot de passe aléatoire que nul ne
   connaît (48 octets, sous la limite de 72 octets de BCrypt);
2. consomme l'invitation;
3. lie (établissement, émetteur, sujet) au compte.

Une identité qui ouvre déjà un compte de l'établissement, ou un compte déjà lié à une autre identité, est refusé
(`IdentiteNumeriqueDejaLiee`). L'invitation reste alors active.

**La connexion ne désigne que le compte lié.** `SeConnecterParIdentiteNumerique` retrouve la liaison par (établissement,
émetteur, sujet). Sans liaison : `IdentiteNumeriqueNonLiee`, et aucun compte n'est créé. Le compte lié doit être
citoyen (`ROLE_TS_USAGER` ou `ROLE_TS_PROCHE`), de cet établissement et en état de se connecter.

**Le niveau de garantie tient lieu de second facteur.** `ValidationDuJetonDIdentite` lit la revendication `acr` dans
`IdentiteAttestee.garantie`. Si elle atteint le minimum de l'établissement, la session s'ouvre sans second facteur.
Sinon, le TOTP local est exigé s'il est actif. Faute de TOTP, la connexion est refusée
(`GarantieDIdentiteInsuffisante`) et la personne se connecte par mot de passe. La session vit au plus le délai de
revalidation de l'établissement.

**Sécurité.**

- Refus par défaut : l'exploitation seule (`ROLE_TS_SUPER_ADMIN`) configure, et un établissement sans configuration
  active ne propose rien.
- Les entrées sont validées aux frontières : Bean Validation, puis les invariants du domaine.
- Une seule adresse de retour exacte, `/api/session/identite-numerique/retour`. L'aller-retour est gardé en session
  serveur et consommé au retour.
- Portée `openid` minimale; tout attribut supplémentaire demande une approbation écrite.
- Le frein anti-force brute de l'activation s'applique aussi à cette voie.
- Aucun secret n'est versionné : le secret est référencé par `env:TELESOIN_OIDC_DEMO_CITOYEN` sur OVH, et par
  OpenBao ou le coffre en production comme pour US-631.

**Doublure (US-651).** Un royaume Keycloak « citoyen » simule le SQIN. Sa marque est VINA, jamais celle du
gouvernement, et il est affiché « SIMULATION ». Ses jetons ont la forme d'un fournisseur gouvernemental OIDC : `sub`
opaque, `acr` porteur du niveau de garantie `urn:vina:sqin-simule:garantie:1..3`, ni courriel ni nom, et aucune
action requise de profil. Deux fichiers le décrivent :

- `bac-a-sable/keycloak-entra/citoyen-simule-realm.json`, pour les essais : utilisé par
  `IdentiteNumeriqueSurKeycloakTest`, sous Testcontainers avec Keycloak et PostgreSQL;
- `telesoin/deploiement/ovh/keycloak/royaumes/telesoin-citoyen.json`, pour la démo OVH. Il est importé
  idempotemment par `importer-sur-l-hote.sh` (US-631), puis déclaré pour SQ-CN et SQ-AT par
  `deposer-les-royaumes.sh declarer-l-identite-numerique`.

## Options écartées

- **Étendre la fédération du personnel avec un indicateur « public »** : une seule table et une seule porte
  mélangeraient deux règles de liaison opposées (revendication préparée d'un côté, invitation de l'autre). Une erreur
  de configuration ouvrirait alors un compte du personnel à une identité citoyenne.
- **Lier à la première connexion par le NAM ou la date de naissance transmis** : c'est du provisionnement à la volée,
  déjà écarté par l'étude (option C). Le NAM n'est pas un attribut d'authentification, et la minimisation (18.2) s'y
  oppose.
- **Créer le compte à la connexion SQIN, puis le rapprocher de la fiche** : un compte sans lien prouvé avec la fiche
  verrait, ou pourrait demander, des données d'un autre usager.
- **Exiger le TOTP en plus d'une garantie suffisante** : cela double le facteur que le SQIN atteste déjà, et exclut
  une partie des usagers âgés, contre l'esprit de 18.4 et de 18.5.
- **Coder en dur les niveaux du SQIN** : les valeurs réelles d'`acr` ne sont pas connues. L'échelle et le minimum sont
  des données de configuration par établissement.
- **Simuler par un service maison** : un royaume Keycloak donne un vrai fournisseur OIDC (découverte, JWKS, PKCE) au
  même coût, et le même adaptateur `FederationOidc` sert le réel comme la doublure.

## Conséquences

- Liquibase **396** (PostgreSQL, `telesoin_cloisonner`), **398** (SQL Server, Security Policy) et **406** (Oracle) :
  tables `federation_citoyenne` et `liaison_identite_numerique`. Le secret ne peut être qu'une référence
  (`ck_federation_citoyenne_reference_secret`), et une seule identité est liée par compte
  (`uq_liaison_identite_numerique_compte`).
- Six opérations : `GET /api/session/identite-numerique`, `…/depart` et `…/retour`,
  `POST /api/activation/identite-numerique`, puis `GET` et `PUT /api/exploitation/etablissements/{code}/federation-citoyenne`.
  Elles sont inscrites à l'instantané OpenAPI, au plan d'inventaire JMeter et aux fonctions offertes.
- Écrans :
  - Connexion : section « Usagers et proches », un bouton par établissement qui l'offre.
  - Activation : choix de la voie.
  - Exploitation, Identités de l'établissement : configuration.
  - Mobile : l'activation par l'identité numérique ouvre le parcours web, puisque le retour OIDC est une adresse web
    exacte.
- `IdentiteAttestee` reçoit une sixième composante, `garantie`. Elle est sans effet sur la fédération du personnel.
- L'inventaire des doublures (`16_doublures_et_produits_vina.md`) porte la ligne SQIN.
- ⛔ La production attend l'entente MCN. Il faudra alors confirmer le protocole (OIDC attendu), l'émetteur, les
  valeurs d'`acr`, les attributs approuvés et l'admissibilité de chaque établissement. Seule la configuration change,
  pas le code.
