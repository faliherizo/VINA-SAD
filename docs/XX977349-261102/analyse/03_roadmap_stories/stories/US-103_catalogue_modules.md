# US-103 — Publier le catalogue des modules déclaré par le code

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` |
| Force | MANDAT (DYN-SA-04, DYN-TX-03) |
| Priorité / Release | P0 / R1 |
| Dépend de | — |
| ADR | ADR-0005 |
| Maquette | SA-03 (catalogue des modules) |
| Écarts couverts | G-05 |

> **Statut (2026-11-17)** : incrément 1 livré — 13 modules déclarés par le code, catalogue synchronisé au démarrage, graphe vérifié contre les imports réels (ArchUnit), écran SA-03 sous `/exploitation/modules` (le préfixe `/api/plateforme` du récit est remplacé par `/api/exploitation`, seul préfixe réservé au super-administrateur). Reste : permissions, types de référentiels et de paramètres par module. Voir le [journal de réalisation](../03_journal_realisation.md).

## 1. Récit

En tant que **super-administrateur**, je veux consulter la liste des modules que la version déployée
sait offrir — avec leur version, leurs dépendances, leurs permissions, leurs référentiels et leurs
paramètres — afin de décider quoi activer pour chaque tenant en sachant exactement ce que cela ouvre.

## 2. Analyse

- **Existant** : aucun catalogue. `gitnexus query "activer module par établissement"` ne renvoie aucun
  flux pertinent. Les capacités sont implicites : rôles de `domain/partage/Role.java`, écrans de
  `telesoin-ui/src/app/noyau/plan-de-navigation.ts`, cas d'utilisation câblés dans
  `telesoin-bootstrap/.../ConfigurationCasDUtilisation.java`.
- **Manque** : port `DescripteurDeModule` (domaine `plateforme`), un bean par module, un registre qui
  fait l'`upsert` au démarrage de `module_catalogue`, `module_dependance`, `permission_catalogue`,
  `type_referentiel`, `type_parametre` (06_modele_dynamique §6.2). Découpage initial proposé des
  modules existants : `identite`, `organisation`, `usager`, `dossier-sante`, `telesurveillance`
  (mesures, protocoles, alertes), `parc`, `questionnaires`, `communication`, `rapports`,
  `evaluation`, `ia-assistance`, puis les modules SAD (`sad-*`).

## 3. Règles métier

- **RG-103-1** Le catalogue est **en lecture seule** pour tous : il reflète le code déployé, aucun écran ni migration ne l'alimente.
- **RG-103-2** Une clé de module, de permission, de type de référentiel ou de paramètre est unique; un doublon fait échouer le démarrage (`DeclarationEnDouble`).
- **RG-103-3** Une dépendance vers un module inconnu ou un cycle de dépendances fait échouer le démarrage (`DependanceInvalide`).
- **RG-103-4** Une capacité absente du code déployé est marquée `retiree_a`, jamais supprimée.
- **RG-103-5** Une capacité retirée alors qu'un tenant l'utilise produit une alerte d'exploitation (lien avec US-308 : pas de retrait de fonctionnalité importante, Contrat 13.03 d).
- **RG-103-6** Les libellés de modules sont des clés i18n fournies par le module (aucune chaîne en dur).

## 4. Données

| Table | Colonnes |
|---|---|
| `module_catalogue` | `cle` PK, `version`, `schema_configuration` jsonb, `cle_libelle_i18n`, `retiree_a` |
| `module_dependance` | `module_cle`, `requiert_cle` |
| `permission_catalogue` | `cle` PK, `module_cle`, `sensible`, `retiree_a` |
| `type_referentiel` | `cle` PK, `module_cle`, `portee`, `hierarchique`, `parent_type_cle`, `schema_attributs`, `retiree_a` |
| `type_parametre` | `cle` PK, `module_cle`, `type`, `min`, `max`, `defaut`, `type_referentiel_cle` |

Aucune donnée insérée par Liquibase : seul le schéma est migré.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/plateforme/modules` | `plateforme.administrer` | plateforme | `PermissionRefusee` |
| GET | `/api/plateforme/modules/{cle}` | idem | plateforme | `ModuleIntrouvable` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (démarrage) | Découvrir les beans `DescripteurDeModule` | — | — | — | 2 |
| 2 | Système | Tâche service | Valider unicité et graphe de dépendances | — | — | — | 3 |
| 3 | Système | Passerelle XOR | Valide ? | — | — | — | 4 / Fin erreur (démarrage refusé) |
| 4 | Système | Tâche service | Upsert catalogue, marquer retraits | — | écrit tables catalogue | — | 5 |
| 5 | Super-admin | Tâche utilisateur | Consulter le catalogue et le détail d'un module | SA-03 | lit catalogue | `plateforme.administrer` | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Auto-enregistrement
  Étant donné un nouveau bean DescripteurDeModule "sad-planification" dépendant de "organisation"
  Quand l'application démarre
  Alors le module, ses permissions, ses types de référentiels et paramètres apparaissent au catalogue

Scénario: Cycle de dépendances
  Étant donné deux modules qui se requièrent mutuellement
  Quand l'application démarre
  Alors le démarrage échoue avec "DependanceInvalide" nommant les deux modules

Scénario: Retrait
  Quand une version ne déclare plus le paramètre "x"
  Alors sa ligne porte retiree_a et reste lisible

Scénario: Accessibilité SA-03
  Alors le tableau du catalogue a des en-têtes explicites, aucune violation axe-core, 4 largeurs sans débordement horizontal
```

## 8. Tests

- Unitaires : `RegistreDesModules` (graphe, doublons, retraits) — domaine 100 %.
- Intégration Testcontainers : deux démarrages successifs idempotents.
- Contrat : chaque `DescripteurDeModule` réel passe la suite `ContratDescripteurDeModule` (clés i18n présentes, schéma de configuration valide).
- ArchUnit : aucun `insert` dans les changelogs (test sur fichiers) ; tout cas d'utilisation appartient à un module déclaré.
- E2E SA-03. Mutation PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus context ConfigurationCasDUtilisation     # câblage des cas d'utilisation à répartir par module
gitnexus query "plan de navigation"               # écrans à rattacher à un module
gitnexus detect-changes
```

Création nette : faible risque sur l'existant; le risque est dans le découpage des cas d'utilisation existants en modules.

## 10. Risques et questions ouvertes

- Granularité des modules : trop fine = paramétrage pénible; trop grosse = activation grossière. Valider le découpage avec les deux établissements.
- ADR requis : ADR-0005.
