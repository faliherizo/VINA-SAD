# ADR-0068 — Heures directes avec l'usager : attribut « direct » du mode d'intervention

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **5.9** (charge de travail selon la période, le territoire, le type d'activité et **le nombre
  d'heures directes avec l'usager**)
- **Remplace** : la décision **C1** d'ADR-0045 (heures directes non distinguées)
- **Migration** : Liquibase 112

## Contexte et problème

ADR-0045 ne distinguait pas les heures directes : classer les modes d'intervention était tenu pour une décision de
l'organisme. Le critère 5.9 reste partiel tant que l'écran ne peut rien en montrer, alors que le classement est une
**donnée** du référentiel, que l'établissement règle sans livraison (ADR-0004).

## Options considérées

1. **Attribut booléen « direct » du référentiel `mode-d-intervention`, semé, réglable par l'administrateur**
   (retenue).
2. Une qualification « directe » sur chaque occurrence planifiée : écartée, la saisie s'alourdit et la même visite
   serait qualifiée différemment selon qui la planifie.
3. Statu quo (ADR-0045, C1) : écartée, 5.9 resterait partiel sans qu'aucune donnée ne manque pour le faire.

## Décision

Option 1.

- Semence : **direct** pour visite à domicile, appel, téléconsultation et intervention conjointe; **indirect** pour
  rencontre interprofessionnelle et activité de coordination. Une valeur ajoutée est indirecte par défaut.
- Liquibase 112 pose l'attribut sur les modes déjà semés des établissements existants, sans écraser un réglage.
- Le domaine reste pur : `ChargeDeTravail.calculer` reçoit l'ensemble des modes directs; `Heures` porte la part
  directe planifiée et réalisée, pour l'équipe, les non-assignées, chaque intervenant et chaque mode. Les modes
  désactivés gardent leur attribut : une activité passée garde sa nature.
- L'écran « Charge de travail » donne le direct planifié et le direct réalisé par intervenant et dans les totaux.

## Conséquences

- Positives : 5.9 démontrable de bout en bout (`ChargesTest`, `ChargesApplicationTest`, `ChargesSurPostgresTest`,
  BDD US-413 CE-11, e2e `charges.spec.ts`).
- Négatives : le classement semé est générique; il est à confirmer par l'organisme, qui le change à son référentiel.
- Une activité d'un mode direct compte entière : le temps de déplacement n'est pas retranché.

## Décision à faire valider

1. Le classement des modes semés, et si le déplacement doit être retranché des heures directes.
