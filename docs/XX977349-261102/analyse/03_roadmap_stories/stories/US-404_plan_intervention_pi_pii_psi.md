# US-404 — Élaborer et réviser le PI / PII / PSI

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-plan` (dépend de `sad-evaluation`, `formulaires`, `workflows`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-403, US-208, US-408 |
| ADR | ADR-0004, ADR-0011 |
| Maquette | SAD-04 — Plan d'intervention |
| Écarts couverts | G-32 |

> **À confirmer par le Devis**
> - H1 : types de plans gérés. Usuellement **PI** (plan d'intervention disciplinaire), **PII** (interdisciplinaire) et **PSI** (plan de services individualisé, multi-établissements).
> - H2 : signature ou consentement de l'usager / représentant au plan.
> - H3 : périodicité de révision et règles d'approbation.

## 1. Récit

**En tant qu'** intervenant pivot,
**je veux** construire avec l'équipe et l'usager un plan d'objectifs et de moyens, le faire approuver puis le réviser,
**afin que** toutes les interventions découlent d'objectifs explicites.

## 2. Analyse

**État actuel.** Aucun plan dans `telesoin` : les protocoles de télésurveillance (`domain/protocole/*`)
fixent seuils et mesures mais pas d'objectifs cliniques. Les tâches (`domain/tache/Tache.java`, impact
gitnexus **20 symboles, 6 directs, 6 flux, CRITICAL**) peuvent porter les moyens planifiés mais ne
doivent pas être restructurées : on y fait référence sans modifier l'agrégat.

**Écart.** Agrégats `PlanIntervention`, `Objectif`, `Moyen`; types de plan, domaines d'objectif,
états et motifs de révision en référentiels; cycle de vie en workflow.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-404-1 | Le type de plan est un référentiel `type-plan` (attr. `est_interdisciplinaire`, `est_intersectoriel`, `exige_consentement_usager`, `periodicite_revision_jours`). |
| RG-404-2 | Un objectif porte un domaine (`domaine-objectif`), une échéance, un indicateur de résultat et un état (`etat-objectif`, attr. `est_atteint`, `est_abandonne`). |
| RG-404-3 | Un moyen désigne un responsable (compte ou partenaire externe), une fréquence et peut générer des visites (US-405). |
| RG-404-4 | Le plan suit le workflow `plan-sad` : seuls les états à `est_modifiable = true` permettent l'édition. |
| RG-404-5 | Une révision crée une nouvelle version; la précédente reste lisible. |
| RG-404-6 | Si `exige_consentement_usager`, l'approbation exige la trace du consentement (signature ou attestation par l'intervenant avec motif). |
| RG-404-7 | Révision échue = approbation + `periodicite_revision_jours` dépassée → tâche et indicateur US-413. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `plan_intervention` (id, tenant_id, episode_id, type_id, version, etat_id, approuve_a, prochaine_revision), `objectif`, `moyen`, `participant_plan` |
| Référentiels | `type-plan`, `domaine-objectif`, `etat-objectif`, `etat-plan` (attr. `est_modifiable`, `est_en_vigueur`), `motif-revision-plan`, `role-participant-plan` |
| Paramètres | `plan.rappel-revision-jours` (ENTIER 0..60, défaut 15) |
| Permissions | `plan.rediger`, `plan.approuver`, `plan.consulter` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/sad/episodes/{id}/plans` | `plan.rediger` | `sad-plan` | `ModuleInactif`, `EvaluationRequise` |
| PUT | `/api/sad/plans/{id}` | `plan.rediger` | `sad-plan` | `PlanNonModifiable`, `ConflitDeVersion` |
| POST | `/api/sad/plans/{id}/transitions` | `plan.approuver` | `sad-plan` | `ConsentementRequis`, `TransitionNonPermise` |
| POST | `/api/sad/plans/{id}/revisions` | `plan.rediger` | `sad-plan` | `MotifObligatoire` |
| GET | `/api/sad/episodes/{id}/plans?version=` | `plan.consulter` | `sad-plan` | `HorsPortee` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début | Évaluation signée (US-403) | — | — | — | 2 |
| 2 | Intervenant pivot | Tâche utilisateur | Crée le plan (type), invite les participants | SAD-04 | `plan_intervention` | `plan.rediger` | 3 |
| 3 | Équipe | Tâche utilisateur (multi-instance parallèle) | Chaque discipline propose objectifs et moyens | SAD-04 | `objectif`, `moyen` | `plan.rediger` | 4 |
| 4 | Intervenant pivot | Tâche utilisateur | Rencontre l'usager, recueille le consentement | SAD-04 | consentement | `plan.rediger` | 5 |
| 5 | Chef d'équipe | Tâche utilisateur | Approuve | SAD-04 | transition | `plan.approuver` | 6 |
| 6 | Système | Tâche service | Génère les besoins de visites (US-405) et la tâche de révision | — | `moyen`, `tache` | — | 7 |
| 7 | Système | Événement intermédiaire minuterie | Révision échue | — | — | — | 8 |
| 8 | Intervenant pivot | Tâche utilisateur | Révise (nouvelle version, motif) | SAD-04 | version | `plan.rediger` | 4 |
| 9 | Système | Événement fin | Fin d'épisode (US-411) clôt le plan | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Plan non modifiable une fois en vigueur
  Étant donné un plan dans un état dont est_modifiable vaut faux
  Quand je modifie un objectif
  Alors l'erreur « Ce plan est en vigueur : créez une révision » est affichée

Scénario: Consentement requis
  Étant donné un type de plan avec exige_consentement_usager vrai
  Quand j'approuve sans consentement
  Alors l'approbation est refusée avec ConsentementRequis

Scénario: Historique
  Quand je révise un plan
  Alors la version précédente reste consultable avec son auteur et sa date

Scénario: Accessibilité
  Alors la liste d'objectifs est navigable au clavier; l'état d'un objectif n'est pas communiqué par la seule couleur
```

## 8. Tests

- Domaine 100 % : versionnement, règles d'état par attributs, consentement.
- Contrat de port `DepotPlans` (JPA + mémoire).
- E2E : création → approbation → révision; axe-core dans chaque état.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus impact Tache --summary-only` | 20 symboles, 6 directs, 6 flux, **CRITICAL** — ne pas modifier l'agrégat; créer les tâches via `GererLesTaches` (impact 4, LOW) |

## 10. Risques et questions

- Le PSI implique des partenaires externes : comptes invités ou simple mention ?
- Format exigé pour la remise du plan à l'usager (PDF signé ?).
