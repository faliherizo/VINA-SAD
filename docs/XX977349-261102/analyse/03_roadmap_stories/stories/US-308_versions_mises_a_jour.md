# US-308 — Gérer versions et mises à jour sans retrait de fonctionnalité

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `plateforme` (catalogue de modules) |
| Force | SOURCE — Contrat 10.17, 10.21, 10.14, 13.03 d), 10.11, 10.27 |
| Priorité | P1 |
| Release | R3 |
| Dépend de | US-103 |
| ADR | — (s'appuie sur ADR-0005) |
| Maquette | SA-03 (onglet versions) |
| Écarts couverts | FONC-S12 |

## 1. Récit

**En tant que** super-administrateur,
**je veux** publier chaque version de la plateforme avec ses notes, ses changements par module et la preuve qu'aucune fonctionnalité importante n'est retirée,
**afin que** chaque établissement soit informé, puisse tester, et que le Contrat ne puisse pas être résilié pour régression.

## 2. Analyse

**Clauses.** 10.17 : mises à jour et rehaussements selon le **Devis**. 10.21 : toute défectuosité est
corrigée « par une mise à jour sans frais et dans un délai raisonnable ». 13.03 d) : résiliation possible
si une modification « a pour effet d'éliminer en totalité ou substantiellement une fonctionnalité
importante » ou de rendre la solution non conforme. 10.14 : remplacement de la solution = avis écrit,
équivalence, même prix ou inférieur. 10.11 / 10.27 : certifications (TGV) maintenues — une version majeure
peut exiger une revalidation (Q TGV).

**État actuel.** Version Maven unique `0.1.0-SNAPSHOT` (`telesoin-api/pom.xml`); aucun point d'API de
version, aucun registre de versions ni notes de version (`gitnexus query "version mise à jour publication"`
renvoie `ProtocoleVersionJpa` — versions de **protocoles cliniques**, sans rapport).

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-308-1 | Chaque module déclare sa version (semver) dans son `DescripteurDeModule`; le catalogue conserve l'historique des versions déployées. | ADR-0005 |
| RG-308-2 | Une version qui **retire** une permission, un type de référentiel, une entrée de navigation ou un point d'API d'un module actif chez au moins un tenant est **bloquée** au démarrage (test de compatibilité du catalogue), sauf dérogation écrite de chaque tenant concerné. | 13.03 d) |
| RG-308-3 | Les retraits passent par une période de dépréciation (durée = paramètre plateforme) avec avis aux tenants. | 13.03 d), 10.14 |
| RG-308-4 | Notes de version en français, par module, visibles dans l'espace admin de chaque tenant pour ses seuls modules actifs. | 10.03 a), c) |
| RG-308-5 | Fenêtres de maintenance et préavis : paramètres plateforme en attente du Devis. | 10.17, Q 40 |
| RG-308-6 | Les correctifs de défauts sont étiquetés « correctif — sans frais » et liés à la demande de soutien d'origine (US-307). | 10.21 |
| RG-308-7 | Une version marquée « impact certification » déclenche la tâche de revalidation TGV avant déploiement en production. | 10.27, Régie 1.06.21 c) |
| RG-308-8 | Les configurations des tenants (référentiels, formulaires, workflows) survivent à toute mise à jour; un test de migration sur copie anonymisée le prouve. | 10.17 |

## 4. Données

`version_plateforme` (numero, publiee_a, notes_ref, impact_certification bool),
`version_module` (module_cle, version, version_plateforme, changements jsonb : ajouts, dépréciations, retraits),
`derogation_retrait` (tenant_id, module_cle, element, accordee_par, reference_ecrit).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/version` | authentifié | plateforme | — |
| GET | `/api/admin/versions` (modules actifs du tenant) | `plateforme.versions.consulter` | plateforme | — |
| POST | `/api/exploitation/versions` | `plateforme.administrer` | plateforme | `RetraitNonAutorise`, `RevalidationTgvRequise` |
| POST | `/api/exploitation/versions/{v}/derogations` | `plateforme.administrer` | plateforme | `ReferenceEcriteManquante` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Équipe produit | Événement début | Candidate de version prête | — | — | — | 2 |
| 2 | CI | Tâche service | Comparer catalogue N et N-1 (permissions, référentiels, API, navigation) | — | Différentiel | — | 3 |
| 3 | CI | Passerelle XOR | Retrait sur module actif ? | — | — | — | 4 / 5 |
| 4 | Super-admin | Tâche utilisateur | Obtenir dérogation écrite par tenant, ou réintroduire | SA-03 | Dérogation | `plateforme.administrer` | 3 |
| 5 | CI | Tâche service | Migration de configuration sur copie anonymisée | — | Rapport | — | 6 |
| 6 | Super-admin | Passerelle XOR | Impact certification ? | SA-03 | — | — | 7 / 8 |
| 7 | Super-admin | Tâche utilisateur | Revalidation TGV avant production | — | Preuve | idem | 8 |
| 8 | Système | Tâche d'envoi | Publier notes et avis (préavis paramétré) | — | — | — | 9 |
| 9 | Système | Événement minuterie | Fenêtre de maintenance atteinte → déployer | — | — | — | 10 |
| 10 | Admin tenant | Tâche utilisateur | Consulter les notes de ses modules | Versions | — | `plateforme.versions.consulter` | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Retrait bloqué
  Étant donné le module "sad-planification" actif chez BSL
  Quand une version retire la permission "visite.replanifier"
  Alors la publication échoue avec "Retrait d'une capacité utilisée par BSL : dérogation écrite requise"

Scénario: Notes limitées aux modules actifs
  Quand l'administrateur de GASPESIE consulte les notes
  Alors il ne voit pas celles du module "telesurveillance" s'il est inactif chez lui

Scénario: Configuration conservée
  Après mise à jour, les 120 valeurs du référentiel "type-intervention" de BSL sont identiques
```

## 8. Tests

- Test de compatibilité du catalogue en CI (comparaison avec l'artefact de la version précédente).
- Test de migration Liquibase + configuration sur base PostgreSQL restaurée (Testcontainers).
- Domaine : règles de dérogation et dépréciation.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "version mise à jour publication"` (2026-11-16) | `ProtocoleVersionJpa`, `InterpreterLeDossier` — sans rapport : pas de gestion de versions de la plateforme |
| À exécuter | `gitnexus impact ConfigurationOpenApi` (exposition de la version), `detect-changes` |

## 10. Risques et questions ouvertes

- Exigences du Devis sur fréquence, approbation préalable et environnement d'acceptation (Q 8 section maintenance).
- Périmètre de revalidation TGV par version : à confirmer auprès du Bureau de certification du MSSS.
