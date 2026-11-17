# US-403 — Réaliser une évaluation standardisée signée

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-evaluation` (dépend de `formulaires`, `sad-demande`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R3 |
| Dépend de | US-207, US-401, US-408 (signature) |
| ADR | ADR-0010 |
| Maquette | SAD-03 — Évaluation |
| Écarts couverts | G-21, G-31 |

> **À confirmer par le Devis**
> - H1 : outils d'évaluation exigés. Usuellement l'**OEMC** (outil d'évaluation multiclientèle) et l'**ISO-SMAF** pour la clientèle SAPA; évaluations disciplinaires (ergothérapie, nutrition, travail social).
> - H2 : droits d'usage des outils (licences) et algorithmes de calcul (profil ISO-SMAF) — fournis par qui ?
> - H3 : évaluation initiale + réévaluations périodiques (périodicité par programme).

## 1. Récit

**En tant que** professionnel,
**je veux** remplir l'évaluation exigée par mon établissement dans un formulaire versionné, puis la signer,
**afin que** le plan d'intervention s'appuie sur une évaluation complète, datée et attribuable.

## 2. Analyse

**État actuel.** Le moteur de questionnaires versionnés existe (`domain/questionnaire/*`; `gitnexus query
"questionnaire version publier"` → flux `Publier → Code`, `Publier → Etablissement`, persistance
`infrastructure/persistance/QuestionnaireJpa.java`). Il est orienté usager (fiches à remplir à domicile),
sans sections conditionnelles complexes, sans calcul de score, sans signature. `TypeQuestion` et
`Licence` sont des énumérations; `TypeQuestion` reste une capacité du moteur, `Licence` devient un référentiel.

**Écart.** Une évaluation = instance de formulaire (US-207) de contexte `evaluation-sad`, liée à un
épisode, avec calculs déclaratifs (score), signature (US-408) et réévaluation programmée.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-403-1 | Le type d'évaluation est un référentiel `type-evaluation` (attr. `formulaire_code`, `periodicite_jours`, `profession_requise_ids`, `regime_licence_id`). |
| RG-403-2 | L'évaluation référence la **version** du formulaire utilisée; une nouvelle version publiée n'altère pas les évaluations existantes. |
| RG-403-3 | Seul un compte dont la profession figure dans `profession_requise_ids` peut signer. |
| RG-403-4 | Une évaluation signée est immuable; une correction crée une nouvelle version liée (US-408). |
| RG-403-5 | Les scores sont calculés par expressions déclaratives du formulaire, jamais par code propre à un outil. |
| RG-403-6 | À la signature, la date de réévaluation = signature + `periodicite_jours` et une tâche est créée. |
| RG-403-7 | Un outil sous licence n'est publiable que si le régime de licence porte `droit_usage_confirme = true`. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `evaluation` (id, tenant_id, episode_id, type_id, formulaire_instance_id, etat_id, prochaine_reevaluation, signee_a) |
| Référentiels | `type-evaluation` (attr. ci-dessus) · `etat-evaluation` (attr. `est_signee`, `est_modifiable`) · `regime-licence-outil` (attr. `droit_usage_confirme`) |
| Paramètres | `evaluation.rappel-reevaluation-jours` (ENTIER 0..60, défaut 14) |
| Permissions | `evaluation.saisir`, `evaluation.signer`, `evaluation.consulter` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/sad/episodes/{id}/evaluations` | `evaluation.saisir` | `sad-evaluation` | `ModuleInactif`, `TypeEvaluationInactif` |
| PUT | `/api/sad/evaluations/{id}/reponses` | `evaluation.saisir` | `sad-evaluation` | `EvaluationVerrouillee`, `FormulaireInvalide`, `ConflitDeVersion` |
| POST | `/api/sad/evaluations/{id}/signature` | `evaluation.signer` | `sad-evaluation` | `ProfessionNonHabilitee`, `ChampsObligatoiresManquants` |
| GET | `/api/sad/episodes/{id}/evaluations` | `evaluation.consulter` | `sad-evaluation` | `HorsPortee` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (signal) | Épisode ouvert ou réévaluation échue → tâche d'évaluation | — | `tache` | — | 2 |
| 2 | Professionnel | Tâche utilisateur | Choisit le type d'évaluation | SAD-03 | `type-evaluation` | `evaluation.saisir` | 3 |
| 3 | Professionnel | Tâche utilisateur | Remplit les sections (sauvegarde de brouillon) | SAD-03 | `formulaire_instance` | `evaluation.saisir` | 4 |
| 4 | Système | Tâche de règle métier | Valide, calcule les scores | — | réponses | — | 5 |
| 5 | Système | Passerelle XOR | Valide ? | — | — | — | 6 / 3 |
| 6 | Professionnel | Tâche utilisateur | Signe | SAD-03 | `signature` | `evaluation.signer` | 7 |
| 7 | Système | Tâche service | Verrouille, programme la réévaluation, notifie l'intervenant pivot | — | `evaluation`, `tache` | — | 8 |
| 8 | Système | Événement fin | Évaluation disponible pour le PI (US-404) | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Version figée
  Étant donné une évaluation signée sur la version 3 du formulaire « OEMC »
  Quand l'admin publie la version 4
  Alors l'évaluation s'affiche toujours selon la version 3

Scénario: Profession non habilitée
  Étant donné un type d'évaluation exigeant la profession « Ergothérapeute »
  Quand une infirmière tente de signer
  Alors l'erreur « Votre profession ne permet pas de signer cette évaluation » est affichée

Scénario: Module inactif
  Quand le module sad-evaluation est désactivé
  Alors l'onglet Évaluations disparaît du dossier et l'API répond 404 erreur.module-indisponible
  Et les évaluations existantes restent incluses dans l'export du tenant (US-303)

Scénario: Accessibilité
  Alors chaque section est un fieldset avec legend; les erreurs sont reliées aux champs (aria-describedby) et résumées en tête
```

## 8. Tests

- Domaine : verrouillage après signature, calcul de réévaluation, habilitation par profession (attribut).
- Moteur de formulaire : calcul de score par expression déclarative (jeux de cas), aucune exécution de script arbitraire.
- E2E : brouillon → signature → affichage en lecture seule; axe-core en états brouillon, erreur, signé.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "questionnaire version publier"` | Flux `Publier → Code` (5 étapes), `Publier → Etablissement`, `Publier → PossedeUnDes`; adaptateur `QuestionnaireJpa` |
| `gitnexus impact Questionnaire --summary-only` | Non résolu (`UNKNOWN`, nom ambigu) — exécuter avec `-f` sur le fichier ciblé avant modification |

## 10. Risques et questions

- Licence de l'OEMC/ISO-SMAF et algorithme de profil : fournis par le MSSS ? Intégration avec un outil provincial existant ?
- Les évaluations doivent-elles être transmises à un autre système (ex. RSIPA) ?
