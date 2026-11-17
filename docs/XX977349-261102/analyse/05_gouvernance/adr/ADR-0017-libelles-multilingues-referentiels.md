# ADR-0017 — Libellés multilingues des référentiels en base

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-202, US-203

## Contexte et problème

Contrat 10.03 a) : solution et interfaces en **français**. Standard interne : pas de chaîne de
traduction en dur. Écart **G-14** : les libellés métier sont dans le code Java
(`Profession("Infirmière ou infirmier")`, `TypeIntervention("Visite à domicile")`) et dans les gabarits
Angular (`<option value="LEGERE">Légère</option>`).

## Facteurs de décision

- Libellés modifiables par l'administrateur du tenant.
- Français obligatoire, anglais facultatif (communautés anglophones, à confirmer).
- Séparer les chaînes d'interface (livrées avec le code) des libellés métier (données).

## Options envisagées

1. **Table `libelle_referentiel(valeur_id, langue, libelle, libelle_court, description)` ; chaînes d'interface en fichiers i18n Angular** (retenue).
2. Colonnes `libelle_fr`, `libelle_en` sur `valeur_referentiel`.
3. Tout en fichiers i18n, y compris les valeurs de référentiel.

## Décision

Option 1. `fr-CA` obligatoire à la création (validation); repli sur `fr-CA` si la langue demandée manque.
L'API renvoie le libellé dans la langue de la session. Les chaînes d'interface restent dans les fichiers
de traduction Angular, vérifiés en CI.

Option 2 écartée : ajouter une langue = migration. Option 3 : non administrable par le tenant.

## Conséquences

**Positives** : conformité Charte démontrée; ajout de langue sans migration.
**Négatives** : jointure supplémentaire (cache, §6.9).

## Conformité

- Test : création d'une valeur sans libellé `fr-CA` refusée.
- Script CI : aucun texte français littéral dans les gabarits hors fichiers de traduction (liste blanche commentée).

## Liens

ADR-0006 · US-202 · Contrat 10.03.
