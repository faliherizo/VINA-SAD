# ADR-0044 — Continuité des suivis : remplacements tracés, suspension et reprise des services, transfert de charge après aperçu

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis **2.7** (continuité lors d'un changement d'intervenant, d'une absence, d'un
  remplacement ou d'un transfert de charge, sans perte des tâches en cours), **5.5** (transférer ou
  réassigner une intervention, une tâche ou un rendez-vous avec traçabilité), **5.11** (suspendre, annuler,
  reporter ou reprendre les services en conservant l'historique, le motif, les dates et les interventions
  touchées), **5.12** (transfert en bloc d'une charge de cas sans perdre tâches, rendez-vous, plans et
  suivis); FONC-P10 (matrice 09). Lot E3, stories US-411 et US-420.
- **Prolonge** : ADR-0023 (réassignation d'une tâche inscrite à son historique, motivée), ADR-0040
  (planification, occurrences, contrôles d'assignation).
- **S'appuie sur** : ADR-0004 (référentiels), ADR-0007 (permissions et portée d'équipe), ADR-0029
  (demandes et leur assignation), ADR-0031 (journalisation), ADR-0033 (disponibilités), ADR-0035 (BDD).

## Contexte et problème

ADR-0040 a livré les interventions planifiées et leurs occurrences : on y assigne des intervenants sous
contrôle des conflits, on déplace ou annule une occurrence. Mais un participant ne se retire pas
(« l'assignation est une trace »), et rien ne permet de : remplacer un intervenant absent sur ses visites
à venir; suspendre les services d'un usager hospitalisé sans annuler ses visites; transférer le suivi d'un
usager ou toute la charge d'un intervenant qui part — interventions, tâches, demandes — en sachant
d'avance ce qui passera et ce qui restera.

Les tâches (ADR-0023) et les demandes (ADR-0029) se réassignent déjà une à une, avec motif et historique,
dans leurs propres modules. Un module ne lit ni n'écrit les tables d'un autre.

## Facteurs de décision

- Rien ne s'efface : l'assignation d'origine, le retrait, la suspension, la reprise, le transfert et son
  rapport restent lisibles, en ajout seul imposé par la base.
- La décision reste humaine : le système propose des remplaçants passés aux contrôles du critère 5.3, il
  ne choisit pas.
- Un transfert en bloc s'écrit en entier ou pas du tout, et dit d'avance ce qui restera en place.
- Les motifs sont des listes de l'établissement (référentiels), jamais des codes lus par le code.
- Ajouter une nature de charge (plans, épisodes…) ne doit pas modifier le transfert.

## Options envisagées

### A. Retirer un participant d'une occurrence

1. **Un retrait en ajout seul (`retrait_participant`) à côté de l'assignation, qui nomme le remplaçant,
   le motif, l'auteur, l'instant et le transfert éventuel; l'occurrence ne compte plus le participant
   retiré** (retenue).
2. Supprimer la ligne de participant et la journaliser.
3. Annuler l'occurrence et en planifier une nouvelle pour le remplaçant.

### B. Suspendre les services d'un usager

1. **Une suspension (motif, période ouverte ou bornée, services visés) qui marque les occurrences à venir
   visées sans les annuler (`occurrence_intervention.suspension_id`), garde la liste des occurrences
   touchées, et une reprise unique qui rend celles à compter de son jour** (retenue).
2. Annuler les occurrences visées avec un motif « suspension ».
3. Suspendre au niveau de l'épisode de suivi (télésurveillance) seulement.

### C. Transférer la charge d'un intervenant

1. **Un cas d'utilisation de la planification qui calcule le périmètre (aperçu sans écriture), puis
   l'exécute en une transaction : occurrences par retrait et assignation contrôlée, tâches et demandes par
   un port `ChargeDUnAutreModule` dont chaque module offre l'adaptateur, qui appelle ses propres cas
   d'utilisation (droits, portée, historique, journal); rapport élément par élément** (retenue).
2. Une requête SQL qui réécrit les porteurs dans toutes les tables.
3. Un transfert par module, sans vue d'ensemble.

## Décision

**A1.** `OccurrenceDIntervention.remplacer(Retrait, Participant)` : seule une occurrence prévue (ni annulée,
ni suspendue) change d'intervenant; le remplaçant est assigné sous les contrôles d'ADR-0040 (blocage →
422, avertissements sans motif → 409); un intervenant retiré ne revient pas sur la même occurrence (on
l'annule et on en planifie une autre). L'agenda ne montre plus l'occurrence à l'intervenant retiré et
affiche les remplacements (« inf.a remplacée par inf.b — Absence de l'intervenant »). Option A2 écartée :
la trace du critère 5.3 disparaîtrait. Option A3 écartée : un remplacement n'est pas une autre
intervention, et la série perdrait sa suite.

**Remplacement d'un absent (2.7).** `GET …/intervenants/{intervenant}/occurrences-a-remplacer` liste ses
occurrences prévues à venir (14 jours par défaut, un trimestre au plus) en signalant celles où il est
indisponible (absence, horaire, pause — port d'ADR-0033); `GET …/occurrences/{id}/remplacants` propose les
membres de l'équipe de l'occurrence, chacun avec ses conflits, les bloqués marqués non proposables;
`POST …/occurrences/{id}/remplacement` remplace sur l'occurrence ou sur elle et les suivantes de la série.

**B1.** `SuspensionDesServices` : motif (référentiel `motif-de-suspension`), du (≥ aujourd'hui), au
facultatif, services visés (vide = tous). Une occurrence suspendue garde sa place et ses participants,
n'occupe plus ses participants (chevauchement), ne reçoit ni ne déplace personne, s'annule encore.
La reprise (une fois; jour ≥ aujourd'hui, ≥ début, ≤ fin s'il y en a une) rend les occurrences tenues à
compter de son jour; celles d'avant restent « Suspendues » : elles n'ont pas eu lieu. « Annuler » et
« reporter » (déplacer) restent les gestes d'ADR-0040. Option B2 écartée : une annulation ne se reprend
pas. Option B3 écartée : l'épisode de télésurveillance n'est pas le service planifié.

**C1.** `TransfererLaCharge` : périmètre (sortant, entrant, usager facultatif — absent : en bloc —, date
d'effet ≥ aujourd'hui, motif du référentiel `motif-de-transfert`). L'aperçu et l'exécution partagent le
même calcul. Une occurrence reste en place si l'entrant a un conflit bloquant, y figure déjà, ou si son
équipe est hors de la portée; une demande reste en place si l'entrant n'est pas membre de son équipe; une
nature dont le module est inactif ou dont la personne n'a pas le droit de réassigner est **nommée** dans
l'aperçu (« non offerte »). L'exécution exige le motif d'acceptation des avertissements (409 sinon),
refuse un transfert où rien ne passe (422), et inscrit le transfert et son rapport. Les plans
d'intervention et les épisodes de suivi sont repris par l'ADR-0058 (nouvelle version motivée du plan;
épisode passé à l'équipe de l'intervenant qui reçoit). Option C2 écartée : elle contourne l'historique et les droits de chaque
module. Option C3 écartée : le critère 5.12 demande un transfert d'ensemble, sans perte.

**Tables** (Liquibase **090**, PostgreSQL et H2, `COMMENT ON` partout, établissement sur chaque table,
usager s'il y a lieu) : colonne `occurrence_intervention.suspension_id` (sans clé étrangère),
`suspension_de_services`, `reprise_de_services`, `occurrence_suspendue`, `retrait_participant`,
`transfert_de_charge`, `element_transfere`. Sur PostgreSQL, `continuite_en_ajout_seul()` refuse
modification, suppression et troncature, sauf destruction de fin de contrat ou ciblée d'un usager.

**Accès** (refus par défaut) : `planification.continuite.gerer` (pilotage clinique), portée d'équipe sur
l'occurrence, les intervenants et l'usager. Les éléments des autres modules passent par leurs propres
permissions : tâches (`telesurveillance.taches.consulter` et `…gerer`), demandes
(`demandes.demandes.consulter` et `…traiter`). Actes journalisés (en fin d'`ActeJournalise`) :
`CONSULTER_LES_OCCURRENCES_A_REMPLACER`, `PROPOSER_DES_REMPLACANTS`, `REMPLACER_UN_INTERVENANT`,
`SUSPENDRE_LES_SERVICES`, `REPRENDRE_LES_SERVICES`, `CONSULTER_LES_SUSPENSIONS`, `APERCEVOIR_UN_TRANSFERT`,
`TRANSFERER_UNE_CHARGE`, `CONSULTER_LES_TRANSFERTS`; chaque tâche ou demande transférée garde de plus son
acte de réassignation (`REASSIGNER_UNE_TACHE`, `ASSIGNER_UNE_DEMANDE`).

**Adresses** : `GET /api/planification/intervenants/{intervenant}/occurrences-a-remplacer`,
`GET /api/planification/occurrences/{id}/remplacants`, `POST /api/planification/occurrences/{id}/remplacement`
(200, 409, 422), `POST|GET /api/planification/usagers/{usager}/suspensions`,
`POST /api/planification/suspensions/{id}/reprise`, `POST /api/planification/transferts/apercu`,
`POST|GET /api/planification/transferts`. Écrans : `/agenda` (remplacer, transférer en bloc, aperçu) et le
dossier de l'usager (suspendre, reprendre, transférer le suivi).

## Conséquences

- Positives : 5.5 et 5.11 démontrables sur les interventions planifiées et les rendez-vous (modes appel et
  téléconsultation), avec traçabilité complète; 2.7 et 5.12 couvrent absences, remplacements et transferts
  de charge avec aperçu et rapport; ajouter une nature de charge = ajouter un adaptateur.
- Négatives : un intervenant retiré ne revient pas sur la même occurrence; une suspension ne se modifie
  pas (on la reprend et on en crée une autre); les plans dont l'intervenant sortant est responsable reçoivent
  une nouvelle version, acte clinique de la personne qui transfère (ADR-0058); le pilotage n'a pas, par défaut, le droit de réassigner les tâches (`telesurveillance.taches.gerer`
  n'est pas dans son modèle) : l'aperçu le dit.
- Hors portée : transfert d'une équipe à une autre (l'orientation des demandes, ADR-0029, et l'équipe de
  l'épisode demeurent), réception automatique d'une hospitalisation (critère 5.4, lot J).

## Décisions à faire valider

1. Semences des motifs : `motif-de-transfert` (absence, départ, répartition de la charge, autre) et
   `motif-de-suspension` (hospitalisation, absence de l'usager, autre).
2. ~~Les plans d'intervention restent hors du transfert automatique (signalés à réviser).~~ Tranché
   autrement par l'ADR-0058 : ils passent par une nouvelle version motivée.
3. Faut-il donner au pilotage clinique la permission de réassigner les tâches, pour qu'un transfert en
   bloc les emporte par défaut?
4. Horizon d'un an pour les occurrences transférées; trimestre au plus pour la liste à remplacer.
