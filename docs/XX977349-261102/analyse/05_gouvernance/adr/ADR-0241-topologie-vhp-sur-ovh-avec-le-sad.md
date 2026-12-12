# ADR-0241 — Topologie de la Vina Health Platform sur OVH, avec Télésoin comme module SAD

- **Statut** : Proposé (à approuver par le responsable technique avant la vague 1)
- **Date** : 2026-12-12
- **Story** : US-639 « Solution finale VHP sur OVH avec le SAD »
- **Exigences** : Devis 13.x (architecture), 19.x (hébergement, exploitation), 23.x (intégration)
- **S'appuie sur** :
  - côté Télésoin : ADR-0161 (services auto-hébergés sur OVH), ADR-0162 (livraison par paliers), ADR-0213 (SQL
    Server d'abord), ADR-0235 (Keycloak de VinaSign comme fournisseur de démonstration) ;
  - côté VHP (`~/project/docs/07-adr/`) : VHP-ADR-002 (base unique, un schéma par module), VHP-ADR-005 (un royaume
    `vhp`), VHP-ADR-008 (persistance multi-SGBD), VHP-ADR-010 (Event Hubs par le protocole Kafka), VHP-ADR-021
    (administration commune), VHP-ADR-022 (contrat et client de la plateforme).
- **Étude complète** : `../../deploiement-vhp-ovh/` (inventaire, état mesuré, budget, vagues, bloquants).

## Contexte et problème

Le 2026-12-12, la décision a été prise de déployer sur le VPS OVH (`51.222.86.37`) la « solution finale » de
démonstration. Elle comprend :

- la plateforme VHP : `plateforme-api`, `portail-bff`, `console-bff`, `plateforme-migration`, et Vina Identity
  (royaume `vhp`) ;
- les services partagés `vhp-*` ;
- les modules santé GePS, PCI, VinaMedic et Transport santé ;
- les bancs, la vitrine et VinaSign ;
- Télésoin, branché comme module SAD.

La production reste sur Azure (`vhp-deploiement` : Terraform, Helm, Flux). OVH est la démonstration et tourne sous
docker compose.

Quatre contraintes bornent la solution. Toutes ont été mesurées le 2026-12-12 (`02-etat-ovh-2026-12-12.md`).

- **Mémoire.** L'hôte a 11 675 Mio, dont 3 112 Mio disponibles, et sa mémoire d'échange est **pleine** (4 083 sur
  4 095 Mio). Arrêter les applications hors santé libère environ 2 807 Mio de mémoire résidente et 1 789 Mio
  d'échange.
- **Disque.** 20 Go libres sur 96 Go, soit 80 % d'occupation.
- **Code.** Les API VHP sont écrites pour SQL Server : `mssql-jdbc` seul pilote d'exécution, et 21 des 29 fichiers
  Liquibase en T-SQL. Le client `plateforme-client` exige HTTPS hors boucle locale et est compilé pour Java 25.
- **Relais.** `vina_nginx` est le seul relais public ; il ne s'arrête jamais.

## Décisions

### 1. Base de données : SQL Server 2022 Express, une base `VHP`, un schéma par module

**Retenu.** Un seul conteneur `mcr.microsoft.com/mssql/server:2022`, édition **Express**
(`MSSQL_PID=Express`), avec `MSSQL_MEMORY_LIMIT_MB=2048` et une limite de conteneur de 2 304 Mio sans échange.

La base unique `VHP` a un schéma par module, comme le prévoit VHP-ADR-002. Elle est préparée par les scripts que
génère `vhp-deploiement` (`sql/genere/local`), suivis de `sql/init-ovh.sh`. Ce script donne à chaque connexion
déployée son propre mot de passe et désactive toutes les autres.

Express suffit à la démonstration : il est gratuit hors développement, son tampon est plafonné à 1 410 Mo et une
base est limitée à 10 Go. Il prend aussi en charge la sécurité au niveau des lignes (`SECURITY POLICY`), dont dépend
la politique de locataire.

**Écartés.**

- **PostgreSQL.** Le socle `vhp-persistance` connaît PostgreSQL, mais seulement en portée de test. Les changelogs
  sont en T-SQL (`UNIQUEIDENTIFIER`, `NVARCHAR`, `DATETIME2`, `SECURITY POLICY`) et aucune API n'embarque le pilote
  `postgresql` à l'exécution. Le porter demanderait de réécrire les changelogs de 7 dépôts et de modifier leurs POM.
  Ce chantier relève du lot « BD multi-SGBD » (note « BD multi-SGBD et socle VHP »), pas d'un déploiement.
- **SQL Server Developer.** Sa licence est réservée au développement et à l'essai ; une démonstration publique en
  sort.
- **Azure SQL Edge.** Ce produit est retiré.
- **Une base par module.** Chaque instance SQL Server coûte au moins 2 Go ; c'est hors de portée.

**Conséquences.**

- La migration (`*-migration`, Liquibase 5.0.4) s'authentifie en SQL (`LIQUIBASE_COMMAND_USERNAME` et
  `LIQUIBASE_COMMAND_PASSWORD`) et non par Entra. `azure-identity` reste dans l'image sans servir.
