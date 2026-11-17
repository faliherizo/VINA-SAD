# US-203 — Consommer les référentiels partout et migrer les énumérations métier

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `referentiel` + tous les modules consommateurs |
| Force | MANDAT (DYN-TA-04, DYN-TX-01, DYN-TX-02, DYN-TX-06) |
| Priorité / Release | P0 / R1-R2 |
| Dépend de | US-202 |
| ADR | ADR-0004, ADR-0006 |
| Maquette | — (composant transverse) |
| Écarts couverts | G-10, G-11, G-14, G-15, G-52 |

## 1. Récit

En tant qu'**intervenant**, je veux que chaque liste déroulante me propose les valeurs que mon
établissement a définies; en tant qu'**équipe produit**, je veux qu'aucune liste métier ne subsiste dans
le code, afin que l'exigence « tout dynamique » soit vérifiée automatiquement à chaque intégration.

## 2. Analyse

- **Existant UI** : 20 `<option value="…">` littéraux dans
  `telesoin-ui/src/app/fonctionnalites/dossier-sante/dossier-sante.ts` (l. 171-764) et
  `fonctionnalites/questionnaires/questionnaires.ts` (l. 235-237); constantes `FAMILLES`
  (`parc/service-parc.ts:274`), `PARAMETRES`, `NIVEAUX`, `TYPES_DE_REGLE`
  (`protocoles/service-protocoles.ts:265-285`), `ETATS_TACHE` (`taches/service-taches.ts:200`),
  `FUSEAUX` (`rappels/reglage-rappels.ts:6`), `PERIODES` (`rapports/service-rapports.ts:100`).
- **Existant API** : ~35 énumérations métier (06_ecarts §3.2), codes stockés en `varchar` sans clé
  étrangère; `Parametre` référencée par 45 fichiers API et 7 UI, `NiveauAlerte` 18/7.
- **Manque** : composant `<ts-selection-referentiel>` (06 §6.4), API de lecture, migration de données
  (code texte → `valeur_referentiel.id`), tests de garde « zéro statique ».

## 3. Règles métier

- **RG-203-1** Toute select box, autocomplétion, filtre ou pastille de valeur métier passe par `<ts-selection-referentiel>` ou le tube `tsLibelleReferentiel`.
- **RG-203-2** La saisie ne propose que les valeurs actives et valides à la date du jour; l'affichage résout toute valeur, même inactive, suffixée « (désactivée) ».
- **RG-203-3** Les données métier référencent `valeur_referentiel.id` (FK `ON DELETE RESTRICT`); aucune colonne ne stocke un code métier textuel.
- **RG-203-4** Le code serveur décide sur attributs (`attribut("est_soignante")`), jamais sur code.
- **RG-203-5** Migration par énumération : (a) créer le type et les valeurs dans le modèle `socle-sad-quebec` (US-106) avec les codes actuels; (b) ajouter la colonne `_id`, la remplir par correspondance de code; (c) basculer lecture/écriture; (d) supprimer l'ancienne colonne et l'énumération.
- **RG-203-6** Seuil d'autocomplétion : au-delà de `interface.seuil-autocompletion` valeurs, le composant passe en recherche serveur.

## 4. Données

Aucune table nouvelle. Colonnes `*_id` ajoutées par table métier consommatrice (ex. `intervention.type_intervention_id`, `allergie.categorie_id`, `allergie.criticite_id`, `regle_alerte.niveau_id`, `appareil.famille_id`, `profil.profession_id`, `mesure.parametre_clinique_id`).

| Paramètre | Type | Défaut |
|---|---|---|
| `interface.seuil-autocompletion` | ENTIER (10..500) | 30 |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/referentiels/{type}?actifs=true&parent={id}&q=` | implicite (module du type actif) | referentiel | `ModuleInactif`, `TypeInconnu` |
| GET | `/api/referentiels/{type}/{id}` | idem | referentiel | `ValeurIntrouvable` |

En-tête `ETag` / `If-None-Match`; cache serveur `(tenant, type)` invalidé par `ReferentielModifie`.

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant | Événement début | Ouvrir un formulaire contenant une liste | Écran métier | — | permission de l'écran | 2 |
| 2 | UI | Tâche service | Charger le type (cache/ETag) | — | lit référentiel | — | 3 |
| 3 | Intervenant | Tâche utilisateur | Choisir une valeur (liste ou autocomplétion) | Écran métier | — | — | 4 |
| 4 | Serveur | Tâche service | Vérifier que l'id appartient au tenant, au type, actif | — | lit valeur | — | 5 |
| 5 | Serveur | Passerelle XOR | Valide ? | — | — | — | 6 / erreur `ValeurNonSelectionnable` |
| 6 | Serveur | Tâche service | Enregistrer l'id | — | écrit donnée métier | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Aucune liste en dur dans l'UI
  Alors aucun fichier de telesoin-ui/src/app (hors tests) ne contient '<option value="' ni de tableau constant de valeurs métier (test de source)

Scénario: Aucune énumération métier
  Alors ArchUnit n'accepte dans domain/ que les énumérations de la liste blanche

Scénario: Aucune colonne de code métier
  Alors la requête sur information_schema ne trouve aucune colonne listée comme "code métier" sans FK vers valeur_referentiel

Scénario: Valeur d'un autre tenant refusée
  Quand j'envoie l'id d'une valeur du tenant B
  Alors l'API répond "ValeurNonSelectionnable"

Scénario: Accessibilité du composant
  Alors le composant a un label associé, annonce le chargement (aria-busy), la liste d'autocomplétion suit le motif combobox ARIA, cible ≥ 24 px (44 px côté usager), aucune violation axe-core ouvert/fermé/erreur
```

## 8. Tests

- Unitaires : résolveur d'attributs, règles de sélection — 100 %.
- Intégration Testcontainers : migration de chaque énumération (avant/après identiques), FK.
- Karma : composant de sélection (états, clavier). Test de source UI, ArchUnit, test de schéma.
- E2E : formulaires du dossier de santé, protocoles, parc, tâches. PIT ≥ 80 % global.

## 9. Impact gitnexus

```bash
gitnexus query "niveau d'alerte règle"           # flux consommant NiveauAlerte
gitnexus query "paramètre clinique mesure"       # flux consommant Parametre (45 fichiers API)
gitnexus context FAMILLES ; gitnexus context PARAMETRES   # constantes UI
gitnexus detect-changes                           # après chaque énumération migrée
gitnexus analyze --skip-git --skip-agents-md .    # réindexer après suppression des énumérations
```

Les énumérations Java ne sont pas résolues par l'index (`UNKNOWN`) : compléter par `grep -rlw <Enum>`.

## 10. Risques et questions ouvertes

- `Parametre` est la plus couplée (seuils, règles d'alerte, décodeurs d'objets) : la migrer en dernier, derrière un adaptateur.
- Un lot par énumération, livrable indépendamment; ordre proposé : dossier de santé (faible couplage) → profession/type d'intervention → parc → alertes → paramètres cliniques.
