# ADR-0277 — Infrastructure Azure en Terraform, cartographie dans le chart et flux internes en TLS

- **Statut** : Accepté. Écrit et vérifié hors ligne; aucun abonnement n'existe encore (voir « Non vérifié »).
- **Date** : 2026-12-18
- **Exigences** : Devis 16.9 (chiffrement des liens internes), 13.14 (paliers distincts), 6.1 à 6.7 (routes);
  soumission XX977349 : P-04 § 2 (architecture d'hébergement), G-03 (flux réseau), G-11 (résidence au Canada),
  G-13 (relève), G-16 (journalisation et surveillance)
- **S'appuie sur** : ADR-0131 (relais TLS des services internes), ADR-0133 (production Azure en Canada Central),
  ADR-0136 (chart Helm), ADR-0162 (livraison par paliers), ADR-0164 (cartographie au profil `cartographie`),
  ADR-0212 (cartographie de démonstration sur OVH)
- **Remplace en partie** : ADR-0164, « Conséquences », 2ᵉ puce (le chart et OVH sans cartographie)
- **Story** : US-656 · **Migration** : aucune

## Contexte et problème

Trois écarts séparaient la soumission du dépôt :

1. **Aucune infrastructure Azure décrite en code.** La soumission engage Canada Central et Canada Est seulement, un
   abonnement par palier, AKS privé sur trois zones, PostgreSQL Flexible Server en haute disponibilité, Key Vault HSM,
   copies immuables des documents et des sauvegardes, passerelle à pare-feu applicatif, Log Analytics et Defender.
   Le dépôt n'avait que le chart. La chaîne lisait `TELESOIN_AKS_GROUPE` et `TELESOIN_AKS_NOM` sans source.
2. **La cartographie manquait au chart.** P-04 la place en production, à côté de l'API. ADR-0164 l'avait limitée à
   Compose, en attendant la question 6.1.
3. **Des flux internes passaient en clair** : de l'API vers les moteurs des routes (`http://geocodeur:8080`,
   `http://itineraires:5000`, `http://optimiseur:3000`), dans Compose comme sur OVH, et de l'interface vers l'API
   (`http://api:8080`) dans le chart. Le Devis 16.9 exige TLS sur chaque lien interne.

## Options envisagées

**Infrastructure**

1. *Bicep.* Écartée : un seul fournisseur, et l'exploitation de VINA tient déjà ses infrastructures en Terraform
   (VinaSign).
2. **Terraform `azurerm` 4.x (retenue)**, un état par palier, l'abonnement passé en variable et jamais versionné.

**Moteurs des routes en TLS**

1. *TLS natif de chaque moteur.* Écartée : ni OSRM, ni VROOM, ni Nominatim ne servent en TLS sans
   reconstruire leur image.
2. *Maillage de services (mTLS automatique).* Écartée pour l'instant : un composant de plus à exploiter, pour trois
   flux. Le relais de l'ADR-0131 fait déjà ce travail pour l'antivirus, le serveur média et le courtier.
3. **Relais TLS voisin de l'ADR-0131 (retenue)** : même gabarit nginx, port 8443, certificat vérifié par l'API,
   nom compris.

**Géocodeur et Pod Security « restricted »**

1. *Image Nominatim reconstruite sans root.* Écartée : PostgreSQL embarqué, changement de compte au démarrage. Une
   image dérivée serait à maintenir à chaque version.
2. **Espace de noms distinct, `telesoin-geocodeur`, en « baseline » (retenue).** L'espace de Télésoin reste en
   « restricted ». Le géocodeur ne reçoit que des adresses de lieux.

## Décision

### 1. Terraform (`telesoin/deploiement/azure/`)

- **Résidence** : la région principale ne peut valoir que `canadacentral` et la relève que `canadaeast` (validation
  des variables). Deux affectations Azure Policy en refus, *Allowed locations* et *Allowed locations for resource
  groups*, portent la liste `local.regions_autorisees`, et rien d'autre.
- **Paliers** : `palier` ∈ {production, test, formation}. Un fichier `paliers/<palier>.tfvars` par palier, et un état
  distinct (`backend.exemple.hcl`). `abonnement_id` et `locataire_id` ne viennent que de `TF_VAR_*` : ils ne sont
  jamais versionnés.
- **AKS** : grappe privée, comptes locaux désactivés, Entra ID et Azure RBAC seulement, OIDC et identité de charge de
  travail, Cilium, pilote CSI du Key Vault, AGIC, Defender et Azure Policy. Deux pools sur les zones 1 à 3, chiffrement
  à l'hôte.
