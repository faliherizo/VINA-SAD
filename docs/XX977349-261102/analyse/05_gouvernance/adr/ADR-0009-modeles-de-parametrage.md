# ADR-0009 — Modèles de paramétrage plutôt que données de référence en migration

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-106

## Contexte et problème

DYN-SA-07, DYN-TX-03. Écart **G-08** : les données de référence et de démonstration sont insérées par
Liquibase (`telesoin-bootstrap/src/main/resources/db/changelog/003-donnees-reference.sql` : règles
d'alerte, questionnaires; `004`, `014`, `019`, `020`, `022`, `024`, `026` : démonstration). Tout nouveau
tenant hérite du même contenu figé, et la démonstration est mêlée au schéma de production.

## Facteurs de décision

- Ouvrir un tenant prêt à l'emploi sans migration.
- Divergence libre du tenant après ouverture.
- Aucune donnée de démonstration en production.
- Rejouable (idempotent) et traçable.

## Options envisagées

1. **Modèles versionnés (`modele_parametrage`, contenu JSON) gérés par le super-admin, appliqués de façon idempotente** (retenue).
2. Garder les migrations Liquibase avec contextes (`demo`, `prod`).
3. Cloner un tenant de référence.
4. Laisser chaque tenant partir de zéro.

## Décision

Option 1 ([06 §6.8](../../02_architecture/06_modele_dynamique_parametrage.md)). Les migrations ne
contiennent plus que du schéma. Les modèles initiaux : `sad-quebec-base` (référentiels SAD usuels,
rôles de départ, paramètres), `telesurveillance-base`, `demonstration` (jamais applicable à un tenant
dont l'état a l'attribut `production = true`). Application par `(type, code)`, sans écrasement sauf
option « aligner »; rapport d'application conservé.

Option 3 écartée : copie aussi des données sensibles par erreur. Option 4 : coût d'implantation
reporté sur l'établissement.

## Conséquences

**Positives** : ouverture d'un tenant en une action; démonstration isolée.
**Négatives** : reprise des 8 changelogs de données en modèles; les tests d'intégration appliquent
un modèle au lieu de compter sur Liquibase.

## Conformité

- Test : les changelogs ne contiennent aucun `insert` (hors tables vides du catalogue).
- Test : appliquer deux fois le même modèle ne change rien (idempotence).
- Test : le modèle `demonstration` est refusé pour un tenant en production.

## Liens

ADR-0006, ADR-0007 · US-106.
