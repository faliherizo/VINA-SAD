# ADR-0136 — Manifestes Kubernetes : chart Helm pour AKS, vérifié sur une grappe locale

- **Statut** : Accepté pour le logiciel; l'installation sur l'abonnement Azure reste ⛔
- **Date** : 2026-11-26
- **Exigences** : Devis **13.4, 13.7, 13.9, 17.5**; 16.9 (liens internes chiffrés), 18.11 (comptes de la base), 13.14
  (environnements distincts)
- **S'appuie sur** : ADR-0049 (haute disponibilité de l'API), ADR-0060 et ADR-0061 (Key Vault, Blob), ADR-0094
  (antivirus), ADR-0114 (compte d'exécution séparé), ADR-0116 (TLS vérifié vers PostgreSQL), ADR-0131 (courtier temps
  réel, relais TLS des services), ADR-0133 (production sur Azure, AKS), ADR-0134 (base sans super-utilisateur)
- **Migration** : aucune
- **Stories** : US-523 (chart Helm et valeurs par environnement), US-524 (vérification sans abonnement)
- **Livrables** : `telesoin/deploiement/kubernetes/telesoin/`, `telesoin/outils/kubernetes/verifier-le-chart.sh`,
  `docs/deploiement/04-azure-aks.md`

## Contexte et problème

ADR-0133 a retenu AKS pour l'interface, l'API, l'antivirus, le serveur média et le courtier, et nommé un reste
logiciel : « manifestes Kubernetes à écrire (aucun dans le dépôt) ». La pile n'existait qu'en `docker-compose.yml`,
dont plusieurs propriétés ne se transposent pas d'elles-mêmes : la migration du schéma au démarrage de l'API (qui
exigeait que chaque instance connaisse le mot de passe du propriétaire), les relais TLS qui partagent l'espace réseau
de leur service (`network_mode: service:…`), un point d'entrée de l'interface qui écrit sa configuration sur un
système de fichiers inscriptible, des secrets lus d'un `.env`.

Sans abonnement, il faut pourtant démontrer que les manifestes sont valides, conformes au profil de sécurité des pods
et **qu'ils déploient réellement** une pile qui fonctionne, politiques réseau comprises.

## Facteurs de décision

- Les secrets ne passent jamais par le dépôt ni par les valeurs; chaque fonction ne lit que les siens.
- Le compte d'exécution de l'API ne possède rien, et l'API ne reçoit plus le mot de passe du propriétaire (18.11).
- Refus réseau par défaut; seuls les flux de la fiche (`15_hebergement…` § 4.2) sont ouverts.
- Pod Security `restricted` partout : non root, lecture seule, aucune capacité, aucun jeton de compte de service.
- Mêmes images et mêmes fichiers de configuration que docker-compose : une divergence se détecte, ne s'installe pas.
- Vérifiable dans l'intégration continue sans Azure.

## Décision

### 1. Outil : Helm

Un chart unique, `telesoin/deploiement/kubernetes/telesoin`, et un fichier de valeurs par environnement
(`values-production.yaml`, `values-demonstration.yaml`, `values-local.yaml`). Les identifiants de l'abonnement n'ont
pas de défaut : `required` et `validations.yaml` **refusent le rendu** tant qu'ils manquent (locataire, identités,
Key Vault, hôte de la base et son autorité, nom public, IP du média).

### 2. Migrations : un travail sous le propriétaire, l'API n'y touche plus

Travail `migration`, crochet Helm `pre-install,pre-upgrade` :

1. conteneur d'initialisation `compte-d-execution` (image `telesoin-base`, script `compte-d-execution.sh` inchangé,
   joint par TCP en `verify-full` par les variables libpq);
2. conteneur `migrations` : **l'outil en ligne de commande de Liquibase contenu dans le jar de l'API** (même version,
   même journal, mêmes noms de fichiers, donc mêmes sommes de contrôle que sous Spring), lancé par le chargeur de
   Spring Boot (`PropertiesLauncher`, `loader.main=liquibase.integration.commandline.LiquibaseCommandLine`). Sa
   dépendance facultative `picocli` est ajoutée au jar (portée `runtime`). Paramètres par variables
   `LIQUIBASE_COMMAND_*` : aucun mot de passe en argument.