- Le script généré porte la mention « développement seulement ». Sur OVH, son mot de passe commun ne sert qu'au
  premier passage : `init-ovh.sh` le remplace aussitôt, connexion par connexion.
- Télésoin **garde sa base PostgreSQL** (`telesoin-base`) sur OVH. Le passer au schéma `SAD` de `vhp-sql` ne réduirait
  pas la mémoire et ajouterait un risque sans rien démontrer de plus.

### 2. Identité : le royaume `vhp` dans le Keycloak de VinaSign

**Retenu.** Le royaume `vhp` est créé dans `vinasign-keycloak` (Keycloak 26.3, base `vinasign-db`). La version est
celle du dev VHP. C'est le même mécanisme que l'ADR-0235 :

- `keycloak/configurer-royaume-vhp.sh` sauvegarde d'abord la base `keycloak` ;
- il refuse `master`, `vinasign` et `telesoin-*` ;
- aucun secret n'est affiché ni passé en argument.

L'émetteur est `https://id.vinasign.vinaitsolution.com/realms/vhp`. Il est imposé par `VHP_SECURITE_EMETTEUR` et
`VHP_BFF_EMETTEUR`, à la place de la valeur par défaut `identite.sante.vinaitsolution.com`.

Le royaume `vhp-realm-ovh.json` est dérivé du royaume de développement, sans secret :

- **Réglages** : HTTPS exigé partout ; les trois comptes de démonstration doivent inscrire un code TOTP.
- **Clients d'interface** : `portail-bff` et `console-bff` s'authentifient par JWT signé (`private_key_jwt`).
- **Comptes de service** : `vhp-<service>-api` pour chaque service, plus `vhp-portail-bff` et `vhp-sad-api`.
- **Portées d'audience** : `vhp-audience-*` pour les 8 audiences.
- **Télésoin** : `vhp-sad-web`, client confidentiel au code d'autorisation avec PKCE S256, comme dans l'ADR-0235.

La limite de `vinasign-keycloak` passe de 768 à 1 024 Mio. Elle est aujourd'hui à 512 Mio pour 768 de limite.

**Écartés.**

- **Un Keycloak dédié « Vina Identity ».** Il coûte 500 à 800 Mio de plus, et sa base aussi. Le dev VHP le met sur
  SQL Server (schéma `IDENTITE`) : cela ajouterait de la charge à `vhp-sql` au moment où sa mémoire est la plus
  contrainte.
- **Le Keycloak de PCI** (`pci-dev-identite-oidc`, 26.8.2). Son nom d'hôte est figé sur
  `pci.vinaitsolution.com/oidc`, et il porte des extensions propres à PCI.

**Conséquence.** Le nom public de l'identité est celui de VinaSign. Une marque « Vina Identity » distincte
demanderait un second nom d'hôte. Or Keycloak n'en sert qu'un par instance : ce serait un Keycloak de plus.

