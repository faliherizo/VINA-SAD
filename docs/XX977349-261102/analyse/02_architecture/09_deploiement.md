# 9. Déploiement, environnements et chaîne de livraison

> Contraintes : tout l'hébergement au **Canada**, relève et sauvegardes comprises (Contrat 10.23.04),
> lieux nommés à l'annexe 7.00 **au dépôt** (Régie 1.06.02); aucun déploiement avant la
> certification **TGV** (Régie 1.06.21); préproduction incluse dans la destruction de fin de
> contrat (annexe 10.23.06 A).

## 9.1 Environnements

| Environnement | Usage | Données | Accès | Hébergement |
|---|---|---|---|---|
| Développement local | Poste de l'équipe (Docker Compose existant) | Synthétiques (modèle `demonstration`) | Équipe | Poste |
| Démonstration | Démonstrations, essais d'intégration sur une pile unique | Synthétiques | Équipe, invités | **OVH, VPS de Beauharnois** (`docs/deploiement/01-ovh-vps.md`) — jamais la production |
| Intégration | Chaque fusion sur `develop` : essais E2E, accessibilité, sécurité | Synthétiques | Équipe | Canada |
| Acceptation | Validation par les établissements, essais de conformité de l'organisme | Synthétiques ou anonymisées | Équipe + établissements | Azure, Canada Central (abonnement distinct) |
| Formation | Formation des utilisateurs (US-309) | Synthétiques réalistes | Établissements | Azure, Canada Central (abonnement distinct) |
| Préproduction | Répétition de la mise en production, de la relève et de la destruction | Synthétiques | Exploitation | Azure, Canada Central et Canada East, identique à la production |
| Production | Service | Réelles | Utilisateurs autorisés | **Microsoft Azure, Canada Central (principale) et Canada East (relève)** — ADR-0133 |

Aucune donnée réelle hors de la production. Comptes, secrets, bases et clés distincts par
environnement.

## 9.2 Topologie de production

> Topologie **logique**, indépendante du fournisseur. Sa réalisation sur Microsoft Azure (hébergeur de production
> désigné le 2026-11-26, ADR-0133) — services, schéma physique, ports, frontières de responsabilité — est au document
> [15](15_hebergement_de_production_azure.md). Cible non en service : aucun abonnement souscrit.

```mermaid
flowchart TB
  U[Utilisateurs<br/>réseau santé et Internet] --> WAF[Pare-feu applicatif web<br/>+ protection DDoS]
  WAF --> LB[Équilibreur TLS 1.2+]
  subgraph RP[Région canadienne principale]
    subgraph PUB[Zone exposée]
      LB
      WEB[Conteneurs web nginx ×2+]
    end
    subgraph APP[Zone applicative privée]
      API[Conteneurs API ×3+]
      ORD[Ordonnanceur ×1 actif]
      RT[Temps réel ×2]
    end
    subgraph DATA[Zone données privée]
      PG[(PostgreSQL primaire)]
      PGR[(Réplique synchrone)]
      OBJ[(Objets chiffrés)]
      KMS[KMS — clé par tenant]
    end
    subgraph OPS[Zone exploitation]
      BAS[Bastion à accès juste-à-temps<br/>MFA, session enregistrée]
      OBS[Observabilité]
    end
  end
  subgraph RR[Région canadienne de relève]
    PGD[(Réplique asynchrone)]
    BKP[(Sauvegardes immuables)]
    OBJ2[(Objets répliqués)]
  end
  LB --> WEB --> API
  API --> PG & OBJ & KMS
  ORD --> PG
  PG --> PGR
  PG -.-> PGD & BKP
  OBJ -.-> OBJ2
  BAS -.administration.-> APP & DATA
```

| Zone | Entrées autorisées | Sorties autorisées |
|---|---|---|
| Exposée | 443 depuis Internet (via WAF) | Zone applicative |
| Applicative | Depuis la zone exposée | Zone données; sorties nommées (relais de courriel, I-CLSC, IA autorisée) par liste blanche |
| Données | Depuis la zone applicative et le bastion | Région de relève (réplication) |
| Exploitation | VPN + MFA | Toutes les zones, journalisé |

## 9.3 Chaîne d'intégration et de livraison

