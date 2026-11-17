# US-207 — Concevoir et publier des formulaires dynamiques versionnés

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `formulaire` |
| Force | MANDAT (DYN-07, FONC-T05) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-202 |
| ADR | ADR-0010 |
| Maquette | TA-06 (concepteur de formulaires) |
| Écarts couverts | G-21 |

## 1. Récit

En tant qu'**administrateur clinique du tenant**, je veux concevoir un formulaire (évaluation, note,
demande) avec sections, champs typés, listes issues des référentiels, conditions et signatures, le
prévisualiser puis le publier, afin que les intervenants l'utilisent sans développement — et que chaque
réponse reste lisible selon la version qui a servi à la saisir.

## 2. Analyse

- **Existant** : moteur de questionnaires versionnés orienté usager — `domain/questionnaire/`
  (`BrouillonQuestionnaire`, `VersionQuestionnaire`, `Question`, `Choix`, `ConditionAffichage`,
  `RegleReponse`, `SerieDeQuestions`, `TypeQuestion`, `Licence`, `ProvenanceQuestionnaire`),
  `infrastructure/web/QuestionnaireController.java`, UI `fonctionnalites/questionnaires/`. Les choix
  sont saisis par question (pas de référentiel), `Licence` est une énumération (options en dur
  `questionnaires.ts:235-237`).
- **Manque** : généraliser en `formulaire_definition` / `formulaire_instance` /
  `formulaire_reponse_indexee` / `signature` (06 §6.7) : contexte d'usage (référentiel
  `contexte-formulaire` : demande, évaluation, visite, plan…), champs liés à un type de référentiel,
  champs calculés déclaratifs, sections répétables, champs indexés pour indicateurs et export,
  signatures requises par rôle de signature. Les questionnaires existants deviennent des définitions
  de contexte `questionnaire-usager` (migration).

## 3. Règles métier

- **RG-207-1** Une définition passe `BROUILLON → PUBLIE → RETIRE` (états du **moteur**, capacité); une version publiée est immuable.
- **RG-207-2** Chaque instance référence `definition_id` + `definition_version`; elle s'affiche toujours avec sa version.
- **RG-207-3** Les types de champ sont des capacités du moteur (texte, nombre, date, booléen, choix-référentiel, choix-multiple-référentiel, échelle, calculé, signature, pièce jointe); un champ de choix pointe vers un **type de référentiel**, jamais vers une liste locale.
- **RG-207-4** Conditions et calculs : expressions déclaratives d'un langage restreint, validées à la publication; **aucun script arbitraire**.
- **RG-207-5** La validation des réponses est faite **côté serveur** selon la version.
- **RG-207-6** Les champs marqués `indexe` sont recopiés dans `formulaire_reponse_indexee` (typés) pour recherche, indicateurs et export.
- **RG-207-7** Publication réservée à `formulaire.publier`, distincte de `formulaire.concevoir` (quatre yeux possible).
- **RG-207-8** Un formulaire sous licence (référentiel `regime-licence`, attribut `exige_droit_usage`) ne peut être publié sans référence de droit d'usage.
- **RG-207-9** Un formulaire d'un module inactif n'est pas proposé à la saisie; ses instances restent consultables et exportables.

## 4. Données

`formulaire_definition`, `formulaire_instance`, `formulaire_reponse_indexee`, `signature` (06 §6.7).
Types de référentiels : `contexte-formulaire` (attribut `module_cle`), `regime-licence` (remplace l'énumération `Licence`; `exige_droit_usage` bool), `role-signature` (`ordre` entier, `obligatoire` bool).
Permissions : `formulaire.concevoir`, `formulaire.publier`, `formulaire.saisir`, `formulaire.consulter`.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET / POST | `/api/admin/formulaires` | `formulaire.concevoir` | formulaire | `DefinitionInvalide` (liste d'erreurs) |
| PUT | `/api/admin/formulaires/{id}` | idem | formulaire | `VersionPubliee`, `ConflitDeVersion` |
| POST | `/api/admin/formulaires/{id}/publication` | `formulaire.publier` | formulaire | `ExpressionInvalide`, `DroitDUsageManquant` |
| POST | `/api/admin/formulaires/{id}/retrait` | idem | formulaire | — |
| GET | `/api/formulaires/{code}/version-courante?contexte=` | `formulaire.saisir` | formulaire | `ModuleInactif` |
| POST / PUT | `/api/formulaires/instances[/{id}]` | idem | formulaire | `ReponsesInvalides` (par champ), `InstanceVerrouillee` |
| POST | `/api/formulaires/instances/{id}/signatures` | selon `role-signature` | formulaire | `SignatureNonAutorisee`, `OrdreDeSignature` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Concepteur | Événement début | Créer un brouillon (contexte, code) | TA-06 | écrit définition | `formulaire.concevoir` | 2 |
| 2 | Concepteur | Tâche utilisateur | Ajouter sections, champs, référentiels, conditions | TA-06 | — | idem | 3 |
| 3 | Concepteur | Tâche utilisateur | Prévisualiser (rendu réel, réponses fictives) | TA-06 | — | idem | 4 |
| 4 | Système | Tâche service | Valider schéma et expressions | — | — | — | 5 |
| 5 | Publieur | Tâche utilisateur | Publier | TA-06 | écrit statut PUBLIE | `formulaire.publier` | 6 |
| 6 | Intervenant | Tâche utilisateur | Saisir une instance dans son contexte | Écran métier | écrit instance, index | `formulaire.saisir` | 7 |
| 7 | Signataire(s) | Tâche utilisateur | Signer dans l'ordre requis | Écran métier | écrit `signature` | selon rôle | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Version figée
  Étant donné 40 instances de "evaluation-chute" v1
  Quand je publie v2 avec un champ supplémentaire
  Alors les 40 instances s'affichent selon v1 et les nouvelles utilisent v2

Scénario: Choix issu d'un référentiel
  Quand j'ajoute un champ choix lié à "type-aide-technique"
  Alors la saisie propose les valeurs actives du tenant, sans liste locale

Scénario: Expression invalide
  Quand je publie une condition qui référence un champ inexistant
  Alors "ExpressionInvalide" nomme le champ et la publication est refusée

Scénario: Validation serveur
  Quand un client envoie une réponse hors bornes en contournant l'UI
  Alors l'API répond "ReponsesInvalides" pour ce champ

Scénario: Accessibilité TA-06 et formulaires rendus
  Alors le concepteur est utilisable au clavier (ajout, réordonnancement par boutons), les formulaires rendus ont fieldset/legend par section, erreurs liées aux champs avec résumé focalisable, aucune violation axe-core dans chaque état, 4 largeurs
```

## 8. Tests

- Unitaires : moteur (validation de schéma, évaluateur d'expressions, versions) — 100 %; mutation ≥ 90 % sur l'évaluateur.
- Intégration Testcontainers : migration des questionnaires existants (réponses relues à l'identique).
- Contrat : `DepotFormulaires` JPA + double.
- E2E : concepteur → publication → saisie → signature. Fuzzing des expressions (entrées hostiles).

## 9. Impact gitnexus

```bash
gitnexus query "questionnaire version publication"
gitnexus context VersionQuestionnaire          # impact non résolu par l'index (UNKNOWN) : compléter par grep
gitnexus context QuestionnaireController
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Outils standardisés sous licence (OEMC, SMAF) : droits d'usage et fidélité de la mise en forme — à confirmer (US-403).
- ADR requis : ADR-0010.
