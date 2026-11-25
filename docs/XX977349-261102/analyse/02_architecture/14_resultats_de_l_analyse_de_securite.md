# Analyse de sécurité outillée — 2026-11-24

> Résumé produit par `telesoin/outils/securite/analyser.sh` (ADR-0106) : ne pas éditer à la main, relancer l'analyse.

**Décision : ÉCHEC** — 1 vulnérabilité(s) bloquante(s) non acceptée(s), 2 acceptée(s) par exception, 1 analyse(s) en échec.

## Outils et bases

| Élément | Valeur |
|---|---|
| Trivy (image) | aquasec/trivy:0.58.1 |
| OWASP ZAP (image) | zaproxy/zap-stable:2.16.1 |
| npm | 10.9.4 |
| OWASP Dependency-Check | 12.1.3 |
| Révision analysée | 816f97cb-dirty |
| Horodatage | 20261124-212640 |
| Base NVD (Dependency-Check) | locale, NON mise à jour par cette exécution (--nvd-hors-ligne) |
| Trivy | 0.58.1 |
| Base Trivy (vulnérabilités), mise à jour | 2026-11-24T19:04:37.825391144Z |
| Base Trivy (Java), mise à jour | 2026-11-23T00:59:57.07158813Z |
| Dependency-Check (moteur) | 12.1.3 |
| OWASP ZAP | 2.16.1 |

## Analyses exécutées

| Analyse | État | Détail |
|---|---|---|
| trivy | ok | POM Maven, verrous npm (interface, mobile, outils) |
| npm-telesoin-ui | ok | npm 10.9.4, dépendances livrées (--omit=dev) |
| npm-telesoin-mobile | ok | npm 10.9.4, dépendances livrées (--omit=dev) |
| dependency-check | ok | base NVD locale, sans mise à jour |
| image-api | ok | image construite, analysée et inventoriée (CycloneDX) |
| image-ui | ok | image construite, analysée et inventoriée (CycloneDX) |
| zap-base | ok | zap-baseline.py, interface et relais nginx |
| zap-api | echec | voir journal.txt |

## Décompte par outil et cible

| Outil — cible | CRITIQUE | ELEVEE | MOYENNE | FAIBLE | INFO | Bloquantes | Acceptées |
|---|---:|---:|---:|---:|---:|---:|---:|
| dependency-check — telesoin-api | 0 | 0 | 2 | 0 | 0 | 0 | 0 |
| npm-audit — telesoin-mobile | 0 | 0 | 1 | 0 | 0 | 0 | 0 |
| trivy — depot | 0 | 0 | 1 | 0 | 0 | 0 | 0 |
| trivy — image-api | 2 | 0 | 4 | 0 | 0 | 0 | 2 |
| zap — api | 0 | 0 | 1 | 5 | 4 | 1 | 0 |
| zap — base | 0 | 0 | 1 | 2 | 3 | 0 | 0 |

## Bloquantes

| Outil | Cible | Identifiant | Composant | Version | Sévérité | Correctif | Exception |
|---|---|---|---|---|---|---|---|
| zap | api | zap-10010 | http://ui:8080 |  | FAIBLE |  | — |

## Acceptées par exception

| Outil | Cible | Identifiant | Composant | Version | Sévérité | Correctif | Exception |
|---|---|---|---|---|---|---|---|
| trivy | image-api | CVE-2026-47884 | org.springframework:spring-webmvc | 6.2.19 | CRITIQUE | 7.0.9 | C-2026-003, revue 2027-01-31 |
| trivy | image-api | CVE-2026-47890 | org.springframework:spring-webmvc | 6.2.19 | CRITIQUE | 7.0.9 | C-2026-003, revue 2027-01-31 |

