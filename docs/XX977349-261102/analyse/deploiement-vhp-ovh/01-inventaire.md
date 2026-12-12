# 01 — Inventaire des composants (US-639)

Relevé le 2026-12-12, en lecture seule, dans les dépôts de `~/project/` : README, Dockerfile, POM,
`application*.yaml`, fichiers compose, `vhp-deploiement` (Helm, Flux, `dev/`, `catalogue/modules.json`) et
`~/project/docs/07-adr`. Les empreintes mémoire mesurées viennent de l'hôte OVH (`docker stats`, et le cgroup pour la
mémoire d'échange) ; les autres sont documentées, ce que la colonne indique.

Les tableaux ne donnent que des **noms** de secrets et de variables, jamais de valeur.

## 1. Socle commun des services VHP

Ce qui suit vaut pour `vhp-plateforme` et les six `vhp-*`.

**Construction et exécution**

- Java 25 (`maven.compiler.release` 25) et Spring Boot 4.1.3 ; groupId `ca.vinaitsolution.vhp.*` ; version
  `0.1.0-SNAPSHOT`.
- **Image d'API ou de BFF** : `FROM eclipse-temurin:25-jre`, qui copie `target/<x>-*-exec.jar`, avec `USER 10001`.
  `ENTRYPOINT java -XX:MaxRAMPercentage=75 -jar /app/<x>.jar`. Ports 8080 (HTTP) et 8081 (gestion,
  `/actuator/health/{liveness,readiness}`).
- **Image de migration** : `FROM liquibase/liquibase:5.0.4`, qui embarque `mssql-jdbc` et `azure-identity`, avec le
  changelog de l'API. Commande `update`. Variables `LIQUIBASE_COMMAND_URL`, `_USERNAME`, `_PASSWORD`,
  `_CHANGELOG_FILE`, `_DEFAULT_SCHEMA_NAME` et `LIQUIBASE_LIQUIBASE_SCHEMA_NAME`.
- **Ni Jib ni `build-image`.** Les jars `*-exec.jar` sont déjà construits localement dans chaque `target/`. Aucune
  image VHP n'existe localement ni sur l'hôte.
- **Résolution Maven.** Aucun `<repositories>` : GitHub Packages n'apparaît qu'en `distributionManagement`. Le socle
  (`vhp-socle-bom` 0.1.0-SNAPSHOT) et tous les produits sont déjà dans `~/.m2/repository/ca/vinaitsolution/vhp/`.

**Configuration**

- **Base** : SQL Server **seulement**. `mssql-jdbc` est le seul pilote d'exécution, et `vhp.persistance.sgbd` vaut
  `sqlserver`. Le socle connaît `oracle` et `postgresql`, mais avec des pilotes en portée de test. Les changelogs sont
  en T-SQL (21 fichiers sur 29).
- **Secrets** : configtree `${VHP_SECRETS_REPERTOIRE:/mnt/secrets}`, un fichier par propriété (le CSI Key Vault en
  Azure).
