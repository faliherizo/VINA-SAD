# Registre des correctifs de sécurité

> Tenu selon la [politique de gestion des vulnérabilités et des correctifs](03_gestion_des_vulnerabilites_et_correctifs.md)
> (Devis 16.4, 16.5). Une entrée par vulnérabilité ou groupe de vulnérabilités d'un même composant,
> retenue au triage. Les entrées ne sont jamais effacées : une entrée close garde ses dates.

## 1. Gabarit d'une entrée

| Champ | Contenu |
|---|---|
| Identifiant | `C-AAAA-NNN` |
| Sources | Avis (CVE, GHSA), outil qui l'a relevé, date de publication |
| Composant | Paquet, version touchée, application (API, interface, mobile, image), chemin de dépendance |
| Classe | Classe de départ (CVSS ou outil) → classe retenue, **avec la justification** du relèvement ou de l'abaissement |
| Échéance | Date de publication + délai de la classe (critique : 72 h visé, 21 jours au plus) |
| Correctif | Version corrigée, demande de fusion, version livrée |
| Validation | Date et environnement (Test/Formation), essais exécutés |
| Production | Date de déploiement, délai obtenu (jours) |
| Mesure compensatoire | Nature, approbateurs, date, échéance de revue — ou « aucune » |
| État | Ouvert · Triage à valider · Corrigé · Clos (mesure compensatoire levée) |

## 2. Entrées

### C-2026-001 — `@angular/router` 21.2.20 (interface web)

| Champ | Contenu |
|---|---|
| Sources | GHSA-ff3f-86qr-9cv3, GHSA-62vg-58rm-qff7, GHSA-57xq-rjx2-v5xh — relevées par `npm audit` le 2026-11-20 |
| Composant | `@angular/router` 21.2.20 (`telesoin-ui`, dépendance directe), versions touchées 21.0.0 à 21.2.24 |
| Classe | Élevée (outil) → **Faible proposée** : les trois avis visent un déni de service du **rendu côté serveur (SSR)**. L'interface est compilée en fichiers statiques et servie par nginx (`telesoin-ui/Dockerfile`); ni `@angular/ssr` ni configuration SSR (`angular.json`) — le code vulnérable ne s'exécute pas côté serveur. |
| Échéance | Élevée : 2026-12-04 (14 jours); faible si l'abaissement est approuvé : prochaine version planifiée |
| Correctif | Montée de tous les paquets `@angular/*` à ≥ 21.2.25 ensemble (groupe Dependabot `angular`) |
| Validation | À faire : Karma, couverture, E2E et axe-core sur l'environnement de Test/Formation |
| Production | — |
| Mesure compensatoire | Aucune nécessaire si l'abaissement est approuvé (code non atteignable) |
| État | **Triage à valider** (responsable de la sécurité). La tâche `dependances-npm` de la CI reste rouge jusqu'au correctif : `npm audit` ne connaît pas d'exemption, c'est voulu. |

### C-2026-002 — Chaîne d'outils Expo (application mobile)

| Champ | Contenu |
|---|---|
| Sources | `npm audit --omit=dev` le 2026-11-20 : 15 paquets vulnérables (1 critique, 7 élevés, 7 modérés) |
| Composant | `telesoin-mobile` : `shell-quote` 1.8.4–1.10.0 (critique, GHSA-pqg4-j6r4-53mv, via `react-devtools-core`); `node-forge` ≤ 1.4.2 (élevée, 21 avis, via `@expo/cli`, `@expo/code-signing-certificates`); `zod` < 4.6.6, `compression` < 1.8.2 (via `@expo/cli`); `js-yaml` (via `@expo/xcpretty`); `source-map-js` (via `postcss`); `brace-expansion`, `glob`, `minimatch` (via `@expo/fingerprint`) |
| Classe | Critique / élevée (outil) → **Moyenne proposée** : tous ces paquets appartiennent à l'outillage de construction et au serveur de développement Expo (CLI, Metro, DevTools, signature de code) exécutés sur le poste ou en CI, **pas au paquet installé sur l'appareil** de l'intervenant. Exposition : poste du développeur et chaîne de construction. À confirmer par la nomenclature de l'application compilée (EAS Build) avant approbation. |
| Échéance | Critique : 2026-11-23 (72 h) / 2026-12-11 (21 jours) tant que l'abaissement n'est pas approuvé |
| Correctif | `npm audit fix` sans rupture pour les avis corrigeables; `@expo/fingerprint` exige une décision (correctif proposé = `expo@52`, régression majeure : **refusée**, attendre le correctif de la ligne Expo en usage) |
| Validation | À faire : `npm run verifier` (mobile), E2E mobile natif |
| Production | — |
| Mesure compensatoire | Proposée en attendant : aucune construction mobile hors de la CI; serveur de développement Expo jamais exposé hors du poste (`localhost`) |
| État | **Triage à valider** |

### Analyse API du 2026-11-20 — aucune entrée ouverte

OWASP Dependency-Check 12.1.3 sur les dépendances livrées de l'API (106 fichiers analysés) : **aucune
vulnérabilité**. Réserve : base NVD locale datée du 2026-10-26 (exécution hors mise à jour); la
tâche `dependances-api` de la CI rejoue l'analyse avec une base à jour.

## 3. Exemple de rapport mensuel remis à l'organisme

> **Rapport des vulnérabilités et correctifs — novembre 2026** (période du 2026-11-01 au 2026-11-30;
> état au 2026-11-20, premier rapport depuis la mise en service de l'outillage)

| Indicateur | Valeur |
|---|---|
| Analyses exécutées | API (Dependency-Check), interface et mobile (`npm audit`); images : à la première exécution de la CI |
| Nouvelles vulnérabilités retenues | 2 entrées (C-2026-001, C-2026-002) couvrant 16 paquets vulnérables |
| Critiques ouvertes | 1 paquet (`shell-quote`, outillage mobile) — échéance 72 h : 2026-11-23 |
| Corrigées pendant la période | 0 |
| Délai moyen de correction (critiques / élevées) | — (aucune fermeture) |
| Dépassements du plafond de 21 jours | 0 |
| Mesures compensatoires en vigueur | 0 approuvée; 1 proposée (C-2026-002) |
| Décisions demandées à l'organisme | Aucune; décisions internes : abaissements C-2026-001 et C-2026-002 |

Le rapport critique (dans les 24 h du triage) reprend la fiche de l'entrée concernée, l'exposition
réelle, la mesure en place et l'échéance.
