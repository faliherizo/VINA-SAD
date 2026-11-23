# ADR-0045 — Charges de travail et charges de cas : planifié contre réalisé lu par un port, attributions datées en ajout seul, charge comparée à la cible du port d'attache

- **Statut** : Proposé — décision C1 remplacée par [ADR-0068](ADR-0068-heures-directes-par-attribut-du-mode.md)
- **Date** : 2026-11-20
- **Exigences** : Devis **5.9** (charge de travail d'une équipe et de ses intervenants selon la période, le
  territoire, le type d'activité et les heures directes) et **5.10** (gestion des charges de cas selon le
  programme, le territoire et les paramètres) — lot E4, story US-413
- **S'appuie sur** : ADR-0024 (territoires, unités, ports d'attache, paramètre « charge de cas cible » par lieu),
  ADR-0040 (planification : occurrences et participants), ADR-0043 (services rendus : version en vigueur),
  ADR-0007 (permissions et portée d'équipe), ADR-0031 (journalisation), ADR-0035 (scénarios BDD)

## Contexte et problème

Le lot A1 a livré la charge **des territoires** (usagers rattachés, capacité selon la cible par unité); le lot E2,
les occurrences planifiées et leurs participants; le lot G, le service rendu de chaque occurrence. Il manquait :
une vue de la charge de travail **par intervenant**, planifiée **et** réalisée (5.9); l'attribution d'un usager à
un intervenant (pivot, professionnel), datée et historisée, et la charge **par intervenant** comparée à la cible
(5.10). Les rattachements de l'usager (A1) ne sont pas historisés.

## Facteurs de décision

- Modules indépendants : un module ne lit jamais les tables d'un autre — les charges lisent la planification et
  les services rendus par un port.
- Rien d'inventé : aucune cible par défaut (0 = aucune cible), aucune qualification « directe / indirecte » que
  rien ne porte.
- Historique : une attribution ne se réécrit pas; la charge d'un jour passé doit pouvoir se recalculer.
- Mandat « tout dynamique » : les rôles auprès de l'usager sont une liste de l'établissement.
- Lectures nominatives (qui suit qui) : journalisées (ADR-0031).

## Options envisagées

### A. Lecture du planifié et du réalisé

1. **Port de lecture `ActivitesDeTravail` du contexte `charge`, adapté sur les ports de la planification et des
   services rendus** (retenue).
2. Requête SQL qui joint `occurrence_intervention`, `participant_occurrence` et `service_rendu_version`.
3. Étendre le rapport « interventions » du lot K.

### B. Attribution d'un usager à un intervenant

1. **Table `attribution_de_cas` en ajout seul et table `fin_attribution_de_cas` (une fin datée et motivée par
   attribution), rôle en référentiel avec un attribut `exclusif`** (retenue).
2. Une colonne « intervenant pivot » sur le rattachement de l'usager (A1), remplacée à chaque changement.
3. Un journal d'événements (ATTRIBUÉ / RETIRÉ) dont l'état se déduit.

### C. Heures directes et indirectes

1. **Ne pas les distinguer, et le dire à l'écran** (retenue).
2. Ajouter un attribut « direct » au référentiel des modes d'intervention, avec des semences qui classent
   visite, appel et téléconsultation en « direct ».

### D. Module

1. **Nouveau module `charges` (contexte `charge`), qui requiert `services-rendus`** (retenue).
2. Ajouter les attributions au module `usager` et la charge de travail au module `planification`.

## Décision

**A1.** `ActiviteDeTravail` est une copie : occurrence, équipe, usager, mode, jour, durée prévue, annulée,
intervenants assignés, durée rendue (version **en vigueur** du service rendu, s'il a eu lieu en tout ou en partie;
une correction en attente n'y compte pas). L'adaptateur `ActivitesDeTravailDeLaPlanification` lit
`DepotInterventionsPlanifiees` (occurrences de l'équipe, et celles où un de ses membres est assigné) et
`DepotServicesRendus`. `ChargeDeTravail.calculer` (domaine, pur) : l'**équipe** compte chacune de ses activités une
fois (assignées ou non; les non assignées à part) et par mode; **chaque intervenant** compte toutes les activités
où il est assigné, celles d'une autre équipe comprises; une occurrence annulée et jamais rendue ne compte pas;
chaque membre a sa ligne. Filtres : période (92 jours au plus, défaut : le mois en cours), type d'activité (mode
d'intervention, ADR-0040), **territoire de résidence de l'usager** (rattachement A1, lu par le port du module
`usager`); une activité sans usager ne réside nulle part. Option A2 écartée : la règle « version en vigueur »
vit dans l'agrégat `ServiceRendu`, la recopier en SQL la dédoublerait; et la règle d'architecture l'interdit.
Option A3 écartée : le rapport compte des notes d'intervention, non le planifié.

**B1.** `AttributionDeCas` (usager, intervenant, rôle, premier jour — jamais à venir —, auteur et instant) et sa
`Fin` (jour à compter duquel elle ne vaut plus, motif obligatoire, auteur). Vaut du début compris à la fin exclue.
Règles : le même intervenant n'a pas deux fois le même usager; un rôle **exclusif** n'a qu'un titulaire à la fois
(le recouvrement se juge du premier jour de la nouvelle attribution, rétroactive comprise); l'intervenant doit être
membre d'une équipe active de la portée. Référentiel `role-aupres-de-l-usager` (module `charges`), semences
`INTERVENANT_PIVOT` (exclusif) et `PROFESSIONNEL` (partagé). Option B2 écartée : pas d'historique, et un seul
intervenant. Option B3 écartée : l'état se recalcule à chaque lecture et une fin sans attribution reste possible.

**Charge de cas.** Par intervenant : usagers distincts attribués aujourd'hui, comparés à la **cible**
`usager.chargeDeCasCibleParIntervenant` résolue à son **port d'attache** (unité → territoire → établissement →
défaut, ADR-0024; sans port d'attache : l'établissement), avec sa provenance, son dépassement, ses places libres.
Par territoire de résidence puis par programme : usagers rattachés (comptés en base, A1), usagers attribués,
sans intervenant, capacité (somme des cibles des intervenants attachés au territoire; « au moins » si l'un d'eux
n'a pas de cible), dépassement. Filtres territoire et programme portés par l'usager.

**C1.** Option C2 écartée : classer les modes serait une décision clinique et contractuelle (« heures directes avec
l'usager ») que l'organisme n'a pas prise; l'attribut peut s'ajouter plus tard sans migration de données.

**D1.** Option D2 écartée : la charge de travail lit les services rendus, que la planification ne connaît pas; et
un établissement peut tenir ses rattachements sans attribuer de charge de cas.

**Tables** (Liquibase **091**, PostgreSQL et H2, `COMMENT ON` partout, établissement et usager sur chaque table) :
`attribution_de_cas`, `fin_attribution_de_cas`. Sur PostgreSQL, `charges_de_cas_en_ajout_seul()` refuse
modification, suppression et troncature, sauf destruction de fin de contrat ou destruction ciblée de l'usager.
Export complet et destructions couverts sans classement particulier.

**Accès** (refus par défaut, portée d'équipe) : `charges.travail.consulter`, `charges.cas.consulter`,
`charges.cas.attribuer` (modèle « Pilotage clinique »). Contexte `charge` classé « de santé » à la journalisation.
Actes : `CONSULTER_LA_CHARGE_DE_TRAVAIL`, `CONSULTER_LA_CHARGE_DE_CAS`, `CONSULTER_LES_ATTRIBUTIONS_D_UN_USAGER`,
`ATTRIBUER_UN_USAGER_A_UN_INTERVENANT`, `TERMINER_UNE_ATTRIBUTION_DE_CAS`.

**Adresses** : `GET /api/charges/travail?equipe&du&au&territoire&mode`, `GET /api/charges/cas?territoire&programme`,
`GET /api/charges/cas/usagers/{usager}`, `POST /api/charges/cas/attributions` (201, 404, 422),
`POST /api/charges/cas/attributions/{attribution}/fin`. Écrans : `/charge-de-travail`, `/charges-de-cas`.

## Conséquences

- Positives : 5.9 démontrable pour l'équipe et chaque intervenant, planifié contre réalisé, par période,
  territoire et type d'activité; 5.10 démontrable : attribution datée, historique, charge par intervenant, par
  territoire et par programme, comparée au paramètre par lieu. Éprouvé du domaine (100 %) au point d'entrée sur
  PostgreSQL (BDD US-413) et à l'écran (axe-core dans chaque état, quatre largeurs).
- Négatives : **heures directes et indirectes non distinguées** (5.9 reste partiel); la charge de cas est celle du
  jour (pas encore de courbe dans le temps, bien que l'historique le permette); pas de pondération des cas
  (lourdeur, intensité); le transfert en bloc (5.12) reste à faire; un pilotage limité à son équipe voit les
  usagers rattachés de tout le territoire mais seulement les attributions de ses équipes.

## Décisions à faire valider

1. Le filtre de territoire porte sur le territoire de **résidence de l'usager** (non celui de l'équipe).
2. Semences `Intervenant pivot` (exclusif) et `Professionnel au dossier`.
3. Distinction directe / indirecte : attribut à ajouter au référentiel des modes, et ses valeurs, par l'organisme.
4. Période maximale de 92 jours; charge de cas lue « aujourd'hui ».
5. Une attribution peut être rétroactive (jamais à venir).
