# ADR-0134 — Témoins du journal sur Azure Blob immuable, et base sans super-utilisateur (Azure Flexible Server)

- **Statut** : Accepté pour le logiciel; les points marqués ⛔ attendent l'abonnement Azure
- **Date** : 2026-11-26
- **Exigences** : Devis **16.14** (journaux protégés contre l'altération), 16.12 (copies anonymisées), 18.11 (comptes
  de la base); s'inscrit dans 13.2 et 17.x par l'hébergement retenu
- **S'appuie sur** : ADR-0115 (témoins externes du journal, port `CoffreDesAncrages`), ADR-0114 (compte d'exécution
  séparé du propriétaire du schéma), ADR-0061 (Azure Blob, Azurite), ADR-0086 (anonymisation), ADR-0133 (production
  sur Azure, régions canadiennes)
- **Migration** : aucune (Liquibase 180 et 181, réservés pour une correction éventuelle, **non utilisés** : aucune
  migration n'exige le super-utilisateur)
- **Stories** : US-517 (coffre des témoins sur Azure Blob), US-518 (migrations et outillage sans super-utilisateur)

## Contexte et problème

ADR-0133 a retenu Azure pour la production et nommé deux restes logiciels :

1. **Témoins du journal.** Le seul adaptateur du port `CoffreDesAncrages` parle S3 et exige le verrou d'objet en mode
   COMPLIANCE. Azure Blob ne parle pas S3; son équivalent est l'**immuabilité au niveau de la version** avec une
   politique de rétention temporelle **verrouillée** (ni le titulaire du compte ni Microsoft ne la lèvent ou ne la
   raccourcissent).
2. **Base sans super-utilisateur.** Sur Azure Database for PostgreSQL – Flexible Server, l'administrateur du serveur
   est `NOSUPERUSER INHERIT CREATEDB CREATEROLE`, membre de `azure_pg_admin`; seul Microsoft est super-utilisateur
   (`azuresu`). Les migrations, le script du compte d'exécution (ADR-0114) et l'outillage n'avaient été éprouvés que
   sous le super-utilisateur du conteneur.

## Facteurs de décision

- Le choix du stockage reste une donnée de configuration; le code métier n'en sait rien (port inchangé).
- Un témoin effaçable n'atteste de rien : l'adaptateur refuse de déposer — et l'application de démarrer — s'il ne
  peut vérifier l'immuabilité.
- Ne réécrire aucune migration déjà appliquée (sommes de contrôle Liquibase).
- Nommer exactement ce que l'émulateur Azurite éprouve et ce qu'il n'éprouve pas.

## Décision

### 1. Adaptateur `CoffreDesAncragesAzureBlob`

- **Même nommage que sur S3** : le témoin est le nom de l'objet, `journal/<établissement>/<nature>/<rang>-<empreinte>`.
- **Jamais d'écrasement** : dépôt sous la condition `If-None-Match: *`. Un témoin déjà présent (409
  `BlobAlreadyExists`) est relu et comparé : identique, le dépôt est idempotent; différent, il est refusé sans rien
  réécrire.
- **Garde du conteneur** (au démarrage et avant chaque dépôt) : la propriété
  `x-ms-immutable-storage-with-versioning-enabled` doit être vraie; sinon `CoffreDesAncragesInjoignable`, et, au
  démarrage, `IllegalStateException` : l'application ne démarre pas.
- **Relecture du témoin déposé** : sa politique doit être en mode `Locked` et courir au moins `verrou-minimal`
  (366 jours) depuis sa création; sinon refus. L'adaptateur **ne pose aucune politique propre à l'objet** : la
  documentation de Microsoft précise qu'une politique posée au dépôt naît **déverrouillée** (donc raccourcissable),
  alors que l'objet qui hérite la politique par défaut **verrouillée** du conteneur l'est d'emblée. La politique du
  conteneur ne se lit que par le plan de contrôle (Azure Resource Manager); celle de l'objet, elle, se relit sur
  l'objet, et c'est elle qui atteste.
- **Relecture des témoins** : liste sous le préfixe de l'établissement, **versions comprises** — supprimer la version
  courante d'un objet versionné en fait une version antérieure, retenue et immuable, qui se relit encore.
