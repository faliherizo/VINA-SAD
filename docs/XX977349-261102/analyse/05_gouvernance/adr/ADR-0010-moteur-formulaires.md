# ADR-0010 — Moteur de formulaires versionnés

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-207, US-403, US-407, US-408

## Contexte et problème

DYN-07 et écart **G-21** : évaluations SAD (OEMC, ISO-SMAF, évaluations disciplinaires — PROPOSITION),
notes évolutives, demandes de services exigent des formulaires modifiables sans livraison. `telesoin`
possède des questionnaires **versionnés** (`domain/questionnaire/*`, changelogs 010, 016, 030) orientés
usager : questions, choix, règles sur réponse, `TypeQuestion` en énumération.

## Facteurs de décision

- Réutiliser l'actif questionnaire.
- Données critiques typées (indicateurs, I-CLSC, export 10.06).
- Rendu accessible WCAG 2.2 AA généré, en ligne et hors ligne (ADR-0012).
- Signature / cosignature (US-408).
- Licences des outils standardisés (`Licence` dans le domaine questionnaire).

## Options envisagées

1. **Étendre le moteur questionnaire : définition JSON versionnée (sections, champs, conditions, champs liés à un référentiel) + réponses JSON + table de réponses indexées typées** (retenue).
2. Écran codé par formulaire (ancienne approche « un écran par formulaire »).
3. Produit tiers (Form.io, SurveyJS).
4. JSON Schema + UI schema génériques (proposition de l'ancienne analyse) sans typage indexé.

## Décision

Option 1 ([06 §6.7](../../02_architecture/06_modele_dynamique_parametrage.md)). Les types de champs
(texte, nombre, date, référentiel, échelle, signature…) sont des capacités du moteur (énumération
technique autorisée). Une définition publiée est immuable; chaque instance retient
`definition_version`. Les champs marqués `indexe` sont copiés dans `formulaire_reponse_indexee`. Les
conditions sont des expressions déclaratives bornées (comparaison, appartenance), jamais du script.

Option 3 écartée : hébergement et sous-traitance à faire autoriser (10.13, 10.23.04), accessibilité non
maîtrisée. Option 4 : perd la recherche et les indicateurs typés.

## Conséquences

**Positives** : continuité avec l'existant; un rendu accessible unique.
**Négatives** : les outils sous licence (SMAF…) exigent un droit d'usage par tenant; les formulaires
très complexes (calculs de score) demandent des capacités de calcul ajoutées par livraison.

## Conformité

- Test de contrat du moteur : chaque type de champ produit un rendu sans violation axe-core.
- Test : une instance relue avec une définition ultérieure s'affiche selon sa version.
- Test : aucune condition n'accepte d'expression hors grammaire.

## Liens

ADR-0006, ADR-0012 · US-207, US-403.