- **Données** : PostgreSQL 16 Flexible Server, HA *ZoneRedundant*, sauvegarde géoredondante, accès privé, TLS 1.2
  minimum exigé, clé gérée par le client. Réplique en Canada Est, en production. Key Vault *premium* (HSM), protection
  contre la purge, RBAC, accès public fermé, un second coffre en Canada Est. Comptes de stockage GZRS, sans clé
  partagée, privés, à clé gérée par le client. Conteneurs immuables (WORM) pour les témoins du journal et les copies
  des sauvegardes, à politique verrouillée en production.
- **Entrée** : Application Gateway WAF_v2 sur trois zones, politique en prévention (DRS 2.1, Bot Manager 1.1),
  TLS 1.2 minimum, suites ECDHE-GCM.
- **Surveillance** : Log Analytics, Azure Monitor (Prometheus géré), Grafana géré privé, diagnostics du coffre, de
  la base, de la passerelle, de la grappe et du registre, journal d'activité de l'abonnement. Defender for Cloud est
  en *Standard* sur les conteneurs, coffres, stockage, bases, ARM, CSPM et VM.
- **Réseau** : réseau virtuel par région, points de terminaison privés et zones DNS privées liées aux deux régions,
  Bastion Premium à enregistrement des sessions.
- **Raccord à la chaîne** : les sorties `TELESOIN_AKS_GROUPE` et `TELESOIN_AKS_NOM` sont posées en variables de
  pipeline par `node deploiement/pipeline/livraison.mjs grappe-azure --sorties <terraform output -json>
  --format github|azure-devops`. La sortie `valeurs_helm_abonnement` donne les valeurs du chart qui dépendent de
  l'abonnement (registre, coffre, identités, base, réseaux).
- **Garde-fous exécutables** : `deploiement/pipeline/politique-azure.mjs` (essai `node --test`) refuse toute
  région hors Canada dans les `.tf`/`.tfvars`, toute stratégie sans refus et tout garde-fou manquant. Le fichier
  `tests/garde-fous.tftest.hcl` (`terraform test`, fournisseur simulé) vérifie le plan de production et refuse
  `eastus`, `westeurope` et un palier inconnu.

### 2. Cartographie dans le chart (`templates/cartographie.yaml`, `cartographie.actif`)

- `itineraires` (OSRM) et `optimiseur` (VROOM) dans l'espace de Télésoin, en « restricted », deux répliques sur les
  zones, PDB. Le graphe et le fond de carte sont sur un volume Azure Files partagé (`cartographie-donnees`, conservé à
  la désinstallation). L'interface sert les tuiles depuis ce volume.
- `geocodeur` (Nominatim), StatefulSet dans `telesoin-geocodeur` (« baseline » : root, mais jamais privilégié, sans
  élévation, capacités limitées au changement de compte, seccomp). Une base par réplique (Azure Disk). L'extrait
  vient d'un PVC ou d'une adresse HTTPS : le rendu refuse l'un et l'autre absents, une adresse en clair, et un
  géocodeur placé dans l'espace de Télésoin.
- Mêmes images que Compose, fixées par empreinte (`osrm-backend:v5.27.1`, `vroom-docker:v1.14.0`,
  `nominatim:4.5`).
- Allumée en `values-production`, `values-preprod` et `values-demonstration`; éteinte en `dev` et `local`.
- Le mot de passe de la base du géocodeur (`telesoin-geocodeur-motdepasse`) est produit par la chaîne
  (`secrets.mjs`), sans rotation.

### 3. Flux internes en TLS

| Flux | Avant | Après |
|---|---|---|
| API → géocodeur, itinéraires, optimiseur (chart) | — | `https://…:8443`, relais voisin, autorité interne |
| API → moteurs (Compose, OVH) | `http://geocodeur:8080`, `:5000`, `:3000` | `https://geocodeur:8443`, `itineraires:8443`, `optimiseur:8443`, autorité `certificats-cartographie` |
| Interface → API (chart) | `http://api:8080` | `https://api:8443` : relais voisin de l'API, `proxy_ssl_verify on`, nom `api` |
| Supervision → API (chart) | 8080 admis | 8443 seul admis par la politique réseau |

- **API** : `telesoin.routes.autorite` (`TELESOIN_ROUTES_AUTORITE`) désigne l'autorité des relais. Le client HTTP des
  moteurs ne fait alors confiance qu'à elle (`ServicesInternesEnTls`, TLS 1.3/1.2, nom vérifié). Le garde
  `GardeDesLiensInternes` compte les moteurs des routes : sous le profil `prod`, un moteur joint autrement qu'en
  `https://` fait refuser le démarrage.
