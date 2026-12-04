# ADR-0184 — Dérogation tracée à un conflit d'assignation

- **Statut** : Accepté (2026-12-02); **réalisé** par US-585 (2026-12-02).
- **Date** : 2026-12-02
- **Exigences** : Devis 5.3 (conflits signalés ou bloqués), 5.5 (modification tracée d'une assignation)
- **Origine** : réponses d'Urgences-santé à l'appel d'offres 26-015-DO (addenda 7, **Q4** et **Q6**) : une règle
  d'horaire peut être levée par une personne autorisée, avec un motif, et la levée est journalisée.
- **S'appuie sur** : ADR-0040 (contrôles à l'assignation, `ControleDeLAssignation`, gravité par nature réglée dans
  les paramètres du module), ADR-0055 (une nature = une vérification), ADR-0007 (décision par permission, refus par
  défaut), ADR-0031 et ADR-0083 (journal d'utilisation et sa précision)
- **Modèle repris** : la décision « déroger » d'Urgences-santé (`~/project/urgences-sante`,
  `effectifs/domaine/AbsencesEffectifs.Decision.DEROGER`, attribution forcée journalisée de `GestionnairePlaces`) —
  le principe seulement : une décision humaine distincte, motivée, journalisée; aucun code repris tel quel.

## Contexte et problème

**Existant vérifié** : depuis ADR-0040, un conflit d'assignation **avertit** ou **bloque** selon la règle de
l'établissement. Un avertissement s'accepte avec un motif obligatoire, consigné sur le participant
(`avertissement_accepte`, en ajout seul); l'acte est journalisé (`ASSIGNER_UNE_INTERVENTION`, qui et quand). Deux
manques :

1. un conflit **bloquant** ne se levait jamais — même par la coordination, même en urgence; on contournait en
   retirant la compétence requise ou en changeant la règle de tout l'établissement;
2. le journal ne disait pas **quels** conflits l'assignation avait passés; un **déplacement** acceptait ses
   avertissements sans en garder aucune trace.

## Options envisagées

1. **Rendre la gravité « bloquante » contournable par tout motif.** Écartée : un blocage ne vaudrait plus rien, et
   un motif saisi pour des avertissements lèverait en silence un blocage apparu entre-temps.
2. **Une gravité de plus, « dérogation requise ».** Écartée : la décision n'est pas une propriété de la nature mais de
   la personne qui assigne; il faudrait doubler chaque réglage.
3. **Une dérogation explicite, permise, motivée et journalisée** (retenue) : le blocage tient pour tous, sauf pour qui
   tient une permission propre et demande la dérogation en toutes lettres, avec un motif.

## Décision

1. **Permission** `planification.conflits.deroger` (module `planification`), dans le modèle de départ du pilotage
   clinique; refus par défaut pour tout autre rôle. Elle n'est **jamais exigée** : elle se lit, et le refus dit
   seulement si la dérogation est offerte.
