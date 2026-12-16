# Gouvernance du service : conformité, responsabilités, tiers, composantes et interfaces

> Livrable documentaire de la grille technologique du Devis, partie B, section 13 (et 19.11).
> Révision 2026-11-20. **Fondé uniquement sur ce que le dépôt établit** (code, configuration, ADR,
> documents d'architecture). Ce qui relève de l'hébergeur est marqué « à confirmer par l'hébergeur »;
> ce qui demande une décision ou un engagement chiffré est marqué « à fixer » et repris au § 7, puis
> transmis à l'organisme ([questions_issues_de_la_realisation.md](../questions/questions_issues_de_la_realisation.md), § I).
> Ce document ne vaut pas engagement signé : la déclaration du § 1 et la matrice du § 2 doivent être
> signées par une personne habilitée du SOUMISSIONNAIRE. Les engagements de ce document sont réunis, avec leur bloc
> de signature, dans le [dossier prêt à signer](24_dossier_a_signer.md) (S-01 à S-05, S-14).
>
> **Révision 2026-11-26 (ADR-0133)** : l'hébergeur de production est désigné — **Microsoft Azure, régions Canada
> Central (principale) et Canada East (relève)**. Le serveur OVH de Beauharnois reste l'hébergement de développement
> et de démonstration.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 13.1 Conformité aux lois, politiques et standards | § 1 | `02_architecture/05_securite_donnees_interoperabilite.md` § 5.1 (clauses → mécanismes); `01_analyse/05_exigences_contractuelles_et_affaires.md`; ADR-0013, 0016, 0025, 0027, 0031, 0036 |
| 13.2 Exploitation technique complète | § 2 | `02_architecture/00_document_architecture_solution.md` § 2.2 (RACI projet); `02_architecture/09_deploiement.md`; `05_processus_de_changement.md` |
| 13.3 Matrice des responsabilités (14 domaines) | § 2 | Idem; `docs/deploiement/01-ovh-vps.md` §§ 14-16 (sauvegarde, mise à jour, supervision d'une pile unique) |
| 13.5 Composante technologique locale | § 4 | `telesoin/docker-compose.yml` (aucun service chez l'organisme); QR-31 |
| 13.6 Responsabilité envers l'organisme, tiers | § 3 | `application.yml` (moteurs d'IA, relais SMTP, serveur média, fédération); `domain/tenant/ContratDeLicence.regionDHebergement`; Contrat 10.13 |
| 13.10 Soutien des composantes, préavis d'un an | § 5 | `telesoin-api/pom.xml` (Spring Boot 3.5.16, Java 21), `telesoin-ui/package.json` (Angular 21.2, TypeScript 5.9), `telesoin-mobile/package.json` (Expo 57, React Native 0.86.2), Dockerfiles, `docker-compose*.yml`; `02_nomenclature_logicielle_sbom.md` |
| 19.11 Documentation des interfaces | § 6 | `infrastructure/web/IngestionController`, `infrastructure/securite/FederationOidc`, `infrastructure/communication/PasserelleCourrielSmtp`, `infrastructure/dossierclinique/AnnuaireFhirDossierClinique`, `infrastructure/assistance/*`, `infrastructure/web/GestionnaireErreurs` (problem+json), OpenAPI `/api/openapi` |

---

## 1. Déclaration de conformité réglementaire (13.1)

### 1.1 Texte de la déclaration (à signer)

> Le SOUMISSIONNAIRE déclare que la SOLUTION et les services offerts dans le cadre du CONTRAT sont
> conçus, exploités et maintenus de manière à respecter, pendant toute la durée du CONTRAT, les lois,
> règlements, politiques, directives, orientations et standards applicables à l'ORGANISME PUBLIC en
> matière de ressources informationnelles, de cybersécurité, de protection des renseignements
> personnels, de gestion des données et de prestation de services infonuagiques, notamment ceux qui
> sont énumérés au tableau 1.2, et s'engage à tenir cette liste à jour selon le mécanisme de veille
> décrit au § 1.3.
>
> Signataire, fonction et date : bloc de signature au [dossier prêt à signer](24_dossier_a_signer.md), S-01.

### 1.2 Références et mécanismes qui les mettent en œuvre

La liste ci-dessous reprend celle de l'analyse ([10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md), 13.1).
Elle **doit être validée par un conseiller juridique** avant le dépôt (Q-13.1) : le dépôt ne
contient ni le texte de ces lois ni d'avis juridique.

| Référence | Objet | Mécanisme de la solution (preuve) |
|---|---|---|
| Loi sur la gouvernance et la gestion des ressources informationnelles (LGGRI) et ses directives | Sécurité de l'information, infonuagique gouvernementale | Hébergement au Canada imposé par la configuration des régions (`telesoin.hebergement.regions`, `GererLesContrats`); verrou de souveraineté des moteurs d'IA (ADR-0027) |
| Loi sur l'accès aux documents des organismes publics et sur la protection des renseignements personnels (A-2.1), modifiée par la Loi 25 | Protection des renseignements personnels, incidents de confidentialité, EFVP | Registre des événements de sécurité à six rubriques (`TenirLeRegistreDeSecurite`); consentements par finalité (ADR-0028); destruction et attestation (`DetruireLesDonnees`, `AttestationEnPdf`) |
| Loi sur les renseignements de santé et de services sociaux (R-22.1) | Accès aux renseignements de santé, journalisation | Journal inaltérable chaîné (ADR-0013), lectures journalisées (ADR-0031, `LecturesJournaliseesArchitectureTest`), cloisonnement par établissement (`CloisonnementMultiLocataireTest`) |
| Directive gouvernementale sur la sécurité de l'information | Gestion des risques, vulnérabilités, accès | [03](03_gestion_des_vulnerabilites_et_correctifs.md), [05](05_processus_de_changement.md), ADR-0025 (identités), ADR-0037 (accès de soutien) |
| Orientations du ministère de la Cybersécurité et du Numérique en matière infonuagique | Choix et qualification de l'hébergeur | Hébergeur désigné : Microsoft Azure, régions canadiennes (ADR-0133); qualification au regard de la cote Pb-E-M **à confirmer** (QR-30) |
| Cadre de certification TGV (Contrat 10.27) | Certification des produits technologiques | Aucune certification détenue (16.1, QR-28) |

### 1.3 Veille réglementaire

| Étape | Responsable (codes du § 2) | Fréquence |
|---|---|---|
| Relevé des modifications législatives et des directives publiées | RSI-F | *à fixer* (Q-13.1) |
| Analyse d'impact sur la solution; ouverture d'une story ou d'un ADR si un écart apparaît | RSI-F avec DEV | À chaque modification relevée |
| Information de l'organisme | Gestionnaire de service | Au rapport périodique (13.8) |
| Mise à jour du tableau 1.2 | RSI-F | À chaque modification relevée |

---

## 2. Matrice des responsabilités d'exploitation (13.2, 13.3)

**R** réalise · **A** approuve et répond · **C** consulté · **I** informé.
SOUM = SOUMISSIONNAIRE (EXP exploitation, DEV équipe produit, RSI-F responsable de la sécurité du
fournisseur); ORG = organisme public et ses établissements (dont l'administrateur du tenant);
HÉB = hébergeur infonuagique : **Microsoft Azure**, régions Canada Central et Canada East, sous-traitant du
SOUMISSIONNAIRE (ADR-0133; partage détaillé : [`02_architecture/15_hebergement_de_production_azure.md`](../02_architecture/15_hebergement_de_production_azure.md) § 6);
TIERS = autres tiers nommés au § 3.

Principe (13.2, 13.6) : le SOUMISSIONNAIRE est **A** sur toute ligne de son périmètre, y compris
lorsque HÉB ou un TIERS réalise. L'organisme n'ouvre, ne coordonne ni ne suit d'incident auprès d'un
tiers du SOUMISSIONNAIRE.

| # | Domaine (13.3) | SOUM | ORG | HÉB | TIERS | Ce que le dépôt établit / ce qui reste |
|---:|---|:-:|:-:|:-:|:-:|---|
| 1 | Application (API, interface web, application mobile) | R/A | C (paramétrage du tenant : R) | — | — | Code, essais et chaîne de livraison du dépôt; le paramétrage métier est dans les données de chaque tenant (`09` § 9.4) |
| 2 | Systèmes d'exploitation | A | I | R | — | Images de base épinglées : `eclipse-temurin:21-jre-alpine`, `nginx-unprivileged:1.27-alpine`, `postgres:16-alpine`, `livekit-server:v1.9`, `coturn:4.6.3`; hôtes, image de nœud AKS publiée et système de Flexible Server : Microsoft; mise à niveau des images de nœud : SOUM (ADR-0133) |
| 3 | Bases de données | R/A | I | R (base gérée) | — | PostgreSQL 16, schéma par Liquibase (`db.changelog-master.yaml`); **Azure Database for PostgreSQL – Flexible Server** en haute disponibilité de zone (ADR-0133) : moteur, correctifs mineurs et réplication par Microsoft |
| 4 | Intergiciels (serveur web, média, relais) | R/A | I | C | — | nginx (relais et en-têtes), LiveKit (média), coturn (relais TURN 443, ADR-0048); aucun courtier de messages |
| 5 | Infrastructure (calcul, réseau, équilibreur, WAF) | A | I | R | — | AKS, Application Gateway v2 + WAF, Load Balancer (ADR-0133); topologie cible `15` § 3 (non en service) |
| 6 | Stockage | A | I | R | — | Azure Blob Storage (RA-GZRS) pour les pièces jointes chiffrées par établissement (ADR-0061); conteneurs à immuabilité verrouillée pour les témoins et la copie des sauvegardes (ADR-0133) |
| 7 | Interfaces (OIDC, SMTP, IA, DCI, objets connectés; HL7 et I-CLSC à venir) | R/A | C (fournit IdP, relais SMTP, accès d'essai) | — | R (fournisseur IA retenu) | § 6 |
| 8 | Surveillance | R/A | I | R (plateforme) | — | Sondes Actuator `liveness`/`readiness`; script de santé d'une pile unique (`01-ovh-vps.md` § 16); supervision outillée : lot TI 13 (non intégré) |
| 9 | Incidents | R/A | C (déclare, priorise) | R (infrastructure) | C | [12_soutien_incidents_et_mco.md](12_soutien_incidents_et_mco.md) |
| 10 | Sauvegardes et restaurations | A | I | R | — | Sauvegardes gérées de Flexible Server (PITR, géoredondance en Canada East) et copie immuable indépendante (ADR-0133 § 3); mécanisme éprouvé en bac à sable (ADR-0107); procédure de démonstration OVH : `01-ovh-vps.md` §§ 14, 14.1 |
| 11 | Correctifs | R/A | I (note de version) | R (infrastructure) | — | [03](03_gestion_des_vulnerabilites_et_correctifs.md), [04](04_registre_des_correctifs.md) |
| 12 | Mises à niveau | R/A | C (changement majeur : acceptation) | R (infrastructure) | — | [05](05_processus_de_changement.md) § 5 |
| 13 | Capacité | R/A | C (volumes prévus) | R | — | Plan et essai de fumée JMeter (`10_sla_sli_slo_essais_de_charge.md`); aucun essai sur l'hébergement cible |
| 14 | Continuité et reprise | R/A | C (essais) | R | — | Cible `08` §§ 8.3-8.4; relève de Canada Central vers Canada East (`15` § 5); restauration éprouvée en bac à sable (ADR-0107), aucun essai sur Azure |

Ce qui reste : faire confirmer les lignes 2, 3, 5, 6, 10, 14 par les conditions de l'abonnement Azure (conditions
des produits, addenda sur la protection des données) ⛔; signer la matrice ([dossier prêt à signer](24_dossier_a_signer.md), S-03).

---

## 3. Liste des tiers et guichet unique (13.6)

| Tiers | Rôle | Données de l'organisme reçues | Statut dans le dépôt |
|---|---|---|---|
| **Microsoft (Azure)**, hébergeur infonuagique | Calcul, base gérée, stockage, coffre de clés, réseau, sauvegardes, supervision, pare-feu applicatif | Toutes | **Désigné le 2026-11-26** (ADR-0133) : Canada Central (Toronto) principale, Canada East (Québec) relève; Azure Policy limitant les emplacements à ces deux régions. Engagement écrit de sous-traitance et attestations SOC 2 / ISO à joindre avec l'abonnement ⛔; qualification Pb-E-M (QR-30). OVHcloud Beauharnois reste l'hébergement de développement et de démonstration (`docs/deploiement/01-ovh-vps.md` § 1.1), jamais la production |
| Fournisseur d'un moteur d'IA distant (Anthropic, ou un fournisseur au protocole ouvert) | Rédaction de l'aide à l'interprétation, assistant, guide | Celles du système concerné ([15](15_declaration_de_l_intelligence_artificielle.md)) | **Aucun retenu par défaut** : règles locales; un moteur distant n'est offert qu'avec un lieu canadien déclaré et retenu par l'établissement sous autorisation écrite (ADR-0027) |
| Relais SMTP | Notifications par courriel, sans contenu clinique | Adresse du destinataire | Relais **de l'établissement** (`PasserelleCourrielSmtp`); canal `aucun` par défaut (`telesoin.notifications.canal`) |
| Fournisseur d'identités de l'établissement | Authentification fédérée | Identifiant, attributs approuvés | Fourni par l'organisme (ADR-0025, QR-29) |
| Éditeurs de logiciels libres intégrés (Spring, Angular, Expo, PostgreSQL, LiveKit, coturn, nginx, Temurin) | Composantes du logiciel | Aucune (logiciel exécuté chez l'hébergeur) | Nomenclature CycloneDX ([02](02_nomenclature_logicielle_sbom.md)) |
| GitHub (dépôt, Dependabot, Actions) | Chaîne de livraison | Aucune donnée de l'organisme (code seulement) | `.github/dependabot.yml`, `.github/workflows/securite-chaine-de-livraison.yml` |
| Expo / EAS, Apple App Store, Google Play | Construction et distribution de l'application mobile | Aucune donnée de l'organisme | `telesoin-mobile/eas.json` (canaux `essai`, `production`); `projectId` « à-renseigner-par-eas-init » |
| CDN/WAF, coffre de secrets, outil de supervision | Exploitation | Selon l'outil | **Retenus chez Microsoft** (ADR-0133) : Application Gateway + WAF (régional, aucun point de présence hors du Canada), Key Vault, Azure Monitor et Managed Grafana avec Prometheus dans AKS |
| Billetterie | Soutien | Demandes de soutien | Billetterie de Télésoin (ADR-0105); un ITSM de l'organisme se brancherait derrière les mêmes ports |
| Téléphonie sans frais | Soutien | Appels | **Non choisie** (Q-13.6, Q-14.1) |

**Engagement de guichet unique (à signer — [dossier](24_dossier_a_signer.md), S-04)** : le SOUMISSIONNAIRE reçoit, qualifie et suit jusqu'à
leur fermeture toutes les demandes et tous les incidents de l'organisme, y compris lorsque la cause
relève d'un tiers du tableau ci-dessus; il coordonne lui-même le tiers et rend compte à l'organisme.

La liste des sous-contractants est, de plus, transmise sur l'annexe 10.13.02 du Contrat dans les
15 jours de l'avis d'adjudication; toute modification est préalablement autorisée (Contrat 10.13.02;
procédure : [16](16_proprietes_souverainete_et_reversibilite.md) § 2).

---

## 4. Composante technologique locale (13.5)

**Déclaration** : la solution **n'a besoin d'aucune composante technologique locale** chez l'organisme public : la pile (`docker-compose.yml` : `base`, `api`,
`media`, `ui`; `docker-compose.relais.yml` : `relais`) est entièrement hébergée, et le poste n'exige
aucun composant installé ([17](17_architecture_client.md) § 4).

Une seule composante **facultative** peut s'installer chez l'organisme : le **client de relevé quotidien des horaires**,
l'une des trois voies admises par le critère 17.6. L'organisme peut s'en passer et appeler l'API de relevé avec son
propre outil. Sa fiche :

| Rubrique (13.5) | Client de relevé des horaires (facultatif) |
|---|---|
| Fonction | Copier chaque jour, sans intervention, les horaires en vigueur et planifiés de l'établissement, pour les consulter si la solution est indisponible (17.6) |
| Lieu d'installation | Serveur choisi par l'organisme, en conteneur ou en service Node |
| Données traitées et conservées | Rendez-vous, intervenants affectés, nom et adresse des usagers, tâches associées; 30 jours par défaut, réglable; dans un dossier que l'organisme contrôle |
| Prérequis techniques | Moteur de conteneurs, ou Node 22; sortie HTTPS vers la solution et l'émetteur de jetons; aucun port entrant |
| Dépendances | Aucune bibliothèque tierce; image de base `node:22-alpine`. SBOM remise avant l'adjudication ([nomenclature § 4](02_nomenclature_logicielle_sbom.md#4-remise-à-lorganisme-avant-ladjudication-addenda-no-4)) |
| Mécanismes de sécurité | OAuth 2.0 à portée unique (`telesoin.horaires.relever`), HTTPS exigé, secret en fichier, conteneur sans privilège et en lecture seule, empreintes SHA-256, relevés journalisés dans la solution |
| Responsabilités | Fournisseur : composante, documentation, corrections et versions, sans frais pendant le contrat. Organisme : serveur, installation, dossier de dépôt, sauvegarde et supervision |
| Comportement en cas d'indisponibilité | Solution indisponible : nouvel essai toutes les 15 minutes, le dernier relevé reste lisible. Client arrêté : aucun effet sur la solution, rattrapage au redémarrage |

Guide complet : [26](26_releve_quotidien_des_horaires.md). Les interfaces HL7 v2 et I-CLSC sont hébergées avec la
solution. Si l'organisme exige une passerelle dans son réseau (QR-31), elle fera l'objet d'une fiche aux mêmes huit rubriques.

---

## 5. Composantes, soutien de leur mainteneur et préavis (13.10)

Versions lues dans le dépôt au 2026-11-20. Les **dates de fin de soutien ne sont pas inscrites** :
elles se lisent sur la page de soutien de chaque mainteneur à la date du dépôt (Q-13.10). Le dépôt ne
contient aucun calendrier de soutien.

| Composante | Version dans le dépôt | Source | Mainteneur | État de soutien |
|---|---|---|---|---|
| Java (exécution) | 21, image `eclipse-temurin:21-jre-alpine` | `pom.xml` (`java.version`), `telesoin-api/Dockerfile` | Eclipse Adoptium | Version LTS; date à vérifier |
| Spring Boot | 3.5.16 | `telesoin-api/pom.xml` | Broadcom (Spring) | **À vérifier en priorité** : l'analyse relève que la fin du soutien libre de la branche 3.5 est annoncée pour 2026 (10_exigences_du_devis, 13.10); migration 4.x à planifier si elle n'est plus soutenue au dépôt |
| Angular | 21.2 | `telesoin-ui/package.json` | Google | À vérifier |
| TypeScript | 5.9 | `telesoin-ui/package.json` | Microsoft | À vérifier |
| Node (construction de l'interface) | 22, image `node:22-alpine` | `telesoin-ui/Dockerfile` | OpenJS | Construction seulement |
| nginx | `nginx-unprivileged:1.27-alpine` | `telesoin-ui/Dockerfile` | F5 / nginx | À vérifier |
| PostgreSQL | 16 (`postgres:16-alpine`) | `docker-compose.yml` | PostgreSQL Global Development Group | À vérifier |
| LiveKit (serveur média) | v1.9; client `livekit-client` 2.22 | `docker-compose.yml`, `telesoin-ui/package.json` | LiveKit | À vérifier |
| coturn (relais TURN) | 4.6.3 | `docker-compose.relais.yml` | Projet coturn | À vérifier |
| Expo / React Native | 57 / 0.86.2 | `telesoin-mobile/package.json` | Expo / Meta | À vérifier |

**Mécanisme de veille** : les bulletins des éditeurs sont déjà une source de la politique des
vulnérabilités ([03](03_gestion_des_vulnerabilites_et_correctifs.md) § 2). Une annonce de fin de
soutien devient une demande de changement **majeur** ([05](05_processus_de_changement.md) § 1).

**Engagement (à signer — [dossier](24_dossier_a_signer.md), S-05)** : tout abandon de soutien affectant la solution est annoncé à l'organisme
au moins un an à l'avance (exigence 13.10), avec un plan de transition comprenant la version cible,
les essais de non-régression, l'échéancier et la note de version (ADR-0038).

---

## 6. Interfaces entrantes et sortantes (19.11)

Interfaces **réalisées** dans le dépôt (mise à jour 2026-11-25, d'après le code). Les interfaces du réseau
(HL7 v2, I-CLSC, index patient, DCI) sont réalisées et éprouvées sur bac à sable ou simulateur; leurs spécifications
réelles (systèmes sources, cadre normatif I-CLSC, index régional, DCI) restent à recevoir de l'organisme (QR-24).

| Interface | Sens | Protocole et format | Correspondances | Règles d'erreur | Responsabilités |
|---|---|---|---|---|---|
| API REST de la plateforme | Entrante | HTTPS, JSON; description OpenAPI servie sous `/api/openapi`, réservée à une session habilitée à l'intégration (`application.yml`, `ConfigurationSecurite`) | Référentiels avec `codes_externes` (`05` § 5.6), dictionnaire des interventions avec correspondances datées (ADR-0034) | `application/problem+json`, aucun détail technique (`GestionnaireErreurs`, `server.error.include-message: never`) | SOUM |
| Ingestion des mesures | Entrante | `POST /api/ingestion`, JSON validé à la frontière; mesures anciennes acceptées avec leur heure réelle de prise | Paramètres du protocole | Refus par champ avant le domaine (`IngestionController`) | SOUM; fournisseur d'appareil pour sa passerelle |
| Fédération d'identité | Sortante | OpenID Connect, code + PKCE, jeton validé par JWKS (ADR-0025) | Revendication configurée ↔ identifiant du compte | Refus de session motivé (`RefusDeSession`) | ORG (IdP), SOUM (client) |
| Courriel | Sortante | SMTP vers le relais de l'établissement; sujet fixe, aucun contenu clinique (`PasserelleCourrielSmtp`) | — | Démarrage refusé si le canal est désigné sans relais (`ConfigurationPasserelles`) | ORG (relais), SOUM |
| Annuaire du dossier clinique | Sortante | FHIR, adresse `telesoin.dossier-clinique.url`; vide = annuaire de démonstration fictif (`AnnuaireFhirDossierClinique`) | — | Lecture seule | ORG (DCI), SOUM |
| Moteurs d'IA distants | Sortante | HTTPS vers l'API Anthropic ou un point de conversation ouvert (`AssistantClaude`, `AssistantOuvert`, `GuideOuvert`, `InterpreteCliniqueClaude`) | — | Réponse non conforme écartée (contrats d'assistant) | SOUM; fournisseur retenu |
| Appels audio et vidéo | Bidirectionnelle (poste ↔ média) | WebRTC par LiveKit; relais TURN sur 443/TLS (ADR-0048) | — | Reprise décrite en `11_fiche_reseau` § 9 | SOUM |
| Export de l'établissement | Sortante (fichier) | ZIP : CSV et JSON Lines par table, dictionnaire, dossiers en FHIR R4 (NDJSON), manifeste SHA-256 scellé; OpenPGP pour la clé du destinataire (ADR-0014, ADR-0038, ADR-0083, ADR-0113) | Dictionnaire tiré des commentaires PostgreSQL | Journalisé (`EXPORTER_LES_DONNEES`) | ORG demande, SOUM produit |
| Import des référentiels | Entrante (fichier) | CSV, séparateur déduit; tout ou rien, aperçu, simulation | Codes externes | Ligne refusée avec motif | ORG |
| Moteur d'interface HL7 v2 — changements de situation | Entrante | HL7 v2.3+ sur MLLP (TLS 1.3 possible, mutuel sur réglage : certificat client exigé et reconnu par `telesoin.interfaces.hl7.tls.confiance`, ADR-0152), un port par flux `telesoin.interfaces.hl7.flux`; ADT A01, A02, A03, A04, A08, A21, A22, A31, annulations A11, A12, A13, A52, A53 (ADR-0063, ADR-0232, `MoteurHl7`, `SignalerLesChangementsDeSituation`) | Systèmes sources au référentiel `systeme-source` (MSH-3, CX-4); types de patient (PV1-18) et dispositions (PV1-36) en paramètres de l'établissement | ACK original : AA, AE (contenu, reprise possible), AR (rejet), segment ERR (table 0357); MSA-2 reprend MSH-10 dès qu'il se lit, même d'un en-tête refusé (ADR-0152); journal chiffré en ajout seul, doublons par MSH-10, reprise au suivi des interfaces | ORG (systèmes sources), SOUM (moteur) |
| Index patient maître — identités | Entrante | HL7 v2 sur MLLP, flux de traitement `index-patient` : A28, A31, A04, A08, A47, A40, A24, A37 (ADR-0065, `SynchroniserAvecLIndexPatient`) | Système source `IPM`; NAM sous l'autorité RAMQ (JHN) | Comme ci-dessus; doublons proposés, jamais fusionnés d'office | ORG (index), SOUM |
| Index patient maître — interrogation | Sortante | QBP^Q22 / RSP^K22 sur MLLP (`telesoin.interfaces.index-patient.*`, délai 10 s réglable; TLS mutuel et borne d'accusé comme pour le DCI, ADR-0152) (ADR-0111, `InterrogerLIndexPatient`) | Critères QPD `@PID.3.1`, `@PID.5.1.1`, `@PID.5.2`, `@PID.7.1`; NAM sous RAMQ | QAK `NF` = aucune réponse; AE/AR, délai, réponse inattendue : refus 503 avec l'explication; interrogation consignée | ORG (index), SOUM |
| DCI — versement des notes | Sortante | HL7 v2 MDM^T02 / T10 sur MLLP (MSH, EVN, PID, PV1 minimal `PV1\|1\|O`, TXA, OBX, NTE), toutes les 5 min (`telesoin.interfaces.dci.*` : délai d'accusé 30 s réglable, accusé borné à 1 Mio, certificat client, confiance, mode mutuel) (ADR-0066, ADR-0152, `TransmettreAuDci`) | Patient par NAM (RAMQ/JHN); type de note du référentiel | Seul AA (ou CA, mode amélioré) vaut versement; AE/AR (CE/CR), injoignable, délai dépassé ou accusé démesuré : en erreur, réémis | ORG (DCI), SOUM |
| I-CLSC — transmission | Sortante (fichier) | Lots TSI1 (format d'hypothèse) déposés par SFTP chaque nuit, empreinte de la clé d'hôte exigée (ADR-0064, `TransmettreAICLSC`) | Identifiant I-CLSC de l'usager (système `ICLSC`); code externe du service | Lot en erreur conservé et redéposé à l'identique | ORG (I-CLSC), SOUM |
| I-CLSC — réception | Entrante (fichier) | Lots TSI1 déposés par I-CLSC, lus par SFTP chaque heure (`repertoire-entrant`) (ADR-0112, `RecevoirDICLSC`) | Identifiant I-CLSC porté à la fiche; NAM pour un identifiant reçu | Lot altéré rejeté entier; ligne fautive refusée avec son numéro; fait sans usager : lot en erreur, reprise; doublon de lot sans effet | ORG (I-CLSC), SOUM |
| Sceau électronique | Sortante | HTTPS vers VinaSign, mode « empreinte », OAuth 2.0 `private_key_jwt` (ADR-0093); fournisseur `interne` par défaut | — | Fournisseur injoignable : l'acte ou l'export échoue (503), rien sans sceau | SOUM (VinaSign) |
| Notifications mobiles | Sortante | Expo Push (`/--/api/v2/push/send`, reçus `/getReceipts`) (ADR-0095, ADR-0109) | Jeton d'appareil | 429/5xx repris; jeton mort retiré | SOUM; ORG (comptes APNs, FCM) |
| Export d'un dossier | Sortante (fichier) | ZIP (PDF/A-2b, JSON, manifeste scellé) ou Bundle FHIR R4 `document` (ADR-0054, ADR-0088, ADR-0099, ADR-0113) | Codes locaux `urn:telesoin:etablissement:<code>:…` | Journalisé (`EXPORTER_LE_DOSSIER_D_UN_USAGER`) | ORG demande, SOUM produit |

**Caractères** : UTF-8 partout (base initialisée en `fr_CA.UTF-8`, `docker-compose.yml`; HL7 v2 : jeu de caractères déclaré par flux, `encodage`; CSV
`text/csv; charset=UTF-8`).
**Niveaux de service et coûts récurrents des interfaces** : *à fixer* (Q-19.11).

**HL7 v2 — comportements à connaître des systèmes sources** (constats 7 et 9 du banc HL7, ADR-0152) :

- **Un flux par traitement.** Un flux `situations` ne traite que les ADT de séjour (A01, A02, A03, A04, A08, A21, A22,
  A31 et les annulations A11, A12, A13, A52, A53; ADR-0232); les événements d'identité A28, A24, A37, A40 et A47 y sont rejetés AR, code 200 (type de message non pris en
  charge) — ils relèvent d'un flux `index-patient` (ADR-0065), sur son propre port. Un système source qui mêle ADT de
  séjour et d'identité sur une seule connexion doit les répartir entre deux flux (deux ports), sans quoi chaque
  événement d'identité lui revient en rejet.
- **Message trop volumineux : AR, code 102.** Un message au-delà de `telesoin.interfaces.hl7.taille-maximale` (1 Mio
  par défaut) n'est pas lu; il est rejeté AR avec ERR-3 = 102 (« Data type error » de la table 0357, qui n'a pas de code
  de taille) et le texte stable « Message de plus de N octets : refusé sans être lu. ». MSA-2 est vide, l'en-tête
  n'ayant pas été lu. Un émetteur qui filtre sur 102 doit distinguer ce cas par le texte d'ERR-8, et non le confondre
  avec un horodatage invalide.

---

## 7. Points à fixer (transmis à l'organisme ou à décider par le soumissionnaire)

| Réf. | Point | Qui |
|---|---|---|
| Q-13.1 | Valider la liste des références réglementaires (§ 1.2) et fixer la fréquence de la veille | Soumissionnaire (conseil juridique); l'organisme peut compléter la liste |
| Q-13.3 | ~~Désigner l'hébergeur~~ — **tranché le 2026-11-26 : Microsoft Azure** (ADR-0133). Reste : confirmation des lignes 2, 3, 5, 6, 10, 14 par les conditions de l'abonnement; signature de la matrice (dossier, S-03) | Soumissionnaire, Microsoft |
| Q-13.6 | CDN/WAF, coffre de secrets et supervision **retenus** (Azure, ADR-0133); billetterie réalisée (ADR-0105). Reste : la téléphonie sans frais | Soumissionnaire |
| Q-13.10 | Relever les dates de fin de soutien de chaque composante à la date du dépôt; décider de la migration Spring Boot 4.x | Soumissionnaire |
| Q-19.11 | Niveaux de service et coûts récurrents attendus par interface; fiches des interfaces HL7 / I-CLSC / index / DCI après QR-24 | Organisme, puis soumissionnaire |
| QR-31 | Passerelle d'interface locale requise ou non (§ 4) | Organisme (question existante) |