### 3. Courtier d'événements : Kafka 4.1 en nœud unique, et seulement à partir de la vague 3

**Retenu.** `apache/kafka:4.1.1` en KRaft à nœud unique, en PLAINTEXT sur le réseau interne `vhp_donnees`, avec
`KAFKA_HEAP_OPTS=-Xms256m -Xmx256m`, une limite de 640 Mio et une rétention de 7 jours ou 256 Mio par partition.

Avant la vague 3, aucun courtier ne tourne. Sans `VHP_EVENEMENTS_SOURCE`, l'autoconfiguration `vhp-evenements` ne
démarre pas (`@ConditionalOnProperty("vhp.evenements.source")`). Le relais de la boîte d'envoi reste alors éteint :
les événements s'accumulent en base et partent quand le courtier arrive.

**Écartés.**

- **Event Hubs** : Azure seulement.
- **Le RabbitMQ déjà présent** (`vina_rabbitmq`) : `vhp-evenements` ne parle que le protocole Kafka
  (`kafka-clients`).
- **Redpanda** : il recommande environ 1 Gio par cœur, et ce n'est pas le courtier de développement de VHP.
- **Aucun courtier, durablement** : l'audit ne recevrait jamais rien.

### 4. Mémoire des JVM et limites des conteneurs

Les images VHP fixent `-XX:MaxRAMPercentage=75` dans leur `ENTRYPOINT`. Un drapeau de ligne de commande l'emporte
sur `JAVA_TOOL_OPTIONS`. Chaque service remplace donc l'entrypoint par un `java -jar` nu et reçoit ses options par
`JAVA_TOOL_OPTIONS` :

```
-XX:MaxRAMPercentage=50 -XX:InitialRAMPercentage=15 -XX:+UseSerialGC -Xss512k
-XX:MaxMetaspaceSize=192m -XX:ReservedCodeCacheSize=96m -XX:MaxDirectMemorySize=64m
-XX:+ExitOnOutOfMemoryError -Djava.io.tmpdir=/tmp
```

- **Ramasse-miettes série.** Un cœur utile par conteneur, et moins de mémoire hors tas que G1.
- **`-Xss512k`.** Les fils virtuels sont actifs dans le BFF ; les fils de plateforme n'ont pas besoin d'une pile de
  1 Mio.
- **CDS.** L'archive par défaut du JDK reste active (`-Xshare:auto`).
- **AOT et AppCDS écartés pour l'instant.** Le cache AOT de Java 25 (JEP 483, 514, 515) demande une exécution
  d'entraînement contre une base à la construction de l'image. Le gain porte surtout sur le démarrage. Il se
  reconsidère après mesure.

Chaque conteneur a `mem_limit` et un `memswap_limit` égal, donc aucun échange : la mémoire d'échange de l'hôte est
déjà pleine, et un dépassement doit tuer et redémarrer le conteneur plutôt que faire ramer l'hôte. Les autres
réglages :

- `cpus` vaut 1, et 2 pour SQL Server ;
- `read_only`, `/tmp` en `tmpfs`, `cap_drop: ALL` et `no-new-privileges` ;
- les journaux sont plafonnés à 3 × 10 Mo.

Les limites retenues sont dans `03-budget-capacite.md`. Mesurées sur l'hôte, des JVM comparables (Java 25 et Spring
Boot 4) occupent : `pci-dev-api` 288 Mio résidents plus 249 Mio échangés, `geps-backend` 144 Mio plus 199 Mio.

### 5. Réseau et relais

Deux réseaux sont créés.

- **`vhp_donnees`** (`internal: true`) : SQL Server, Redis, Kafka, Azurite, Mailpit et l'antivirus. Il n'a aucune
  sortie.
- **`vhp_partage`** : les API, les BFF, `vina_nginx` (par `docker network connect`) et Télésoin.

Aucun port n'est publié sur l'hôte.

**Relais TLS interne de plateforme-api.** `plateforme-client` refuse une URL `http://` hors boucle locale
(`ProprietesClientPlateforme.exigerHttps`). Le chemin retenu :

