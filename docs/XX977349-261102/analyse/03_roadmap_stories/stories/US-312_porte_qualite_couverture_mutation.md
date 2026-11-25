# US-312 — Remonter la porte qualité à 96 % par classe et mesurer le MSI

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle (qualité transverse) |
| Module | — (chaîne de construction) |
| Force | Standard interne (CLAUDE.md « Porte de qualité »); appui contractuel indirect : Régie 1.12.01 g) h) essais de conformité, Contrat 10.21 garantie, 13.03 d) |
| Priorité | P0 |
| Release | R1 (préalable à toute story suivante) |
| Dépend de | — |
| ADR | — |
| Maquette | — |
| Écarts couverts | G-50, G-51, G-52 (partie porte), voir §10 sur G-50 |

## 1. Récit

**En tant que** responsable de la qualité,
**je veux** une porte automatisée qui échoue si la couverture agrégée descend sous 96 %, si **une seule classe** est sous 96 %, ou si le score de mutation baisse,
**afin que** chaque story ajoutée au produit soit testée uniformément et que le chiffre ne masque aucune classe critique.

## 2. Analyse

**Exigence.** Couverture agrégée ≥ 96 % lignes, ≥ 92 % branches; **chaque classe** ≥ 96 % lignes
(`COUNTER=LINE`, `VALUE=COVEREDRATIO`, `ELEMENT=CLASS`); domaine 100 %; MSI ≥ 80 % global, ≥ 90 % domaine;
cliquet; exclusions **nominatives** justifiées; UI ≥ 96 %.

**État actuel vérifié** (lecture de `telesoin-api/telesoin-couverture/pom.xml`, `telesoin-api/*/pom.xml`,
`telesoin-ui/outils/verifier-couverture-ui.mjs`, `telesoin-mobile/package.json`) :

| Élément | Constat | Conforme ? |
|---|---|---|
| Rapport agrégé JaCoCo | `report-aggregate` + `merge` de tous les `jacoco.exec` (porte « qui laissait tout entrer » corrigée) | Oui |
| Seuil agrégé lignes | `BUNDLE LINE ≥ 0.965` (cliquet au niveau atteint 96,44 %) | Oui |
| Seuil agrégé branches | `BUNDLE BRANCH ≥ 0.940` | Oui (≥ 92 %) |
| Domaine | `PACKAGE ca.vinaitsolution.telesoin.domain.*` LINE et BRANCH = 1.00 | Oui |
| **Règle par classe** | **Absente** (aucun `<element>CLASS</element>`) | **Non** |
| Exclusions | `**/infrastructure/persistance/*Jpa*.class` (**motif** de paquet) + `**/ApplicationTelesoin.class` | **Partiel** : le motif `*Jpa*` exclut aussi le prochain adaptateur JPA non relu |
| PIT domaine | `telesoin-domain/pom.xml` : `mutationThreshold` 90 | Oui |
| PIT application | `telesoin-application/pom.xml` : `mutationThreshold` 96 | Oui |
| PIT infrastructure | Aucun seuil | **Non mesuré** (MSI global inconnu) |
| ArchUnit | Présent (`telesoin-bootstrap`, archunit-junit5 1.3.0) | Base disponible |
| UI | `verifier-couverture-ui.mjs` (US-464) : agrégé ≥ 99 % de lignes, 94 % de branches, 99 % de fonctions; **chaque fichier instrumenté ≥ 96 %** de lignes, nommé sinon; 100 % de la logique sans rendu instrumentée, hors deux exclusions nommées et vérifiées; composants jamais instrumentés : vérifiés par Playwright | Oui pour la logique et les composants instrumentés; les autres écrans restent hors du rapport unitaire |
| Mobile | `npm test` : « Aucun essai unitaire » — parcours éprouvés par E2E uniquement | **Non** : non mesuré = 0 % |

## 3. Règles métier (règles de la porte)

