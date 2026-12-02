# ADR-0161 — Coffre de clés OpenBao et entrepôt de documents S3 auto-hébergés, choisis par configuration

- **Statut** : Accepté — logiciel livré et éprouvé par essais unitaires; essais sur conteneurs réels et répétition du
  déploiement écrits, à rejouer (voir « Preuves »)
- **Date** : 2026-11-27
- **Exigences** : Devis 16.8 (chiffrement au repos), **16.10** (cycle de vie des clés), 16.9 (liens internes en TLS),
  22.4 (suppression sécurisée); critère 3.7 (pièces jointes)
- **S'appuie sur** : ADR-0060 (service de clés, port `ServiceDeCles`), ADR-0061 (pièces jointes, port
  `EntrepotDeDocuments`), ADR-0101 (sel au coffre), ADR-0115 (signature AWS v4 écrite plutôt qu'empruntée),
  ADR-0131 (autorité des liens internes), ADR-0133 (production sur Azure; OVH pour la démonstration)
- **Migration** : aucune

## Contexte et problème

Le 2026-11-27, le déploiement de `develop` sur le serveur de démonstration OVH a échoué : sous le profil `prod`,
l'API refuse de démarrer sans `TELESOIN_COFFRE_DE_CLES` (Azure Key Vault) ni `TELESOIN_ENTREPOT_DE_DOCUMENTS`
(Azure Blob). OVH n'a pas Azure. Le `docker-compose.yml` ne transmettait d'ailleurs aucune de ces deux variables :
la pile prod n'avait jamais démarré telle quelle, et aucune vérification ne le disait.

L'utilisateur a tranché : des services **réels** auto-hébergés, non les émulateurs Lowkey Vault et Azurite du bac à
sable (ceux-ci acceptent une identité factice, ne persistent rien de façon fiable et ne sont pas faits pour garder
des clés).

## Facteurs de décision

- Le choix d'implémentation est une donnée de configuration, jamais une condition dans le code métier (DIP).
- Même contrat observable que les adaptateurs Azure, erreurs comprises (LSP), prouvé par les suites de contrat
  existantes exécutées contre **toutes** les implémentations.
- La production Azure reste inchangée : défaut `azure`, aucune variable nouvelle exigée d'elle.
- Le profil `prod` refuse toujours de démarrer sans coffre ni entrepôt complets, et le message nomme la propriété.
- La destruction de fin de contrat (doc 22) doit rester une destruction : pas de corbeille, pas de versions.
- Construction hors ligne (`mvn -o`) : aucune dépendance nouvelle à télécharger.

## Décision

### 1. `ServiceDeClesOpenBao` — moteur `transit` d'OpenBao

| Opération du port | Au coffre |
|---|---|
| `envelopper` (crée au premier usage) | `GET transit/keys/telesoin-<établissement>`; absente : `POST` (type `aes256-gcm96`, `exportable=false`, `allow_plaintext_backup=false`); puis `transit/encrypt`. La version est lue dans l'enveloppe (`vault:vN:`) : `openbao:transit/telesoin-<ét.>/vN` |
| `desenvelopper` | Refus `RegleMetierViolee` sans appel si la version ne nomme pas la clé de l'établissement (cloisonnement); `transit/decrypt`; échec et clé absente : `CleDetruite` |
| `pivoter` | `transit/keys/…/rotate` (ou création si la clé manque), puis la version courante |
| `detruire` | `deletion_allowed=true` puis `DELETE` : le moteur ne garde rien, toutes versions comprises; rejouable |

- **Clé AES-256-GCM** plutôt que RSA : le moteur `transit` chiffre l'enveloppe au coffre, la clé ne le quitte
  jamais; l'enveloppe RSA d'Azure n'est qu'un moyen, le contrat est le même.
- **Désactivation** d'une version compromise (politique de gestion des clés, « Révocation ») : procédure
  d'exploitation hors du port — `bao write transit/keys/<clé>/config min_decryption_version=<N>` — après une
  rotation; documentée dans `docs/deploiement/01-ovh-vps.md`.
- **`ClientOpenBao`** : connexion **AppRole** (`role_id`, `secret_id` par variables d'environnement), jeton en
  mémoire renouvelé 30 s avant son échéance ou sur refus 403 (rejoué une fois); jamais journalisé.
- **Politique de l'API** (`outils/cles/politique-telesoin-api.hcl`) : clés `telesoin-*` du moteur transit, chiffrer,
  déchiffrer; ni export, ni sauvegarde de clé, ni configuration du coffre.
- **Sel de pseudonymisation** (ADR-0101) : inchangé, il passe par le port; le coffre compte comme configuré quel qu'en
  soit le fournisseur (`ConfigurationDesCles.selsDePseudonymisation`).

### 2. `EntrepotDeDocumentsS3` — stockage S3 compatible (MinIO)

- Un **seau dédié** (`telesoin-documents`), préfixe `telesoin-<établissement>/<usager>/<pièce>` (même normalisation
  que le conteneur Azure : même comportement, collisions comprises).
- Dépôt **conditionnel** (`If-None-Match: *`) : un contenu ne s'écrase pas, comme `upload(…, false)` sur Azure.
  Absent : `RessourceIntrouvable`. Effacements par liste paginée (`list-type=2`, jeton de suite), comptés.
- **Seau sans versions exigé au démarrage** (`exigerLeSeau`) : versionné ou suspendu, absent ou refusé, l'API ne
  démarre pas — un effacement y laisserait des versions, et la destruction n'en serait pas une.
- Signature AWS v4 par `SignatureAws4` (ADR-0115), rendue publique : pas de trousse AWS ni de client MinIO.
- Compte d'accès de l'API distinct du compte racine, limité au seau, privé de `PutBucketVersioning`, `DeleteBucket`,
  `PutBucketPolicy`… (`preparer-l-entrepot-des-documents.sh`).

### 3. Choix par configuration

- `telesoin.cles.fournisseur=azure|openbao` et `telesoin.documents.fournisseur=azure|s3`, défaut `azure`; un registre
  de fournisseurs par nom (on en ajoute un par une entrée, OCP). Valeur inconnue : démarrage refusé, valeurs admises
  nommées.
- `telesoin.cles.obligatoire` et `telesoin.documents.obligatoire`, **vrais sous le profil `prod`** (remplacent les
  espaces réservés sans repli `${TELESOIN_COFFRE_DE_CLES}` et `${TELESOIN_ENTREPOT_DE_DOCUMENTS}`) : sans la
  configuration complète du fournisseur choisi, démarrage refusé — « Démarrage refusé : le fournisseur de clés
  « openbao » exige telesoin.cles.openbao.role-id (variable TELESOIN_CLES_OPENBAO_ROLE_ID). »
- Hors production, rien de réglé : indisponible et le dit (comportement antérieur); réglage **partiel** : refusé.
- OpenBao et S3 se joignent en **TLS seulement** (`https://`), sous la seule autorité déclarée
  (`…autorite`, PEM; `AutoriteDesLiensInternes`), nom du serveur vérifié, TLS 1.2 au plus bas.

### 4. Composition

- Profil **`auto-heberge`** : `cles` (OpenBao **2.7.2**, stockage Raft sur le volume `donnees-cles`, TLS, 256 Mio,
  sonde verte seulement descellé), `documents` (MinIO, même image à empreinte figée que le coffre des sauvegardes,
  volume `donnees-documents`, 512 Mio), `documents-preparation`. Le `coffre` du profil `sauvegarde` est un autre
  service, à un autre usage (sauvegardes sous verrou) : non touché.
- Certificats : `cles` et `documents` ajoutés au certificat d'essai de `certificats-d-essai`; un certificat antérieur
  qui ne les couvre pas est reproduit (redémarrage complet de la pile alors nécessaire).
- **Surcharge versionnée** `deploiement/ovh/docker-compose.production.yml` : la composition exacte du serveur
  (limites mémoire, journaux, réseau du relais, fournisseurs `openbao`/`s3`, secrets exigés par `:?`, contextes
  `production,demo`); validée avec le fichier du dépôt par `outils/verifier-compose.sh`.
- **Initialisation unique** du coffre (`deploiement/ovh/initialiser-le-coffre-de-cles.sh <fichier>`) : une part de
  descellement (seuil 1), écrite en 0600 dans un fichier **hors dépôt** (refusé dans un dépôt git), moteur et
  AppRole configurés, jeton racine révoqué; une seconde initialisation est refusée.
- **Descellement au démarrage** par `TELESOIN_CLES_PART_DE_DESCELLEMENT` (script de démarrage du conteneur).

### 5. Répétition du déploiement

`deploiement/repeter-ovh.sh` démarre la composition exacte du serveur sous un projet à part, avec un `.env`
d'essai généré, et vérifie : initialisation unique, API saine sous `prod`, `/connexion`, dépôt et relecture d'une pièce
jointe (clé d'établissement créée au coffre, chiffré au repos à l'entrepôt), arrêt complet, redémarrage, relecture —
la persistance des clés est prouvée. C'est la vérification qui manquait le 2026-11-27 : elle précède désormais toute
mise à jour du serveur (doc 01, § 15).

## Conséquences

- ✅ Le serveur OVH démarre sous le profil `prod` sans Azure, avec un vrai coffre et un vrai stockage objet; la
  production Azure est inchangée (défaut `azure`).
- ✅ Une configuration incomplète se lit au démarrage, propriété nommée, au lieu d'un espace réservé non résolu.
- ⚠️ **Limite de démonstration, assumée** : la part de descellement vit dans le `.env` du serveur et l'environnement
  du conteneur. Qui lit le `.env` **et** le volume `donnees-cles` déchiffre tout. Une production auto-hébergée
  descellerait par un module matériel (seal `pkcs11`), un service de clés externe, ou à la main par plusieurs
  détenteurs de parts (seuil ≥ 2) — jamais par une variable.
- ⚠️ **Effacement cryptographique et sauvegardes** : détruire une clé au moteur transit est immédiat et définitif,
  mais une copie du volume `donnees-cles` (ou un instantané Raft) antérieure la contient encore. La procédure de
  destruction (doc 22, étape 4) doit inscrire à l'attestation l'échéance de la dernière copie du coffre de clés, comme
  pour les sauvegardes de la base.
- ⚠️ La perte de la part **et** du coffre rend toutes les données chiffrées illisibles : le fichier d'initialisation
  est le séquestre, à ranger hors du serveur.
- ⚠️ Pas de journal d'audit du coffre : OpenBao 2.x n'admet plus l'activation d'un périphérique d'audit par l'API;
  à déclarer dans `cles.hcl` si l'organisme l'exige pour la démonstration.
- Deux images de plus à suivre (OpenBao 2.7.2; MinIO déjà suivi).

## Preuves

| Preuve | État |
|---|---|
| `ServiceDeClesOpenBaoTest` (contrat du port + chemins d'erreur, simulateur du dialogue) | ✅ 20/20 |
| `EntrepotDeDocumentsS3Test` (contrat du port + pagination, refus, garde du seau) | ✅ 13/13 |
| `ConfigurationDesClesTest`, `ConfigurationDeLEntrepotDeDocumentsTest`, `SecretsDeProductionSansRepliTest` | ✅ |
| `ServiceDeClesSurOpenBaoTest`, `SelsAuCoffreSurOpenBaoTest`, `EntrepotDeDocumentsSurMinioTest` (conteneurs réels) | 🟡 écrits, à rejouer (Docker occupé) |
| `deploiement/repeter-ovh.sh` | 🟡 écrit, à rejouer (Docker occupé) |

## Options écartées

- **Émulateurs Lowkey Vault et Azurite en production de démonstration** : refusés par l'utilisateur; ils acceptent
  une identité factice et ne sont pas des produits de garde de clés.
- **HashiCorp Vault** : licence BSL depuis 2023; OpenBao en est la reprise sous licence MPL 2.0, API compatible.
- **Trousse AWS v2 ou client MinIO** : absents du dépôt Maven hors ligne; une cinquantaine de bibliothèques pour cinq
  verbes; la signature v4 existe déjà dans le code (ADR-0115).
- **Clé maîtresse dans un fichier ou une variable, chiffrement local** : la clé quitterait le coffre et ne se
  détruirait pas de façon vérifiable (Devis 16.10, 22.4).
- **Descellement automatique par seal statique** : même exposition que la part en variable, sans procédure
  d'initialisation ni séquestre lisible.
- **Seau versionné avec suppression des versions** : un compte capable d'effacer des versions est plus puissant que
  nécessaire; un seau sans versions, gardé au démarrage, suffit.
- **Choix du fournisseur par profil Spring** (`openbao`, `azure`) : mêle la nature de l'environnement et le choix
  d'implémentation; une propriété explicite se lit et se teste.

## Notes

1. **Coffre et entrepôt exigés du seul déploiement sur Azure (2026-12-02).**
   - *Constat* : le profil `prod` rendait le coffre de clés et l'entrepôt des documents obligatoires partout. La pile
     docker-compose, qui active ce profil sur un poste local comme au serveur OVH, ne démarrait plus sans eux : l'API
     redémarrait en boucle sur `Could not resolve placeholder 'TELESOIN_COFFRE_DE_CLES'` (version antérieure) ou sur
     le refus nommant la propriété manquante.
   - *Décision* (responsable du produit) : ils ne sont exigés que d'un déploiement sur Azure. `telesoin.cles.obligatoire`
     et `telesoin.documents.obligatoire` lisent `TELESOIN_CLES_OBLIGATOIRE` et `TELESOIN_DOCUMENTS_OBLIGATOIRE`, faux par
     défaut sous `prod`; les valeurs Helm du chart (AKS : dev, preprod, démonstration, production) les déclarent vraies,
     la grappe locale k3d les remet à faux. Sur OVH et en local, un coffre réglé (OpenBao, profil `auto-heberge`) reste
     employé; sans réglage, le chiffrement au repos, les pièces jointes et les extractions pseudonymisées se disent
     indisponibles à l'usage, sans clé de fortune. Jamais le bac à sable sous `prod`.
   - *Options écartées* : déduire l'obligation du fournisseur (`azure` ⇒ obligatoire) — `azure` est aussi le défaut,
     et un poste local sans réglage aurait de nouveau refusé de démarrer; un profil Spring `azure` — mêle la nature de
     l'environnement et l'hébergeur, comme l'écartait déjà la décision; garder l'obligation sous `prod` et fournir
     OpenBao à toute pile locale — contraire à la décision, et une initialisation de coffre avant tout premier
     démarrage.
   - *Conséquences* : `SecretsDeProductionSansRepliTest` vérifie le défaut faux sous `prod`, la déclaration vraie des
     valeurs Azure et le défaut faux de la pile; `.env.exemple` et `docker-compose.yml` documentent les deux variables.