L'API démarre ensuite avec `SPRING_LIQUIBASE_ENABLED=false`, sous le compte d'exécution seul. Le compte de service, la
classe de secrets et la politique réseau du travail sont des crochets de poids −10, présents avant lui dès la
première installation. Un échec du travail arrête la mise à niveau : l'ancienne API continue de servir.

### 3. Secrets : Key Vault par le pilote CSI, identité de charge de travail

Trois identités, trois comptes de service : `telesoin-api`, `telesoin-migration` (seule à lire le mot de passe du
propriétaire), `telesoin-services` (antivirus, média, courtier, interface). Chaque `SecretProviderClass` lit ses
objets au Key Vault et les **synchronise en secrets Kubernetes** (`secretObjects`), que les pods lisent par
`secretKeyRef` : le même gabarit sert la grappe locale, où ces secrets sont créés par le script. L'API garde
`DefaultAzureCredential` (ADR-0060, ADR-0061, ADR-0134) : l'étiquette `azure.workload.identity/use` lui injecte le
jeton fédéré. Aucun pod ne monte le jeton de l'API Kubernetes.

### 4. Réseau

- **CNI d'AKS : Azure CNI propulsé par Cilium**, moteur de politiques réseau Cilium. Les `NetworkPolicy` standard
  du chart s'y appliquent; aucune politique propre à Cilium (CRD) n'est employée, pour rester portable.
- **Refus par défaut** (entrée et sortie) dans l'espace de noms; DNS de la grappe ouvert; puis :
  Application Gateway → interface 8443 et média 7443; interface → API 8080; supervision → API 8080; API → base 5432,
  antivirus 3311, courtier 61614, HTTPS 443 (Key Vault, Blob, Entra ID; liste par nom de domaine au pare-feu de
  sortie d'Azure); migration → base 5432; courtier ↔ courtier 61616; postes → média 7981/TCP et 30300/UDP;
  freshclam → HTTPS 443.
- La fiche listait « API → LiveKit 7443 » : l'API ne joint pas le serveur média (elle signe des jetons que le
  navigateur présente); le flux **n'est pas ouvert**.
- **Entrée** : Application Gateway v2 + WAF par AGIC, TLS public terminé à la passerelle, HTTP redirigé, puis
  **chiffrement de bout en bout** vers le relais TLS du pod (`backend-protocol: https`, nom de dorsale vérifié contre
  la racine interne chargée dans la passerelle). Délai de requête d'une heure pour le temps réel.
- L'interface relaie `/api` et `/ws` vers `http://api:8080` dans l'espace de noms, comme sous docker-compose : ce
  saut reste en clair, protégé par la politique réseau (seule l'interface peut joindre l'API).

### 5. Pods