| ID | Règle |
|---|---|
| RG-312-1 | Ajouter une règle JaCoCo `CLASS` / `LINE` / `COVEREDRATIO` / `minimum 0.96` sur le rapport fusionné; le rapport nomme chaque classe fautive et son taux. |
| RG-312-2 | Remplacer le motif `*Jpa*` par la **liste nominative** des entités JPA exclues, chacune avec son motif en commentaire; une nouvelle entité n'est exclue qu'après relecture. |
| RG-312-3 | Ajouter PIT à `telesoin-infrastructure` et une porte MSI agrégée ≥ 80 % (cliquet au niveau atteint s'il est supérieur). |
| RG-312-4 | UI : instrumenter les composants dans les tests unitaires **ou** les exécutions Playwright (istanbul via `vite-plugin-istanbul`/`@cypress/code-coverage` équivalent pour Playwright) et fusionner les rapports; plancher porté par paliers à 96 % (cliquet), Stryker pour le MSI UI. |
| RG-312-5 | Mobile : tests unitaires Jest sur la file d'envoi hors ligne et les services (`src/services`), seuil 96 % par fichier; la future application intervenant (US-406/407) naît sous cette porte. |
| RG-312-6 | Cliquets : toute baisse fait échouer la construction, même au-dessus du seuil (valeurs de référence versionnées dans le dépôt). |
| RG-312-7 | Rattrapage **classe par classe** : ouvrir la classe, identifier la décision non couverte, écrire le test de cette décision — jamais de test sans assertion (le MSI le détecterait). |
| RG-312-8 | Tests d'architecture « zéro statique » (08 §8.5) : ArchUnit liste blanche d'énumérations techniques, test de schéma sans `CHECK … IN`, test UI sans `<option value=` littéral ni tableau constant de valeurs métier. |
| RG-312-9 | Budgets : unitaires < 60 s; chaîne de PR < 20 min (PIT incrémental `withHistory`). |

## 4. Données

Fichiers de référence des cliquets (`qualite/cliquets.json` : couverture par module, MSI par module, part UI
instrumentée). Rapports publiés comme artefacts de CI.

## 5. API

Sans objet (chaîne de construction). Le script `verifier-adresses-orphelines` existant (règle mémoire) est
intégré à la même porte.

## 6. Parcours BPMN 2.0 — porte de PR

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Développeur | Événement début | Pousser une PR | — | Diff | — | 2 |
| 2 | CI | Tâche service | `gitnexus detect-changes` : symboles et flux touchés | — | Rapport | — | 3 |
| 3 | CI | Passerelle AND (divergente) | Lancer tests API, UI, mobile, PIT incrémental, ArchUnit | — | — | — | 4 |
| 4 | CI | Passerelle AND (convergente) | Fusionner rapports JaCoCo / istanbul / PIT / Stryker | — | — | — | 5 |
| 5 | CI | Tâche règle métier | Agrégé ≥ 96 %, chaque classe ≥ 96 %, MSI ≥ seuils, cliquets non régressés | — | Cliquets | — | 6 |
| 6 | CI | Passerelle XOR | Porte franchie ? | — | — | — | 7 / 8 |
| 7 | CI | Événement fin | PR intégrable; cliquets relevés si dépassés | — | — | — | — |
| 8 | Développeur | Tâche utilisateur | Lire les classes fautives nommées, écrire les tests de décision | — | — | — | 1 |

## 7. Critères d'acceptation

```gherkin
Scénario: Une classe sous 96 % fait échouer la construction
  Étant donné la classe "GererLesEtablissements" couverte à 90 % et un agrégé à 97 %
  Quand on lance "mvn verify"
  Alors la construction échoue avec "GererLesEtablissements : lignes 90,0 % < 96 %"

Scénario: Exclusion nominative
  Quand une nouvelle entité "SignatureJpa" est ajoutée sans test
  Alors elle n'est pas exclue automatiquement et la porte par classe échoue

Scénario: Cliquet
  Étant donné un agrégé de référence 96,44 %
  Quand une PR le fait passer à 96,30 %
  Alors la construction échoue bien que le seuil de 96 % soit respecté

Scénario: MSI
  Quand le MSI du domaine passe sous 90 %
  Alors la construction échoue et liste les mutants survivants
```

## 8. Tests

La story est elle-même vérifiée par des **tests de la porte** : un module témoin volontairement sous-couvert
dans un projet de test doit faire échouer la construction (sinon la porte ne garde rien).

## 9. Impact gitnexus

| Commande | Usage |
|---|---|
| `gitnexus detect-changes` | Étape 2 de la porte : limiter PIT incrémental aux symboles touchés |
| `gitnexus analyze --skip-git --skip-agents-md .` | Réindexation après changement structurel (le dépôt n'est pas un dépôt git) |
| `gitnexus query "<classe fautive>"` | Retrouver les flux qui exercent une classe à rattraper avant d'écrire ses tests |

## 10. Risques et questions ouvertes

- **Incohérence G-50** : l'analyse d'écarts reprend « 94,4 % » du `telesoin/README.md` comme couverture agrégée serveur. La configuration réelle impose 96,5 % agrégé (cliquet à 96,44 %); le chiffre 94,4 % provient de l'ancienne porte **UI** qui ne mesurait que 7 fichiers sur 46 (commentaire de `verifier-couverture-ui.mjs`). L'écart réel n'est pas « −1,6 pt global » mais : règle par classe absente, exclusion par motif, PIT infrastructure absent, UI plafonnée à 85 % hors écrans, mobile non mesuré. Le README est à corriger.
- Instrumenter Playwright alourdit la chaîne : vérifier le budget de 20 min.
