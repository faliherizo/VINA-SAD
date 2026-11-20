# ADR-0046 — Chaîne de livraison : nomenclature CycloneDX, analyse des dépendances et des images, politique des correctifs

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis **13.11** (SBOM), **16.3** (inventaire des composantes), **16.4** (processus de
  gestion des vulnérabilités), **16.5** (correctif critique ≤ 3 semaines sauf mesure compensatoire),
  **14.7** (processus de changement) — lot TI 14.
- **Dépend de** : ADR-0038 (notes de version publiées avant la date d'effet), architecture 05 § 5.3-5.4
  et 09 § 9.3.
- **Questions liées** : Q-16.5 (approbateur d'une mesure compensatoire chez l'organisme), Q-14.7
  (processus d'acceptation d'un changement majeur).

## Contexte et problème

L'architecture prévoyait une nomenclature jointe à chaque version, l'analyse des dépendances et des
images et des correctifs critiques sous 72 h (05 § 5.3-5.4, 09 § 9.3), mais **rien n'était outillé** :
ni greffon CycloneDX, ni analyse de dépendances, ni CI (`.github/` absent). La construction de l'équipe
est **hors ligne** (`mvn -o`) : un greffon absent du dépôt Maven local ne peut pas être ajouté à la
construction par défaut sans la casser. Le Devis exige en outre un processus **écrit** (vulnérabilités,
changements) et un **exemple de rapport**.

## Facteurs de décision

- Format de nomenclature reconnu, lisible par les outils de l'organisme, couvrant Java, npm et images.
- Ne jamais casser `mvn -o -q clean verify` ni les essais de l'interface.
- Une seule commande pour produire toutes les nomenclatures, utilisable aussi sans réseau.
- Outils libres, sans compte tiers obligatoire, sans secret dans le dépôt.
- Délai de correction fondé sur le risque **et** plafond contractuel de 21 jours vérifiable au registre.

## Options envisagées

### A. Format de nomenclature
1. **CycloneDX 1.6 (JSON)** — outils officiels pour Maven, npm et images (Trivy), conçu pour la sécurité
   (purl, empreintes, VEX).
2. SPDX 2.3 — norme ISO, orientée licences; outillage Maven moins répandu.

### B. Production de la nomenclature
1. Greffon dans la construction par défaut — casse la construction hors ligne.
2. **Profil Maven `sbom` + script npm `sbom` (outils de référence, réseau) et un générateur de repli
   hors ligne** lisant les verrous, réunis par `outils/produire-sbom.sh`.
3. Syft sur les répertoires et les images — un binaire de plus à installer, mêmes limites hors ligne.

### C. Analyse des vulnérabilités
1. **OWASP Dependency-Check (Maven) + `npm audit` + Trivy (images) + Dependabot (veille et demandes de
   fusion)**.
2. Snyk / Mend — services tiers à compte, données du dépôt envoyées hors du contrôle de l'équipe.
3. Renovate au lieu de Dependabot — plus souple (regroupements, calendrier), mais application ou
   service à héberger; Dependabot est intégré à GitHub, sans secret.

## Décision

- **A1** : CycloneDX 1.6 JSON (et XML pour l'API).
- **B2** :
  - `telesoin-api/pom.xml`, profil `sbom` : `cyclonedx-maven-plugin` 2.9.1, `makeAggregateBom`
    (compile + runtime, sans essais) → `target/telesoin-api.cdx.{json,xml}`.
  - `telesoin-ui` et `telesoin-mobile`, script `sbom` : `@cyclonedx/cyclonedx-npm` 7.0.1
    `--package-lock-only --omit dev --output-reproducible` (le verrou suffit, aucune installation).
  - `telesoin/outils/sbom/nomenclature-hors-ligne.mjs` : repli CycloneDX 1.6 sans réseau depuis
    `package-lock.json` et `mvn -o dependency:list` (purl, SHA-256 des jars lus dans `~/.m2`, SHA-512
    et licences npm); 19 essais, 100 % des lignes. Il ne fournit ni graphe de dépendances ni licences
    Maven : il sert au poste et au contrôle, **jamais de nomenclature livrée**.
  - `telesoin/outils/produire-sbom.sh [--reseau]` : une commande, sortie `telesoin/livrables/sbom/`
    (non versionnée) avec `SHA256SUMS`; en mode réseau, images par Trivy si présent.
- **C1** :
  - Profil Maven `vulnerabilites` : Dependency-Check 12.1.3 `aggregate`, échec à CVSS ≥ 7,
    exemptions datées dans `dependency-check-exemptions.xml` (chacune liée au registre), clé NVD lue
    dans la variable `NVD_API_KEY` (jamais dans le dépôt). Le greffon refuse `-o`; hors ligne on
    l'exécute sans `-o` avec `-Ddependency-check.autoUpdate=false` (base locale).
  - Script `audit:vulnerabilites` (interface, mobile) : `npm audit --omit=dev --audit-level=high`.
  - `.github/dependabot.yml` (Maven, npm ×2, Docker ×2, actions) et
    `.github/workflows/securite-chaine-de-livraison.yml` (nomenclature, Dependency-Check, npm audit,
    Trivy; PR, fusion, étiquette, chaque lundi; `permissions: contents: read`).
- **Politique** : [03_gestion_des_vulnerabilites_et_correctifs.md](../03_gestion_des_vulnerabilites_et_correctifs.md)
  (critique : 72 h visé, **21 jours au plus**; mesure compensatoire approuvée, datée, revue tous les
  21 jours), [registre](../04_registre_des_correctifs.md) avec exemple de rapport,
  [processus de changement](../05_processus_de_changement.md).

## Conséquences

- **Positives** : nomenclatures produites et comparables (repli et référence retrouvent les mêmes paquets
  tiers : API 137, interface 22, mobile 479); premières analyses réelles inscrites au registre (C-2026-001,
  C-2026-002); construction hors ligne inchangée.
- **Négatives** : la CI n'a jamais tourné (dépôt distant sans Actions activées); ses tâches
  `dependances-npm` seront **rouges** dès la première exécution tant que C-2026-001 et C-2026-002 ne
  sont pas corrigées — c'est la porte qui fonctionne. Les actions GitHub sont épinglées par étiquette,
  pas par empreinte de commit.
- **À surveiller** : l'âge de la base NVD locale (Dependency-Check hors ligne ne voit pas les avis
  postérieurs); la nomenclature mobile décrit le projet npm, pas encore le paquet compilé (EAS Build).

## Options écartées

- **A2 SPDX** : utile pour les licences; peut être dérivé de CycloneDX si l'organisme l'exige.
- **B1** : casse `mvn -o`. **B3 Syft** : n'apporte rien que Trivy ne donne déjà pour les images.
- **C2 Snyk / Mend** : compte tiers et envoi du code hors contrôle. **C3 Renovate** : à reconsidérer si
  les regroupements de Dependabot ne suffisent pas.

## À valider

1. Abaissements proposés au registre (C-2026-001 : SSR non utilisé; C-2026-002 : outillage Expo hors
   du paquet installé).
2. Approbateur d'une mesure compensatoire côté organisme (Q-16.5) et processus d'acceptation (Q-14.7).
3. Épinglage des actions par empreinte (SHA) et signature des images (cosign) — non outillés ici.