- **Image de l'interface** : l'amont de `/api/` et `/ws/` est sorti dans `amont-api.conf` (en clair dans l'image,
  pour Compose). Le chart remplace ce fichier.
- **Compose** : service `certificats-cartographie` (autorité propre, noms `geocodeur`, `itineraires`, `optimiseur`) et
  relais `geocodeur-tls`, `itineraires-tls`, `optimiseur-tls`. L'autorité est distincte de `certificats-d-essai` : la
  renouveler pour allumer la cartographie sur un palier en service invaliderait les certificats de la base, du coffre
  et de l'entrepôt, qui ne sont pas recréés.
- **OVH** : la surcharge dérive les adresses de `TELESOIN_PROFIL_CARTOGRAPHIE`, et non du `.env`, qui porte encore
  les adresses en clair du dépôt du 2026-12-10. OSRM y écoute sur la boucle locale seulement.
  `deposer-la-cartographie.sh` n'écrit plus d'adresse et démarre les relais.

### Restent en clair, et pourquoi

- **Sondes du kubelet et de Compose** (`127.0.0.1` ou adresse du pod : API 8080, interface 8080, Nominatim 8080,
  serveur média 7880). Elles ne sortent pas du nœud, et les politiques réseau ne les filtrent pas.
- **Relais → service amont**, dans le même pod ou le même espace réseau, sur la boucle locale.
- **Compose** : l'interface joint l'API en `http://api:8080` sur le réseau interne de la pile (OVH : derrière le
  relais TLS public). Nominatim (8080) et VROOM (3000) écoutent encore sur ce réseau, car leurs images ne savent pas se
  limiter à la boucle locale. L'API ne les joint plus que par 8443, et aucune politique réseau n'existe en Compose.
- **Redis du serveur média dans le chart** (`redis-media`, local et démonstration) : refusé en production, où Azure
  Cache for Redis est joint en TLS (ADR-0210).

## Conséquences

- **Positives** : la résidence au Canada est garantie trois fois. Les variables refusent une autre région, Azure
  Policy refuse le déploiement, et un essai refuse la région dans le code. Chaque flux de l'API vers la cartographie
  est chiffré et authentifié, dans les trois formes de déploiement. Le chart porte enfin ce que P-04 décrit.
- **Négatives** : quatre conteneurs de plus en Compose (une autorité, trois relais, environ 30 Mio). Le certificat
  interne du Key Vault doit couvrir `api`, `itineraires`, `optimiseur` et
  `geocodeur.telesoin-geocodeur.svc.cluster.local` (doc 04 § 4). L'espace `telesoin-geocodeur` se crée à la main en
  « baseline ».
- **Écart signalé à la soumission** : G-03 donne le port 8080 pour les flux de la passerelle et de la supervision
  vers l'interface et l'API. Le chart sert 8443 en TLS de bout en bout. Le document G-03 serait à aligner.
- **Non codé (hors de cette story)** : grappe AKS de relève en Canada Est, bascule DNS (Traffic Manager ou
  Front Door), groupes de sécurité réseau par sous-réseau. Ces éléments restent décrits par G-13 et attendent
  l'abonnement.

## Non vérifié faute d'abonnement

`terraform plan` et `apply` contre Azure n'ont pas été lancés. Restent donc non vérifiés : la disponibilité des
SKU et des zones dans l'abonnement, la fonction `EncryptionAtHost` à enregistrer, les quotas, les noms globaux
(coffres, comptes de stockage, registre), les rôles du compte de déploiement, et l'exécution de Terraform depuis le
réseau virtuel (coffre et stockage privés). Le certificat public de la passerelle (E-13) et le déploiement du chart
sur une vraie grappe AKS ne sont pas vérifiés non plus.

## Vérification

- `terraform init -backend=false`, `terraform validate`, `terraform fmt -check -recursive`, `terraform test`
  (fournisseur simulé).
- `node --test` de `deploiement/pipeline` avec la porte de couverture (lignes ≥ 96 %, branches ≥ 92 %) :
  `politique-azure`, `azure`, `livraison grappe-azure`, `secrets`, `deposer-la-cartographie` (surcharge OVH en TLS).
- `outils/kubernetes/verifier-le-chart.sh --sans-grappe` : lint et kubeconform des cinq jeux, refus de rendu de la
  cartographie, flux en TLS seulement (8443), profil « restricted » hors de l'espace du géocodeur.
- `ConfigurationDesRoutesTest`, `GardeDesLiensInternesTest`, `AdaptateursDesPreuvesTest`; scénarios BDD
  `liens-internes-en-tls.feature` (US-656 CE-01, CE-02).