- `vina_nginx` reçoit, sur `vhp_partage`, l'alias `plateforme-api.demo.sante.vinaitsolution.com`. Les conteneurs
  joignent ce nom sans passer par l'Internet, avec le certificat public de la lignée `demo.sante` ;
- le bloc nginx ne relaie que `/api/v1/service/`, n'admet que les réseaux Docker (172.16/12 et 192.168/16), et chaque
  appel porte un jeton client credentials.

Deux options sont écartées :

- **Un magasin de confiance interne**, avec une autorité privée ajoutée à `cacerts` dans chaque JVM : c'est fragile,
  et il faut le reconduire à chaque image ;
- **Assouplir `plateforme-client`** : cela modifierait un autre dépôt et affaiblirait une règle de sécurité.

**Point à vérifier en vague 2.** Si Docker relaie l'IPv6 par son mandataire en espace utilisateur, l'adresse source
d'un client IPv6 externe peut apparaître comme la passerelle Docker. Un essai depuis l'extérieur en IPv6 doit rendre
403 ; à défaut, il faut retirer le nom du DNS public.

**Noms.**

- Les tenants OVH sont sous `demo.sante.vinaitsolution.com` (`VHP_SECURITE_DOMAINE`), par exemple
  `cisss-demo.demo.sante.vinaitsolution.com`.
- La console est `console.demo.sante.vinaitsolution.com`.
- `sante.vinaitsolution.com` reste réservé à la production Azure (`flux/clusters/prod`) et à la vitrine.
- Le certificat est une **lignée propre**, `demo.sante.vinaitsolution.com`, émise par webroot avec des noms
  explicites. On ne lance jamais `--expand` sur la lignée partagée `vinaitsolution.com`.

**Édition du nginx central.** Elle se fait en place, par `nginx/editer-prod-conf-en-place.sh` : copie datée,
`cat > prod.conf` (même inode), `nginx -t`, puis rechargement, avec retour automatique en cas d'échec.

Avant tout `docker stop`, les amonts écrits en dur vers les conteneurs arrêtés passent par une variable :
`cms-backend` (3 fois), `roundcube`, `freelance-frontend`, `assnat-web` (3 fois) et `assnat-cms`. Sans cela, le
premier `nginx -s reload` échouerait (« host not found in upstream ») et bloquerait toutes les vagues suivantes. Un
redémarrage de `vina_nginx` couperait même tous les sites.

### 6. Services d'appui partagés ou dédiés

