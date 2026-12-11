# ADR-0219 — Gabarits de note au cycle des formulaires : essai, publication, retrait daté et motivé

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **4.10** (« les formulaires, plans et gabarits évoluent par versions : essai, publication,
  retrait daté et motivé »)
- **S'appuie sur** : ADR-0032 (moteur de formulaires enrichi; `RetraitDeVersion`, bac à sable), ADR-0057 (brouillon de
  note et gabarits de notes ciblés, versions en ajout seul)
- **Story** : US-615
- **Migration** : Liquibase 258 (`258-cycle-des-gabarits-de-note.sql`)

## Contexte et problème

La revue finale du 2026-12-10 laissait le critère 4.10 partiel : les formulaires s'essayaient en bac à sable, se
publiaient et se retiraient par un retrait daté et motivé (ADR-0032), mais les gabarits de notes (ADR-0057) n'avaient
qu'une case « actif ». Retirer un gabarit publiait une version inactive, sans date ni motif, effective tout de suite;
rien ne permettait de vérifier une version avant de la proposer aux intervenantes. Le brouillon de note ne retenait que
le code du gabarit, pas la version qui l'avait amorcé.

Il fallait décider comment donner aux gabarits le même cycle, sans dupliquer la règle du retrait, sans réécrire
l'historique des versions déjà publiées, et en gardant les brouillons ouverts intacts.

## Options considérées

### Règle du retrait

1. **Réemployer `RetraitDeVersion`** (domaine questionnaire), en lui donnant une décision générique sur une version
   désignée par son code et son numéro (`RetraitDeVersion.VersionRetiree`).
2. **Copier la règle** dans un `RetraitDeGabarit` propre au contexte intervention.
3. **Inscrire le retrait dans la version elle-même** (colonnes `retiree_a`, `motif` sur `gabarit_de_note`).

### Essai

- **A.** Essai sans état : la définition est vérifiée comme à la publication, puis évaluée sur une situation d'exemple;
  rien n'est écrit, l'essai est journalisé.
- **B.** Brouillon de version persistant, publié ensuite (statut « en essai » sur `gabarit_de_note`).

### Traçabilité du brouillon

- **I.** Le brouillon retient `GabaritUtilise(code, version)`, colonne `note_brouillon.gabarit_version`.
- **II.** Le brouillon garde le code seul; la version se déduit de la date d'ouverture.

### Exposition

- **X.** Un contrôleur dédié `/api/interventions/gabarits` (liste administrée, versions, publication, essai, retrait).
- **Y.** Garder ces adresses dans le contrôleur des notes progressives.

## Décision

**Option 1, A, I et X.**

- `RetraitDeVersion` gagne `decider(VersionRetiree, effectifA, auteur, motif, maintenant)` et `vise(code, numero)` :
  même tolérance de cinq minutes, jamais dans le passé, motif obligatoire de 500 caractères au plus. Les versions de
  formulaire passent par la même décision; leur comportement observable est inchangé.
- `VersionDeGabarit` (domaine) joint une version à son retrait éventuel et calcule son état : `PROPOSEE`,
  `RETRAIT_PREVU` (retrait daté à l'avenir) ou `RETIREE`. Une version publiée inactive avant US-615 se lit `RETIREE`,
  sans motif. `GabaritDeNote.estProposeA` et `motifsDeNonProposition` tiennent compte des retraits à l'instant donné.
- Le retrait vit dans sa propre table `gabarit_de_note_retrait`, en ajout seul (déclencheur
  `retraits_de_versions_en_ajout_seul`), unique par (établissement, code, version) : un retrait ne se reprend pas;
  republier rend le gabarit sous une version nouvelle. Port `DepotRetraitsDeGabarits`.
- `VersionsDesGabaritsDeNotes` (application) lit la liste administrée et les versions sous
  `questionnaires.questionnaires.configurer`, et retire sous `questionnaires.versions.retirer`, comme les formulaires;
  le retrait est journalisé (`RETIRER_UNE_VERSION_DE_GABARIT_DE_NOTE`). Refus typés :
  `version-gabarit-note-introuvable`, `version-gabarit-note-deja-retiree`.
- `DefinirLesGabaritsDeNotes.essayer` passe par la préparation même de la publication (ciblage, type de note actif),
  rend la version qui serait publiée, son verdict sur la situation d'exemple et ses motifs; rien n'est écrit, l'essai
  est journalisé (`ESSAYER_UN_GABARIT_DE_NOTE`).
- `BrouillonDeNote` retient `GabaritUtilise`; Liquibase 258 remplit `gabarit_version` des brouillons existants par la
  version en vigueur à leur ouverture, contrainte de cohérence (code et version ensemble), et le déclencheur
  `brouillon_de_note_clos_fige` fige aussi la version.
- `GabaritsDeNotesController` porte `GET /api/interventions/gabarits`, `GET /{code}/versions`, `PUT /{code}`,
  `POST /{code}/essai` et `POST /{code}/versions/{version}/retrait` (201). L'écran d'administration des gabarits
  propose « Essayer sans publier », « Publier le gabarit », « Versions » et un panneau de retrait (motif obligatoire,
  date facultative).

## Options écartées

- **2** : deux copies de la même règle réglementaire divergent à la première correction.
- **3** : les versions sont en ajout seul (ADR-0057); y écrire un retrait les rendrait modifiables et mêlerait la
  décision de retrait à la définition.
- **B** : un état « en essai » ajoute un statut à gérer et une version visible en base avant décision; l'essai sans
  état suffit à vérifier, comme le bac à sable des formulaires.
- **II** : une déduction par date se trompe dès que deux versions sont publiées la même minute, et ne dit rien d'un
  brouillon ouvert avant un retrait prévu.
- **Y** : le contrôleur des notes sert l'intervenante; l'administration des gabarits relève d'un autre acteur et d'autres
  permissions.

## Conséquences

- Les gabarits, comme les formulaires, s'essaient, se publient et se retirent par un retrait daté et motivé; le critère
  4.10 est couvert pour les formulaires et les gabarits de notes. Les plans d'intervention gardent leur propre
  évolution par versions (critère 4.11).
- Un brouillon ouvert depuis une version retirée garde son texte et sa version; une note inscrite ne change pas.
- La case « actif » reste acceptée à la publication (compatibilité), mais l'écran ne s'en sert plus pour retirer.
- Le message de refus d'une date de retrait dans le passé est celui des formulaires, partagé.
- Inventaire des fonctions offertes, OpenAPI et plan d'inventaire JMeter mis à jour pour les trois adresses nouvelles.
