# ADR-0235 — Le Keycloak de VinaSign comme fournisseur d'identités de démonstration sur OVH

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigences** : Devis **18.1, 18.2, 18.4, 18.5, 18.7, 18.12, 18.13, 18.14**; addenda 1, réponse 11; addenda 3,
  réponse 11 (intégration au service d'identité démontrable « de façon simulée »)
- **S'appuie sur** : ADR-0025 (fédération OpenID Connect par établissement), ADR-0158 (identité `iss` + `sub`, forme
  d'Entra ID), ADR-0161 (services auto-hébergés sur OVH), ADR-0162 (livraison par paliers)
- **Story** : US-631

## Contexte et problème

La fédération OpenID Connect par établissement existe depuis l'ADR-0025 et elle est éprouvée contre un Keycloak de
bac à sable (`FederationEntraSurKeycloakTest`, royaumes « Entra simulés »). La démonstration OVH
(`https://telesoin.vinaitsolution.com`) ne la montrait pas : aucun fournisseur n'y était joignable. Or le comité veut
voir la connexion par **le** service d'identité de l'organisme, avec une authentification multifacteur **exigée**
(18.1, 18.4), et l'addenda 3 admet qu'elle soit simulée.

Deux contraintes bornent la solution :

- **la mémoire de l'hôte.** Il est partagé avec les autres produits VINA. Le 2026-12-11, il avait 2,7 Go disponibles
  sur 11,7 Go, et sa mémoire d'échange était presque pleine. Un Keycloak de plus demande de 500 à 800 Mio;
- **il y en a déjà un.** VinaSign fait tourner sur le même hôte un Keycloak 26.3 en mode production
  (`vinasign-keycloak`, base `vinasign-db`, limite de 768 Mio, environ 550 Mio utilisés), publié à
  `https://id.vinasign.vinaitsolution.com`.

L'appel d'offres ne nomme jamais Entra ID (`entra-id.md`, § A.0) : la démonstration doit rester de l'OpenID Connect
standard, et non une imitation d'un produit.

## Options considérées

1. **Royaumes Télésoin dans le Keycloak de VinaSign.**
2. **Un second Keycloak sur OVH**, dédié à Télésoin, sur le modèle du bac à sable.
3. **`mock-oauth2-server`** (ou la doublure OIDC du bac à sable) publié sur OVH.
4. **Un locataire de développement Entra ID**, avec des comptes d'essai Microsoft.

## Décision

L'option 1 est retenue.

**Royaumes.** Un royaume par établissement de la démonstration, `telesoin-sq-cn` et `telesoin-sq-at`, versionnés sans
secret dans `telesoin/deploiement/ovh/keycloak/royaumes/`. Chaque royaume :
- n'a qu'un client, `telesoin`, **confidentiel**, au code d'autorisation seul, **PKCE S256 exigé**, à l'adresse de
  retour exacte de l'API OVH, sans flux implicite, sans octroi direct, sans compte de service, sans déconnexion par
  canal avant;
- n'émet par défaut que les portées `basic` et `acr` : le jeton porte `sub`, `preferred_username` (rattachement) et
  `amr`, et rien d'autre (18.2);
- exige HTTPS partout (`sslRequired: all`), protège contre la force brute (5 échecs, attente croissante jusqu'à
  15 minutes), impose une politique de mots de passe (12 caractères au moins, ni l'identifiant ni le courriel,
  historique de 5) et des sessions courtes (30 minutes d'inactivité, 10 heures au plus) (18.14);
- journalise les événements de connexion et d'administration, conservés 90 jours (18.13);
- parle français par défaut, et anglais.

**Multifacteur.** Le parcours `navigateur-telesoin` exige, après le mot de passe, un second facteur :
- le facteur déjà inscrit, code TOTP ou clé de sécurité WebAuthn au choix de la personne;
- à défaut, l'inscription d'un code TOTP, imposée avant tout retour à Télésoin (action requise `CONFIGURE_TOTP`).

Le mappeur AMR de Keycloak lit des références posées sur les étapes **réellement franchies** : `pwd` pour le mot de
passe, `otp` pour le code, `hwk` pour la clé, et `mfa` sur une étape « accès permis » qui ne s'atteint qu'après le
second facteur. Le jeton porte donc `amr = ["pwd","otp","mfa"]`, jamais une valeur fixe. Télésoin déclare chaque
fournisseur avec `mfaExigeeDuFournisseur` levé : un jeton sans `mfa` est refusé (18.4).

**Importation.** `deploiement/ovh/keycloak/deposer-les-royaumes.sh <hôte> importer`, idempotent :
1. sauvegarde d'abord tous les royaumes (copie complète de la base `keycloak` et export lisible de chaque royaume,
   sur l'hôte, hors de git);
2. tire au hasard, une fois, le mot de passe et la graine TOTP des comptes de démonstration et les secrets des
   clients. Ils restent sur l'hôte, dans `~/telesoin/keycloak/secrets-de-demonstration.env` et `~/telesoin/.env`
   (0600). Ils ne sont jamais affichés ni passés en argument;
3. crée les royaumes absents, met à jour les présents sans toucher aux facteurs déjà inscrits, et crée les comptes
   absents à identifiant fixe : réimporter un compte ne rompt pas sa liaison `iss` + `sub` avec Télésoin.

Toute écriture vise un royaume `telesoin-*` : le script refuse `master` et `vinasign`.

**Secrets côté Télésoin.** Le mécanisme existant est retenu : `ReferenceDeSecret` désigne `env:TELESOIN_OIDC_DEMO_*`,
que `CoffreParVariablesDEnvironnement` lit dans l'environnement de l'API. La surcharge OVH
(`docker-compose.production.yml`) passe ces deux variables du `.env` de l'hôte à l'API. Le coffre OpenBao
`telesoin-cles` ne garde que des clés de chiffrement : il n'a pas de lecture de secrets d'application, et en ajouter
une sortirait du périmètre de la story.

**Thème.** Le thème `vina-telesoin` prolonge `keycloak.v2`. Il ne change que la feuille de style, avec les jetons
`--ts-*` de l'interface recopiés et leurs contrastes calculés, ainsi que le sigle VINA et les messages en français et
en anglais. Les gabarits de Keycloak ne changent pas.
- Il est monté en lecture seule dans `vinasign-keycloak` par une surcharge Compose déposée à côté de celle de VinaSign
  (`docker-compose.theme-telesoin.yml`).
- Il n'est choisi que par les royaumes Télésoin (`loginTheme`) : les royaumes de VinaSign gardent le leur.
- Le montage a demandé **un** redémarrage de `vinasign-keycloak` (`monter-le-theme`, `--no-deps`), approuvé.
- La branche VinaSign `telesoin-theme-keycloak` fait inclure cette surcharge par `deployer.sh`.

## Options écartées

- **Second Keycloak (2).** Le même logiciel aurait coûté 500 à 800 Mio de plus, sur un hôte qui n'a que 2,7 Go
  disponibles et une mémoire d'échange presque pleine. Il aurait aussi doublé la base, les mises à jour de sécurité et
  le certificat. Le seul gain aurait été l'isolement d'une démonstration, que les royaumes séparés donnent déjà
  (clés de signature, comptes, sessions, événements et politiques par royaume).
- **`mock-oauth2-server` (3).** Il émet des jetons sans authentifier personne : aucun mot de passe, aucun second
  facteur, aucune protection contre la force brute, aucun journal. Il ne démontre ni 18.4, ni 18.13, ni 18.14, et
  un `amr` qu'il porterait serait déclaratif.
- **Locataire de développement Entra ID (4).** Il ferait dépendre la démonstration d'un compte Microsoft, de ses
  licences et de ses politiques. Il ferait aussi présenter Entra ID comme acquis, alors que l'appel d'offres ne le
  nomme pas (QR-29). Il reste l'essai réel facultatif d'US-629 (`connexion-entra-reelle.spec.ts`).

## Conséquences

- La démonstration montre, de bout en bout et filmée (`telesoin-ui/e2e/ovh/connexion-federee-ovh.spec.ts`), la
  connexion fédérée avec inscription du code TOTP puis saisie du code, la clé de sécurité, les refus, les erreurs et
  la déconnexion. Chaque écran est contrôlé dans chaque état, de 360 à 1680 px : axe-core, débordement,
  recouvrement et cibles de 44 px.
- `FournisseurDeDemonstrationOvhTest` importe le royaume **versionné** dans un Keycloak 26.3 réel et prouve trois
  choses : le second facteur est exigé, `amr` contient `mfa`, et PKCE est exigé. Il prouve aussi qu'un jeton du
  même fournisseur sans `mfa` est refusé par Télésoin.
- Le compte local reste ouvert aux autres comptes de démonstration : déclarer un fournisseur ne change pas la règle
  d'authentification de l'établissement.
- **Dépendance d'exploitation.** Un redémarrage ou une mise à jour de `vinasign-keycloak` interrompt la connexion
  fédérée de la démonstration, et le compte local reste ouvert. Une montée de version majeure de Keycloak par VinaSign
  doit relire le thème, qui prolonge `keycloak.v2`.
- **Thème en cache.** En production, Keycloak garde en cache les gabarits et les messages. Une modification des
  messages demande un redémarrage de `vinasign-keycloak`. Une modification de la feuille de style est servie sans
  redémarrage, puisque le dossier est monté.
- **Hors démonstration.** En production, le fournisseur est celui de l'organisme : Entra ID ou un autre fournisseur
  OIDC, déclaré par établissement (`entra-id.md`, § A.4). Rien de ces royaumes n'y est repris.
- **Route du relais central.** Le relais nginx partagé de l'hôte (`~/vina-cms/nginx/prod.conf`) ne publiait que le
  royaume `vinasign` d'`id.vinasign`. Les royaumes `telesoin-*` exigent d'y ouvrir leur chemin; la correction est
  versionnée dans la référence nginx de VinaSign (branche `telesoin-theme-keycloak`), `master` et la console restant
  fermés. Le thème monté par une surcharge compose n'est conservé aux livraisons de VinaSign que si son
  `deployer.sh` l'inclut (même branche).
- **Session du fournisseur.** La déconnexion de Télésoin ne ferme pas la session ouverte chez le fournisseur : sur un
  poste partagé, la connexion suivante au même royaume reprend l'identité précédente sans redemander le mot de passe.
  La reconnexion forcée (`prompt=login`) n'est demandée qu'à la réauthentification. Écart à trancher hors de cette
  décision (déconnexion initiée par Télésoin vers le point `end_session_endpoint`).
