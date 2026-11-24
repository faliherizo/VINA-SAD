# ADR-0084 — La réconciliation des saisies de terrain en conflit

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **6.9** (synchronisation au retour de la connectivité, avec gestion des conflits et sans
  perte de données)
- **S'appuie sur** : ADR-0050 (tournée hors ligne et synchronisation), ADR-0043 (services rendus, corrections),
  ADR-0039 (notes d'intervention), DYN-08 (cycle de vie des tâches)
- **Migration** : Liquibase 125
- **Story** : US-436

## Contexte et problème

La synchronisation (ADR-0050) n'écrase rien : une saisie faite hors ligne sur une version du service qui n'est plus
la bonne, ou qu'une règle refuse au retour du réseau, est conservée au journal des opérations
(`operation_de_terrain`, ajout seul) et ouvre une tâche `SYNCHRONISATION` pour l'équipe de la visite. Mais la
saisie n'y était gardée qu'**en clair** — lisible, non rejouable —, et aucun écran ne permettait à l'équipe de
trancher : la tâche ne pouvait que se fermer à la main, la saisie restant lettre morte.

## Décision

1. **Forme rejouable.** À la synchronisation, un conflit garde, en plus de son contenu en clair, sa saisie champ par
   champ (`operation_de_terrain.saisie_rejouable`, colonne ajoutée vide : aucune ligne n'est réécrite), au format
   d'un formulaire encodé, produit et relu par la couche application (`SaisieRejouable`). Un conflit reçu avant
   cette migration n'en a pas : il ne peut qu'être écarté.
2. **Écran de réconciliation** `/taches/:tache/reconciliation`, ouvert depuis la tâche (« Réconcilier la saisie »,
   offert à qui tient `terrain.saisies.reconcilier` — intervenants et pilotage). L'équipe y lit côte à côte la
   saisie de l'intervenant et l'état de la visite au serveur (visite planifiée, version en vigueur du service
   rendu), chacun avec sa version.
3. **Appliquer** renvoie la version du service que l'écran montrait (verrou optimiste) : si elle a changé
   entre-temps, rien n'est appliqué (`EtatChangeDepuisLaLecture`, 409) et l'écran se relit. La saisie est rejouée
   par le module qui tient la donnée, **avec les droits de la personne qui décide** : une confirmation est
   confirmée si personne ne l'a fait, sinon versée comme **correction à approuver** (ADR-0043 : rien ne s'écrase),
   par le mécanisme que la personne peut employer — elle-même si elle est assignée, la saisie a posteriori sinon,
   avec pour provenance la saisie hors ligne; une note est consignée au dossier (elle ne remplace rien et n'a pas
   de version).
4. **Écarter** exige un motif (1 000 caractères au plus).
5. **Une seule décision**, consignée en ajout seul dans `reconciliation_de_terrain` (clé primaire sur la saisie :
   deux décisions simultanées, la seconde est refusée), journalisée (`CONSULTER_UNE_SAISIE_EN_CONFLIT`,
   `APPLIQUER_UNE_SAISIE_EN_CONFLIT`, `ECARTER_UNE_SAISIE_EN_CONFLIT`; l'acte rejoué laisse aussi sa propre trace).
   Rejeu, décision et achèvement de la tâche forment une seule transaction.
6. **La décision achève la tâche** `SYNCHRONISATION` née de ce conflit, et seulement elle
   (`GererLesTaches.acheverParLeGeste` : même origine, même fait déclencheur), par le premier pas que son cycle
   offre vers un état « Faite », le constat de la décision pour note de réalisation. Le droit vient du geste : la
   personne qui réconcilie n'a pas à tenir la gestion des tâches. Si le cycle configuré n'achève pas d'un seul pas,
   la tâche reste ouverte et l'écran le dit.

Adresses : `GET /api/terrain/reconciliations/{tache}`, `POST /api/terrain/reconciliations/{tache}/application`
(`{versionLue}`), `POST /api/terrain/reconciliations/{tache}/ecart` (`{motif}`).

La décision nomme l'usager : la destruction ciblée et celle de fin de contrat l'effacent (déclencheur
`operations_de_terrain_en_ajout_seul`, `DestructionSurPostgresTest`).

## Options écartées

- **Rejouer depuis le contenu en clair** : il se lit, il ne se relit pas sans deviner — un rejeu deviné est
  précisément l'écrasement que la synchronisation s'interdit.
- **Rejouer avec les droits de l'intervenant d'origine** : la décision serait celle de quelqu'un qui ne l'a pas
  prise; les droits sont ceux de la personne qui décide, comme partout ailleurs.
- **Écraser le service rendu en vigueur** : une confirmation devancée devient une correction à approuver
  (ADR-0043), jamais un remplacement silencieux.
- **Fermer la tâche par sa transition avec les droits des tâches** : le pilotage, qui réconcilie, ne gère pas les
  tâches; la tâche est achevée par le geste qui la résout, et par lui seul.
- **Modifier la ligne du journal** (une colonne « réconciliée ») : le journal est en ajout seul; la décision
  s'inscrit à côté.

## Conséquences

- Positives : aucune saisie n'est perdue ni écrasée; chaque conflit reçoit une décision motivée, tracée, qui ferme
  sa tâche (`ConflitDeTerrainTest`, `ReconciliationApplicationTest`, `SaisieRejouableTest`, `GererLesTachesTest` ›
  achèvement par le geste, `AdaptateursDeLaReconciliationTest`, `ReconciliationsControllerTest`,
  `TourneeSurPostgresTest` › réconciliation, `DestructionSurPostgresTest`, BDD US-436, Karma
  `reconciliation-de-saisie.spec.ts`, e2e `reconciliation-de-saisie.spec.ts` et `mise-en-page.spec.ts`).
- Négatives : un conflit reçu avant la migration 125 ne peut qu'être écarté (après reprise à la main au besoin);
  appliquer une confirmation exige d'être assigné à la visite ou de pouvoir saisir les services rendus de l'équipe,
  et appliquer une note exige de pouvoir consigner — sinon, la personne écarte ou confie la tâche.
- Reste : la démonstration de bout en bout sur un appareil réel (critère 6.9 toujours 🟡).
