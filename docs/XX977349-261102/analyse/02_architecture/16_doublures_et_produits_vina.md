# 16. Doublures des dépendances externes et produits VINA proposés

> Établi le 2026-11-27, **analyse seulement** : aucun projet n'est créé dans `~/project/`, aucune construction ni aucun
> essai n'a été lancé. Ce document est une **proposition à valider** par la direction de Vina IT Solution. Aucune
> décision d'architecture n'y est prise : pas d'ADR (le numéro ADR-0150 reste réservé à la décision qui suivra).
>
> **Demande** : « les applications mockées (dépendances) : si on connaît les fonctionnalités attendues, les mettre en
> place pour avoir un nouveau produit ». **Règle de marque** : chaque doublure à fonctionnalités connues devient un
> produit générique **sous la marque VINA**, qui parle le **même protocole**, et n'imite **jamais** le nom, la marque ni
> l'apparence d'un système gouvernemental ou tiers réel (I-CLSC, DSQ, index patient régional, Expo, Keycloak, etc.).
>
> **Méthode** : graphe gitnexus du dépôt (commit `349cf1d`), recherche des fichiers `*Simul*`, `*Doublure*`,
> `BacASable*`, faux serveurs (`HttpServer.create`, `ServerSocket`, SSHD embarqué), conteneurs Testcontainers,
> `docker-compose` (profils), `telesoin/bac-a-sable/`, `telesoin/simulateur-objets/`, API simulées de l'interface et de
> l'application mobile; puis lecture des ADR qui fixent les fonctionnalités attendues et des essais de contrat. Le
> registre des dépendances est [`../dependances-externes-pour-finaliser.md`](../dependances-externes-pour-finaliser.md).

> **Révisé le 2026-12-14 (US-651, ADR-0266)** : l'inventaire courant, tiré du code et vérifié par un essai
> d'architecture, est au [§ 8](#8-inventaire-révisé--2026-12-14-us-651--chaque-dépendance-externe-sa-doublure-et-son-contrat);
> les § 1 à 7 restent l'analyse du 2026-11-27 et les évaluations qui l'ont suivie.

Documents liés : [`05_securite_donnees_interoperabilite.md`](05_securite_donnees_interoperabilite.md),
[`15_hebergement_de_production_azure.md`](15_hebergement_de_production_azure.md),
[`../05_gouvernance/10_gouvernance_raci_tiers_et_composantes.md`](../05_gouvernance/10_gouvernance_raci_tiers_et_composantes.md) § 3 (tiers).

---

## 1. Classes retenues

| Classe | Sens | Suite proposée |
|---|---|---|
| **(a)** | Un logiciel libre auto-hébergeable remplit déjà le rôle et parle le protocole | Mise en place (bac à sable, puis exploitation); **pas** de nouveau produit |
| **(b)** | Produit de Vina IT Solution existant | Correctifs et enrichissements dans ce produit (VinaSign) |
| **(c)** | Fonctionnalités suffisamment connues (contrat public, profil normalisé, ADR et essais) et valeur d'un produit | **Candidat à un produit `vina-…`** (§ 4) |
| **(d)** | Format ou comportement propre à l'organisme, ou inconnu | Reste doublure ⛔ jusqu'à la spécification de l'organisme |
| **(h)** | Hors classement : la doublure imite **Télésoin lui-même** ou le système d'exploitation de l'appareil, pas un tiers | Reste outil d'essai; aucune suite |

## 2. Inventaire des doublures de systèmes externes

Chemins relatifs à `telesoin/telesoin-api/` sauf mention. `inf` = `telesoin-infrastructure/src/test/java/…/infrastructure`,
`app` = `telesoin-application/src/test/java/…/application`.

### 2.1 Classe (a) — couvert par un logiciel libre (15)

| # | Doublure | Système réel imité | Protocole / format | Fonctionnalités attendues (source) | Inconnu | Logiciel libre |
|---|---|---|---|---|---|---|
| A1 | `inf/securite/FournisseurOidcSimule` | Fournisseur d'identités de l'établissement (Entra ID ou autre) | OIDC code + PKCE, découverte, JWKS, RS256 | Découverte, jetons d'identité signés, PKCE vérifié, rotation des clés, refus (émetteur, audience, expiration, nonce) — ADR-0025 | IdP réel, attributs approuvés (QR-29) | Keycloak (déjà au bac à sable, profil `emetteur`) |
| A2 | `inf/securite/externe/EmetteurDeJetonsDEssai`, `bac-a-sable/keycloak/telesoin-bac-a-sable-realm.json` | Émetteur OAuth2 de l'organisme (système à système) | OAuth2 `client_credentials`, JWT RS256, RFC 8705 optionnel | Jetons courts, audience, scopes, révocation — ADR-0096, E-05 | Émetteur de l'organisme, mTLS (E-13) | Keycloak |
| A3 | `app/doubles/AnalyseurDeFichiersSimule`, `FichierDEssaiEicar` | Antivirus de l'organisme (port `AnalyseurDeFichiers`) | Port du domaine, contrat `ContratDeLAnalyseurDeFichiers` | EICAR détecté, sain, « non analysé » — ADR-0094 | Produit retenu par l'organisme (D-11) | ClamAV |
| A4 | `inf/antivirus/ClamdSimule` | `clamd` | TCP `INSTREAM`, morceaux préfixés de leur longueur | Réponse, silence, coupure, réponse trop longue — ADR-0094 | — | ClamAV (`clamav/clamav:1.4`, déjà éprouvé) |
| A5 | `inf/route/SimulateurNominatim` | Géocodeur | HTTP `GET /search?q=` JSON Nominatim | Adresse → lat/lon, seule l'adresse sort — ADR-0062 | Hébergement canadien (E-11) | Nominatim ou Photon |
| A6 | `bac-a-sable/docker-compose.yml` (`itineraires`, `optimiseur`), tuiles PMTiles | Service cartographique | OSRM HTTP, VROOM JSON, PMTiles en plages HTTP | Matrices, tracés, optimisation, fond de carte — ADR-0062, 0097, 0104 | Extrait régional complet | OSRM, VROOM, PMTiles (déjà en place) |
| A7 | `bac-a-sable` `coffre` (Lowkey Vault), `app/doubles/ServiceDeClesEnMemoire` | Azure Key Vault | API REST Key Vault | Clés par établissement, enveloppe, versions, purge — ADR-0060, 0101 | Abonnement (E-12) | Lowkey Vault (émulateur); production : Azure Key Vault |
| A8 | `bac-a-sable` `stockage`, `BacASableAzurite`, `app/doubles/EntrepotDeDocumentsEnMemoire` | Azure Blob Storage | API Blob | Contenus chiffrés des pièces — ADR-0061 | Abonnement | Azurite; production : Azure Blob |
| A9 | MinIO (profil `sauvegarde`), `inf/journal/CoffreDesAncragesS3Test`, `JournalChaineEnMemoire` | Stockage objet immuable (témoins du journal, sauvegardes) | S3 + verrou d'objet COMPLIANCE | Témoins en ajout seul, rétention — ADR-0107, 0115, 0134 | Copie immuable Azure (E-10) | MinIO |
| A10 | `inf/ServeurAnthropicLocal` | API Messages d'un fournisseur d'IA distant | HTTP `POST /v1/messages` | Rédaction d'aide, assistant, guide — ADR-0016, 0027 | Fournisseur retenu (aucun par défaut) | Moteur local au protocole ouvert (`AssistantOuvert` → Ollama, vLLM). Imiter l'API d'un tiers n'a pas de valeur de produit |
| A11 | Profil `supervision` (Prometheus, Alertmanager, Grafana) | Supervision de production | Prometheus, webhook Alertmanager | Règles d'alerte, registre des incidents — ADR-0100 | Supervision Azure, astreinte (E-15) | Prometheus, Alertmanager, Grafana |
| A12 | Metabase (ADR-0139) | Outil de BI de l'organisme (Power BI) | PostgreSQL en lecture, OData v4 | Création autonome de rapports — ADR-0098, 0139 | Outil de l'organisme (D-08) | Metabase |
| A13 | `PasserelleJournalSeul` (repli, aucun envoi) | Relais SMTP de l'établissement | SMTP | Invitations, notifications sans contenu clinique — ADR-0059 | Relais réel | Mailpit pour le bac à sable (aucune doublure SMTP aujourd'hui : à ajouter) |
| A14 | Serveur SFTP embarqué (Apache MINA SSHD) dans `DepotDeFichiersSftpTest`, `SourceDeFichiersSftpTest`, `TransmissionICLSCSurPostgresTest` | Serveur de dépôt de fichiers | SFTP, empreinte de clé d'hôte, dépôt atomique | Dépôt, lecture, classement — ADR-0064, 0112 | Serveur, compte, clé (E-01) | OpenSSH `sftp-server` |
| A15 | `app/doubles/IdentiteNumeriqueEnMemoire`; `bac-a-sable/keycloak-entra/citoyen-simule-realm.json`; `deploiement/ovh/keycloak/royaumes/telesoin-citoyen.json` (ajout du 2026-12-14, US-649, US-651) | Service québécois d'identité numérique (SQIN), public citoyen | OIDC code + PKCE S256, `acr` porteur du niveau de garantie | Activation par l'invitation puis liaison `iss` + `sub`, garantie tenant lieu de second facteur, refus non liée / insuffisante / déjà liée — ADR-0264 | Entente MCN, protocole, attributs et valeurs d'`acr` réels (⛔) | Keycloak, royaume « citoyen » à marque VINA affiché « SIMULATION » |

