# ADR-0011 — Machine à états déclarative interne plutôt qu'un moteur BPMN embarqué

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-208, US-101 (cycle de vie tenant), US-401, US-411

## Contexte et problème

DYN-08, écart **G-22** : transitions codées dans `domain/suivi/TransitionSuivi`, `EtatSuivi` (15
fichiers), `EtatTache`, `EtatAlerte`. Les cycles de vie SAD (demande, épisode, visite, note) doivent être
configurables par tenant. L'ancienne analyse proposait « BPMN 2.0 ou DSL contrôlé ».

## Facteurs de décision

- Configurable par un administrateur fonctionnel, pas par un développeur.
- États = valeurs de référentiel avec attributs sémantiques (ADR-0004).
- Transitions gardées par permission, minuteries (délais par priorité).
- Empreinte technique et certification TGV.
- Fonctionnement hors ligne (US-407).

## Options envisagées

1. **Machine à états déclarative interne (JSON versionné : états, transitions, permission, garde, minuterie)** (retenue).
2. Moteur BPMN embarqué (Camunda 7, Flowable).
3. Camunda 8 / Zeebe en service séparé.
4. Transitions codées par objet (actuel).

## Décision

Option 1 ([06 §6.7](../../02_architecture/06_modele_dynamique_parametrage.md)). Une définition par
`objet_cle` (ex. `demande-sad`), versionnée; une instance retient sa version. Gardes = expressions
déclaratives bornées sur attributs; minuteries = paramètre ou attribut (`delai_cible` de la priorité).
Les tableaux BPMN 2.0 de [04_bpmn_2_tableaux.md](../../02_architecture/04_bpmn_2_tableaux.md) restent
la notation d'**analyse**, pas un format d'exécution.

Option 2 écartée : moteur lourd (tables propres, versions), modélisation BPMN hors de portée d'un
administrateur d'établissement, logique hors ligne impossible côté mobile. Option 3 : service
supplémentaire à héberger au Canada et à certifier. Option 4 : contraire au mandat.

## Conséquences

**Positives** : même évaluateur côté serveur et mobile; validation à la publication (atteignabilité,
état initial unique, au moins un terminal).
**Négatives** : pas d'orchestration multi-acteurs complexe (parallélisme BPMN) → hors périmètre;
à réévaluer si le Devis l'exige.

## Conformité

- Test de propriété : toute définition publiée a un état initial unique, aucun état inatteignable.
- Test de contrat : l'évaluateur Java et l'évaluateur TypeScript (mobile) donnent les mêmes transitions sur une suite commune.
- ArchUnit : aucune énumération d'état métier dans `domain`.

## Liens

ADR-0004, ADR-0012 · US-208.
