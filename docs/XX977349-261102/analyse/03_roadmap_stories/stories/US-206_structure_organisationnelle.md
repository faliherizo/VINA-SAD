# US-206 — Gérer la structure organisationnelle hiérarchique et datée

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `organisation` |
| Force | MANDAT (DYN-TA-07) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-202 |
| ADR | — |
| Maquette | TA-05 (organisation) |
| Écarts couverts | G-24 |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux décrire l'organisation de mon établissement
(installations, territoires de CLSC, équipes, points de service) sous forme d'arbre daté et y affecter
les intervenants, afin que la planification, les portées d'accès et les indicateurs suivent la réalité
de l'établissement.

## 2. Analyse

- **Existant** : `domain/organisation/Equipe.java`, `Territoire.java`, `PointDeService.java`,
  `DepotOrganisation.java`; `application/organisation/GererLOrganisation.java`;
  `infrastructure/web/OrganisationController.java` (`/api/organisation/territoires`,
  `/points-de-service`, `/equipes`, `/mes-equipes`, membres, désactivation); UI
  `fonctionnalites/organisation/`. Trois types à plat, figés dans le code. Impact gitnexus :
  `Equipe` 16 symboles (HIGH), `Territoire` 7 (HIGH), `GererLOrganisation` 4 (LOW).
- **Manque** : entité générique `unite_organisationnelle` typée par le référentiel `type-unite`
  (installation, territoire, équipe, point de service — **valeurs**, pas classes), hiérarchie
  `parent_id`, validité datée, affectations datées d'intervenants; la portée des rôles (US-204) s'appuie
  sur cette hiérarchie.

## 3. Règles métier

- **RG-206-1** Le type d'une unité est une valeur de `type-unite`; l'attribut `peut_contenir` liste les types enfants autorisés (`ImbricationInterdite`).
- **RG-206-2** Pas de cycle dans l'arbre.
- **RG-206-3** Une unité close (`valide_au` passé) n'accepte plus d'affectation; ses données historiques restent rattachées.
- **RG-206-4** Une unité qui a des enfants actifs ou des affectations en cours ne peut être close (`UniteNonVide`).
- **RG-206-5** Une affectation porte une période; un intervenant peut appartenir à plusieurs unités (attribut `accepte_membres`).
- **RG-206-6** Une portée « territoire » couvre toutes les unités descendantes à la date de la demande.

## 4. Données

| Table | Colonnes |
|---|---|
| `unite_organisationnelle` | `id`, `tenant_id`, `type_id` FK (`type-unite`), `parent_id`, `nom`, `code_externe` (ex. code d'installation MSSS), `valide_du`, `valide_au` |
| `affectation_intervenant` | `id`, `unite_id`, `compte_id`, `fonction_id` FK (`fonction-equipe`), `valide_du`, `valide_au` |

Types de référentiels : `type-unite` (`accepte_membres` bool, `peut_contenir` liste, `est_territoire` bool), `fonction-equipe` (`est_pivot` bool).
Permissions : `organisation.administrer`, `organisation.consulter`.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/organisation/unites?date=` | `organisation.consulter` | organisation | `ModuleInactif` |
| POST / PUT | `/api/organisation/unites[/{id}]` | `organisation.administrer` | organisation | `ImbricationInterdite`, `CycleHierarchique`, `ConflitDeVersion` |
| POST | `/api/organisation/unites/{id}/cloture` | idem | organisation | `UniteNonVide` |
| GET / POST | `/api/organisation/unites/{id}/affectations` | idem | organisation | `UniteClose`, `AffectationChevauchante` |
| GET | `/api/organisation/mes-unites` | session | organisation | — |

Les chemins `/api/organisation/territoires`, `/points-de-service`, `/equipes` sont retirés après migration (aucune adresse orpheline).

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Ouvrir « Organisation » (arbre) | TA-05 | lit unités | `organisation.administrer` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Ajouter une unité sous un parent, choisir son type | TA-05 | — | idem | 3 |
| 3 | Système | Tâche service | Valider imbrication, cycle | — | lit `type-unite` | — | 4 |
| 4 | Admin tenant | Tâche utilisateur | Affecter des intervenants avec période et fonction | TA-05 | écrit affectation | idem | 5 |
| 5 | Système | Événement fin | Portées recalculées (US-204) | — | — | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Arbre BSL
  Quand je crée "Installation Rimouski" > "Territoire CLSC Rimouski" > "Équipe SAD Rimouski"
  Alors l'arbre s'affiche et l'équipe accepte des membres

Scénario: Imbrication interdite
  Quand je place une installation sous une équipe
  Alors l'erreur "ImbricationInterdite" s'affiche

Scénario: Migration
  Alors toutes les équipes, territoires et points de service existants sont repris avec leurs membres

Scénario: Accessibilité TA-05
  Alors l'arbre suit le motif ARIA treeview (flèches, Entrée, Origine/Fin), aucun déplacement par glisser seulement, aucune violation axe-core (arbre replié, déployé, formulaire), 4 largeurs sans chevauchement
```

## 8. Tests

- Unitaires : arbre, règles d'imbrication et de période — 100 %.
- Intégration Testcontainers : migration des trois tables; portée par descendance (requête récursive).
- E2E TA-05. PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus impact Equipe -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/organisation/Equipe.java         # 16 symboles, 2 flux — HIGH
gitnexus impact Territoire -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/organisation/Territoire.java # 7 symboles, 3 flux — HIGH
gitnexus impact GererLOrganisation -f telesoin-api/telesoin-application/src/main/java/ca/vinaitsolution/telesoin/application/organisation/GererLOrganisation.java   # 4 — LOW
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Q : quels codes externes (installations MSSS, territoires RLS/CLSC) les établissements veulent-ils porter pour I-CLSC (US-409) ?
