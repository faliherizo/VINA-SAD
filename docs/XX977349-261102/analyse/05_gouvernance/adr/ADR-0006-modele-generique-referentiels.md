# ADR-0006 — Modèle générique de référentiels (type + valeur)

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-201, US-202, US-203

## Contexte et problème

Mandat : « les select box ou lookups doivent être gérés depuis l'espace admin du tenant » (DYN-TA-01
à DYN-TA-04). Écarts G-10 à G-15 : 20 `<option value=…>` littéraux dans
`telesoin-ui/src/app/fonctionnalites/dossier-sante/dossier-sante.ts` et `questionnaires/questionnaires.ts`;
tableaux constants `FAMILLES`, `PARAMETRES`, `NIVEAUX`, `TYPES_DE_REGLE`, `ETATS_TACHE`, `FUSEAUX`,
`PERIODES`; codes métier en `varchar` sans clé étrangère dans les changelogs 001 à 032.

## Facteurs de décision

- Un seul écran d'administration pour toutes les listes.
- Intégrité référentielle en base.
- Hiérarchies et listes dépendantes; codes externes (I-CLSC, SNOMED CT, LOINC).
- Multilinguisme des libellés (ADR-0017).
- Export de réversibilité lisible (10.06).

## Options envisagées

1. **Tables génériques `type_referentiel` / `valeur_referentiel` / `libelle_referentiel`, FK par `id` uuid** (retenue).
2. Une table par référentiel (`profession`, `type_intervention`…).
3. Entity-Attribute-Value complet pour toutes les données métier.
4. Fichiers de configuration (YAML) par tenant.

## Décision

Option 1, schéma de [06 §6.4](../../02_architecture/06_modele_dynamique_parametrage.md). Les données
métier référencent `valeur_referentiel.id` avec `ON DELETE RESTRICT`; une valeur référencée se
désactive. Les attributs sémantiques (ADR-0004) et codes externes sont en `jsonb` validé par le schéma
du type. Le composant Angular `ts-selection-referentiel` est le seul moyen d'afficher une liste métier.

Option 2 écartée : chaque nouvelle liste = migration + écran + API, contraire au mandat. Option 3 :
perd le typage des données critiques (indicateurs, I-CLSC). Option 4 : non administrable par le tenant,
non historisé.

## Conséquences

**Positives** : nouvelles listes sans écran dédié; historique et désactivation uniformes; export uniforme.
**Négatives** : une FK générique ne garantit pas le **type** de la valeur → contrainte de cohérence
(`type_cle` vérifié par déclencheur ou par colonne `type_cle` dupliquée + FK composite); requêtes de
libellé plus nombreuses → cache par tenant (§6.9).

## Conformité

- Test de schéma : aucune contrainte `CHECK (… IN (…))`, aucune colonne `*_code varchar` hors liste blanche.
- Test UI (script dans la CI) : aucun `<option value=` littéral ni constante de valeurs métier sous `src/app`.
- Test d'intégration : la suppression d'une valeur référencée échoue; la désactivation la retire des listes de saisie.

## Liens

ADR-0004, ADR-0017 · US-201 à US-203.