- **Pod Security `restricted`** (étiquette d'espace de noms, appliquée par le serveur) : `runAsNonRoot` avec l'UID de
  chaque image, `readOnlyRootFilesystem`, `capabilities: drop [ALL]`, `seccompProfile: RuntimeDefault`,
  `allowPrivilegeEscalation: false`; volumes `emptyDir` bornés pour `/tmp` et les données éphémères.
- **Relais TLS des services en conteneur voisin** (même espace réseau que le service, qui n'écoute que sur la boucle
  locale) : les fichiers `relais-tls-de-service.*` du docker-compose, recopiés dans `files/` et **comparés octet pour
  octet** par le script.
- **Interface** : nginx lancé sans le point d'entrée de l'image; `configuration.json` et `politique-contenu.conf`
  rendus par le chart et montés en lecture seule. Le script compare ces fichiers à ceux qu'écrit le point d'entrée de
  l'image avec les mêmes variables.
- **Antivirus** : `clamd` et `freshclam` lancés directement sous le compte `clamav` avec une configuration montée; les
  signatures de l'image recopiées dans un volume que freshclam met à jour.
- **API** : 3 répliques au moins en production, `HorizontalPodAutoscaler` (processeur 70 %, 3 à 9), réparties par
  `topologySpreadConstraints` sur `topology.kubernetes.io/zone` (`DoNotSchedule`) et anti-affinité de zone préférée,
  `PodDisruptionBudget` (une indisponible au plus), sondes `startup`, `liveness` et `readiness` sur les points
  d'Actuator existants, pause `preStop` avant l'arrêt gracieux de Spring.
- **Courtier : paire Artemis en grappe symétrique** (StatefulSet de 2) : connexion de grappe en TLS vérifié (61616,
  format PEM d'Artemis, nom de chaque pod dans le certificat), redistribution à la demande vers le courtier qui porte
  l'abonné, rien de durable (la voie temps réel ne transporte que des diffusions éphémères). Les API joignent le
  service `courtier-temps-reel`; la perte d'un courtier les fait se reconnecter à l'autre.
- **Serveur média** : une instance (plusieurs instances de LiveKit exigent un Redis partagé), IP publique dédiée.

### 6. Vérification sans abonnement (US-524)

`outils/kubernetes/verifier-le-chart.sh` : fichiers partagés identiques; `helm lint --strict` des trois jeux;
refus du rendu de production sans les valeurs ⛔; `helm template` + **kubeconform** strict (Kubernetes 1.31), la
`SecretProviderClass` validée contre le schéma de sa CRD (catalogue datreeio; à défaut ignorée **en le disant**);
contrôle statique de chaque conteneur; puis **grappe k3d réelle** : rendu de production soumis à l'admission
`restricted` du serveur, PostgreSQL en pod (TLS exigé), installation `--wait`, migrations, compte connecté, interface
en TLS vérifié, configuration de l'interface, paire de courtiers, politiques réseau (pod quelconque bloqué vers la
base, l'API et l'antivirus; témoin aux étiquettes de l'API admis vers la base), pod privilégié refusé. La grappe est
détruite à la fin.

**Choix de la grappe locale** : k3d (k3s) plutôt que kind. Le CNI par défaut de kind n'applique pas les
`NetworkPolicy`; k3s embarque un contrôleur de politiques (kube-router) actif par défaut : la vérification porte sur
des politiques réellement appliquées, sans installer Calico ni Cilium. Limite : c'est kube-router qui applique les
politiques en local, Cilium sur AKS; seules des politiques standard sont écrites, que les deux appliquent.

### 7. Constats du déploiement réel, et corrections

| Constat | Correction |
|---|---|
| **L'API ne démarrait pas** sous le compte d'exécution avec le rôle applicatif : `GardeDuTransportVersLaBase` lit `pg_stat_ssl` de sa propre session, mais après `set role telesoin_application` (ADR-0090) la ligne de la session ouverte par `telesoin_execution` (ADR-0114) n'est plus visible (zéro ligne, constaté au `psql`) — refus « connexion non chiffrée » alors qu'elle l'était. La combinaison ADR-0090 × ADR-0114 × ADR-0116 touchait aussi le profil `prod` de docker-compose. | La garde lit le protocole sous le compte de connexion, dans une transaction annulée (`set local role none`) : la connexion retrouve son rôle aussitôt. Essais : `GardeDuTransportVersLaBaseTest` › lectureSousLeCompteDeConnexion, `TlsVersLaBaseTest` › gardeSousLeRoleApplicatif (PostgreSQL réel); classe à 100 % de lignes et de branches |
| **Liquibase sans contexte joue tout**, les 19 changements `contextFilter:demo` compris : `TELESOIN_CONTEXTES_BD` vide (défaut du profil `prod`) ne donne pas « structure seule » | Le chart exige un contexte (`base.contextes`, `production` par défaut, refus du rendu s'il est vide); constaté sur k3d : 19 changements écartés pour contexte. Le défaut vide de `application.yml` et de docker-compose **n'est pas modifié ici** (hors du lot) : à corriger à part |
| Un pod neuf est refusé quelques secondes par les politiques réseau, le temps que son adresse parvienne au moteur (kube-router; Cilium a le même délai de propagation des identités) | Le travail de migration attend la base (`pg_isready`, 2 min au plus) avant d'agir |
| Les certificats d'essai produits par LibreSSL (macOS) portent des clés EC à paramètres explicites, refusés par OpenSSL 3 (libpq, nginx) | Le script les produit dans l'image d'outillage (OpenSSL 3), comme docker-compose |
| Artemis : `-Xms512M` du profil par défaut au-dessus de `--java-memory` | `JAVA_ARGS_APPEND=-Xms<memoireJava>` |

## Options écartées

- **Kustomize** : pas de valeurs requises ni de refus du rendu, pas de crochets ordonnés (la migration avant l'API
  demanderait un ordonnanceur externe); les variantes par environnement auraient dupliqué des correctifs.
- **Bicep ou Terraform pour l'applicatif** (fournisseur Kubernetes ou Helm de Terraform) : ces outils restent ceux de
  l'**infrastructure** (abonnement, AKS, Flexible Server, Key Vault, Application Gateway); y mêler les manifestes lie
  chaque livraison de l'application à un plan d'infrastructure et à ses droits. Terraform peut appeler ce chart.
- **Migrations au démarrage de l'API** (comme sous docker-compose) : chaque réplique recevrait le mot de passe du
  propriétaire, et plusieurs répliques se disputeraient le verrou de Liquibase pendant un déploiement progressif.
- **Image Liquibase officielle** pour la migration : une image de plus à suivre, et une version de Liquibase à tenir
  alignée à la main sur celle de Spring Boot (sommes de contrôle). **Ancienne interface `liquibase…Main`** : présente,
  mais ne lit pas les variables d'environnement (mot de passe en argument ou en fichier) et dépréciée.
- **Secrets Kubernetes créés par le pipeline** au lieu du CSI : copie des secrets hors du coffre, rotation manuelle.
- **kind + Calico ou Cilium** pour la vérification locale : plus lourd à installer sur une machine chargée, sans
  bénéfice sur ce que vérifie le script; k3s applique déjà les politiques.
- **Artemis en réplication primaire / secours** : exige un arbitrage (quorum) pour éviter deux primaires, et ne
  protège que des messages durables, que la voie temps réel n'a pas. La grappe symétrique suffit.
- **Maillage de services (mTLS partout)** : chiffrerait aussi le saut interface → API, au prix d'une pièce de plus à
  exploiter; la politique réseau ferme ce saut à tout autre pod.

## Conséquences

- **Positives** : le reste logiciel « manifestes Kubernetes » d'ADR-0133 est réalisé; l'API ne connaît plus le mot de
  passe du propriétaire hors docker-compose; chaque changement du chart est vérifié par un déploiement réel, politiques
  réseau et profil `restricted` appliqués par le serveur.
- **Négatives** : deux copies des fichiers de relais TLS et de `livekit.yaml` (gardées identiques par le script); la
  configuration de l'interface est rendue par le chart et non par le point d'entrée de l'image (comparée par le
  script); `picocli` ajouté au jar de l'API pour un usage hors de l'API; un seul serveur média tant que Redis n'est pas
  ajouté; le saut interface → API reste en clair dans l'espace de noms.
- **Aucun critère ne passe à ✅** : 13.4, 13.7, 13.9 et 17.5 attendent l'installation sur l'abonnement et les essais
  de bascule et de charge.

## Ce qui reste externe (⛔)

- Abonnement : identités, Key Vault, AKS (Cilium, CSI, identité de charge de travail, AGIC), Flexible Server et
  l'autorité publique de son certificat, Application Gateway, ACR, plans d'adressage.
- Installation en préproduction puis en production; essais de perte de nœud et de zone, de charge (HPA), de rotation
  d'un secret, de politiques réseau sous Cilium, de TLS de bout en bout de la passerelle, du média par l'IP dédiée.
- Autorité interne de production (certificat du Key Vault portant les noms des services).
