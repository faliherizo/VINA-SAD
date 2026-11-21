# ADR-0052 — Note de réalisation portée par la transition qui achève une tâche, en ajout seul

- **Statut** : Proposé (exigence de la note à tout achèvement à faire valider)
- **Date** : 2026-11-20
- **Stories** : US-411 — lot E6
- **Critère du Devis** : 5.7 — « La SOLUTION permet d'ajouter une tâche ponctuelle, de préciser son
  échéance et d'en documenter la réalisation. »
- **Complète** : [ADR-0011](ADR-0011-moteur-workflow.md) (historique des transitions des tâches,
  Liquibase 067) et [ADR-0023](ADR-0023-corrections-tracees-et-motivees.md) (réassignation tracée,
  Liquibase 070).

## Contexte et problème

Les deux premiers tiers de 5.7 existaient : `POST /api/taches` ouvre une **tâche ponctuelle** — une
instance unique, sans règle de récurrence (`Tache.ouvrir`, aucun champ de récurrence dans `Tache` ni
dans la table `tache`; la récurrence n'existe que pour les interventions planifiées, ADR-0040) — avec
une **échéance obligatoire** (`Tache.reporterA` refuse une échéance absente; essais `TacheTest`,
`GererLesTachesTest`, écran `/taches`, champ « Échéance »).

La **réalisation**, elle, ne se documentait pas : la clôture par « Terminer » ne portait qu'un motif de
transition facultatif. Rien ne disait ce qui avait été constaté, combien de temps le travail avait pris,
ni quand il avait eu lieu — une tâche close le soir pour un appel passé le matin se lisait comme faite
le soir.

## Facteurs de décision

- Une réalisation documentée ne se réécrit pas : même exigence d'ajout seul que l'historique clinique
  (ADR-0018) et l'historique des tâches (ADR-0011), imposée par la base.
- Le cycle de vie est configurable (DYN-08) : « achever » ne peut pas dépendre d'un code de transition
  (« TERMINER », « VALIDER »…), seulement de la **nature** de l'état d'arrivée.
- L'heure saisie est celle du lieu : elle se lit au fuseau de l'établissement (DYN-05), comme les autres
  dates d'effet.
- Aucune adresse nouvelle si une existante suffit (inventaire `fonctions-offertes.txt`); le
  cloisonnement par établissement et la portée d'équipe de la transition s'appliquent d'office.
- Ne rien inventer pour le passé : aucune réalisation antérieure n'est reconstituée.

## Options envisagées

1. **Note portée par la ligne d'historique de l'achèvement** (colonnes `realisation_*` de
   `tache_transition`, Liquibase 096), saisie avec la transition (`POST
   /api/taches/{id}/transitions/{transition}`, corps `realisation`) — **retenue**.
2. Table à part `tache_realisation`, avec son propre déclencheur d'ajout seul — écartée : elle dédouble
   le déclencheur de 067 et ses deux exceptions de destruction, ajoute une table à l'export, à la
   destruction et aux recomptes de `DestructionSurPostgresTest`, pour une ligne qui ne vit jamais sans la
   transition qu'elle documente (même auteur, même instant d'inscription).
3. Adresse dédiée `POST /api/taches/{id}/realisation` après la transition — écartée : deux gestes pour
   un seul fait, et une fenêtre où la tâche est « Faite » sans rien dire; la transition atomique avec sa
   note l'évite.