```mermaid
flowchart LR
  DEV[Branche de story] --> PR[Demande de fusion vers develop]
  PR --> Q1[Construction + essais unitaires]
  Q1 --> Q2[Essais d'intégration<br/>PostgreSQL Testcontainers]
  Q2 --> Q3[Porte qualité<br/>couverture 96 % globale et par classe, MSI]
  Q3 --> Q4[Sécurité<br/>SAST, dépendances, secrets, SBOM, image]
  Q4 --> Q5[ArchUnit, schéma, zéro statique]
  Q5 --> Q6[E2E Playwright + axe-core, 4 largeurs]
  Q6 --> REV[Revue + gitnexus detect-changes]
  REV --> DEVELOP[(develop)]
  DEVELOP --> INTG[Déploiement auto : intégration]
  INTG --> ACC[Promotion : acceptation]
  ACC --> MAIN[(main, version étiquetée)]
  MAIN --> PREP[Préproduction : répétition]
  PREP --> PROD[Production : déploiement progressif]
```

| Règle | Détail |
|---|---|
| Branches | `main` = version en production; `develop` = intégration; une branche par story (`story/US-xxx-…`) |
| Fusion | Demande de fusion vers `develop`, toutes les portes vertes, revue d'un pair |
| Version | Étiquette sémantique sur `main`; notes de version en français (US-308) |
| Artefacts | Images de conteneurs signées, SBOM joint, construites une fois et promues sans reconstruction |
| Durée | Chaîne de PR < 20 min (essais unitaires < 60 s) |
| Retour arrière | Version précédente redéployable en < 10 min; migrations de schéma compatibles sur deux versions |

**Réalisation (ADR-0162).** La livraison suit trois paliers — **dev** (développement et essais), **preprod**,
**prod** — sur Azure (AKS) comme sur OVH (Compose, démonstration), avec une **approbation humaine** pour preprod et prod
(environnements GitHub ou Azure DevOps), une étiquette **signée** pour prod, et la preuve signée que chaque empreinte a
franchi le palier inférieur. Deux orchestrateurs — GitHub Actions (`.github/workflows/livraison-par-paliers.yml`) et
Azure DevOps (`azure-pipelines.yml`) — n'enchaînent que des **gabarits**; la logique commune, essayée, est dans
`telesoin/deploiement/pipeline/`. Correspondance avec le tableau du § 9.1 : « Intégration » ≈ palier **dev**;
« Préproduction » = **preprod**; « Production » = **prod** (Azure) — sur OVH, prod est le serveur de démonstration.
Acceptation et formation restent des déploiements distincts (`values-demonstration.yaml`). Détails :
`docs/deploiement/05-pipeline-par-paliers.md`, contrôles de sécurité : `06-devsecops-ci-cd.md`, secrets et Entra ID :
`07-secrets-et-configuration-entra-id.md`.

```mermaid
flowchart LR
  D[(develop)] -->|automatique| DEV[dev]
  M[(main)] --> DEV
  T[(vX.Y.Z signée)] --> DEV
  DEV -->|attestation dev + approbation| PRE[preprod]
  PRE -->|attestation preprod + approbation + étiquette signée| PROD[prod]
```

## 9.4 Infrastructure en code et configuration

