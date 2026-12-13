# 04 — Déploiement de production sur Azure : AKS

> Cible de production retenue : **Microsoft Azure, régions canadiennes** (ADR-0133). Ce guide couvre la partie
> Kubernetes (ADR-0136) : le chart Helm `telesoin/deploiement/kubernetes/telesoin`, ses valeurs par environnement et
> la vérification sans abonnement. Le provisionnement des ressources Azure (abonnements, réseau virtuel, AKS,
> Flexible Server, Key Vault, Application Gateway, ACR) relève de l'infrastructure en code de l'exploitation et
> **attend l'abonnement** (⛔). Le serveur OVH de démonstration reste en docker-compose (`01-ovh-vps.md`).

## 1. Ce que le chart déploie

| Charge de travail | Objet | Répliques (production) | Ports | Notes |
|---|---|---|---|---|
| API Spring Boot | Deployment `api`, HPA, PDB | 3 à 9 (HPA processeur 70 %), réparties sur les 3 zones | 8080 | sondes `startup`/`liveness` (`/actuator/health/liveness`) et `readiness` (`/actuator/health/readiness`, base comprise); arrêt gracieux; ne migre jamais |
| Migrations | Job `migration` (crochet `pre-install,pre-upgrade`) | 1 | — | compte d'exécution remis en conformité, puis Liquibase sous le propriétaire du schéma |
| Interface | Deployment `ui`, PDB | 3 | 8443 (relais TLS) | nginx en lecture seule, configuration rendue par le chart |
| Antivirus | Deployment `clamav` | 1 | 3311 (relais TLS) | clamd sur la boucle locale; freshclam en voisin |
| Serveur média | Deployment `media`, Services `media` et `media-public` | 1 | 7443 (relais TLS), 7981/TCP, 30300/UDP | IP publique dédiée du Load Balancer |
| Courtier temps réel | StatefulSet `courtier`, PDB | 2 (paire) | 61614 (relais TLS), 61616 (grappe, TLS) | grappe symétrique, rien de durable |
| Entrée | Ingress `ui`, `media-signalisation` | — | 443 public | Application Gateway v2 + WAF (AGIC), TLS de bout en bout |

PostgreSQL est **Azure Database for PostgreSQL – Flexible Server**, hors grappe, joint en `sslmode=verify-full`.

Le chart ne déploie **pas** la cartographie (ADR-0164). Les moteurs OSRM et VROOM, le géocodeur Nominatim et le fond
de carte ne sont que dans le profil Compose `cartographie`; le chart prévoit seulement `ui.tuilesOrigine`, pour un
fond de carte servi ailleurs. Leur place dans AKS en Canada Central (ADR-0133) attend la question 6.1 (E-11). D'ici
là, l'API ne reçoit aucune adresse `TELESOIN_ROUTES_*`, et l'écran des routes dit que la planification est
indisponible.

## 2. Prérequis côté Azure (⛔ abonnement)

1. **Grappe AKS** privée, Kubernetes ≥ 1.30, trois groupes de nœuds répartis sur les zones 1, 2, 3 de Canada Central;
   **Azure CNI propulsé par Cilium** (moteur de politiques réseau : Cilium) — sans moteur de politiques, les
   `NetworkPolicy` du chart seraient acceptées mais **inopérantes**;
   modules : pilote **Secrets Store CSI** et fournisseur Azure (`azure-keyvault-secrets-provider`, avec rotation),
   **identité de charge de travail** et émetteur OIDC, **AGIC** relié à l'Application Gateway.
2. **Espace de noms** `telesoin` en Pod Security `restricted` :
   ```bash
   kubectl create namespace telesoin
   kubectl label namespace telesoin pod-security.kubernetes.io/enforce=restricted \
     pod-security.kubernetes.io/enforce-version=latest pod-security.kubernetes.io/warn=restricted
   ```