4. Rattacher la clôture à une **note d'intervention** (ADR-0039) ou à un **formulaire** (ADR-0032),
   comme le suggérait l'écart relevé — écartée pour cet incrément : la note d'intervention relève du
   dossier clinique, de ses champs d'exercice et de ses règles de signature, qu'une tâche administrative
   (« récupérer l'oxymètre ») n'a pas à satisfaire; un formulaire configurable reste possible plus tard
   sans changer le contrat (voir Suites).
5. Note facultative à l'achèvement — écartée par défaut : une tâche « Faite » sans constat oblige la
   personne suivante à refaire l'appel pour savoir. **À faire valider** (voir Conséquences).

## Décision

- **Domaine** : `NoteDeRealisation` (constat obligatoire, 2 000 caractères au plus; durée réelle en
  minutes facultative, de 1 à 1 440; instant de réalisation). `Tache.transiter` **exige** la note de la
  transition dont l'état d'arrivée a la nature `FAITE`, la **refuse** de toute autre (démarrage,
  annulation, état intermédiaire), et refuse une réalisation datée après l'instant du passage. La note est
  une composante de `TransitionDeTache`, admise sur une transition du cycle seulement (ni ouverture, ni
  réassignation); son auteur est celui de la ligne.
- **Application** : `GererLesTaches.Passage` porte une `Realisation` (constat, durée, date et heure
  **locales**); l'heure se lit au fuseau de l'établissement (`CalendrierDesEtablissements`, désormais
  dans `GererLesTaches.Regles`), et vaut « à l'instant » quand elle est absente. La file annonce, par
  `VueTransition.realisationExigee`, la transition qui demandera la note. L'historique rend
  `VueRealisation` : constat, durée, date et heure au fuseau de l'établissement, fuseau, instant.
- **Persistance** (Liquibase 096) : `realisation_constat varchar(2000)`, `realisation_duree_minutes
  integer`, `realisation_realisee_a timestamp` sur `tache_transition`; contrainte
  `ck_tache_transition_realisation` : note entière ou absente, sur une transition non réassignation,
  durée de 1 à 1 440, réalisation antérieure ou égale à l'inscription (`survenue_a`). Le déclencheur
  `historique_des_taches_en_ajout_seul` (067) protège déjà ces colonnes : ni mise à jour, ni
  suppression, hors destructions sur instruction.
- **API** : aucune adresse nouvelle; `DemandeTransition` accepte `realisation: {constat,
  dureeEnMinutes, realiseeLe}`. Refus en `422` rédigés en clair. Le journal d'utilisation consigne
  l'acte existant `FAIRE_AVANCER_UNE_TACHE` : aucun acte nouveau.
- **Écran `/taches`** : un bouton de transition qui achève la tâche (« Terminer… ») ouvre, **dans le
  flux de la page** au-dessus de la file, la section « Documenter la réalisation » (constat, durée, date
  et heure préremplies à l'instant, bornées à maintenant); les erreurs, de l'écran comme du serveur,
  s'affichent en clair sous les champs (`role="alert"`) sans perdre la saisie. L'historique affiche la
  « Réalisation » de l'étape d'achèvement.

## Conséquences

**Positives** : 5.7 se démontre de bout en bout (ouvrir une tâche ponctuelle, préciser l'échéance,
documenter la réalisation, la relire); la note ne se réécrit pas; aucune table, aucune fonction ni
aucune adresse nouvelles (les recomptes de `DestructionSurPostgresTest` et de
`DonneesDeLEtablissementSurPostgresTest` sont inchangés, `fonctions-offertes.txt` aussi).

**Négatives** :
- **Changement de contrat** : `POST …/transitions/TERMINER` sans `realisation` est désormais refusé
  (`422`). Tout client qui achève une tâche doit fournir la note — l'écran web le fait; l'application
  mobile n'achève pas de tâche aujourd'hui. **À faire valider** : rendre la note facultative par
  paramètre d'établissement, si l'organisme le demande, se ferait sans changer le stockage.
- Les tâches achevées avant ce changement n'ont pas de note, et l'historique n'en invente pas.
- Le contrôle « pas dans le futur » de l'écran se fait à l'heure du navigateur; le serveur, seul juge,
  le refait à l'heure de l'établissement.

**Hors périmètre (reste)** : rattacher la réalisation à l'intervention **planifiée** de l'usager le même
jour (module de planification, ADR-0040) — non inventé ici; une note de réalisation par formulaire
configurable (ADR-0032).

## Conformité

- Domaine : `NoteDeRealisationTest`, `TacheTest`; BDD `realisation-d-une-tache.feature` (7 scénarios).
- Application : `GererLesTachesTest.RealisationDocumentee` (fuseau, « à l'instant », refus,
  cloisonnement); BDD `application/tache/realisation-d-une-tache.feature` (6 scénarios).
- PostgreSQL réel : `RealisationDesTachesSurPostgresTest` (relue telle quelle, ajout seul, contrainte),
  `HistoriqueDesTachesSurPostgresTest`; BDD des points d'entrée `realisation-des-taches.feature`
  (8 scénarios); `ParcoursHttpCompletTest` (refus sans note puis achèvement documenté).
- Interface : `service-taches.spec.ts`, `saisie-de-realisation.spec.ts` (Karma); Playwright
  `ecrans-du-lot-g.spec.ts` — saisie, refus de l'écran et du serveur, historique, axe-core dans les états
  « note ouverte » et « refus affiché », mise en page sans débordement ni recouvrement à chaque largeur de référence.

## Liens

ADR-0011, ADR-0018, ADR-0023, ADR-0035, ADR-0040 · Liquibase 067, 070, 096 · US-411.
