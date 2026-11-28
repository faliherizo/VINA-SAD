# 07 — Secrets et configuration d'Entra ID, par palier

> Décisions : **ADR-0162** (livraison par paliers), ADR-0158 (fédération Entra ID, identité `iss` + `sub` — branche
> `lot-oidc-entra`, doc `02_architecture/16_federation_oidc_entra_id.md`), ADR-0136 (identités de charge de travail),
> ADR-0161 (coffre OpenBao sur OVH). Déroulement de la chaîne : [`05-pipeline-par-paliers.md`](05-pipeline-par-paliers.md).
>
> **Aucun locataire Entra ID ni abonnement Azure n'existe à cette date.** Les composants ci-dessous ont été écrits,
> essayés et exécutés en `--simulation` seulement : chaque identifiant (locataire, abonnement, application, principal)
> reste à fournir, et aucun n'a été inventé (le plan n'en contient aucun — essai `entra.test.mjs`).

## 1. Faut-il développer des composants ? — l'évaluation

| Besoin | Sans composant | Décision | Composant |
|---|---|---|---|
| Le pipeline s'authentifie à Azure sans secret | principal de service à secret, rotation manuelle, fuite possible | **développé** | `configurer-entra` : identité de livraison par palier + informations d'identification **fédérées** (GitHub, Azure DevOps) |
| Droits du pipeline limités à SON palier | rôle `Contributor` sur l'abonnement (pratique courante, trop large) | **développé** | même commande : utilisateur de la grappe du palier, *RBAC Writer* sur l'espace de noms `telesoin`, `AcrPull` |
| Les pods lisent le Key Vault sans secret | secret Kubernetes copié à la main | **développé** | trois identités de charge de travail fédérées aux comptes de service, *Secrets User* **par secret** |
| Inscription Entra de chaque établissement, par palier | portail, saisie à la main, URI de retour erronée, rôles d'application ajoutés « pour bien faire » | **développé** | inscription de fédération : locataire unique, URI exacte du palier, `openid` seul, aucun rôle d'application, affectation requise, consentement, secret client **versé au coffre** sans être affiché |
| Secrets d'un palier neuf | mots de passe inventés, copiés dans un fichier | **développé** | `amorcer-les-secrets` (Key Vault) et `preparer-le-palier.sh` (OVH, sur l'hôte) |
| Rotation | aucune | **développé** (partiel) | `amorcer-les-secrets --rotation <noms>`, `configurer-entra --rotation-oidc`; mots de passe de la base : procédure (§ 6) |
| Coffre sur OVH | — | **existant** | OpenBao, `initialiser-le-coffre-de-cles.sh` (ADR-0161) — réemployé par palier |
| Provisionnement des ressources (AKS, Key Vault, ACR, Flexible Server) | — | **non développé** | infrastructure en code de l'exploitation (09_deploiement § 9.4) : ces commandes supposent les ressources créées |

Tous ces composants sont des commandes de `telesoin/deploiement/pipeline/livraison.mjs`, **idempotentes** (une étape
lit d'abord; ce qui existe n'est pas recréé — `etapes.mjs`), avec `--simulation` qui affiche les appels `az` sans rien
exécuter. Ils s'exécutent par une personne de l'exploitation, connectée par `az login` avec les droits du § 3.4 — pas
par la chaîne de livraison, qui n'a aucun droit sur Entra ID.

## 2. Qui fait confiance à qui