- **Toute défaillance** du stockage (refus, réseau, délai) devient `CoffreDesAncragesInjoignable`.
- La vérification est un composant séparé, `ExigenceDImmuabilite` : la production construit
  `ImmuabiliteVerrouilleeAzure`; une exigence nulle n'existe que dans les sources d'essai, pour Azurite.

### 2. Choix par configuration

`telesoin.journal.ancrage.type` (`TELESOIN_ANCRAGE_TYPE`) : `s3` (défaut, inchangé) ou `azure-blob`. En `azure-blob`,
`adresse` est le point Blob du compte (`https://<compte>.blob.core.windows.net`, TLS exigé), `seau` le conteneur;
l'identité gérée de la charge de travail s'authentifie (`DefaultAzureCredential`, comme ADR-0060 et ADR-0061) : ni
clé ni secret. Un type inconnu fait échouer le démarrage. Rôle Azure suffisant pour l'identité : *Storage Blob Data
Contributor* sur le seul conteneur des témoins (la politique verrouillée refuse la suppression quel que soit le rôle).

### 3. Contrat du port exécuté contre toutes les implémentations

`ContratDuCoffreDesAncrages` (sources d'essai de l'application) : coffre configuré et vide pour un établissement
neuf; dépôt relu, redépôt sans doublon; deux natures et plusieurs rangs; cloisonnement entre établissements, y
compris quand un code prolonge l'autre. Exécuté contre le double en mémoire (`CoffreDesAncragesEnMemoireTest`), le
coffre S3 sur MinIO à verrou COMPLIANCE réel (`AncrageDuJournalSurMinioTest`) et le coffre Azure Blob sur Azurite
(`CoffreDesAncragesAzureBlobSurAzuriteTest`).

**Ce qu'Azurite 3.33.0 applique réellement** (constaté par sonde) : la condition `If-None-Match: *` (409 sur un
objet présent), les préfixes. **Ce qu'il n'applique pas** : la propriété d'immuabilité du conteneur (absente), la
politique de l'objet (ignorée au dépôt, 500 à la pose), les versions (aucun identifiant; un objet supprimé
disparaît). D'où :

- sur Azurite, la garde de production **refuse** le conteneur (essai `gardeDeProduction`) — preuve du chemin de
  refus contre un vrai service;
- le chemin d'acceptation est éprouvé contre un service simulé qui renvoie les en-têtes documentés de l'API Blob
  (`CoffreDesAncragesAzureBlobDialogueTest` : `locked` ≥ 366 jours admis; `unlocked` ou trop court refusés; un dépôt
  refusé par le service nommé avec son statut), et la garde elle-même par `ImmuabiliteVerrouilleeAzureTest` (toutes les branches).

### 4. Migrations et outillage sans super-utilisateur

Essai `MigrationsSansSuperUtilisateurSurPostgresTest` (PostgreSQL 16 en Testcontainers) : le super-utilisateur du
conteneur joue la plateforme et ne pose que `azure_pg_admin` — modélisé **sans aucun** rôle prédéfini, le cas le plus
strict — et l'administrateur `NOSUPERUSER INHERIT CREATEDB CREATEROLE` qui en est membre. Sous cet administrateur :
création de la base, script du compte d'exécution, **toutes** les migrations (aucune restée en attente selon
Liquibase), propriété de tous les objets; puis l'application démarre sous `telesoin_execution`, et les fonctions du
propriétaire qui créent et révoquent des comptes de lecture analytiques (Liquibase 139) marchent.

Constats et corrections :