- **Variables communes** :
  - `SERVER_PORT`, `MANAGEMENT_SERVER_PORT`, `JAVA_TOOL_OPTIONS`, `VHP_MODULE`, `VHP_ROLE`,
    `VHP_SECRETS_REPERTOIRE` ;
  - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_JPA_PROPERTIES_HIBERNATE_DEFAULT_SCHEMA` ;
  - `VHP_SECURITE_EMETTEUR`, `VHP_SECURITE_AUDIENCE`, `VHP_SECURITE_DOMAINE` ;
  - `VHP_EVENEMENTS_SOURCE`, `VHP_EVENEMENTS_KAFKA_BOOTSTRAP_SERVERS`.
- **Client plateforme** : `VHP_PLATEFORME_CLIENT_URL` (HTTPS obligatoire hors boucle locale), client
  `vhp-<svc>-api`, secret `vhp.plateforme.client.jeton.secret`.
- **Événements** : `vhp-evenements` utilise `kafka-clients` en direct. Il n'est actif que si `VHP_EVENEMENTS_SOURCE`
  est fourni.

**Mémoire documentée par Helm** (`vhp-deploiement/helm`, `flux/apps/int`)

- `plateforme-api` : requête 1 Gio, limite 2 Gio.
- BFF : 512 Mio, limite 1 Gio.
- Services partagés : 768 Mio, limite 1 536 Mio.
- Migrations : 512 Mio, limite 1 Gio.

Ces valeurs sont celles d'AKS. Les limites retenues pour OVH sont dans `03-budget-capacite.md`.

## 2. Composants

### 2.1 Plateforme et identité

| Composant | Dépôt et image | Exécution | Dépendances | Variables et secrets propres (noms) | Port, nom public OVH | Mémoire |
|---|---|---|---|---|---|---|
| `plateforme-api` | `vhp-plateforme/plateforme-api`, `Dockerfile`, jar de 52 Mo | Java 25, Spring Boot 4.1 | SQL Server (schéma `VHP`), Keycloak `vhp` (audience `vhp-plateforme`), Kafka (dès la vague 3) | `spring.datasource.password` ; manifestes `vhp-<module>-api` → module (dont `vhp-sad-api: SAD`) | 8080/8081 ; interne ; relais TLS `plateforme-api.demo.sante.vinaitsolution.com` | Helm 1–2 Gio ; OVH 640 Mio |
| `plateforme-migration` | `vhp-plateforme/plateforme-migration`, Liquibase | Tâche ponctuelle | SQL Server, compte `VHP_MIGR_VHP` | `LIQUIBASE_COMMAND_PASSWORD` | — | 512 Mio pendant la migration |
| `portail-bff` | `vhp-plateforme/plateforme-bff`, `portail-bff.Dockerfile` (profil `portail`), jar de 42 Mo | Java 25, Spring Boot 4.1, fils virtuels | Keycloak (client `portail-bff`, **private_key_jwt**), Redis (sessions), plateforme-api, routes notifications, absences et audit | `VHP_BFF_MODULE`, `VHP_BFF_EMETTEUR`, `VHP_BFF_CLIENT_ID`, `VHP_BFF_API_CIBLE`, `VHP_BFF_ROUTES_*`, `SPRING_DATA_REDIS_HOST` ; fichiers `cle-privee-jwt`, `vhp.plateforme.client.jeton.secret`, `spring.data.redis.password` | `*.demo.sante.vinaitsolution.com` | Helm 512 Mio–1 Gio ; OVH 512 Mio |
| `console-bff` | même jar, `console-bff.Dockerfile` (profil `console`) | idem | Keycloak (client `console-bff`), Redis, plateforme-api | idem, sans client plateforme | `console.demo.sante.vinaitsolution.com` | OVH 512 Mio |
| `plateforme-client` | bibliothèque (`plateforme-client-0.1.0-SNAPSHOT.jar`) | **compilée en Java 25** | `spring-security-oauth2-client` | `vhp.plateforme.client.{url,delai,jeton.emetteur,jeton.client,jeton.secret}` | — | — |
| Vina Identity (Keycloak, royaume `vhp`) | En dev : `quay.io/keycloak/keycloak:26.3` sur SQL Server (schéma `IDENTITE`). Sur OVH : royaume dans `vinasign-keycloak` 26.3 (ADR-0241) | — | Base `vinasign-db` (PostgreSQL 16) | Administration : `KEYCLOAK_ADMIN`, `KEYCLOAK_ADMIN_MDP` (`.env.vinasign`) | `id.vinasign.vinaitsolution.com/realms/vhp` | 512 Mio mesurés pour 768 de limite ; à porter à 1 024 |
| `vhp-front` | Bibliothèques npm (`@vhp/jetons`, `ds`, `entete`, `acces`, `i18n`, `e2e`) et `demo/` sur serveur fictif | Node ≥ 22.12 | — | — | **Aucune SPA déployable** (bloquant B-03) | — |

### 2.2 Services partagés

Tous en Java 25 et Spring Boot 4.1, avec le socle commun ci-dessus. Les jars font 53 à 89 Mo.

| Service | Schéma et compte | Dépendances propres | Variables et secrets propres (noms) | Mémoire Helm ; OVH |
|---|---|---|---|---|
| `absences-api` + migration | `ABSENCES` / `VHP_APP_ABSENCES`, `VHP_MIGR_ABSENCES` | Kafka | `vhp.plateforme.client.jeton.secret` | 768 Mio–1,5 Gio ; 576 Mio |
| `audit-api` + migration | `AUDIT` | Kafka (consomme `vhp-audit`, `vhp-plateforme`, `vhp-absences`, `vhp-document`, `vhp-patient`, `vhp-integration`) | `VHP_AUDIT_CONCENTRATEURS` | idem |
| `document-api` + migration | `DOCUMENT` | **`azure-storage-blob`** (clé partagée acceptée, donc Azurite), antivirus clamd en clair sur 3310 | `VHP_DOCUMENT_STOCKAGE_POINT_ACCES`, `VHP_DOCUMENT_ANTIVIRUS_HOTE` ; fichiers `vhp.document.stockage.nom-compte`, `vhp.document.stockage.cle-compte` | idem |
| `document-antivirus` | — | `clamav/clamav:1.4_base`, signatures figées à la construction | — | 1,5–2 Gio ; OVH 1 Gio |
| `notification-api` + migration | `NOTIFICATION` | **SMTP** (587, STARTTLS exigé), vina-poussée, chiffrement | `SPRING_MAIL_HOST`, `SPRING_MAIL_USERNAME`, `VHP_NOTIFICATION_COURRIEL_DE`, `VHP_NOTIFICATION_POUSSEE_URL`, `VHP_CHIFFREMENT_REPERTOIRE_CLES` ; fichiers `spring.mail.password`, `cle-v1`, `version-courante` | 768 Mio–1,5 Gio ; 576 Mio |
| `integration-api` + migration | `INTEGRATION` | MLLP 2575 en TLS, `vhp-hl7`, chiffrement | `VHP_INTEGRATION_MLLP_PORT`, `VHP_CHIFFREMENT_REPERTOIRE_CLES` ; fichiers `mllp-certificat.pem`, `mllp-cle-privee.pem`, `mllp-autorites-clientes.pem`, `mllp-revocations.crl`, `cle-v1`, `version-courante` | idem |
| `patient-api` + migration | `PATIENT` | appelle integration-api, chiffrement | `VHP_PATIENT_INTEGRATION_URL`, `VHP_CHIFFREMENT_REPERTOIRE_CLES` | idem |

### 2.3 Modules santé

| Module | Dépôt, images, exécution | Dépendances | Variables et secrets (noms) | Nom public | Sur OVH aujourd'hui | Mémoire |
|---|---|---|---|---|---|---|
| **Télésoin (SAD)** | Ce dépôt : `telesoin-api` (Java 21, Spring Boot 3.5.16), `telesoin-ui` (Angular 21, nginx) | PostgreSQL 16 (`telesoin-base`), OpenBao, MinIO, LiveKit, ClamAV avec relais TLS, OSRM, VROOM, Nominatim ; fédération OIDC par établissement (Keycloak de VinaSign, ADR-0235) | `TELESOIN_BD_*`, `TELESOIN_CLES_OPENBAO_*`, `TELESOIN_DOCUMENTS_S3_*`, `TELESOIN_MEDIA_*`, `TELESOIN_OIDC_DEMO_*`, `TELESOIN_FEDERATION_RETOUR`, … (`telesoin-bootstrap/.../application.yml`) | `telesoin.vinaitsolution.com` | Oui (projet `telesoin`, 14 conteneurs) | api 671 Mio mesurés (limite 1 500) ; ensemble ≈ 1,9 Gio résidents |
| **GePS** | `urgences-sante` : backend Java 25 / Spring Boot 4.0.7, web React et nginx | SQLite (`/app/data`), JWT propre (`JWT_SECRET`), SMTP | `deploy/geps/env.geps.exemple` : `ADMIN_*`, `SUPERADMIN_*`, `JWT_SECRET`, `CORS_ORIGINS`, `PUBLIC_*_URL`, … | `geps.vinaitsolution.com` et 3 sous-noms | Oui (`vina-geps`, `~/projets/vina-geps/deploy/geps`) | backend 144 Mio + 199 échangés (limite 1 Gio) ; web 4 Mio |
| **PCI** | `vina-si-pinf` : api Java 25 / Spring Boot 4.1.3, web React 19, Keycloak 26.8.2 avec extensions | PostgreSQL 17, Keycloak (`pci-plateforme`, `pci-demo`) | `deploiement/ovh/docker-compose.yml` : `PCI_DB_*`, `PCI_CHIFFREMENT_*`, `PCI_JETON_*`, `PCI_OIDC_*`, `PCI_KEYCLOAK_*`, `PCI_DEMO_MDP_*`, … | `pci.vinaitsolution.com`, `demo.pci.vinaitsolution.com` | Oui (`pci-dev`, `~/pci-dev`) | api 288 + 249 ; oidc 391 + 194 ; postgres 56 ; web 4 |
| **VinaMedic** | `VinaMedic` : backend Java 25 / Spring Boot 4.1.3, frontend React et nginx | PostgreSQL 17, Keycloak 26.8.2 (`vinamedic-demo`, `/oidc`) | `VINAMEDIC_DB_URL`, `VINAMEDIC_OIDC_EMETTEURS/CLES/AMONT`, `VINAMEDIC_PROFILS`, `VINAMEDIC_CSP_CONNEXION`, `VINAMEDIC_INTEGRATION_MLLP_*` | Aucun (DNS absent) | **Non** ; aucun palier OVH (bloquant B-07) | Documentée : aucune ; estimée à 900 Mio avec son Keycloak |
| **Transport santé** | `vina-transport-sante` : backend Java 21 / Spring Boot 3.2, frontend React et nginx | PostgreSQL 16, émetteur Entra (`APP_AUTH_ENTRA_ISSUER_URI`) | `APP_JWT_SECRET`, `APP_CRYPTO_KEY`, `APP_DOMAIN`, `APP_CORS_ALLOWED_ORIGINS`, `APP_AUTH_*`, `SPRING_DATASOURCE_*` | **`sante.vinaitsolution.com`** (vérifié : titre « VINA Santé — Transport des usagers ») | Oui (`vina-sante`, `~/vina-sante`) | backend 294 + 214 ; postgres 25 ; web 3 |

### 2.4 Bancs, passerelles et vitrine

| Composant | Dépôt, image, exécution | Dépendances | Variables et secrets (noms) | Ports | Sur OVH | Mémoire |
|---|---|---|---|---|---|---|
| `vina-index-patient` | Dockerfile multi-étapes ; Java 21, Spring Boot 3.5.16 | PostgreSQL | `VIP_BD_URL`, `VIP_BD_UTILISATEUR`, `VIP_BD_MOT_DE_PASSE`, `VIP_CONTEXTES`, `VIP_JETON_ADMINISTRATION`, `VIP_MLLP_*` | 8080, 2575 | Non | estimée à 320 Mio |
| `vina-poussee` | idem (Java 21, Spring Boot 3.5) | PostgreSQL | `VINA_POUSSEE_BD_URL`, `_UTILISATEUR`, `_MOT_DE_PASSE`, `VINA_POUSSEE_BANC_JETON`, `VINA_POUSSEE_ENVOIS_REELS`, `VINA_POUSSEE_SECRETS` | 8080 | Non | estimée à 300 Mio |
| `vina-banc-hl7` | idem (Java 21) | aucune base | `VBH_JETON_API`, `VBH_PORT_*`, `VBH_SFTP_*`, `VBH_TLS_*` | 8080, 2575, 2222 | Non. Il existe `~/telesoin/docker-compose.banc-hl7.yml`, qui ouvre le flux de Télésoin et ne lance pas le banc | estimée à 300 Mio |
| `vina-banc-objets` | Python 3.12, outil en ligne de commande (`CMD catalogue`) | — | — | aucun | Non | à la demande (128 Mio) |
| `vhp-vitrine` | Site statique, `nginx-unprivileged:1.29` | — | — | 8080 | **Non servie** : `sante.vinaitsolution.com` sert Transport santé (bloquant B-10) | 8 Mio |
| **VinaSign** | `vinasign` : serveur Java 21 / Spring Boot 4.2 ; Keycloak 26.3 ; trois interfaces | PostgreSQL 16, Azurite, Gotenberg, Mailpit, ClamAV | `deploy/ovh/env.vinasign.exemple` | `vinasign.`, `id.vinasign.`, `signer.vinasign.`, `courriel.vinasign.` | Oui (`vinasign`, 11 conteneurs) | ≈ 850 Mio résidents |

## 3. Intégration avec VHP, telle qu'elle est aujourd'hui

- **Aucun module produit n'utilise `plateforme-client`.** Ni Télésoin, ni PCI, ni GePS, ni VinaMedic, ni Transport
  santé. Le royaume de développement prévoit `pci-api` et `pci-bff`, mais PCI ne s'y connecte pas.
- **Catalogue `vhp-deploiement/catalogue/modules.json`.**
  - Clés : `VHP`, `IDENTITE`, `ABSENCES`, `AUDIT`, `DOCUMENT`, `NOTIFICATION`, `PATIENT`, `INTEGRATION`, `PCI`,
    `GEPS`, `SAD`, `SIGN`, `SIGN_CONFIANCE`, `BRAN`, `MED`, `RAPPORT`.
  - Il n'y a pas d'URL : la tuile suit la convention `/<module>/`.
  - **SAD existe déjà** : schéma, comptes `VHP_APP_SAD` et `VHP_MIGR_SAD`, et manifeste `vhp-sad-api: SAD`.
- **Contrat de service** (`plateforme-contrat/CheminsService`), sous `/api/v1/service` :
  - `locataires/resolution`, `locataires/actifs`, `locataires/{id}/sel` ;
  - `locataires/{id}/modules/{module}` (activations) ;
  - `locataires/{id}/utilisateurs/{utilisateur}/contexte` ;
  - `modules/{module}/manifeste` (PUT) ;
  - `locataires/{id}/modules/{module}/parametres` et `locataires/{id}/referentiels/{type}`.
- **Écarts du royaume de développement** relevés pour OVH, et corrigés dans `keycloak/vhp-realm-ovh.json` :
  - il manquait les comptes de service `vhp-<svc>-api` et `vhp-portail-bff`, et les audiences `document`, `patient`,
    `integration` et `sad` ;
  - les BFF s'authentifiaient par secret alors que le code exige private_key_jwt.