```mermaid
flowchart LR
  subgraph ORCH["Orchestrateurs"]
    GH[GitHub Actions<br/>environnement dev / preprod / prod / construction]
    ADO[Azure DevOps<br/>connexion de service telesoin-azure-‹palier›]
  end
  subgraph ENTRA["Entra ID — locataire de l'hébergement"]
    LIV[Inscription telesoin-livraison-‹palier›<br/>aucun secret]
    CONS[Inscription telesoin-construction<br/>aucun secret]
    WI[Identités gérées id-telesoin-‹palier›-api / migration / services]
  end
  subgraph AZ["Abonnement du palier"]
    AKS[AKS — espace de noms telesoin]
    KV[(Key Vault du palier)]
    ACR[(ACR)]
    KVS[(Clé d'attestation<br/>Key Vault partagé)]
  end
  subgraph OVHH["Hôte OVH"]
    SSHD[sshd — compte de déploiement<br/>clé du palier, empreinte épinglée]
    ENV[(~/telesoin-‹palier›/.env<br/>0600, produit sur l'hôte)]
    BAO[(OpenBao — coffre de clés)]
  end
  subgraph ETAB["Entra ID — locataire de l'établissement"]
    FED[Inscription telesoin-‹palier›-federation-‹CODE›<br/>locataire unique · openid · aucun rôle]
  end

  GH -- "jeton OIDC (sujet repo:…:environment:‹palier›)" --> LIV
  ADO -- "jeton (sujet sc://org/projet/connexion)" --> LIV
  GH -- "environment:construction" --> CONS
  LIV -- "Cluster User + RBAC Writer (telesoin)" --> AKS
  LIV -- AcrPull --> ACR
  CONS -- AcrPush --> ACR
  CONS -- "Crypto User (signer)" --> KVS
  AKS -- "jeton du compte de service (émetteur OIDC de la grappe)" --> WI
  WI -- "Secrets User, secret par secret" --> KV
  FED -- "secret client (versé par configurer-entra)" --> KV
  GH -- "SSH, clé de l'environnement" --> SSHD
  ADO -- "SSH, fichier sécurisé" --> SSHD
  SSHD -- "docker compose (lit)" --> ENV
  ENV -- "part de descellement, AppRole" --> BAO
```

## 3. Entra ID par palier

### 3.1 Identité de livraison — `telesoin-livraison-<palier>`

| Élément | Valeur |
|---|---|
| Type | inscription d'application, **locataire unique**, **aucun secret ni certificat** |
| Fédération GitHub | émetteur `https://token.actions.githubusercontent.com`, sujet `repo:<organisation>/<dépôt>:environment:<palier>`, audience `api://AzureADTokenExchange` |
| Fédération Azure DevOps | émetteur `https://vstoken.dev.azure.com/<identifiant de l'organisation>`, sujet `sc://<organisation>/<projet>/telesoin-azure-<palier>` (les valeurs exactes sont affichées par Azure DevOps à la création de la connexion de service : les reporter) |
| Rôles | *Azure Kubernetes Service Cluster User Role* sur la grappe du palier; *Azure Kubernetes Service RBAC Writer* sur `<grappe>/namespaces/telesoin`; *AcrPull* sur l'ACR — **rien d'autre** (ni abonnement, ni Key Vault, ni autre palier) |
| Prérequis de la grappe | intégration Entra ID, comptes locaux désactivés, **Azure RBAC pour l'autorisation Kubernetes** activé |

Le sujet GitHub lie l'identité à **l'environnement** : un job sans l'environnement `prod` (donc sans ses relecteurs)
ne peut pas obtenir le jeton de l'identité de prod.

### 3.2 Identité de construction — `telesoin-construction`

Fédérée à l'environnement GitHub `construction` et à la connexion Azure DevOps `telesoin-construction`; *AcrPush*
sur l'ACR; *Key Vault Crypto User* sur la **seule** clé d'attestation (Azure DevOps : cosign `azurekms://`). Elle
pousse les images et les attestations; elle ne déploie rien.

### 3.3 Identités de charge de travail — `id-telesoin-<palier>-{api,migration,services}`

