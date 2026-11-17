# US-202 — Administrer les valeurs de référentiels

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `referentiel` (socle) |
| Force | MANDAT (DYN-TA-01, DYN-TA-02, DYN-TA-03) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-201 |
| ADR | ADR-0006, ADR-0017 |
| Maquette | TA-01 (liste des référentiels), TA-02 (édition d'une valeur) |
| Écarts couverts | G-13 |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux ajouter, renommer, réordonner, désactiver et importer
les valeurs des listes de mon établissement (types d'intervention, motifs, professions…), afin d'adapter
les formulaires à nos pratiques sans demander de livraison au fournisseur.

## 2. Analyse

- **Existant** : `telesoin-ui/src/app/fonctionnalites/administration/` ne gère que les comptes
  (`administration.ts`, `service-comptes.ts`). Aucune table de référentiel dans les changelogs 001-032.
  Le rôle `ROLE_TS_PILOTAGE` mentionne des « tables de référence » sans écran correspondant.
- **Manque** : écran TA-01/TA-02, API d'administration (06 §6.4), libellés `fr-CA`/`en-CA`
  (ADR-0017), hiérarchie et listes dépendantes, import CSV en simulation, historique des versions,
  verrou optimiste.

## 3. Règles métier

- **RG-202-1** `code` unique par `(tenant, type)`, immuable après création; libellés modifiables.
- **RG-202-2** Libellé `fr-CA` obligatoire (Charte, Contrat 10.03); `en-CA` facultatif avec repli.
- **RG-202-3** Une valeur référencée par une donnée ne se supprime pas : seule la désactivation est offerte; une valeur jamais référencée peut être supprimée.
- **RG-202-4** Désactiver la dernière valeur active d'un type marqué obligatoire (`au_moins_une_active`) est refusé.
- **RG-202-5** `valide_au ≥ valide_du`; une valeur hors période n'apparaît pas en saisie.
- **RG-202-6** Hiérarchie : pas de cycle; un enfant ne peut être actif si son parent est inactif.
- **RG-202-7** Liste dépendante : le parent appartient au `parent_type_cle` déclaré.
- **RG-202-8** Import CSV : UTF-8, colonnes `code;libelle_fr;libelle_en;ordre;actif;parent_code;attributs.*`; simulation d'abord, rapport ligne par ligne; application atomique.
- **RG-202-9** Chaque modification crée une entrée `historique_referentiel` (instantané, auteur, motif) et publie `ReferentielModifie`.
- **RG-202-10** Modification concurrente → `ConflitDeVersion` (message invitant à recharger).

## 4. Données

`valeur_referentiel`, `libelle_referentiel`, `historique_referentiel` (06 §6.4).
Permission déclarée par le module `referentiel` : `referentiel.administrer`, `referentiel.consulter-historique`.

| Paramètre | Type | Défaut |
|---|---|---|
| `referentiel.taille-max-import` | ENTIER (lignes, 100..50 000) | 5 000 |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/referentiels/{type}/valeurs?inclureInactives=true` | `referentiel.administrer` | referentiel | `TypeInconnu`, `ModuleInactif` |
| POST | `/api/admin/referentiels/{type}/valeurs` | idem | referentiel | `CodeDejaUtilise`, `AttributsInvalides`, `LibelleFrancaisObligatoire` |
| PUT | `/api/admin/referentiels/{type}/valeurs/{id}` | idem | referentiel | `ConflitDeVersion`, `CycleHierarchique` |
| POST | `/api/admin/referentiels/{type}/valeurs/{id}/desactivation` | idem | referentiel | `DerniereValeurActive` |
| DELETE | `/api/admin/referentiels/{type}/valeurs/{id}` | idem | referentiel | `ValeurReferencee` |
| POST | `/api/admin/referentiels/{type}/ordre` | idem | referentiel | `ConflitDeVersion` |
| POST | `/api/admin/referentiels/{type}/import?simulation=true` | idem | referentiel | `ImportInvalide` (rapport) |
| GET | `/api/admin/referentiels/{type}/export` | idem | referentiel | — |
| GET | `/api/admin/referentiels/{type}/valeurs/{id}/historique` | `referentiel.consulter-historique` | referentiel | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Ouvrir « Référentiels », filtrer par module | TA-01 | lit types | `referentiel.administrer` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Choisir un type, voir ses valeurs | TA-01 | lit valeurs | idem | 3 |
| 3 | Admin tenant | Passerelle XOR | Ajouter / modifier / désactiver / importer ? | — | — | — | 4 / 7 |
| 4 | Admin tenant | Tâche utilisateur | Saisir code, libellés, attributs, période, parent | TA-02 | — | idem | 5 |
| 5 | Système | Tâche service | Valider (schéma, unicité, hiérarchie) | — | — | — | 6 |
| 6 | Système | Tâche service | Enregistrer, historiser, invalider cache | — | écrit valeur, historique | — | Fin |
| 7 | Admin tenant | Tâche utilisateur | Déposer un CSV, lire le rapport de simulation, confirmer | TA-01 (dialogue) | — | idem | 6 |

## 7. Critères d'acceptation

```gherkin
Scénario: Ajouter un type d'intervention
  Étant donné le module "sad-planification" actif
  Quand j'ajoute "VISITE-CONJOINTE" libellé "Visite conjointe" avec code_iclsc "…"
  Alors la valeur apparaît immédiatement dans la liste de planification

Scénario: Désactiver une valeur utilisée
  Étant donné 30 visites typées "VISITE-SOIR"
  Quand je tente de supprimer "VISITE-SOIR"
  Alors seule la désactivation est proposée et les 30 visites affichent "Visite du soir (désactivée)"

Scénario: Import en simulation
  Quand je dépose un CSV de 200 lignes dont 3 sans libellé français
  Alors le rapport liste les 3 lignes en erreur et rien n'est enregistré

Scénario: Autre tenant
  Alors les valeurs créées par le tenant A sont invisibles du tenant B

Scénario: Accessibilité TA-01/TA-02
  Alors réordonner est possible au clavier (boutons monter/descendre, pas seulement glisser-déposer), erreurs associées aux champs, aucune violation axe-core (liste, édition, import, rapport d'erreurs), 4 largeurs sans chevauchement
```

## 8. Tests

- Unitaires : agrégat `ValeurDeReferentiel` (RG-202-1..7) — 100 %; analyseur CSV.
- Intégration Testcontainers : `ON DELETE RESTRICT`, RLS, concurrence.
- Contrat : `DepotReferentiels` JPA + double.
- E2E : TA-01, TA-02, import, 4 largeurs. PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus context AdministrationComptesController   # point d'insertion de l'espace admin existant
gitnexus query "administration comptes écran"
gitnexus detect-changes
```

Création nette : risque faible sur l'existant.

## 10. Risques et questions ouvertes

- Volume de certains référentiels (répertoire de produits, SNOMED) : autocomplétion serveur obligatoire au-delà du seuil.
- ADR requis : ADR-0006, ADR-0017.