| Besoin | Décision | Motif |
|---|---|---|
| Sessions BFF (Redis) | `redis:7.4-alpine` dédié, sans persistance, 48 Mo max | VinaSign et Télésoin n'ont pas de Redis ; 16 Mio |
| Stockage Blob | Azurite 3.33.0 dédié (image déjà sur l'hôte), compte `vhpdocuments` à clé tirée sur l'hôte | `document-api` accepte la clé partagée (`ConfigurationDocument.java:59-62`) ; jamais la clé publique de l'émulateur |
| Antivirus | `document-antivirus` dédié (clamd, signatures figées) | Le ClamAV de Télésoin n'écoute que sur sa boucle locale, derrière un relais TLS (ADR-0131), et `document-api` parle clamd en clair |
| SMTP | Mailpit dédié, sans relais externe | `notification-api` exige STARTTLS : `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_REQUIRED=false`, écart de démonstration assumé |
| Secrets | Fichiers 0600 sous `~/vhp/secrets`, lus par configtree (`/mnt/secrets`) comme le CSI Key Vault en Azure. Les conteneurs tournent sous l'UID de `deploy` | `preparer-le-palier-vhp.sh` tire tout sur l'hôte, sans affichage |

### 7. Télésoin comme module SAD

**Retenu, en deux phases.**

**Phase A (vague 4).** Télésoin reste à `telesoin.vinaitsolution.com`, sur sa base, son API et son interface. Il se
branche à VHP de trois façons :

1. **Tuile.** La tuile `/sad/` du portail, qui suit la convention `/<module>/` de `MoiControleur.TuileModule`, est
   une redirection 302 de nginx vers `telesoin.vinaitsolution.com`.
2. **Identité.** Une fédération d'établissement vers le royaume `vhp`, par le client `vhp-sad-web` et le mécanisme
   de l'ADR-0025 et de l'ADR-0235 (`env:TELESOIN_OIDC_DEMO_VHP`). La session Keycloak du portail rend la connexion à
   Télésoin immédiate (SSO).
3. **Plateforme.** Un **adaptateur Télésoin** du contrat HTTP de la plateforme (`/api/v1/service/**`) :
   - **port** côté application : lire les activations du module pour un tenant, publier le manifeste ;
   - **adaptateur** côté infrastructure : `RestClient` avec un jeton client credentials `vhp-sad-api`, refus par
     défaut (fail-closed) et cache court.

   Le manifeste SAD est publié au démarrage (`PUT /api/v1/service/modules/SAD/manifeste`). L'accès est refusé si le
   module est inactif pour le tenant.

**Phase B (plus tard).** L'interface est servie sous `/<tenant>.demo.sante…/sad/` (base href), derrière le portail,
et l'adaptateur passe au `plateforme-client` officiel quand Télésoin sera passé à Java 25 et Spring Boot 4.

**Écarté pour l'instant : utiliser `plateforme-client` tel quel.** Il est compilé en `release 25`, que la JVM 21 de
`telesoin-api` ne charge pas, et il dépend de Spring Boot 4.1 alors que Télésoin est en 3.5.16. Migrer Télésoin vers
Java 25 et Spring Boot 4 serait une story à part entière.

**Écarts relevés (à couvrir par une story Télésoin) :**

| # | Écart | Nature |
|---|---|---|
| G-1 | Adaptateur du contrat plateforme (port, adaptateur, essais de contrat sur les JSON de `plateforme-contrat`), propriétés `TELESOIN_VHP_*` | Code |
| G-2 | Contenu du manifeste SAD (fonctionnalités `SAD.*`, permissions, sections d'administration) | Code et donnée |
| G-3 | Correspondance organisation `vhp` (portée `organization`) ↔ établissement Télésoin | Code ou paramétrage |
| G-4 | Parcours MFA avec `amr` dans le royaume `vhp` (Télésoin refuse un jeton sans `mfa`, ADR-0235), à reprendre de `telesoin-sq-cn` ; la console l'exige aussi (VHP-ADR-022) | Configuration Keycloak |
| G-5 | Redirection `/sad/` (phase A), puis base href `/sad/` (phase B) | Configuration, puis code |
| G-6 | Entrée `TELESOIN` absente de `vhp-deploiement/catalogue/modules.json` : la clé `SAD` existe et `vhp-sad-api: SAD` est déjà au manifeste de `plateforme-api`, donc on la réutilise | Aucun changement côté VHP |
| G-7 | Réseau : `telesoin-api` rejoint `vhp_partage` (surcharge `docker-compose.vague-4-telesoin.yml`) | Configuration |

## Conséquences

- **Ce qui ne tient pas.** La solution complète demande environ 8,3 Gio résidents de plus. Après la vague 0, on
  dispose d'environ 4,7 Gio utilisables (`03-budget-capacite.md`). Sans plus de mémoire, une partie est différée,
  selon le classement du budget.
- **Le portail n'a pas d'interface.** `vhp-front` ne livre que des bibliothèques. Tant qu'une SPA « portail »
  n'existe pas, le parcours de bout en bout passe par les points `/bff/**`.
- **Divergences avec Azure.** La démonstration diverge de la production sur quatre points : authentification SQL au
  lieu d'Entra, Kafka en clair au lieu d'Event Hubs avec OAUTHBEARER, secrets en fichiers au lieu de Key Vault,
  Mailpit au lieu d'un SMTP réel. Chacun est réglé par une variable ; aucun ne demande de code.
- **Garde-fous et retour arrière.** Les fichiers compose sont versionnés dans `telesoin/deploiement/ovh/vhp/`. Chaque
  vague a son propre retour arrière, et aucune n'emploie `rm` ni `prune`.
