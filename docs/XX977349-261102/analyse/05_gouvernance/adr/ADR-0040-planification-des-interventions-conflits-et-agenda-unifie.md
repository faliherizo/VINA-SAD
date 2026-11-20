# ADR-0040 — Planification des interventions : série récurrente bornée et occurrences matérialisées, contrôles d'assignation à gravité configurable, agenda unifié multimode

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **5.2**, **5.3** et **5.8** (lot E2, story US-405); FONC-P05 (matrice 09)
- **S'appuie sur** : ADR-0004 (référentiels), ADR-0007 (permissions et portée d'équipe), ADR-0024 (socle
  organisationnel), ADR-0029 (demandes), ADR-0030 (plans), ADR-0031 (journalisation), ADR-0033 (horaires
  et port `DisponibilitesDesIntervenants`), ADR-0035 (scénarios BDD)

## Contexte et problème

Le Devis exige la planification d'interventions « uniques ou récurrentes avec le service, la durée, la
fenêtre horaire, la priorité, le lieu et les compétences requises » (5.2), la détection des « conflits
d'horaire, indisponibilités et chevauchements » et le signalement d'une « assignation incompatible avec
les qualifications, habilitations, permissions ou compétences configurées » (5.3), et un « même agenda »
pour les visites, appels, téléconsultations, rencontres interprofessionnelles, interventions conjointes et
activités de coordination (5.8).

L'existant : la disponibilité effective des intervenants (ADR-0033), offerte par un port; équipes et
portée d'équipe; demandes et plans de l'usager; référentiels administrables; paramètres de module datés
(DYN-05). Aucune intervention planifiée, aucun agenda.

## Facteurs de décision

- Une série doit rester explicable : ce qui a été assigné, contrôlé et accepté ne se réécrit pas.
- Les contrôles doivent être **déterministes et testables** : fonction pure du domaine, horloge, fuseau et
  identifiants injectés.
- « Avertissement ou blocage selon une règle configurée » : la règle appartient à l'établissement.
- Listes métier en référentiels (modes, priorités, compétences); aucune donnée légale ou clinique inventée.
- L'agenda nomme des usagers et leurs visites : ses lectures sont journalisées (ADR-0031).

## Options envisagées

### A. Récurrence

1. **Règle bornée (sous-ensemble RFC 5545 : quotidienne ou hebdomadaire, intervalle, date de fin ou
   nombre), horizon d'un an et 200 occurrences, occurrences toutes matérialisées à la planification**
   (retenue).
2. Règle RFC 5545 complète, occurrences calculées à la lecture.
3. Règle sans fin, occurrences matérialisées par un traitement de fond sur un horizon glissant.

### B. Contrôles à l'assignation

1. **Fonction pure du domaine (`ControleDeLAssignation`) sur une `Situation` lue une fois pour toutes les
   occurrences visées; gravité de chaque nature lue dans les paramètres du module; décision séparée
   (`trancher`) : blocage → 422, avertissements sans motif → 409, avec motif → consignés** (retenue).
2. Contrôles dans le cas d'utilisation, sans gravité configurable.
3. Contrôles a posteriori (tableau des conflits), sans empêcher l'assignation.

### C. Compétences et permissions de l'intervenant

1. **Compétences : référentiel `competence` administrable, reconnues à un intervenant par le pilotage
   (`competence_intervenant`); permission : `planification.interventions.realiser` résolue sur les rôles
   connus du compte (compte local, rôles personnalisés attribués)** (retenue).
2. Compétences déclarées par l'intervenant dans son profil.
3. Déduire la compétence de la profession.

### D. Module

1. **Nouveau module `planification`** (requiert `organisation`, `horaires`, `usager`) (retenue).
2. Étendre le module `horaires`.

## Décision

**Module `planification`**, contexte `planification`, classé « contexte de santé » à la journalisation :
toute méthode publique d'un cas d'utilisation porte `@Journalise`. Option D2 écartée : les horaires ne
nomment aucun usager et ne sont pas journalisés en lecture; un établissement peut tenir les horaires sans
planifier dans la plateforme; les référentiels et permissions sont distincts.