2. **Domaine** : `AcceptationDesConflits(motif, derogationDemandee, derogationPermise)`;
   `ControleDeLAssignation.trancherSelon` lève les conflits bloquants **seulement** si la dérogation est demandée,
   permise **et** motivée; sinon `AssignationEnConflit` bloquée, avec `estDerogeable()`. Le conflit levé **garde sa
   gravité** `BLOCAGE`; `Participant.estUneDerogation()` le dit. L'ancien `trancher(conflits, motif)` reste, sans
   dérogation (remplacement, transfert de charge, application d'un plan de routes : inchangés).
3. **Commandes** : `CommandeAssignation` et `CommandeDeplacement` portent `derogation` (faux par défaut, absent du JSON
   = faux). **API** : `422` porte `derogeable` (vrai si la personne pourrait déroger).
4. **Trace** : sur l'assignation, la ligne `avertissement_accepte` porte désormais sa **gravité** (Liquibase **225**,
   colonne `gravite`, défaut `AVERTISSEMENT` pour l'existant, table toujours en ajout seul). Au **journal**,
   l'entrée de l'acte reçoit une précision (`PrecisionAuJournal`) qui nomme les conflits — intervenant, nature,
   gravité, jamais le détail (une consigne de sécurité peut s'y lire) ni le motif (consigné sur le participant) :
   « Dérogation, conflits levés : … », « Avertissements acceptés : … », et pour un refus « Refus, conflits
   bloquants : … » ou « En attente de motif : … ». Le déplacement (`VueDeplacement`, l'écran reçoit toujours
   l'occurrence) nomme de même ce qu'il a accepté.
5. **Écran** (`ts-occurrence-choisie`) : sur un blocage dérogeable, l'aide « Vous pouvez déroger… consignée sur
   l'assignation et au journal, à votre nom », le champ « Motif de la dérogation » et un **geste exprès**
   « Déroger et assigner » / « Déroger et déplacer », distinct du bouton « Assigner »; sans motif, une alerte dit quoi
   corriger et rien ne part.

## Conséquences

- Positives : aucun blocage n'est levé en silence; la décision appartient à un profil nommé; le journal répond à
  « qui a passé outre quoi, quand »; les avertissements acceptés à un déplacement ne se perdent plus.
- Négatives : le motif d'un **déplacement** n'est conservé qu'au retour de l'API, pas en base (le journal nomme les
  conflits, non le motif, pour ne pas y écrire de texte libre); à reprendre si l'organisme exige le motif du
  déplacement en base.
- Le remplacement, le transfert de charge et l'application d'un plan de routes ne dérogent pas : un blocage y reste un
  blocage (à étendre au besoin par la même `AcceptationDesConflits`).
- Les natures de conflit qu'ajoutent US-582 (compétence échue) et US-583 (règle de travail) héritent de la dérogation
  sans code de plus (ADR-0185).

## Note du 2026-12-02 — le motif d'un déplacement conservé en base

L'écart signalé aux conséquences (« le motif d'un déplacement n'est conservé qu'au retour de l'API ») est comblé, sans
changer la décision :

- **Domaine** : `Deplacement` (période quittée, nouvelle période, auteur, instant, motif, conflits acceptés) applique
  la même règle du motif que `Participant` — obligatoire dès qu'un conflit est accepté ou levé, 512 caractères au
  plus, oublié s'il n'y a rien à justifier —, règle désormais commune (`MotifDAcceptation`). `estUneDerogation()` dit,
  comme pour le participant, qu'un conflit bloquant a été levé; chaque conflit garde sa gravité.
- **Port** : `DepotInterventionsPlanifiees.deplacer(occurrence, deplacement)` inscrit l'occurrence déplacée et son
  déplacement dans la même écriture. `AssignerLesIntervenants.deplacer` l'appelle après la décision du domaine : un
  refus ne consigne rien.
- **Base** : Liquibase **241**, deux tables en **ajout seul** (déclencheur `deplacement_en_ajout_seul`, seules les
  destructions consignées effacent), cloisonnées par établissement (ADR-0090) : `deplacement_occurrence` (périodes,
  auteur, instant, `motif_acceptation`) et `conflit_accepte_au_deplacement` (rang, intervenant, nature, **gravité**,
  preuve au format de `avertissement_accepte`). Chaque déplacement est consigné, avec ou sans conflit : le motif n'y
  figure que s'il a justifié un conflit. Aucune table existante n'est réécrite.
- **Journal** : inchangé — l'entrée `DEPLACER_UNE_OCCURRENCE` nomme les conflits (intervenant, nature, gravité), jamais
  le motif; `DerogationAuxConflitsSurPostgresTest` le vérifie sur l'entrée entière.
- **API et écran** : inchangés (aucune adresse ni valeur codée nouvelle); la trace se lit à l'export des données de
  l'établissement.
- **Preuves** : `DeplacementTest`; BDD CE-585-07 à 09; `PlanificationApplicationTest` (déplacement accepté, levé par
  dérogation, sans conflit); `DerogationAuxConflitsSurPostgresTest` (refus sans trace, dérogation consignée, motif hors
  du journal, ajout seul).

## Note du 2026-12-04 — la trace se relit à l'écran

Le motif d'un déplacement n'était lisible qu'à l'export. Il se relit désormais au panneau de l'occurrence choisie,
section « Déplacements », pour une occurrence déplacée : période quittée et nouvelle (heure locale), auteur, instant,
motif, dérogation et conflits acceptés. Lecture seule, sous les droits de l'occurrence (introuvable hors de sa
portée) : `GET /api/planification/occurrences/{occurrence}/deplacements`, port
`DepotInterventionsPlanifiees.deplacementsDe`, cas `LireUneOccurrence.deplacements`, journalisée comme la lecture de
l'agenda. Preuves : `PlanificationApplicationTest` (« ses déplacements se lisent… »), `DerogationAuxConflitsSurPostgresTest`
(lecture par l'API, 404 d'un autre établissement), Karma `occurrence-choisie.spec.ts`, e2e
`planification-et-agenda.spec.ts` (état « déplacements consignés » contrôlé par axe-core aux quatre largeurs).

## Note du 2026-12-04 — la dérogation au remplacement, au transfert et à l'application d'un plan de routes

**Contexte.** La dérogation ne valait que pour l'assignation et le déplacement. Le remplacement d'un intervenant,
le transfert d'une charge (et son retour) et l'application d'un plan de routes tranchaient encore sans elle : un
conflit bloquant refusait le remplacement et le plan, et laissait l'occurrence en place au transfert, même pour une
personne autorisée.

**Décision.** Les trois gestes passent par la même décision du domaine, `ControleDeLAssignation.trancherSelon`, avec
l'`AcceptationDesConflits` que compose `AssignerLesIntervenants.acceptation` (demande, motif, permission lue côté
serveur). La surcharge « sans dérogation » de `trancher` est retirée : aucun geste ne tranche plus autrement.

- **Commandes** : `derogation` (booléen, faux par défaut) s'ajoute à `CommandeRemplacement`, `CommandeTransfert`,
  `CommandeRetour`, `CommandeApplication` et `RoutesController.DemandeApplication`. Les constructeurs sans
  dérogation restent : un appel existant garde son sens.
- **Transfert** : la dérogation demandée fait passer les occurrences bloquées au lieu de les laisser en place; leurs
  conflits rejoignent ceux à trancher (`Calcul.conflitsATrancher`). Si la permission ou le motif manque, le transfert
  entier est refusé (422, `derogeable` selon la permission) : une dérogation demandée n'est jamais ignorée en silence.
  L'aperçu dit `derogeable` (une occurrence bloquée, et la permission) : l'écran n'offre la case « Déroger aux
  conflits bloquants » que dans ce cas.
- **Journal** : `VueApplication` nomme ses conflits acceptés ou levés, comme l'assignation (`PrecisionAuJournal`); le
  remplacement le faisait déjà par `VueAssignation`. Le transfert garde son rapport, et chaque participant consigné
  porte ses conflits avec leur gravité.
- **Base** : inchangée — le participant consigné porte déjà ses conflits et leur gravité (Liquibase 225).
- **Écrans** : continuité — un remplaçant bloqué se choisit sous « Bloqués — par dérogation seulement », et le refus
  dérogeable ouvre « Motif de la dérogation » et « Déroger et remplacer »; l'aperçu du transfert offre la case; le
  retour, « Déroger et rendre »; routes — « Déroger et appliquer ». Le geste ordinaire ne déroge jamais.

**Options écartées.** Laisser le transfert ignorer une dérogation non permise et laisser les occurrences en place :
la personne croirait avoir dérogé. Exposer la permission à l'écran : le serveur reste seul juge, par `derogeable`.

**Preuves.** `ContinuiteApplicationTest` (remplacement et transfert, avec et sans permission, sans motif),
`RoutesApplicationTest.Application.derogation`, `RoutesControllerTest`; BDD application CE-585-10 à 18
(`derogation-a-la-continuite.feature`); Karma `continuite.spec.ts`, `routes.spec.ts`, `service-continuite.spec.ts`;
e2e CE-585-E4 à E9 (`derogation-a-la-continuite.spec.ts`, axe-core aux quatre largeurs).
