# 06 — DevSecOps de la chaîne d'intégration et de livraison

> Décisions : ADR-0046 (nomenclature), ADR-0106 (porte de sécurité du poste), **ADR-0162** (livraison par paliers).
> Déroulement et réglages : [`05-pipeline-par-paliers.md`](05-pipeline-par-paliers.md). Secrets et identités :
> [`07-secrets-et-configuration-entra-id.md`](07-secrets-et-configuration-entra-id.md).
>
> Chaque contrôle est marqué **en place** (dans le dépôt, exécuté par la chaîne) ou **⛔ à activer** (réglage du dépôt
> ou de l'organisation, hors YAML). Rien n'a encore été exécuté sur GitHub ni Azure DevOps (doc 05 § 9).

## 1. Le flux de bout en bout

```mermaid
flowchart TB
  DEV([Développeuse<br/>branche de story]) -->|demande de fusion| PR
  subgraph PR["Demande de fusion vers develop / main"]
    direction LR
    PR1[Porte de sécurité<br/>Trivy fs · npm audit ·<br/>Dependency-Check · images · ZAP] --- PR2[Revue d'un pair<br/>+ vérifications requises]
    PR2 --- PR3[⛔ Analyse de code CodeQL<br/>⛔ Analyse des secrets<br/>+ protection à la poussée]
  end
  PR --> FUSION[(develop · main · étiquette vX.Y.Z signée)]
  FUSION --> ORCH
  subgraph ORCH["Orchestrateur — gabarits"]
    direction TB
    Q[Qualité de la chaîne<br/>essais des scripts ≥ 96 %/fichier ·<br/>actionlint · shellcheck · chart · compositions]
    B[Construction et essais<br/>construction → unitaires · intégration ×3 ·<br/>BDD → porte JaCoCo par classe ·<br/>ArchUnit · Karma]
    S[Porte de sécurité<br/>SCA · images · DAST ZAP<br/>registre d'exceptions daté]
    I[Images<br/>construites une fois · Trivy de l'image POUSSÉE ·<br/>signature cosign · SBOM CycloneDX ·<br/>provenance SLSA]
    Q --> I
    B --> I
    S --> I
  end
  I -->|manifeste par empreinte| P1
  subgraph PALIERS["Paliers"]
    direction LR
    P1[dev<br/>porte · déploiement ·<br/>essai de fumée · attestation] --> AP1{{Approbation<br/>humaine}} --> P2[preprod<br/>attestation dev exigée]
    P2 --> AP2{{Approbation humaine<br/>+ étiquette signée}} --> P3[prod<br/>attestation preprod exigée]
  end
  P3 --> RUN[(Exploitation<br/>journaux · alertes ·<br/>analyse hebdomadaire)]
  RUN -.->|lundi 10 h : nouvelle vulnérabilité<br/>sur dépendance inchangée| S
```

## 2. Contrôles par étape

| Étape | Contrôle | Outil | Bloquant | État |
|---|---|---|---|---|
| Demande de fusion | analyse des dépendances (SCA) | Trivy `fs`, `npm audit`, OWASP Dependency-Check (NVD) | critique/élevée non acceptée | **en place** (`securite-chaine-de-livraison.yml`) |
| | DAST de l'interface et de l'API | OWASP ZAP (base + OpenAPI), règles `zap-regles.tsv` | élevée | **en place** |
| | nomenclature des dépendances | CycloneDX (API, interface, mobile, images) | — | **en place** |
| | veille des dépendances | Dependabot (groupes, `develop`) | — | **en place** (`.github/dependabot.yml`); « security updates » ⛔ à activer |
| | analyse statique du code (SAST) | CodeQL (Java, TypeScript) | alerte élevée | ⛔ à activer : *Code security › Code scanning › Default setup* (gratuit, dépôt public); sur Azure DevOps : *GitHub Advanced Security for Azure DevOps* |
| | secrets dans le code | analyse des secrets + **protection à la poussée** | toute découverte | ⛔ à activer : *Secret scanning* et *Push protection*; Azure DevOps : idem par Advanced Security |
| | règles d'architecture | ArchUnit | violation | **en place** (Maven `verify`) |
| | revue | demande de fusion, pair, vérifications requises | — | ⛔ règles de protection de `develop` et `main` (doc 05 § 3) |
| Qualité de la chaîne | scripts de livraison essayés | `node --test`, ≥ 96 % des lignes **par fichier**, ≥ 92 % des branches | seuil | **en place** (`gabarit-qualite.yml`) |
| | workflows | `actionlint` (et `shellcheck` de chaque bloc `run`) | toute erreur | **en place** |
| | scripts shell | `shellcheck --severity=warning` sur les 28 `*.sh` versionnés (hors `.claude/`, outillage local en zsh) | avertissement | **en place** |
| | pipeline Azure DevOps | YAML lu, scripts `bash` / `inlineScript` passés à `shellcheck` (`verifier-azure-devops.py`) | avertissement | **en place** |
| | manifestes Kubernetes | `helm lint`, `kubeconform -strict`, Pod Security `restricted` (lecture seule, sans capacité, non root, mémoire bornée) pour chaque palier | violation | **en place** (`verifier-le-chart.sh --sans-grappe`) |
| | compositions Docker | `docker compose config` de chaque fichier, surcharges OVH comprises | refus | **en place** (`verifier-compose.sh`) |
| Construction | compilation et empaquetage | Maven `package` sans essais, classes partagées avec les étapes suivantes | échec | **en place** (`gabarit-construction-et-essais.yml`, tâche « API — construction ») |
| | essais unitaires, d'intégration (3 tranches), BDD | JUnit (profils `essais-unitaires`, `essais-integration`, `essais-bdd`), Testcontainers (PostgreSQL réel), Cucumber, Karma; classement vérifié par `CategoriesDesEssaisTest` (ADR-0183) | échec | **en place** (tâches parallèles) |
| | couverture | JaCoCo `check` global et **par classe** (≥ 96 %) sur les données fusionnées des étapes, seuils Karma | baisse | **en place** (tâche « API — porte de couverture », pom) |
| | mutation | PIT (domaine ≥ 90 %, application ≥ 96 %), profil Maven `mutation` | MSI sous le seuil | sur le poste; ⛔ pas encore dans la chaîne (durée : à planifier en exécution nocturne) |
| Images | construites une fois, poussées par empreinte | BuildKit (`docker/build-push-action`) | — | **en place** (`gabarit-images.yml`) |
| | vulnérabilités de l'image **poussée** | Trivy image, jugé par `evaluer.mjs` + `exceptions.tsv` (mêmes règles que le poste) | critique/élevée non acceptée | **en place** |
| | signature | cosign — sans clé sur GitHub (OIDC, Fulcio, Rekor), clé du Key Vault sur Azure DevOps | — | **en place** |
| | SBOM attaché | CycloneDX en attestation cosign; SBOM BuildKit | — | **en place** |
| | provenance | SLSA (`provenance: mode=max`), `actions/attest-build-provenance` | — | **en place** |
| Promotion | même empreinte d'un palier à l'autre | manifeste de livraison, `images.*.empreinte` du chart, `.env.livraison` OVH | étiquette refusée | **en place** |
| | palier inférieur franchi | attestation `palier-franchi/v1`, identité du gabarit (develop, main, étiquette) | absence | **en place** (`promotion.mjs`) |
| | étiquette signée (prod) | `git verify-tag`, signatures SSH, `signataires-autorises` | absence, signature inconnue | **en place** — liste ⛔ à remplir |
| | approbation humaine | environnements GitHub / Azure DevOps | refus, délai | ⛔ réglages (doc 05 § 3, § 4) |
| Déploiement | moindre privilège | identité de livraison par palier : utilisateur de SA grappe, écriture dans `telesoin` seulement, lecture du registre | — | **en place** (`configurer-entra`) — ⛔ à créer sur le locataire |
| | aucun secret Azure stocké | fédération OIDC (GitHub) / fédération d'identité de charge de travail (Azure DevOps) | — | **en place** |
| | hôte OVH authentifié | `StrictHostKeyChecking=yes`, `known_hosts` épinglé, clé par palier, compte non root | hôte inconnu | **en place** |
| | jeton du registre | entrée standard de `docker login`, `docker logout` après tirage, lecture seule | — | **en place** |
| | sauvegarde avant migration | `pg_dump -Fc` vérifié non vide (OVH); `helm --atomic` (AKS) | échec | **en place** |
| | coffre de clés préservé | aucune commande `down`, `-v`, `volume rm` (essai `ovh.test.mjs`) | — | **en place** |
| Vérification | essai de fumée | `/connexion`, version et environnement servis, relais vers l'API | échec → retour arrière | **en place** |
| Exploitation | analyse hebdomadaire | `schedule` du lundi : une dépendance inchangée peut devenir vulnérable | — | **en place** |

## 3. La chaîne de confiance d'une image

```mermaid
sequenceDiagram
    autonumber
    participant O as Orchestrateur (gabarit images)
    participant R as Registre (GHCR ou ACR)
    participant F as Fulcio / Rekor (GitHub) ou Key Vault (Azure DevOps)
    participant D as Gabarit de déploiement (palier N)
    participant A as AKS ou hôte OVH

    O->>R: poussée — telesoin-api@sha256:…
    O->>R: Trivy de l'image poussée → evaluer.mjs (exceptions.tsv)
    O->>F: certificat éphémère (OIDC de l'exécution) ou signature par la clé du coffre
    O->>R: signature, SBOM CycloneDX, provenance SLSA (artefacts OCI liés à l'empreinte)
    O-->>D: manifeste {version, images par empreinte}
    D->>R: cosign verify-attestation --type palier-franchi/v1 (palier N−1, même version)
    alt preuve absente, autre identité, autre version
        D-->>D: refus — rien n'est déployé
    else preuve valide
        D->>A: helm --atomic / docker pull @sha256 + compose up
        D->>A: essai de fumée public
        D->>R: attestation palier-franchi/v1 (palier N), signée
    end
```

## 4. Principes retenus

- **Une règle, un endroit** : la porte de sécurité est `outils/securite/analyser.sh` + `evaluer.mjs` (ADR-0106), la
  livraison est `deploiement/pipeline/livraison.mjs` (ADR-0162). Les YAML des deux orchestrateurs n'en recopient aucune.
- **Ce qui est promu est ce qui a été essayé** : l'empreinte, jamais l'étiquette; la preuve de palier est attachée à
  l'empreinte dans le registre.
- **Refus par défaut** : liste de signataires vide → pas de production; attestation illisible → pas de promotion;
  `.env` absent sur l'hôte → pas de déploiement; empreinte mal formée → rendu Helm refusé.
- **Aucun secret dans les journaux** : les secrets passent par l'entrée standard (`docker login`, `az keyvault secret
  set --file /dev/stdin`), jamais en argument; `--simulation` n'affiche que la mention « entrée standard fournie ».
- **Moindre privilège par palier** : une identité de livraison par palier, sans droit sur les autres; l'écriture au
  registre réservée à l'identité de construction, dans un job distinct de celui qui déploie.

## 5. Écarts connus (⛔)

- CodeQL, analyse des secrets et protection à la poussée : réglages à activer (§ 2).
- Les actions tierces sont épinglées par **version majeure** (`@v4`), comme le workflow existant : l'épinglage par
  empreinte de commit, recommandé, se fera avec Dependabot (`package-ecosystem: github-actions`), à ajouter.
- L'identité de livraison du palier reçoit *Azure Kubernetes Service RBAC Writer* sur l'espace de noms : son
  suffisance pour les `SecretProviderClass` (ressource personnalisée) est à vérifier sur la grappe; à défaut, un rôle
  personnalisé limité à l'espace de noms.
- L'essai de fumée ne remplace pas les E2E de la pile réelle (Playwright, axe-core) contre le palier : à brancher sur
  preprod quand elle existera.