### 2.2 Classe (b) — produit existant : VinaSign (2)

| # | Doublure | Protocole | Fonctionnalités attendues | Suite |
|---|---|---|---|---|
| B1 | `inf/signature/vinasign/SimulateurVinaSign`, `app/doubles/SignatureElectroniqueDEssai`, `SignaturePersonnelleDEssai` | OAuth2 assertion JWT RS256, API v1 (`/api/v1/empreintes/signature`, `/verifications`, `/envelopes`) | Sceau d'empreinte CAdES horodaté, signature personnelle attestée (`amr`, `auth_time`) — ADR-0093, 0126 | Reste doublure pour les pannes non provocables sur le vrai serveur |
| B2 | `inf/signature/vinasign/BacASableVinaSign` | Le **vrai** VinaSign en conteneurs | Idem | Correctifs dans `~/project/VinaSign-correctifs-telesoin` (signer une enveloppe « empreinte » à l'écran, signataire « sur place » — D-04, D-06) |

### 2.3 Classe (c) — candidats à un produit VINA (6)

| # | Doublure | Système réel imité | Protocole / format | Fonctionnalités attendues (source) | Inconnu | Produit proposé |
|---|---|---|---|---|---|---|
| C1 | `inf/notification/SimulateurExpoPush` (+ `~/project/urgences-sante/bac-a-sable/poussee`, même contrat, en Node) | Passerelle de notifications poussées (service public d'Expo, puis APNs et FCM) | HTTP JSON `POST /--/api/v2/push/send`, `POST /--/api/v2/push/getReceipts` | Tickets par message dans l'ordre, `DeviceNotRegistered`, `MessageRateExceeded`, 400/429/5xx, reçus 1 à 1000, `InvalidCredentials` — ADR-0095, 0109 | Identifiants APNs/FCM de l'organisme (E-16), essai sur appareil réel (E-21) | **`vina-poussee`** |
| C2 | `telesoin/simulateur-objets/` (Python, autonome; retiré le 2026-12-04 au profit de `vina-banc-objets`) et `SimulateurDAppareil` (domaine, code de production servant au diagnostic) | Objets connectés au domicile et leur passerelle | BLE GATT IEEE-11073 (`0x2A5E`, `0x2A9D`, `0x2A1C`, `0x2A35`, `0x2A18`), Cayenne LPP (LoRaWAN), Zigbee IAS Zone `0x0500`, JSON de fabricant, `POST /api/objets-connectes/trames` | Appairage, trames réelles, scénarios (stable, dégradation, amélioration), graine reproductible, sortie en erreur si une trame est refusée — `simulateur-objets/README.md` | Appareils et passerelles réellement retenus par l'organisme | **`vina-banc-objets`** |
| C3 | `app/doubles/IndexPatientSimule`, index MLLP simulé dans `IndexPatientSurPostgresTest`, émetteur ADT du flux « index-patient » | Index patient maître (régional) | HL7 v2 sur MLLP/TLS : PDQ `QBP^Q22` / `RSP^K22`; ADT A28, A31, A04, A08, A40, A24, A37, A47 | Recherche par NAM (autorité RAMQ), identifiant, nom, date de naissance; RCP 20 réponses; `QAK` `OK`/`NF`; refus `AE`; fusion, lien, déliaison annoncés — ADR-0065, 0111 | Protocole réel de l'index régional, autorité de l'identifiant, règles d'appariement (E-02) | **`vina-index-patient`** |
| C4 | Récepteur MLLP simulé (`EcouteurMllp` à l'écoute) dans `VersementAuDciSurPostgresTest`, `EmetteurHl7` lambda dans `TransmettreAuDciTest` | Dossier clinique informatisé (DCI) qui reçoit les notes | HL7 v2 `MDM^T02` / `T10` sur MLLP/TLS, accusé AA/AE/AR | Une note, un message; rectification T10; refus expliqué (ERR-8) — ADR-0066 | Point d'entrée du DCI de l'organisme, types de documents (E-04) | **`vina-dossier-clinique`** (récepteur) et **`vina-banc-hl7`** (essais) |
| C5 | Serveur FHIR local dans `inf/dossierclinique/AnnuaireFhirDossierCliniqueTest`; **annuaire de démonstration dans le code de production** (`AnnuaireFhirDossierClinique.BUNDLE_DEMONSTRATION`) | Annuaire d'identités du DCI | FHIR R4 `GET /Patient?name=`, `?identifier=` (type `JHN`), `Bundle` `searchset` | Recherche et rapatriement d'identité, résultats bornés, panne tolérée — ADR-0066 | Base FHIR réelle | **`vina-dossier-clinique`** |
| C6 | Émetteur MLLP des essais `InterfacesHl7SurPostgresTest`, `TransfertEtCongeSurPostgresTest`, scénarios BDD `changements-de-situation.feature`, `annulation-de-situation.feature`, `transfert-et-conge-temporaire.feature` | Systèmes ADT des centres hospitaliers et registre des décès | HL7 v2.3+ ADT A01, A02, A03, A04, A08, A21, A22, A31, A11, A12, A13, A52, A53 sur MLLP/TLS | Hospitalisation, hébergement, décès, retour, transfert, congé temporaire et retour, annulations — ADR-0063, ADR-0232 | **Codes réels** des systèmes sources (PV1-18, PV1-36, MSH-3, CX-4) : propres à l'organisme (E-03) | **`vina-banc-hl7`** (le protocole est connu; les jeux de codes restent des paramètres, ⛔ tant qu'ils ne sont pas fournis) |

### 2.4 Classe (d) — propre à l'organisme ou inconnu : reste doublure ⛔ (3)

| # | Doublure | Système réel | Format | Pourquoi aucun produit |
|---|---|---|---|---|
| D1 | `app/doubles/ReceptionICLSCEnMemoire` (`Depot`, `Faits`, `lot(…)`) | I-CLSC, sens entrant | **TSI1**, format d'hypothèse de Télésoin, déposé en SFTP | Format, transport et nomenclature réels inconnus (cadre normatif 22-855-01W, QR-24, E-01). Un simulateur « d'I-CLSC » imiterait un système gouvernemental : proscrit |
| D2 | `DepotDeFichiers` d'essai dans `TransmettreAICLSCTest` | I-CLSC, sens sortant | TSI1 sur SFTP | Idem |
| D3 | `app/doubles/FormatsEnMemoire`, scénarios `EtapesDuFormatDesFactures` | Factures des prestataires | TFP1 et formats configurés (ADR-0067, 0110) | Formats propres à chaque prestataire (E-06); le format est déjà configurable sans développement |

### 2.5 Classe (h) — hors classement (imitent Télésoin ou l'appareil)

| Groupe | Fichiers | Ce qu'ils imitent |
|---|---|---|
| H1 | `telesoin-ui/e2e/librairie/api-simulee.ts` et 38 autres `*-simule*.ts` (39) | L'API de Télésoin, pour les essais Playwright |
| H2 | `telesoin-mobile/outils/api-de-demonstration.mjs`, `.maestro/donnees/demonstration.json` | L'API de Télésoin, pour la démonstration native (ADR-0132) |
| H3 | `telesoin-mobile/src/intervenant/essais/doublures.ts` | Trousseau et stockage du système d'exploitation mobile |
| H4 | `app/doubles/*EnMemoire`, `*DEssai` (une cinquantaine) | Les dépôts de Télésoin (persistance), sous les mêmes suites de contrat |

### 2.6 Bilan

| Classe | Nombre |
|---|---:|
| (a) logiciel libre | 14 |
| (b) VinaSign | 2 |
| (c) candidats VINA | 6 (→ 5 produits) |
| (d) organisme ou inconnu | 3 |
| **Total des doublures de systèmes externes** | **25** |
| (h) hors classement | 4 groupes, environ 90 fichiers |

---

## 3. Principes communs aux produits proposés

- **Nom et apparence** : préfixe `vina-`, charte VINA. Aucun produit ne reprend le nom, le logo, les couleurs, les
  libellés d'écran ni la désignation d'un système réel. Le protocole est nommé par sa norme ou son contrat public
  (« compatible avec le contrat HTTP public d'Expo Push », « profil IHE PDQ »), jamais par la marque du produit imité.
  Chaque produit affiche dans son interface et ses réponses qu'il est un produit VINA (par exemple `MSH-3 = VINA-IPM`,
  en-tête `Server: vina-poussee`), pour qu'une identité ou un document de démonstration ne soit jamais pris pour une
  donnée du réseau.
- **Pile** : Java 21, Spring Boot 3.5, architecture hexagonale découpée par contexte métier, PostgreSQL 16, Liquibase,
  Testcontainers, JaCoCo (≥ 96 % agrégé et par classe), PIT (MSI ≥ 80 %), ArchUnit, comme Télésoin; interface Angular
  quand une console est utile, contrôlée par axe-core (SGQRI 008 3.0, WCAG 2.2 AA) aux quatre largeurs de référence.
  Exception justifiée : `vina-banc-objets` reste en Python (voir § 4.2).
- **Deux modes** : *production* (le service réel) et *banc* (comportements réglables : refus, silence, réponse
  tronquée, débit dépassé), pour que le produit remplace aussi les doublures d'essai qui provoquent les pannes.
- **Preuve d'acceptation** : les essais de contrat **déjà écrits dans Télésoin**, pointés vers le produit par la seule
  configuration (aucune ligne de Télésoin modifiée). C'est la condition de substitution de Liskov à l'échelle d'un
  système.
- **Données** : aucune donnée de santé réelle dans les bancs; identités fictives avec NAM valides au chiffre de
  contrôle, marquées comme fictives.

## 4. Produits proposés

### 4.1 `vina-poussee` — passerelle de notifications mobiles

| Rubrique | Contenu |
|---|---|
| Remplace | C1 (`SimulateurExpoPush`) et le bac à sable `poussee` de VINA GePS |
| MVP | `POST /--/api/v2/push/send` et `POST /--/api/v2/push/getReceipts` au contrat public (tableau ou message seul, 100 messages par requête, 4 096 octets, tickets ordonnés, erreurs `DeviceNotRegistered`, `MessageTooBig`, `MessageRateExceeded`, `InvalidCredentials`, 400 `VALIDATION_ERROR`, jeton d'accès optionnel); livraison **directe** à APNs (HTTP/2, jeton `.p8`) et FCM HTTP v1; reçus tenus en base; mode banc (téléphones simulés, statuts imposés, reçus retenus) |
| Protocoles | HTTP/JSON (contrat Expo Push public), APNs HTTP/2, FCM HTTP v1 |
| Pile | Java 21 / Spring Boot, client HTTP/2 du JDK, PostgreSQL (tickets, reçus, jetons d'appareils par application cliente) |
| Dépendances | Comptes Apple Developer et Firebase **de chaque client**; l'application mobile doit enregistrer le **jeton natif** (`getDevicePushTokenAsync`) et non le jeton Expo, qu'une passerelle tierce ne sait pas résoudre |
| Effort | **S** (contrat et cas d'erreur déjà spécifiés deux fois : Java dans Télésoin, Node dans GePS) à **M** avec APNs/FCM réels |
| Valeur Télésoin | Lève E-16 sans confier les identifiants à un tiers américain; données de livraison au Canada |
| Valeur hors Télésoin | VINA GePS (alertes critiques, critère 18), VINA Transport et `bus-ecole`, toute application mobile VINA |
| Risques | Marque : ne jamais se présenter comme Expo; compatibilité de protocole seulement. Alerte critique iOS : droit Apple accordé au cas par cas. Alternative libre : **Gorush** (APNs/FCM, licence MIT) avec son propre protocole — un adaptateur Télésoin derrière `CanalDeNotification` suffirait; `vina-poussee` ne se justifie que par la compatibilité de contrat et les reçus |
| Preuve d'acceptation | `CanalExpoPushTest`, `RecusExpoPushTest`, `NotificationsSurPostgresTest`, suites `ContratDuCanalDeNotification` et `ContratDeLaPasserelleDesRecus`, BDD `veille-et-recus-de-livraison.feature`, avec `TELESOIN_NOTIFICATIONS_EXPO_ADRESSE` pointée vers `vina-poussee`; scénarios de `SimulateurExpoPushTest` rejoués contre lui |
| **Branché (2026-12-04)** | Image `vina-poussee:0.1.0` (`~/project/vina-poussee`), surcharge `docker-compose.poussee.yml` (mode banc, aucune base, aucun envoi réel; `TELESOIN_NOTIFICATIONS_EXPO_ADRESSE=http://poussee:8080`). Preuve : `CanalExpoPushSurVinaPousseeTest` (infrastructure) — `CanalExpoPush` de Télésoin contre l'image, les **deux contrats de port** (`ContratDuCanalDeNotification`, `ContratDeLaPasserelleDesRecus`) et le jeton périmé retiré : 9/9; minimisation vérifiée sur les requêtes relues au banc. Reste : envois réels APNs/FCM (⛔ VPO-ADR-014, comptes Apple et Firebase), jeton natif côté mobile |

### 4.2 `vina-banc-objets` — banc d'objets connectés

| Rubrique | Contenu |
|---|---|
| Remplace | C2 (`telesoin/simulateur-objets`), sorti du dépôt Télésoin et rendu indépendant de lui |
| MVP | Catalogue d'appareils (oxymètre, balance, thermomètre, tensiomètre, glucomètre, mouvement, chute, pilulier, bouton) encodés aux formats réels; scénarios (stable, dégradation, amélioration) et graine reproductible; **cibles enfichables** : API Télésoin (`/api/objets-connectes/trames`), HTTP générique, MQTT; sortie en erreur si une trame est refusée (CI); console web de démonstration (choisir un usager fictif, lancer un scénario, voir les trames) |
| Protocoles | BLE GATT (IEEE-11073 SFLOAT/FLOAT), Cayenne LPP, Zigbee IAS Zone, JSON de fabricant, HTTPS, MQTT |
| Pile | **Python 3.11, bibliothèque standard** pour le moteur : c'est volontairement un autre langage que le décodeur Java, pour qu'un encodeur et un décodeur ne partagent pas la même erreur (motif consigné dans le README actuel). Console : Angular. Porte de qualité : `coverage` ≥ 96 %, `mutmut` |
| Dépendances | Aucune externe; spécifications publiques des profils Bluetooth et de Cayenne LPP |
| Effort | **S** (643 lignes existantes, déjà autonomes) |
| Valeur Télésoin | Démonstration sans matériel, essai du connecteur avant réception des appareils, diagnostic d'un domicile silencieux |
| Valeur hors Télésoin | Tout produit qui reçoit des mesures (télésurveillance, VinaMedic s'il reçoit des signes vitaux), formation des équipes de soutien |
| Risques | Ne pas nommer de marque d'appareil réel; les profils GATT sont normalisés, les JSON de fabricant restent génériques. Un banc ne certifie pas un appareil réel |
| Preuve d'acceptation | `SimulationAllerRetourTest`, `AppairageEtFicheTest`, `InvariantesDesObjetsConnectesTest` côté Télésoin, et une exécution `--tout --cycles` contre la pile Docker sans trame refusée |
| **Branché (2026-12-04)** | Image `vina-banc-objets:0.1.1` (`~/project/vina-banc-objets`), surcharge `docker-compose.banc-objets.yml` (exécution unique, profil `banc-objets`). Preuve : `ObjetsConnectesSurVinaBancObjetsTest` (bootstrap, PostgreSQL) — le produit ouvre une session sur Télésoin démarré et confronte, pour tout le catalogue et huit cycles, chaque valeur du **décodeur de production** à la valeur émise; trames tronquées toutes refusées; identifiants refusés → sortie 3 : 3/3. **Défaut relevé et corrigé** : le poids (`0x2A9D`) était arrondi au centième — une pesée sur deux majorée de 5 g (77,925 → 77,93); il est désormais lu au gramme (`DecodeurGattBinaire`, colonne `numeric(12, 3)`). **Retiré (2026-12-04)** : `telesoin/simulateur-objets/` est supprimé du dépôt; les scénarios de bout en bout `pile-reelle/objets-connectes-catalogue.spec.ts` et `demonstration/04-objets-connectes.spec.ts` lancent l'image du produit (`e2e/pile-reelle/banc-objets.ts`, cible `telesoin`, compte du magasin), et se déclarent sautés si elle est absente. **Défaut du produit relevé et corrigé (0.1.1, constat 7)** : la pile pose son témoin de session `Secure`; joint en HTTP, le banc 0.1.0 ne le renvoyait pas (appairage et trames en 401) — option `--temoins-securises-sur-http`, employée par la surcharge et les scénarios |

### 4.3 `vina-banc-hl7` — banc d'interfaces HL7 v2 et de dépôt de fichiers

| Rubrique | Contenu |
|---|---|
| Remplace | C6 (émetteur ADT des essais), le récepteur MLLP simulé de C4 dans les démonstrations, et sert de point SFTP de démonstration |
| MVP | **Émetteur** de scénarios ADT (A01, A03, A04, A08, A11, A13, A28, A31, A24, A37, A40, A47) et MDM sur MLLP/TLS, avec **jeux de codes paramétrables** (PV1-18, PV1-36, MSH-3, CX-4) — aucun jeu « réel » livré; **récepteur** à accusé réglable (AA, AE, AR avec ERR, silence, connexion coupée, accusé tronqué, réponse trop longue); journal des messages échangés; console (rejouer, comparer, exporter) |
| Protocoles | HL7 v2.3 à 2.9 (ER7), MLLP, MLLP/TLS 1.3, SFTP |
| Pile | Java 21 / Spring Boot; analyse ER7 reprise du domaine `interfacage` de Télésoin (sans dépendance), Apache MINA SSHD |
| Dépendances | Aucune externe |
| Effort | **S à M** |
| Valeur Télésoin | Démonstration des critères 5.4, 19.3 à 19.6, 19.10, 19.12 sur une vraie connexion réseau; recette chez l'organisme avant l'arrivée des systèmes sources |
| Valeur hors Télésoin | VinaMedic (admissions, pharmacie, microbiologie), VINA Santé Transport (ADT), toute intégration santé VINA |
| Risques | Faible : protocole normalisé, aucun système réel imité. Alternative libre : **Open Integration Engine** ou BridgeLink (fourches de Mirth Connect 4.5.2, dernière version libre; NextGen a rendu Mirth Connect propriétaire à la 4.6) — capables d'émettre et de recevoir, mais lourds pour un banc, et à surveiller quant à leur maintenance |
| Preuve d'acceptation | `InterfacesHl7SurPostgresTest`, `VersementAuDciSurPostgresTest`, `EmetteurMllpTest`, `EcouteurMllpTest`, BDD `changements-de-situation.feature`, `annulation-de-situation.feature`, `versement-au-dci.feature`, avec le banc comme pair réseau |

### 4.4 `vina-index-patient` — index patient maître

| Rubrique | Contenu |
|---|---|
| Remplace | C3 (`IndexPatientSimule`, index MLLP simulé) |
| MVP | Registre de personnes (identifiant attribué par l'index, NAM sous autorité configurable, nom, date de naissance, sexe); **PDQ HL7 v2** `QBP^Q22` → `RSP^K22` (QPD `@PID.3.1`, `@PID.3.4`, `@PID.5.1.1`, `@PID.5.2`, `@PID.7.1`, RCP); **abonnés** à qui il pousse A28, A31, A40, A24, A37, A47 sur MLLP/TLS avec reprise jusqu'à l'accusé; fusion et lien décidés par une personne, annulables, en ajout seul; journal des interrogations; console; mode banc (vide, refus, muet, bavard) |
| Après le MVP | FHIR R4 **PDQm** et **PIXm**, `Patient/$match` (appariement déterministe puis probabiliste) |
| Protocoles | HL7 v2 (profil IHE PDQ, PIX), MLLP/TLS; FHIR R4 ensuite |
| Pile | Java 21 / Spring Boot hexagonal, PostgreSQL (RLS par client), réutilisation de l'analyse ER7 de `vina-banc-hl7` |
| Dépendances | `vina-banc-hl7` (bibliothèque ER7 commune) |
| Effort | **M** (MVP v2), **L** avec FHIR et appariement probabiliste |
| Valeur Télésoin | Lève la démonstration de 3.1, 19.7, 19.9 sur un index réel au sens du protocole; prête à servir un client qui n'a pas d'index |
| Valeur hors Télésoin | Produits VINA multi-établissements (identités partagées entre VinaMedic, Transport, GePS), petits réseaux sans index |
| Risques | **Confusion avec l'index régional** : nommer, afficher et identifier (`MSH-3 = VINA-IPM`) le produit comme VINA, jamais comme l'index du réseau; un index de production porte des renseignements de santé (Loi 25, R-22.1) : hébergement au Canada, EFVP, journalisation. **Alternative libre à évaluer d'abord** : SanteMPI (SanteSuite, Apache-2.0, conforme OpenHIE, FHIR) — la prise en charge de PDQ HL7 v2 reste **à vérifier** dans sa documentation; OpenCR (FHIR seulement). Si SanteMPI couvre `QBP^Q22` et l'émission des ADT, la classe devient (a) |
| Preuve d'acceptation | `IndexPatientSurPostgresTest`, BDD `interrogation-index-patient.feature` et `index-patient-et-doublons.feature`, avec `telesoin.interfaces.index-patient.*` pointé vers le produit |
| **Livré (2026-12-04)** | **0.1.0** dans `~/project/vina-index-patient` : PDQ `QBP^Q22` → `RSP^K22` sur MLLP, registre PostgreSQL (Liquibase, contexte `demonstration` = identités de l'annuaire de démonstration), API d'administration sous jeton en refus par défaut, image `vina-index-patient:0.1.0`. Preuve : `IndexPatientSurVinaIndexPatientTest` (bootstrap) — `EmetteurMllp` et `InterrogationQbp` de Télésoin contre l'image, 3/3. Reste au MVP : diffusion ADT aux abonnés, fusion décidée par une personne, mode banc, TLS (feuille de route du produit) |

### 4.5 `vina-dossier-clinique` — récepteur de documents cliniques

| Rubrique | Contenu |
|---|---|
| Remplace | C4 et C5, et l'annuaire de démonstration logé dans le code de production d'`AnnuaireFhirDossierClinique` (qui pourrait alors en sortir) |
| MVP | Annuaire FHIR R4 `Patient` (recherche par nom, par identifiant `JHN`); réception **MDM^T02/T10** sur MLLP/TLS avec accusé et refus expliqué; versions de document (rectification T10); `DocumentReference` FHIR en lecture; import d'un `Bundle` FHIR R4 de l'export de dossier (ADR-0088) comme récepteur de réversibilité; écran de consultation; appel contextuel vers Télésoin |
| Après le MVP | Lancement SMART on FHIR (contexte signé, remplace le NAM dans l'adresse — ADR-0066 option 3) |
| Protocoles | FHIR R4 REST, HL7 v2 MDM sur MLLP/TLS, SMART on FHIR ensuite |
| Pile | Java 21 / Spring Boot; **HAPI FHIR** (bibliothèque) pour le modèle FHIR, ou HAPI FHIR JPA Server derrière un adaptateur; ER7 de `vina-banc-hl7` |
| Effort | **M** |
| Valeur Télésoin | Démonstration de 19.10 et de l'export FHIR (3.8, 22.2) de bout en bout |
| Valeur hors Télésoin | Destinataire de réversibilité pour tout produit VINA; base d'un futur dossier partagé |
| Risques | **Dérive de portée** : un DCI complet est un produit majeur; le MVP s'en tient à recevoir, versionner et montrer. Confusion avec le DCI de l'organisme ou le DSQ : nom et charte VINA, aucune reprise d'écran. Alternative libre : HAPI FHIR JPA Server (Apache-2.0) pour la partie FHIR, plus un moteur d'intégration pour MDM → `DocumentReference`; si cette composition suffit, la classe devient (a) |
| Preuve d'acceptation | `AnnuaireFhirDossierCliniqueTest` (adresse vers le produit), `VersementAuDciSurPostgresTest`, BDD `versement-au-dci.feature`; import réussi du `Bundle` produit par l'export FHIR de Télésoin |

### 4.6 Écartés à ce stade

| Idée | Pourquoi pas maintenant |
|---|---|
| Passerelle d'interfaces de production (extraire le moteur HL7/SFTP de Télésoin en produit autonome) | Ce n'est pas une doublure : c'est du code de Télésoin. L'extraire dupliquerait un module éprouvé; à reconsidérer si VinaMedic ou un autre produit en a besoin (mutualisation, autre décision) |
| Simulateur d'I-CLSC | Système gouvernemental, format inconnu (TSI1 est une hypothèse) : proscrit par la règle de marque et sans spécification |
| Émulateur de coffre, de stockage, de fournisseur d'identités | Logiciels libres matures (classe a) |
| Imitation d'une API de fournisseur d'IA | Aucune valeur de produit; le protocole ouvert et un moteur local couvrent le besoin |

---

## 5. Ordre recommandé

1. **`vina-banc-objets`** (S) — déjà autonome; extraction, cibles enfichables, console. Gain immédiat pour les
   démonstrations.
2. **`vina-poussee`** (S → M) — contrat spécifié deux fois, deux produits clients (Télésoin, GePS); lève E-16.
3. **`vina-banc-hl7`** (S → M) — socle ER7 et MLLP commun aux deux suivants; démonstration de toute la section 19.
4. **`vina-index-patient`** (M → L) — **après** l'évaluation de SanteMPI (une journée) : construire seulement si
   l'outil libre ne couvre pas PDQ v2 et la poussée des ADT.
5. **`vina-dossier-clinique`** (M) — en dernier, borné au récepteur; d'abord vérifier si HAPI FHIR JPA + banc suffit.

Effort cumulé indicatif : 2 S + 2 M + 1 M/L, soit l'ordre de 10 à 16 semaines-personne pour les cinq MVP, selon le
recours aux outils libres pour les deux derniers.

## 6. Ce qu'il faut pour décider

| # | Décision attendue de la direction | Effet |
|---|---|---|
| 1 | Accord sur la liste et l'ordre (§ 5), ou sous-ensemble retenu | Création des dépôts `~/project/vina-…` et de l'ADR-0150 qui consigne le choix et les options écartées |
| 2 | Licence de chaque produit (propriétaire VINA, ou libre) et modèle de distribution (SaaS, sur site, image Docker) | Conditionne la réutilisation par des clients et la compatibilité avec les licences des bibliothèques (HAPI FHIR, MINA SSHD : Apache-2.0) |
| 3 | `vina-poussee` : la direction accepte-t-elle de tenir des comptes Apple Developer et Firebase au nom des clients, ou chaque client fournit-il les siens? | Modèle d'exploitation et responsabilité (Loi 25) |
| 4 | `vina-index-patient` et `vina-dossier-clinique` : autorisation d'une évaluation préalable de SanteMPI et de HAPI FHIR JPA (une à deux journées) | Peut ramener ces deux candidats en classe (a) |
| 5 | Ces produits sont-ils présentés à l'organisme dans la réponse à l'AO XX977349, ou restent-ils des outils internes de démonstration et de recette? | Si présentés : engagements de soutien (13.10) et place dans la liste des tiers (`10_gouvernance` § 3) |
| 6 | Nom et charte définitifs (`vina-poussee`, `vina-banc-objets`, `vina-banc-hl7`, `vina-index-patient`, `vina-dossier-clinique`) | Vérification d'antériorité de marque avant toute publication |

Ce qui ne dépend pas de ces décisions et reste ⛔ côté organisme : format et transport d'I-CLSC (E-01), protocole de
l'index régional (E-02), codes ADT réels (E-03), point d'entrée du DCI (E-04), formats de factures (E-06).

Sources externes consultées le 2026-11-27 : licence de SanteMPI ([Digital Public Goods Alliance](https://www.digitalpublicgoods.net/r/santesuite)),
passage de Mirth Connect 4.6 en licence propriétaire ([NextGen](https://www.nextgen.com/products-and-services/mirth-connect-downloads)),
fourche [Open Integration Engine](https://github.com/openintegrationengine/engine).

## 7. Évaluations menées

### 2026-12-14 — Royaume Keycloak « citoyen » comme doublure du SQIN (A15) : **retenu, classe (a)**

`IdentiteNumeriqueSurKeycloakTest` lance Keycloak 26.8.2 (Testcontainers) avec le royaume
`bac-a-sable/keycloak-entra/citoyen-simule-realm.json`, et PostgreSQL réel. L'adaptateur OIDC de production
(`FederationOidc`) y est branché, avec le secret lu par référence. Quatre cas sur quatre passent :

- le départ (PKCE S256, adresse de retour exacte);
- l'activation par l'invitation, qui lie `iss` + `sub` sans liaison du personnel, puis la connexion du compte lié
  (rôle `ROLE_TS_USAGER` seul), puis le refus d'une seconde activation avec la même identité;
- le refus d'une garantie insuffisante et d'une identité non liée;
- la forme du jeton : `sub` et `acr` présents, ni courriel, ni nom, ni `preferred_username`.

Aucun produit VINA n'est nécessaire : le même adaptateur sert le réel et la doublure. Le royaume de démonstration OVH
(`telesoin-citoyen`, guide de déploiement § 12.4) est **préparé, non déployé**. ⛔ ne désigne plus que l'entente et
les valeurs réelles.

### 2026-12-04 — HAPI FHIR JPA comme annuaire du dossier clinique (C5) : **retenu, classe (a)**

`AnnuaireDossierCliniqueSurHapiFhirTest` branche l'adaptateur `AnnuaireFhirDossierClinique` sur HAPI FHIR JPA
Server (`hapiproject/hapi:v8.12.0-2`, Apache-2.0) chargé des cinq identités de démonstration : recherche par nom de
famille, par prénom, sans égard aux accents, par numéro d'assurance maladie entier, et lecture exacte par numéro —
4 cas sur 4. L'évaluation a révélé **deux défauts de l'adaptateur**, corrigés dans le même changement : un numéro
entier partait en recherche par nom (`name=`, qu'un serveur réel ne rapproche d'aucun identifiant) — il part
désormais en `identifier=`, normalisé; et le filtre côté client, sensible aux accents, écartait « Côté » que le
serveur avait trouvé pour « cote ». Suite : la surcharge `docker-compose.dossier-clinique.yml` (HAPI chargé des
identités fictives, chargement rejouable) remplace l'annuaire codé dans la démonstration. **Aucun produit VINA** pour
C5; le **récepteur de notes** (C4, MDM sur MLLP) reste éprouvé par `vina-banc-hl7`.

### 2026-12-04 — SanteMPI comme index patient (C3) : **écarté**, `vina-index-patient` à construire

`santesuite/santedb-mpi:2.5.12` (dernière image publiée, 2023-07-04), avec PostgreSQL 16 et les fonctions de la
documentation de l'image (`HL7`, `FHIR`, `MDM`, `MATCHING`) : démarrage en trois minutes environ, écoute MLLP sur le
port 2100. Le `QBP^Q22` de Télésoin, tel que `InterrogationQbp.composer` l'écrit, reçoit
`MSA|AR|…|207^Error authenticating application`; avec l'application d'essai fournie (`fiddler`, secret en MSH-8),
le même refus, assorti d'une erreur interne (« String reference not set to an instance of a String »). La réponse
d'erreur est un `RSP^K21`, et non le `RSP^K22` que Télésoin lit.

Conclusion : brancher SanteMPI exigerait d'inscrire chaque application émettrice et son appareil par l'API
d'administration de SanteDB (OAuth), d'ajouter à Télésoin un secret en MSH-8 qu'aucun index du réseau n'a demandé,
et d'exploiter un serveur .NET dont l'image n'a pas bougé depuis plus de trois ans. Le critère du § 5 (« construire
seulement si l'évaluation échoue ») est atteint : **`vina-index-patient` se construit**, au protocole IHE PDQ
(ITI-21) et au flux ADT d'identité que Télésoin emploie déjà, éprouvé contre `IndexPatientSurPostgresTest`.

**Suite (même jour)** : `vina-index-patient` 0.1.0 construit (stories VIP-001 à VIP-004, un ADR chacune) et éprouvé
par Télésoin lui-même : `IndexPatientSurVinaIndexPatientTest` lance l'image avec sa base, et l'interrogation de
production (NAM, nom sans accents, identifiant de l'index, NF, identité incomplète) passe. La surcharge
`telesoin/docker-compose.index-patient.yml` branche la pile de démonstration sur le produit (autorité `IPM`, le code
du système d'identifiants du jeu de démonstration).

## 8. Inventaire révisé — 2026-12-14 (US-651) : chaque dépendance externe, sa doublure et son contrat

> **Tiré du code, non de mémoire.** Depuis US-651 (ADR-0266), l'inventaire des adaptateurs sortants est **exécutable** :
> `telesoin-bootstrap/src/test/java/…/architecture/RegistreDesDependancesExternes.java`, confronté au code compilé par
> `DependancesExternesArchitectureTest`. Un adaptateur sortant — classe de `telesoin-infrastructure` qui tient un port du
> domaine ou de l'application et emprunte une voie sortante (client HTTP, prise réseau, SMTP, SFTP, kit Azure ou
> Anthropic, client TCP Netty), directement ou par un auxiliaire — ne peut plus entrer sans doublure ni suite de
> contrat jouée contre lui **et** contre la doublure. Le tableau ci-dessous en est la lecture humaine. Un ⛔ ne désigne
> que l'**accès réel** (compte, entente, identifiants de l'organisme).

Où tourne le contrat : **U** = essais unitaires (sans Docker), **I** = essais d'intégration (Testcontainers),
**OVH** = la doublure est celle de la démonstration OVH.

### 8.1 Adaptateurs sortants de `telesoin-infrastructure` (33 entrées, 31 adaptateurs)

| Système tiers | Port | Adaptateur réel | Doublure(s) | Suite de contrat → exécuteurs | ⛔ accès réel |
|---|---|---|---|---|---|
| Antivirus (clamd) | `AnalyseurDeFichiers` | `AnalyseurClamAv` | `AnalyseurDeFichiersSimule` (U); `clamav/clamav` (I, pile démo) | `ContratDeLAnalyseurDeFichiers` → `AnalyseurDeFichiersSimuleTest` (U), `AnalyseurClamAvSurClamdTest` (I) | produit et signatures de l'organisme (D-11) |
| Fournisseur d'IA distant | `AssistantConversationnel` | `AssistantClaude` | `AssistantLocal` (U, OVH) | `ContratDAssistantTest` → `AssistantLocalContratTest` (U); **lacune** : contrat non joué contre l'adaptateur (§ 8.4); protocole et indisponibilité sur Ollama, `AdaptateursAnthropicSurOllamaTest` (I) | fournisseur, entente, clé |
| Moteur d'IA ouvert | `AssistantConversationnel` | `AssistantOuvert` | `AssistantLocal` (U, OVH); `MoteurOllamaDEssai` — Ollama, vrai petit modèle (I) | `ContratDAssistantTest` → `AssistantLocalContratTest` (U), `AssistantOuvertSurOllamaContratTest` (I) | moteur retenu |
| Moteur d'IA ouvert | `GuideDeLApplication` | `GuideOuvert` | `GuideLocal` (U, OVH); `MoteurOllamaDEssai` (I) | `ContratDuGuideTest` → `GuideLocalContratTest` (U), `GuideOuvertSurOllamaContratTest` (I) | moteur retenu |
| Fournisseur d'IA distant | `InterpreteClinique` | `InterpreteCliniqueClaude` | `InterpreteCliniqueLocal` (U, OVH) | **nouveau** `ContratDeLInterpreteClinique` → `InterpreteCliniqueLocalContratTest` (U); **lacune** (§ 8.4); protocole et indisponibilité sur Ollama, `AdaptateursAnthropicSurOllamaTest` (I) | fournisseur, entente, clé |
| Coffre OpenBao | `ServiceDeCles` | `ServiceDeClesOpenBao` (+ auxiliaire `ClientOpenBao`) | `ServiceDeClesEnMemoire` (U); `SimulateurOpenBao` (U); OpenBao en conteneur (I, OVH) | `ContratDuServiceDeCles` → `ServiceDeClesEnMemoireTest`, `ServiceDeClesOpenBaoTest` (U), `ServiceDeClesSurOpenBaoTest` (I) | aucun (auto-hébergé) |
| Azure Key Vault | `ServiceDeCles` | `ServiceDeClesAzureKeyVault` | `ServiceDeClesEnMemoire` (U); `nagyesta/lowkey-vault` (I) | `ContratDuServiceDeCles` → `ServiceDeClesAzureKeyVaultTest` (I) | abonnement Azure (E-12) |
| Relais SMTP | `PasserelleDEnvoi` | `PasserelleCourrielSmtp` | `RelaisDEssai` (U); `axllent/mailpit` (I, OVH) | **nouveau** `ContratDeLaPasserelleDEnvoi` → `PasserelleCourrielSmtpContratTest` (U), `RelaisSmtpSurMailpitContratTest` (I) | relais de l'établissement |
| Relais SMTP | `CourrierDesPartenaires` | `CourrierDesPartenairesSmtp` | idem | **nouveau** `ContratDuCourrierDesPartenaires` → `CourrierDesPartenairesSmtpContratTest` (U), Mailpit (I) | idem |
| Relais SMTP | `CourrierDesTravaux` | `CourrierDesTravauxSmtp` | idem | **nouveau** `ContratDuCourrierDesTravaux` → `CourrierDesTravauxSmtpContratTest` (U), Mailpit (I) | idem |
| Relais SMTP | `MessagerieDesInvitations` | `MessagerieDesInvitationsParCourriel` | idem | `ContratDeLaMessagerieDesInvitations` → `MessageriesDesInvitationsContratTest` (U), **ajout** Mailpit (I) | idem |
| Fournisseur de textos (SMS) | `MessagerieDesInvitations` | *aucun encore* — `MessagerieDesInvitationsParTextoSimule` tient la place (US-644, ADR-0265) | `RelaisDEssai` (U); texto remis à Mailpit (I, OVH) | idem | fournisseur, entente, numéro d'expéditeur |
| Azure Blob (pièces) | `EntrepotDeDocuments` | `EntrepotDeDocumentsAzureBlob` | `EntrepotDeDocumentsEnMemoire` (U); `BacASableAzurite` (I) | `ContratDeLEntrepotDeDocuments` → `EntrepotDeDocumentsEnMemoireTest` (U), `EntrepotDeDocumentsAzureBlobTest` (I) | compte Azure (E-10) |
| Stockage S3 (pièces) | `EntrepotDeDocuments` | `EntrepotDeDocumentsS3` | `EntrepotDeDocumentsEnMemoire`, `SimulateurS3` (U); MinIO (I, OVH) | → `EntrepotDeDocumentsS3Test` (U), `EntrepotDeDocumentsSurMinioTest` (I) | aucun (MinIO) |
| DCI — annuaire FHIR R4 | `AnnuaireDossierClinique` | `AnnuaireFhirDossierClinique` | **nouveau** `ServeurFhirLocal` (U); `hapiproject/hapi` (I, compose `dossier-clinique`) | **nouveau** `ContratDeLAnnuaireDuDossierClinique` → `AnnuaireFhirDossierCliniqueContratTest` (U), `AnnuaireDossierCliniqueSurHapiFhirTest.ContratDuPort` (I) | point FHIR du DCI (E-04) |
| Serveur SFTP (I-CLSC sortant) | `DepotDeFichiers` | `DepotDeFichiersSftp` | **nouveau** `ServeurSftpEmbarque` (U); `vina-banc-hl7` (OVH) | **nouveau** `ContratDuDepotDeFichiers` → `DepotDeFichiersSftpContratTest` (U) | serveur, compte, clé (E-01) |
| Serveur SFTP (I-CLSC entrant) | `SourceDeFichiers` | `SourceDeFichiersSftp` | `ServeurSftpEmbarque`, `ReceptionICLSCEnMemoire` (U); `vina-banc-hl7` (OVH) | **nouveau** `ContratDeLaSourceDeFichiers` → `SourceDeFichiersSftpContratTest`, `SourceDeFichiersEnMemoireContratTest` (U) | idem |
| Systèmes HL7 v2 (DCI, index) | `EmetteurHl7` | `EmetteurMllp` (+ `ChiffrementMllp`) | `IndexPatientSimule`, **nouveau** `RecepteurMllpDEssai` (U); `vina-index-patient` (I, compose `index-patient`) | **nouveau** `ContratDeLEmetteurHl7` → `IndexPatientSimuleContratTest`, `EmetteurMllpContratTest` (U), `IndexPatientSurVinaIndexPatientTest.ContratDuPort` (I) | points MLLP/TLS (E-02, E-04) |
| Azure Blob immuable (témoins) | `CoffreDesAncrages` | `CoffreDesAncragesAzureBlob` (+ `ImmuabiliteVerrouilleeAzure`) | `JournalChaineEnMemoire` (U); `BacASableAzurite` (I) | `ContratDuCoffreDesAncrages` → `CoffreDesAncragesEnMemoireTest` (U), `CoffreDesAncragesAzureBlobSurAzuriteTest` (I) | compte Azure à immuabilité (E-10) |
| S3 à verrou (témoins) | `CoffreDesAncrages` | `CoffreDesAncragesS3` | `JournalChaineEnMemoire` (U); MinIO COMPLIANCE (I, OVH) | → `AncrageDuJournalSurMinioTest` (I) | aucun (MinIO) |
| Notifications poussées (contrat Expo) | `CanalDeNotification`, `PasserelleDesRecus` | `CanalExpoPush` | `SimulateurExpoPush` (U); `vina-poussee` (I, compose `poussee`) | `ContratDuCanalDeNotification`, `ContratDeLaPasserelleDesRecus` → `CanalExpoPushTest`, `RecusExpoPushTest` (U), `CanalExpoPushSurVinaPousseeTest` (I) | comptes Apple et Firebase (E-16) |
| APNs VoIP (US-634) | `PasserelleDeSonnerie` | `PasserelleApnsVoip` | `SimulateurDeVoie` (U); `PasserelleDeSonnerieSimulee` (U, OVH : `telesoin.sonnerie.mode=simulee`) | `ContratDeLaPasserelleDeSonnerie` → `PasserelleApnsVoipTest`, `PasserelleDeSonnerieSimuleeTest` (U) | clé `.p8`, droit VoIP (E-16) |
| FCM HTTP v1 (US-634) | `PasserelleDeSonnerie` | `PasserelleFcm` | idem | → `PasserelleFcmTest`, `PasserelleDeSonnerieSimuleeTest` (U) | projet Firebase (E-16) |
| Géocodeur (Nominatim) | `Geocodeur` | `GeocodeurNominatim` | `SimulateurNominatim` (U) | **nouveau** `ContratDuGeocodeur` → `GeocodeurNominatimTest` (U) | aucun (auto-hébergé); hébergement canadien (E-11) |
| OSRM (matrices, tracés) | `MatriceDeDeplacements.Calcul`, `TraceDeRoute.Calcul` | `MatriceOsrm`, `TraceOsrm` | `RoutesEnMemoire` (U); `osrm-backend` (I, OVH) | `ContratDuMoteurDItineraires` → `ItinerairesEnMemoireTest` (U), `RoutesSurBacASableTest` (I) | aucun |
| VROOM | `PlanDeRoutes.Optimiseur` | `OptimiseurVroom` | `vroom-docker` (I, OVH) | **nouveau** `ContratDeLOptimiseurDeRoutes` → `RoutesSurBacASableTest` (I) | aucun |
| OIDC (Entra ID multi-locataire US-629, SQIN US-649) | `ProtocoleDeFederation` | `FederationOidc` (+ `MetadonneesOidc`) | `FournisseurOidcSimule` (U); Keycloak, royaumes `entra-simule-*` (I, OVH US-631) | **nouveau** `ContratDuProtocoleDeFederation` → `FederationOidcContratTest` (U), `FederationOidcSurKeycloakContratTest` (I) | locataire Entra de l'organisme; entente SQIN (US-649) |
| OIDC (essai de connexion) | `EssaiDuFournisseur` | `EssaiDuFournisseurOidc` | `FournisseurOidcSimule` (U); Keycloak `entra-simule-sq-cn` (I, OVH) | **nouveau** `ContratDeLEssaiDuFournisseur` → `EssaiDuFournisseurOidcContratTest` (U), `EssaiDuFournisseurSurKeycloakContratTest` (I) | locataire Entra |
| VinaSign (sceau, US-636) | `ServiceDeSignatureElectronique` | `SignatureElectroniqueVinaSign` (+ `JetonsVinaSign`) | `SimulateurVinaSign` (U); `BacASableVinaSign` — le vrai VinaSign en conteneurs (I) | `ContratDuServiceDeSignatureElectronique` → `SignatureVinaSignSimuleeTest` (U), `SignatureVinaSignContratTest` (I) | compte client sur `vinasign.vinaitsolution.com` |
| VinaSign (signature personnelle; mobile ADR-0262) | `ServiceDeSignaturePersonnelle` | `SignaturePersonnelleVinaSign` | idem | `ContratDuServiceDeSignaturePersonnelle` → `SignaturePersonnelleVinaSignSimuleeTest` (U), `SignaturePersonnelleVinaSignContratTest` (I) | idem |
| Plateforme VHP (état du module SAD, US-639, ADR-0271) | `EtatDesModulesVhp` | `EtatDesModulesVhpHttp` (+ `AppelsDeLaPlateformeVhp`, `JetonsPlateformeVhp`, `EtatDesModulesVhpEnCache`) | `SimulateurPlateformeVhp` (U); `PlateformeVhpEnMemoire` (application) | `ContratDeLEtatDesModulesVhp` → `EtatDesModulesVhpHttpTest`, `EtatDesModulesVhpEnMemoireTest` (U) | secret du client `vhp-sad-api` et identifiant du tenant, sur la plateforme déployée |
| Plateforme VHP (manifeste du module SAD) | `PublicationDuManifesteVhp` | `PublicationDuManifesteVhpHttp` | idem | `ContratDeLaPublicationDuManifesteVhp` → `PublicationDuManifesteVhpHttpTest`, `PublicationDuManifesteVhpEnMemoireTest` (U) | secret du client `vhp-sad-api` |

**Auxiliaires réseau nommés** (12) : `ClientOpenBao`, `ImmuabiliteVerrouilleeAzure`, `ExigenceDImmuabilite`,
`JetonsVinaSign`, `MetadonneesOidc`, `ChiffrementMllp`, `CanalVersLeService`, `CanalTls`, `CanalEnClair` (rattachés à
leur adaptateur); `GardeDesAdressesSortantes` (garde, non appel); `EcouteurMllp` (entrant : les systèmes du réseau
appellent Télésoin, banc `vina-banc-hl7`); `RelaisVersUnCourtierExterne` (composant hébergé : Artemis, comme la base).

### 8.2 Composants hébergés et dépendances hors adaptateur

| Dépendance | Rôle | Doublure / mise en œuvre | ⛔ |
|---|---|---|---|
| PostgreSQL 16 | Base de production | Conteneur (`SurPostgresReel`, OVH) | — |
| Oracle 23ai (US-609-i, ADR-0260) | SGBD de rechange | Conteneur (`SurOracleReel`, `ContratJpaSurOracle`) | licence et base de l'organisme |
| SQL Server | SGBD de rechange | Conteneur (`ContratJpaSurSqlServer`) | idem |
| Courtier STOMP (ActiveMQ Artemis) | Temps réel multi-instances | Conteneur derrière relais TLS (`TempsReelSurPlusieursInstancesTest`, profil `courtier`) | — |
| LiveKit (SFU) et Redis | Visioconférence, grappe | Conteneurs (`docker-compose.deux-instances.yml`, `ServeurMediaEnGrappeSurRedisTest`) | — |
| coturn (TURN) | Relais média | Conteneur (`docker-compose.relais.yml`) | — |
| Metabase | BI de l'organisme (Power BI) | Conteneur (`docker-compose.bi.yml`) | outil de l'organisme (D-08) |
| Prometheus, Alertmanager, Grafana | Supervision | Conteneurs (profil `supervision`) | supervision Azure (E-15) |
| Tuiles PMTiles, Nominatim, OSRM, VROOM | Cartographie | Conteneurs; démo OVH par OpenStreetMap (ADR-0212) | hébergement canadien (E-11) |
| Objets connectés | Mesures au domicile | `vina-banc-objets` (compose `banc-objets`) | appareils retenus |
| Émetteurs ADT du réseau | Changements de situation | `vina-banc-hl7` (compose `banc-hl7`) | codes réels (E-03) |
| SQIN (US-649) | Identité citoyenne | **Construite par US-649** (branche `us-649-sqin`, ADR-0264) : royaume Keycloak « citoyen », `IdentiteNumeriqueEnMemoire`; même adaptateur `FederationOidc`, donc même contrat | entente MCN |

### 8.3 Application mobile et interface web

| Côté | Dépendance tierce appelée directement | Doublure | ⛔ |
|---|---|---|---|
| Mobile | Service de jetons Expo (`getExpoPushTokenAsync`, avis de tournée) | Port `PasserelleDeNotifications`; doublure Node des essais; sur émulateur, `Device.isDevice` faux : aucun jeton demandé; API de démonstration (ADR-0132) | projet EAS (E-21) |
| Mobile | APNs/FCM natifs (`getDevicePushTokenAsync`, sonnerie US-634) | Port de la sonnerie de l'appareil; voie `PasserelleDeSonnerieSimulee` côté serveur | E-16 |
| Mobile | LiveKit (`livekit-client`) | SFU hébergé (conteneur) | — |
| Mobile | Fond de carte MapLibre | Tuiles servies par la pile (PMTiles) | — |
| Mobile | Trousseau, stockage, localisation, appareil photo du système | `src/intervenant/essais/doublures.ts` (classe h) | — |
| Web | Aucun tiers appelé directement : STOMP, LiveKit, tuiles PMTiles et OSM passent par la pile; `login.microsoftonline.com` n'est qu'un modèle d'adresse d'émetteur à l'écran des identités | — | — |

### 8.4 Lacunes et suites

| # | Lacune | Pourquoi | Suite |
|---|---|---|---|
| L1 | `AssistantClaude`, `InterpreteCliniqueClaude` : contrat joué contre la doublure locale seulement (`LACUNES_ADMISES`). **Comblée le 2026-12-15 pour `AssistantOuvert` et `GuideOuvert`** (Ollama, ADR-0270) | Ollama 0.40.22 sert l'API Messages (`/v1/messages`) mais y ignore la sortie structurée (`output_config.format`) : le modèle rend du texte libre, et aucune réponse conforme ne peut revenir. Conversion éprouvée contre `ServeurAnthropicLocal`, protocole et indisponibilité contre Ollama | Rejouer à chaque montée de version d'Ollama : `AdaptateursAnthropicSurOllamaTest` échoue dès que la sortie structurée y est servie. Sinon, accès d'essai au fournisseur ⛔ |
| L2 | ~~Serveur SFTP absent de la démo OVH~~ **Comblée le 2026-12-15** | Le banc `vina-banc-hl7` (service `depot-iclsc`) tient la place du serveur de l'organisme. Prouvé par l'ordonnanceur réel : à 10 h 00, 5 statistiques de SQ-CN remises dans `entrant` (`ICLSC-SQ-CN-20261215150000-676278.hl7`); à 10 h 15, un lot TSI1 de 5 lignes relevé de `sortant` et classé dans `recus`. Ce lot fictif nomme un établissement inconnu : il est rejeté, aucun fait n'est proposé | Format I-CLSC toujours une hypothèse (D1, D2); serveur, compte et clé réels ⛔ (E-01) |

**Défaut trouvé en jouant L2 sur OVH** : le dépôt est commun à tous les établissements, et le premier interrogé prenait
le lot d'un autre, le rejetait et le classait; son destinataire ne l'aurait jamais reçu. `RecevoirDICLSC` laisse
désormais en place le lot qui nomme un autre établissement de la plateforme, même suspendu.

**Écart corrigé en rédigeant les suites** : le dépôt I-CLSC en mémoire (`ReceptionICLSCEnMemoire.Depot`) rendait `null`
pour un lot absent, là où la source SFTP lève une erreur; le double suit désormais le réel (contrat
`ContratDeLaSourceDeFichiers`).
