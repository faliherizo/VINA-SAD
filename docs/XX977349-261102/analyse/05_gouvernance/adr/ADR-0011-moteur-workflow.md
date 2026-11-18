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

### Historique des transitions (complément du 2026-11-18)

Chaque pas d'une instance est conservé, motif compris — jusque-là, seul le motif de clôture restait
sur la tâche, et celui d'une étape intermédiaire n'existait qu'au journal d'utilisation, sans texte.
Appliqué aux tâches (`tache_transition`, Liquibase 067) :

- **Modèle** : `TransitionDeTache` (état de départ, état d'arrivée, code de transition, version du
  cycle, auteur, instant, motif). La ligne d'**ouverture** n'a ni départ ni transition. La tâche
  porte les pas faits depuis son ouverture ou sa relecture (`transitionsEmpruntees`), non tout son
  historique : la file n'a pas à le charger pour chaque ligne. Le dépôt n'insère que les pas absents
  de la base, reconnus par leur identifiant — un second enregistrement n'écrit rien. Le rang ordonne
  la relecture; son unicité refuse deux pas concurrents au même rang.
- **Ajout seul imposé par la base** : déclencheurs `before update or delete` et `before truncate`
  (`historique_des_taches_en_ajout_seul`), avec les deux seules exceptions de l'historique clinique
  ([ADR-0018](ADR-0018-historique-clinique-ajout-seul.md), Liquibase 062) : destruction de fin de contrat de l'établissement, destruction des
  renseignements de l'usager sur instruction. La table porte l'établissement et l'usager de la
  tâche : l'export et la destruction la filtrent directement.
- **Lecture** : `GET /api/taches/{id}/historique`, mêmes habilitations et même portée d'équipe que
  la file; l'écran des tâches l'ouvre dans un dialogue.
- **Tâches existantes** : aucune transition passée n'est reconstituée (ni auteur ni instant connus).
  Une ligne d'ouverture est reprise quand l'état initial est certain — celui de la version publiée
  que la tâche retient, ou `A_FAIRE` pour la version 1 non encore semée (par construction le cycle
  par défaut). L'historique se dit alors **incomplet** (`complet: false`) quand il ne part pas de
  l'ouverture, présente un saut, ou n'aboutit pas à l'état courant; l'écran l'affiche.

Restent hors de cet incrément : les autres objets (épisodes, notes, demandes SAD — après le Devis),
les minuteries et gardes déclaratives, et l'évaluateur mobile.

## Conformité

- Test de propriété : toute définition publiée a un état initial unique, aucun état inatteignable.
- Test de contrat : l'évaluateur Java et l'évaluateur TypeScript (mobile) donnent les mêmes transitions sur une suite commune.
- ArchUnit : aucune énumération d'état métier dans `domain`.
- Historique : `HistoriqueDesTachesSurPostgresTest` (une ligne par pas, motif compris; réenregistrer
  ne réécrit rien; la base refuse modification, suppression et troncature; destruction d'usager
  circonscrite; reprise 067), `DestructionSurPostgresTest.tablesProtegeesConnues`.

## Liens

ADR-0004, ADR-0012 · US-208.