3. **Trois identités gérées** et leurs informations d'identification fédérées (sujet
   `system:serviceaccount:telesoin:<compte>`), rôle *Key Vault Secrets User* limité aux secrets nommés :

   | Identité | Compte de service | Lit au Key Vault | Autres rôles |
   |---|---|---|---|
   | API | `telesoin-api` | mot de passe du compte d'exécution, clés du média, mots de passe du courtier, jetons de supervision, autorité interne | *Key Vault Crypto User* (clés des établissements, ADR-0060), *Storage Blob Data Contributor* (pièces jointes, ADR-0061; conteneur des témoins, ADR-0134) |
   | Migration | `telesoin-migration` | **mot de passe du propriétaire du schéma**, mot de passe du compte d'exécution | — |
   | Services | `telesoin-services` | clés du média, mots de passe du courtier, certificat et autorité internes | — |

4. **Secrets au Key Vault** (noms par défaut : `secrets.objetsKeyVault` de `values.yaml`). Chaque objet listé doit
   exister, sans quoi le pilote CSI refuse le montage et le pod reste en attente. Un secret facultatif (par exemple
   `telesoin-relais-secret` sans relais TURN) se retire de la liste par les valeurs (`… : null`).
   Le certificat interne est un **certificat** du Key Vault (autorité interne, noms `ui`, `media`, `clamav`,
   `courtier-temps-reel`, `*.courtier-paire.telesoin.svc.cluster.local`), lu comme secret : clé et chaîne dans un PEM.
5. **Flexible Server** : base `telesoin`, administrateur = propriétaire du schéma (non super-utilisateur, ADR-0134),
   `log_statement = none`, accès privé seulement; l'autorité publique de son certificat en PEM (`base.autoritePem`).
6. **Application Gateway v2 + WAF** : certificat public importé du Key Vault (`entree.certificatAppGw`), racine de
   l'autorité interne chargée comme racine de confiance (`entree.racineDeConfianceAppGw`).
7. **Images** poussées dans l'ACR (`images.registre`) : `telesoin-api`, `telesoin-ui`, `telesoin-base` (outillage de
   la base : client psql et `compte-d-execution.sh`), et les images tierces recopiées (`az acr import`).

## 3. Valeurs par environnement

| Fichier | Usage |
|---|---|
| `values.yaml` | défauts sûrs (production) |
| `values-production.yaml` | production : 3 zones, `DoNotSchedule`, antivirus en refus des fichiers non analysés |
| `values-demonstration.yaml` | démonstration / formation sur AKS : environnement `formation`, contexte Liquibase `demo`, 2 répliques |
| `values-preprod.yaml` | palier **preprod** de la chaîne de livraison (ADR-0162) : forme de la production, environnement `recette` |
| `values-dev.yaml` | palier **dev** : une zone, 2 répliques de l'API, environnement `developpement` |
| `values-local.yaml` | grappe de vérification locale seulement |

Les identifiants de l'abonnement (locataire, identités, noms de ressources, plans d'adressage, nom public) vont dans
un fichier tenu par l'exploitation, **hors dépôt**. Le rendu échoue tant qu'il en manque un.

## 4. Installer et mettre à niveau

> 🔁 **Par la chaîne de livraison** (ADR-0162) : chaque palier (dev, preprod, prod) est installé par
> `deploiement/pipeline/livraison.mjs deployer`, avec les images désignées par **empreinte**
> (`images.*.empreinte`), `--atomic`, essai de fumée et `helm rollback` sur échec, après approbation humaine pour
> preprod et prod. Déroulement et réglages : [`05-pipeline-par-paliers.md`](05-pipeline-par-paliers.md); identités
> fédérées du pipeline et des pods, secrets du Key Vault : [`07-secrets-et-configuration-entra-id.md`](07-secrets-et-configuration-entra-id.md).
> La commande ci-dessous reste celle d'une installation à la main.

```bash
helm upgrade --install telesoin telesoin/deploiement/kubernetes/telesoin -n telesoin \
  -f telesoin/deploiement/kubernetes/telesoin/values-production.yaml -f abonnement-production.yaml \
  --wait --timeout 20m
```