**A1.** `InterventionPlanifiee` (équipe responsable, usager facultatif — rencontre ou coordination —,
`Caracteristiques` : service `service-offert`, mode `mode-d-intervention`, priorité
`priorite-d-intervention`, lieu, durée ≥ 5 min tenant dans la `FenetreHoraire` du même jour, compétences
requises; premier jour ≥ aujourd'hui au calendrier de l'établissement; `RegleDeRecurrence` facultative;
rattachement facultatif à une demande ou à un plan **de son usager**). Ce rattachement se vérifie par un port de lecture étroit, `RattachementsDeLUsager` (adaptateur JDBC : la demande ou le plan existe dans l'établissement et nomme cet usager) : la planification ne lit ni demande ni plan, et les modules `demandes` et `dossier-sante` restent facultatifs. La série est figée; chaque
`OccurrenceDIntervention` est prévue au début de la fenêtre, au fuseau de l'établissement (9 h reste 9 h
au changement d'heure), et se **déplace** (jamais dans le passé) ou s'**annule** une fois avec motif, sans
toucher aux autres. Un jour hors des jours choisis d'une règle hebdomadaire n'est pas une occurrence.

**B1.** Natures : `CHEVAUCHEMENT` (autre occurrence active du même intervenant), `INDISPONIBILITE` (la
période n'est pas couverte par sa disponibilité effective — horaire, pause, exception, absence — lue par
tranches de 90 jours sur le port d'ADR-0033), `COMPETENCE_MANQUANTE`, `PERMISSION_MANQUANTE`. Paramètres
`conflitChevauchement`, `conflitIndisponibilite`, `conflitCompetence`, `conflitPermission`
(AVERTISSEMENT ou BLOCAGE); défauts : avertir, avertir, **bloquer**, avertir. Une assignation porte sur une
occurrence ou sur elle et les suivantes de la série; rien n'est écrit tant que tous les placements ne sont
pas décidés. Chaque participant garde le motif et les avertissements qu'il a levés. Déplacer une occurrence
recontrôle ses participants sous la même règle.

**C1.** Option C2 écartée : le profil ne décide d'aucun accès (ADR-0007), une compétence qu'on se donne
ne lève pas un conflit. Option C3 écartée : aucune règle de l'organisme ne lie profession et compétence.
Semences génériques de démonstration : `PERMIS_DE_CONDUIRE`, `INTERVENTION_EN_ANGLAIS` (ni cliniques ni
réglementaires) — la liste réelle (habilitations, actes réservés) est celle de l'organisme. Les rôles d'un
compte **fédéré** n'arrivent qu'avec son jeton : sa permission est réputée absente, d'où l'avertissement
par défaut pour cette nature (décision à valider).

**Agenda (5.8).** Jour ou semaine (lundi à dimanche); son agenda (`planification.agenda.consulter`), celui
d'un intervenant ou d'une équipe (`planification.equipe.consulter`, portée d'équipe). L'agenda d'équipe
montre les interventions de l'équipe, assignées ou non, et celles où participe un de ses membres. Modes :
référentiel `mode-d-intervention`, semences VISITE_A_DOMICILE, APPEL, TELECONSULTATION,
RENCONTRE_INTERPROFESSIONNELLE, INTERVENTION_CONJOINTE, COORDINATION (génériques, à valider); priorité
ordonnée par l'attribut `rang`.

**Tables** (Liquibase **086**, PostgreSQL et H2, `COMMENT ON` partout, chacune portant l'établissement et,
s'il y a lieu, l'usager) : `intervention_planifiee`, `intervention_competence_requise`,
`occurrence_intervention`, `participant_occurrence`, `avertissement_accepte`, `competence_intervenant`.
Sur PostgreSQL, `planification_en_ajout_seul()` refuse modification et suppression de l'intervention, de
ses compétences requises, des participants et des avertissements acceptés, sauf destruction de fin de
contrat ou destruction ciblée de l'usager. Export complet et destructions couverts sans classement
particulier.

**Accès** (refus par défaut) : `planification.agenda.consulter` et `planification.interventions.realiser`
(intervenant, pilotage); `planification.equipe.consulter`, `planification.interventions.planifier`,
`planification.competences.gerer` (pilotage). Actes journalisés : `PLANIFIER_UNE_INTERVENTION`,
`ASSIGNER_UNE_INTERVENTION`, `DEPLACER_UNE_OCCURRENCE`, `ANNULER_UNE_OCCURRENCE`, `CONSULTER_L_AGENDA`,
`CONSULTER_LES_COMPETENCES`, `GERER_LES_COMPETENCES`.

**Adresses** : `GET /api/planification/agenda`, `GET /api/planification/equipes`,
`GET /api/planification/equipes/{equipe}/agenda`, `POST /api/planification/interventions`,
`POST /api/planification/occurrences/{id}/assignation` (200, 409, 422), `…/deplacement`, `…/annulation`,
`GET|POST /api/planification/intervenants/{intervenant}/competences`,
`DELETE /api/planification/intervenants/{intervenant}/competences/{competence}`. Écran : `/agenda`.

## Conséquences

- Positives : 5.2, 5.3 et 5.8 démontrables, éprouvés du domaine (100 %) au point d'entrée sur PostgreSQL
  (BDD US-405) et à l'écran (axe-core dans chaque état, quatre largeurs). La disponibilité du lot E1 sert
  telle quelle; la règle des conflits se règle sans livraison.
- Négatives : récurrences mensuelles et annuelles non offertes; une série ne se modifie pas — on annule ses
  occurrences et on en planifie une autre; un participant ne se retire pas (l'assignation est une trace :
  annuler l'occurrence et la replanifier); le lieu n'est pas géocodé (lot H); une occurrence n'est pas
  encore reliée à l'intervention réalisée (lot des services rendus); permission des comptes fédérés
  inconnue hors connexion.
- Option A2 écartée : des conflits calculés à la lecture ne laissent aucune trace de ce qui a été accepté.
  Option A3 écartée : un traitement de fond de plus, et des assignations sur des horaires non encore fixés.
- Option B2 écartée : le Devis exige la règle configurée. Option B3 écartée : signaler après coup ne
  satisfait pas « signale une assignation incompatible ».

## Décisions à faire valider

1. Gravités par défaut (compétence bloquante, les trois autres avertissements).
2. Semences de modes, de priorités et de compétences.
3. Permission réputée absente pour un compte fédéré (avertissement).
4. Horizon d'un an et 200 occurrences par série.