| Élément | Outil (proposition) | Règle |
|---|---|---|
| Infrastructure | Terraform / OpenTofu | Régions canadiennes uniquement, vérifiées par politique (refus d'une autre région) |
| Déploiement applicatif | Manifestes Kubernetes ou service de conteneurs géré | Conteneurs non privilégiés, système de fichiers en lecture seule (déjà le cas dans `docker-compose.yml`) |
| Secrets | Coffre géré canadien | Jamais dans le dépôt (`.gitignore` racine), rotation; amorçage et rotation par `livraison.mjs amorcer-les-secrets`, identités fédérées par `configurer-entra` (ADR-0162, doc 07) |
| Configuration applicative | Variables d'environnement par environnement | **Aucune configuration métier** : celle-ci est dans les données de chaque tenant (PD-1) |
| Inventaire | Export automatique comparé au registre d'hébergement | Écart = alerte (US-311) |

## 9.5 Mise en service d'un établissement

| Étape | Acteur | Référence |
|---|---|---|
| 1. Inscrire le tenant, son contrat et sa région | Super-admin | P1, US-101 |
| 2. Appliquer le modèle de paramétrage | Super-admin | US-106 |
| 3. Activer les modules du bon de commande | Super-admin | P2, US-104 |
| 4. Ouvrir le premier compte administrateur | Super-admin | US-102 |
| 5. Ajuster listes, rôles, formulaires, organisation | Admin du tenant | P3, P4 |
| 6. Créer les comptes, former | Admin du tenant, formateurs | US-309 |
| 7. Pilote sur une équipe, puis vagues | Établissement, fournisseur | Roadmap R5-R6 |
| 8. Passer le tenant « actif » | Super-admin | US-101 |

## 9.6 Signature électronique par VinaSign (ADR-0093, ADR-0126)

Par défaut, aucune variable n'est requise : les actes sont scellés par la signature authentifiée interne. VinaSign
s'active par configuration, et chaque établissement le retient ou non.

**Variables d'environnement du serveur** (liaison Spring de `telesoin.signature-electronique.*`) :

| Variable | Rôle | Défaut |
|---|---|---|
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_SERVEUR` | Adresse de l'API de VinaSign | vide : VinaSign non offert |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_EMETTEUR` | Émetteur des jetons de VinaSign (audience de l'assertion; `…/attestations` pour l'attestation) | — |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_CLIENTID` | `client_id` de l'application cliente Télésoin | — |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_CLEPRIVEE` | Clé privée RSA PKCS#8 (PEM) de Télésoin — **au coffre**, jamais dans un fichier | — |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_KID` | Identifiant de la clé dans le JWKS enregistré | vide |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_ORIGINESIGNATAIRE` | Origine de l'interface du signataire (iframe), ex. `https://signer.vinasign.ca`; requise pour la signature personnelle | vide : signature personnelle non offerte |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_SECRETSWEBHOOK` | Un ou deux secrets HMAC des webhooks (rotation), séparés par une virgule — **au coffre** | vide : `POST /api/integrations/vinasign/evenements` répond 404 |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_TYPESIGNATAIRE` | Type de signataire du référentiel de VinaSign | `utilisateur-application` |
| `TELESOIN_SIGNATUREELECTRONIQUE_VINASIGN_DUREEENVELOPPEMINUTES` | Échéance d'une enveloppe de signature personnelle | 60 |
| `TELESOIN_SIGNATUREELECTRONIQUE_FOURNISSEUR`, `…_PARETABLISSEMENT_<CODE>` | Sceau des actes : `interne` ou `vinasign` (ADR-0093) | `interne` |
| `TELESOIN_SIGNATUREELECTRONIQUE_PERSONNELLE_PARETABLISSEMENT_<CODE>` | Établissement qui **exige** la signature personnelle : `vinasign` | aucun |
| `TELESOIN_SIGNATUREELECTRONIQUE_PERSONNELLE_NIVEAU`, `…_NIVEAUPARETABLISSEMENT_<CODE>` | Niveau exigé (`simple`, `renforce`) — D-04 | `renforce` |

**Variable de l'image de l'interface** : `TELESOIN_VINASIGN_ORIGINE` (même valeur que l'origine du signataire) ajoute
cette seule origine à `frame-src` de la politique de contenu; sans elle, aucune iframe tierce ne s'affiche.

Un fournisseur nommé (sceau ou signature personnelle) mais non configuré **fait refuser le démarrage**.

**Enregistrement de Télésoin chez VinaSign** (par l'exploitation de VinaSign, VS-011, VS-013, VS-091) :

1. Générer la paire RSA 2048 de Télésoin; déposer la clé privée au coffre; remettre le JWKS public (avec `kid`).
2. Enregistrer l'application cliente dans l'organisation de l'organisme, environnement de production, avec les
   portées `empreintes-signer` (sceau) et, pour la signature personnelle, `enveloppes-creer signataires-gerer
   enveloppes-envoyer enveloppes-lire sessions-creer`; déclarer l'**origine de Télésoin** (ex.
   `https://telesoin.organisme.ca`) parmi les origines d'intégration : c'est elle que `frame-ancestors` autorisera.
3. Créer la destination de webhooks `https://<télésoin>/api/integrations/vinasign/evenements` (événements
   `signer.signed`, `signer.declined`, `envelope.expired`, `envelope.cancelled`); déposer le secret remis au coffre,
   puis, à la rotation, les deux secrets le temps de la bascule.
4. Vérifier : un acte signé dans un établissement d'essai, puis « Vérifier la signature » au panneau.