Ordre garanti par Helm : compte de service, classe de secrets et politique réseau de la migration (crochets de poids
−10), puis le travail `migration` (poids 0) : s'il échoue, **rien d'autre n'est déployé**, l'ancienne version de l'API
continue de servir. Ensuite seulement, l'API démarre sous le compte d'exécution, avec `SPRING_LIQUIBASE_ENABLED=false`.

Une migration incompatible avec la version en cours de l'API (suppression de colonne) se fait en deux livraisons :
d'abord le code qui n'en dépend plus, puis la migration.

## 5. Vérifier sans abonnement

```bash
telesoin/outils/kubernetes/verifier-le-chart.sh               # rendu, schémas, puis grappe k3d réelle
telesoin/outils/kubernetes/verifier-le-chart.sh --sans-grappe # rendu et schémas seulement
```

La grappe locale (k3d, k3s 1.31) applique les `NetworkPolicy` par son contrôleur intégré (kube-router) : aucun
Calico ni Cilium à installer. Cas d'essai : `telesoin/outils/kubernetes/cas-d-essai/US-523-US-524-chart-kubernetes-aks.md`.

## 6. Ce qui reste à faire sur l'abonnement (⛔)

- Provisionner les ressources du § 2 et relever leurs identifiants;
- installer le chart en préproduction, puis en production; constater les pods répartis sur trois zones;
- éprouver : perte d'un nœud et d'une zone (PDB, répartition), bascule de Flexible Server, montée en charge (HPA),
  rotation d'un secret au Key Vault, TLS de bout en bout de l'Application Gateway (scan du point public),
  politiques réseau sous Cilium, trafic média par l'IP publique dédiée.

## 7. Fédération d'identité : Entra ID par établissement (ADR-0025, ADR-0158, ADR-0249)

Procédure complète, côté Entra et côté Télésoin :
`docs/XX977349-261102/analyse/02_architecture/16_federation_oidc_entra_id.md`, § 9.

- `TELESOIN_FEDERATION_RETOUR` (`values.yaml`) = `https://<hôte public>/api/session/federation/retour`, **à
  l'identique** de l'URI de redirection « Web » de chaque inscription d'application Entra.
- Un **secret client par établissement**, au Key Vault (`telesoin-oidc-<code>`), ajouté à `secrets.objetsKeyVault` et
  exposé à l'API comme variable `OIDC_<CODE>`; l'écran Exploitation › Identités ne le désigne que par `env:OIDC_<CODE>`.
  La variable est lue au démarrage du processus : après une rotation au Key Vault, redémarrer l'API
  (`kubectl rollout restart deployment/api -n telesoin`) avant de retirer l'ancien secret chez Entra.
- **Par certificat (recommandé, ADR-0249)** : `deploiement/pipeline/entra.mjs` avec `authentification: 'certificat'`
  crée au Key Vault le certificat `telesoin-oidc-<code>-certificat` (politique `application/x-pem-file`), l'attache à
  l'inscription d'application et rend la ligne `secrets.objetsKeyVault.api.OIDC_<CODE>_CERTIFICAT`. L'API reçoit le PEM
  (clef privée PKCS #8 puis certificat) par le pilote CSI; l'écran le désigne par `env:OIDC_<CODE>_CERTIFICAT`, méthode
  « certificat », et signale l'échéance à 30 jours. Renouveler au Key Vault, redémarrer l'API, puis retirer l'ancien
  certificat chez Entra. Guide de l'organisme : `docs/documentation-utilisateur/guide-d-adhesion-entra-id.md`.
- Émetteur à saisir : `https://login.microsoftonline.com/<tid>/v2.0` (locataire unique; `common`, `organizations`,
  `consumers` refusés).
- Sortie réseau : l'API joint `login.microsoftonline.com` en 443 (découverte, clefs, échange du code); la garde des
  adresses sortantes (ADR-0145) reste fermée aux réseaux internes.
- Les migrations 202 (`liaison_institutionnelle`) et 384 (ADR-0249 : méthode du client, locataire, groupes) passent
  avec le Job `migration`; rien d'autre à déployer.
- ⛔ Essai contre le locataire réel de l'organisme : `connexion-entra-reelle.spec.ts` (§ 9.5 du document 16).