| Constat | Correction |
|---|---|
| Aucune migration n'exige le super-utilisateur : aucune extension (`plpgsql` seule, intégrée; `gen_random_uuid()` est du cœur depuis PostgreSQL 13), aucun `ALTER SYSTEM`, aucun attribut réservé | Aucune — Liquibase 180 et 181 non utilisés; aucune migration réécrite |
| Le script `compte-d-execution.sh` nommait `NOSUPERUSER NOREPLICATION NOBYPASSRLS` : sous PostgreSQL 16, même pour les retirer, seul un super-utilisateur peut nommer ces attributs — le script échouait (code 3) sur Azure | Ils ne sont retirés que s'ils sont portés; un attribut qu'un super-utilisateur aurait accordé fait échouer le script, transaction annulée (essai `scriptSansSuperUtilisateur`) |
| Le même script masque le mot de passe des journaux par `set log_statement = 'none'`, réservé au super-utilisateur | Refus toléré, comme avant; **réglage de serveur exigé** : `log_statement` reste à `none` (défaut d'Azure), sans quoi le `ALTER ROLE … PASSWORD` paraîtrait dans les journaux |
| L'anonymisation d'une copie (16.12) levait les déclencheurs d'ajout seul par `session_replication_role`, réservé au super-utilisateur | Sans super-utilisateur, le propriétaire les lève table par table (`disable trigger user`) dans la transaction et les rétablit avant la validation; essai `AnonymisationSansSuperUtilisateurSurPostgresTest` (mêmes essais + aucun déclencheur resté levé) |
| La révocation d'un compte de lecture interrompt ses sessions par `pg_terminate_backend`, qui exige `pg_signal_backend` | Déjà prévu par Liquibase 139 (refus capté, avis émis) : sans ce droit, les sessions ouvertes perdent l'accès avec le groupe; rien à changer |

**`azure.extensions`** : la liste requise par Télésoin est **vide**. `plpgsql` est installée d'office et n'y figure
pas. Le paramètre `shared_preload_libraries` n'a rien à porter non plus.

## Ce qui reste externe (⛔)

- Que Blob Storage réel **renvoie** `x-ms-immutable-storage-with-versioning-enabled` sur le conteneur et la politique
  héritée (`x-ms-immutability-policy-mode: locked`, échéance) sur l'objet, que la suppression d'un témoin y soit
  refusée et qu'une version supprimée se relise : à constater sur l'abonnement. À défaut, l'adaptateur **refuse**
  (jamais l'inverse).
- La pose, par l'exploitation, de la politique par défaut **verrouillée** ≥ 366 jours sur le conteneur (plan de
  contrôle, Terraform ou `az storage container immutability-policy`), et son verrouillage, irréversible.
- Les rôles prédéfinis que porte réellement `azure_pg_admin` et la version de PostgreSQL du serveur : l'essai vaut
  pour le cas le plus strict; à reconstater sur le serveur réel, avec la valeur de `log_statement`.
- La copie immuable des **sauvegardes** de la base (ADR-0133 § 3) n'a pas de port Java : elle relève de l'outillage
  et de l'essai de RPO sur l'abonnement, hors de cet ADR.

## Options écartées

- **Poser une politique propre à chaque objet au dépôt** : naît déverrouillée, donc raccourcissable par le compte qui
  dépose; la verrouiller ensuite exige un second appel et un droit plus large. La politique héritée du conteneur,
  verrouillée une fois pour toutes, est plus sûre et se vérifie de même sur l'objet.
- **Vérifier la politique du conteneur par Azure Resource Manager au démarrage** : ajouterait une dépendance et un
  droit sur le plan de contrôle à l'identité de l'application; la relecture de chaque témoin suffit et prouve plus.
- **Passerelle S3 devant Blob** : écartée par ADR-0133.
- **Exiger d'Azure un super-utilisateur** ou réécrire les migrations : impossible pour le premier, inutile pour le
  second — aucune ne l'exige.
- **Désactiver la garde sur Azurite par un drapeau de configuration** : un drapeau livré pourrait être levé en
  production; l'exigence nulle n'existe que dans les sources d'essai.

## Conséquences

- **Positives** : le coffre des témoins se branche sur Azure par configuration, sous le même contrat que S3, éprouvé
  contre les trois implémentations; l'application refuse de démarrer sur un conteneur non immuable; toutes les
  migrations et l'outillage (compte d'exécution, anonymisation) passent sans super-utilisateur, ce qu'un essai
  rejouable démontre; `azure.extensions` est documenté (vide).
- **Négatives** : l'acceptation d'un témoin sur Azure réel n'est éprouvée que contre un simulateur des en-têtes
  documentés; l'anonymisation sans super-utilisateur verrouille chaque table anonymisée pendant la transaction (copie
  hors production : sans effet); le masquage du mot de passe dans les journaux repose sur un réglage du serveur.
- **Aucun critère ne passe à ✅** : 16.14 attend l'essai sur l'abonnement et l'attestation d'horloge; 16.12 et 18.11
  gardent leurs restes.