Identités gérées, fédérées à l'émetteur OIDC de la grappe du palier, sujet `system:serviceaccount:telesoin:<compte>`.
*Key Vault Secrets User* **par secret** (portée `<coffre>/secrets/<nom>`), selon `SECRETS_PAR_IDENTITE` (`entra.mjs`,
vérifié contre `values.yaml` par essai) : la migration seule lit le mot de passe du propriétaire du schéma; l'API a en
plus *Key Vault Crypto User* sur le coffre (clés des établissements créées à l'usage, ADR-0060) et les secrets clients
de fédération. Les `clientId` vont dans les valeurs de l'abonnement (`identites.*.clientId`).

### 3.4 Inscription de fédération d'un établissement — `telesoin-<palier>-federation-<CODE>`

Conforme au doc 16 (ADR-0158), **une par établissement et par palier** (un `sub` Entra est propre à une inscription :
dev et prod ne partagent pas de liaison d'identité, et c'est voulu).

| Réglage | Valeur | Pourquoi |
|---|---|---|
| Comptes pris en charge | **cet annuaire seulement** (`AzureADMyOrg`) | Télésoin refuse les émetteurs multi-locataires |
| URI de redirection (Web) | `https://<nom public du palier>/api/session/federation/retour` — exacte | `TELESOIN_FEDERATION_RETOUR` du palier |
| Jetons implicites | désactivés (jeton d'identité et d'accès) | flux code + PKCE, échange côté serveur |
| Permissions | Microsoft Graph `openid` (délégation) **seule**, consentement administrateur | minimisation (18.2) |
| Rôles d'application | **aucun** | les rôles vivent dans Télésoin (ADR-0007, ADR-0158); un rôle Entra n'accorde rien |
| Affectation requise | **oui** (`appRoleAssignmentRequired=true`) | contrôle d'entrée côté Entra : affecter les groupes du personnel autorisé |
| Secret client | 12 mois, créé par `credential reset --append`, **versé directement** au Key Vault sous `telesoin-oidc-<code>` | jamais affiché, jamais dans Télésoin (qui ne porte que `env:OIDC_<CODE>`) |

À reporter ensuite : `secrets.objetsKeyVault.api.OIDC_<CODE>: telesoin-oidc-<code>` dans les valeurs de l'abonnement;
à l'écran *Exploitation › Identités* : émetteur `https://login.microsoftonline.com/<locataire>/v2.0`, identifiant de
client, référence `env:OIDC_<CODE>`. `configurer-entra` imprime ces lignes à la fin.

Droits nécessaires pour exécuter cette partie : *Application Administrator* (inscriptions) et *Privileged Role
Administrator* ou *Cloud Application Administrator* (consentement), **dans le locataire de l'établissement**. Si ce
locataire n'est pas celui de l'hébergement, exécuter une configuration ne contenant que cet établissement, connecté à
son locataire, puis verser le secret au Key Vault de l'hébergement par l'exploitation (⛔ procédure inter-locataires à
convenir avec l'organisme).

### 3.5 Exécuter

```bash
cd telesoin
cp deploiement/pipeline/configuration-entra.exemple.json ~/hors-depot/entra-dev.json   # remplir chaque « <…> »
node deploiement/pipeline/livraison.mjs configurer-entra --configuration ~/hors-depot/entra-dev.json --simulation
az login --tenant <locataire>                                                          # exploitation, droits du § 3.4
node deploiement/pipeline/livraison.mjs configurer-entra --configuration ~/hors-depot/entra-dev.json
node deploiement/pipeline/livraison.mjs configurer-entra --configuration ~/hors-depot/entra-dev.json --rotation-oidc  # rotation
```

L'exécution réelle est **refusée** tant qu'une valeur `<…>` reste dans la configuration. Rejouer la commande ne change
rien à ce qui existe (sauf les réglages forcés : URI de retour, jetons implicites, permission, affectation, consentement
— ils sont réappliqués à chaque passage, pour corriger une modification faite au portail).

## 4. Ce qui vit où, par palier

| Élément | dev | preprod | prod | Sur OVH (chaque palier) |
|---|---|---|---|---|
| Mots de passe de la base (propriétaire, exécution) | Key Vault `kv-…-dev` | Key Vault preprod | Key Vault prod | `.env` du palier, produit sur l'hôte |
| Clés du média, courtier, jetons de supervision | idem | idem | idem | idem |
| Certificat et autorité internes | Key Vault (certificats, ⛔ émis par l'exploitation) | idem | idem | certificat d'essai produit par `certificats-d-essai` |
| Clés des établissements (chiffrement des pièces) | Key Vault (clés RSA, ADR-0060) | idem | idem | OpenBao `transit` (ADR-0161) |
| Part de descellement d'OpenBao | — | — | — | `.env` du palier; séquestre **hors** du serveur |
| Secrets clients de fédération | Key Vault `telesoin-oidc-<code>` | idem | idem | `.env` (`OIDC_<CODE>=…`, doc 01 § 7) |
| Identifiants Azure du pipeline | variables de l'environnement GitHub `dev` / groupe `telesoin-dev` (**pas des secrets**) | `preprod` | `prod` | — |
| Clé SSH de déploiement | — | — | — | secret de l'environnement / fichier sécurisé, **une par palier** |
| Empreinte d'hôte SSH | — | — | — | variable de l'environnement (publique, mais épinglée) |
| Valeurs de l'abonnement (identifiants, noms, plans d'adressage) | secret de l'environnement / fichier sécurisé | idem | idem | — |
| Clé d'attestation des paliers | Key Vault partagé (Azure DevOps); aucune sur GitHub (sans clé) | idem | idem | — |
| Signataires des étiquettes | `signataires-autorises` (dépôt, clés **publiques**) | | | |

Rien de ce tableau n'est dans le dépôt, à l'exception des clés publiques des signataires.

## 5. Amorcer et faire tourner les secrets du Key Vault

```bash
node deploiement/pipeline/livraison.mjs amorcer-les-secrets --key-vault kv-telesoin-dev --simulation
node deploiement/pipeline/livraison.mjs amorcer-les-secrets --key-vault kv-telesoin-dev
node deploiement/pipeline/livraison.mjs amorcer-les-secrets --key-vault kv-telesoin-prod --rotation telesoin-media-secret,telesoin-supervision-jeton
kubectl -n telesoin rollout restart deployment/api statefulset/courtier-temps-reel deployment/media   # relire les secrets
```

Valeurs de 256 bits (CSPRNG du poste), versées par `--file /dev/stdin`, jamais en argument ni affichées. Un secret
présent n'est pas touché, sauf rotation nommée. La rotation **refuse** les mots de passe de la base : ils exigent aussi
`ALTER ROLE` (§ 6).

## 6. Rotation — calendrier et procédures

| Secret | Fréquence | Azure | OVH |
|---|---|---|---|
| Secret client de fédération | 12 mois (avant échéance) | `configurer-entra --rotation-oidc` (nouveau secret ajouté, l'ancien reste), redémarrer l'API, supprimer l'ancien dans Entra | nouveau secret dans Entra, `.env`, `up -d api` |
| Clés du média, courtier, jetons | 12 mois, ou sur incident | `amorcer-les-secrets --rotation …`, redémarrage | modifier le `.env`, `up -d` (services concernés) |
| Mots de passe de la base | 12 mois, ou sur départ | ⛔ procédure : nouveau secret au Key Vault, `ALTER ROLE … PASSWORD` par le propriétaire, redémarrage de l'API | idem dans le `.env` et la base |
| Clé SSH de déploiement | 12 mois, ou sur départ | — | nouvelle clé, `authorized_keys`, secret de l'environnement, retrait de l'ancienne |
| Clés des établissements | selon la politique (ADR-0060) | `pivoter` (Key Vault) | `pivoter` (OpenBao transit) |
| Pipeline (Azure) | **aucune** : pas de secret | — | — |

## 7. Ce qui reste à fournir (⛔ exige un vrai locataire ou abonnement)

1. Un **locataire Entra ID** d'hébergement et, par palier, un **abonnement** avec AKS (Azure RBAC activé, émetteur
   OIDC), Key Vault, ACR, Flexible Server — provisionnés par l'infrastructure en code de l'exploitation.
2. Les **valeurs** de `configuration-entra.exemple.json` par palier (locataire, abonnement, émetteur OIDC de la grappe,
   noms publics, identifiant de l'organisation Azure DevOps, établissements et leur locataire).
3. Une personne de l'exploitation avec les droits du § 3.4 pour l'exécution réelle, et l'administration de chaque
   établissement pour le consentement et l'affectation des groupes.
4. La **clé d'attestation** au Key Vault partagé (Azure DevOps) et sa clé publique en fichier sécurisé.
5. Les **clés publiques** des signataires des étiquettes de production (`signataires-autorises`).
6. Les certificats internes (autorité, certificat de service) au Key Vault de chaque palier.
7. La vérification sur grappe réelle de la suffisance de *RBAC Writer* pour la `SecretProviderClass` (doc 06 § 5).
