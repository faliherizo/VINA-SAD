# ADR-0033 — Horaires, disponibilités et absences des intervenants : horaire type daté sans rétroactivité, exceptions, absences, disponibilité effective offerte par un port

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **5.1** (lot E1, story US-425); fondation de **5.3** (conflits et indisponibilités, lot E2) et de 5.5, 6.1, 6.5 (remplacements, routes)
- **Questions liées** : QR-06 (accès par territoire); approbation des absences et règles de convention collective (non demandées par le Devis, à confirmer avec l'organisme)

## Contexte et problème

Le Devis exige que « la SOLUTION gère les horaires, disponibilités, absences, pauses, quarts de travail,
secteurs et ports d'attache des intervenants » (5.1, preuve : démonstration). Le lot E2 détectera « les
conflits d'horaire, indisponibilités et chevauchements » (5.3) : il lui faut une **disponibilité
effective** calculée, non une simple liste d'absences.

L'existant : territoires, unités administratives et équipes; port d'attache d'un intervenant
(`PortDAttache`, ADR-0024, Liquibase 071); calendrier de chaque établissement — son fuseau est un
paramètre (DYN-05, `CalendrierDesEtablissements`); portée d'équipe (ADR-0007); référentiels (ADR-0004).
Aucun horaire d'intervenant. L'« horaire des rappels » concerne les rappels aux usagers.

## Facteurs de décision

- **Sans rétroactivité** : ce qui a été planifié sur un horaire doit rester explicable par lui.
- **Fuseau de l'établissement** et changements d'heure : un quart de nuit dure 9 h ou 7 h deux nuits
  par an; une absence d'une journée dure 23 ou 25 h.
- Quart qui **chevauche minuit**, absence **partielle**, horaire qui **change en cours de période**.
- Listes métier en référentiels (`ListesMetierArchitectureTest`, plafond inchangé), aucune règle de
  convention collective inventée.
- Une lecture réutilisable par E2 et E3, sans permission propre, cloisonnée à l'établissement.
- Domaine pur : horloge, fuseau et identifiants injectés; calcul déterministe.

## Options envisagées

### A. Horaire type

1. **Versions datées en ajout seul : chaque version porte ses quarts par jour de la semaine (heures
   locales), leurs pauses et les secteurs desservis; date d'effet ≥ aujourd'hui; à même date, le plus
   grand numéro l'emporte** (retenue).
2. Un horaire unique modifiable en place.
3. Des plages datées (une ligne par jour travaillé, générées à l'avance).

### B. Représentation du temps

1. **Saisie et affichage en heures locales; calcul en instants au fuseau de l'établissement; un quart
   appartient au jour où il commence, une fin ≤ début le termine le lendemain** (retenue).
2. Tout en heures locales (`LocalDateTime`), sans fuseau.
3. Tout en UTC, saisie comprise.

### C. Absences et exceptions

1. **Deux objets distincts : l'exception remplace les quarts d'un jour (autres heures, ou aucune);
   l'absence retire une période en instants, typée par le référentiel `type-d-absence`. L'une et
   l'autre s'annulent une fois, avec un motif, sans s'effacer** (retenue).
2. Une seule notion d'« indisponibilité » générique.
3. Une absence soumise à un circuit d'approbation.

### D. Secteurs

1. **Les territoires de l'établissement (ADR-0024), choisis par version d'horaire** (retenue).
2. Un nouveau référentiel « secteur ».

### E. Lecture offerte à E2

1. **Port de domaine `DisponibilitesDesIntervenants` (jours civils ou période en instants) rendant une
   `DisponibiliteEffective` : prévu, disponible, absences; `couvre`, `manquesSur`, `absencesSur`**
   (retenue).
2. Une adresse REST que E2 appellerait.
3. Laisser E2 relire les tables.

## Décision

**Module `horaires`** (requiert `organisation`), contexte `horaire`. Tables (Liquibase **080**, PostgreSQL
et H2, `COMMENT ON` partout, chacune portant l'établissement) : `horaire_type` (version, date d'effet,
auteur), `horaire_type_quart` (jour ISO, début, fin), `horaire_type_pause`, `horaire_type_secteur`
(code de territoire), `horaire_exception` (jour, motif, annulation), `horaire_exception_plage`,
`absence_intervenant` (type, début et fin en UTC, motif facultatif, déclarant, annulation). Sur
PostgreSQL, `horaire_en_ajout_seul()` refuse toute modification ou suppression des versions, quarts,
pauses, secteurs et plages d'exception; `annulation_inscrite_une_fois()` n'admet sur une exception ou
une absence que l'inscription unique de son annulation. Seule la destruction de fin de contrat efface
(aucune ligne ne nomme un usager : la destruction ciblée d'un usager ne les touche pas); l'export complet
les emporte.

**A1 / B1.** `HoraireType` (version ≥ 1, `etablir` refuse une date d'effet antérieure au jour de
l'établissement), `Quart(jour, PlageDuJour)`, `PlageDuJour(début, fin, pauses)` — pauses strictement à
l'intérieur, sans chevauchement; deux quarts d'une semaine ne se chevauchent pas, y compris le quart du
dimanche soir sur le lundi. `PlageDuJour.travailLe(date, fuseau)` convertit chaque heure locale en
instant (heure sautée reportée d'une heure; une part qui ne finit plus après son début disparaît).

**C1.** `ExceptionDHoraire` (jour ≥ aujourd'hui, motif obligatoire, une seule active par jour);
`Absence` (période `Intervalle` en instants, déclarable après coup — elle constate un fait; deux absences
actives d'un même intervenant ne se chevauchent pas). Types d'absence : référentiel `type-d-absence`,
semences génériques **Vacances, Maladie, Formation, Autre**; le code n'en lit aucun : toute absence active
retire son temps. **Aucune approbation** : le Devis ne la demande pas; l'absence compte dès sa
déclaration (décision à valider).

**Calcul** (`CalculDeDisponibilite`, fonction pure) : pour chaque jour de la fenêtre et la veille, les
plages qui y commencent — celles de l'exception active, sinon les quarts de la version en vigueur ce
jour-là —, converties au fuseau, pauses retirées, fusionnées; puis les absences actives retirées; le tout
rogné à la fenêtre [premier jour 0 h, lendemain du dernier jour 0 h). Fuseau : celui de l'établissement,
lu par le calendrier injecté.

**E1.** `DisponibilitesDesIntervenants` (domaine) : `de(contexte, intervenant, du, au)`, `de(contexte,
intervenants, du, au)` (trois lectures quel que soit le nombre d'intervenants), `sur(contexte,
intervenant, Intervalle)`; fenêtre bornée à 92 jours. Implémentation `CalculerLesDisponibilites`
(application), exposée comme bean de ce type. **Aucune permission vérifiée** : le cas d'utilisation
appelant (E2, E3) a déjà décidé de ce que la personne peut faire; la garde du module `horaires`
s'applique (E2 devra déclarer requérir ce module).

**Accès** (refus par défaut; portée d'équipe : l'intervenant visé doit être membre d'une équipe active
dont on est membre) : `horaires.mon-horaire.consulter` et `horaires.absences.declarer` (intervenant,
pilotage, inscription — chacun pour soi); `horaires.equipe.consulter` et `horaires.horaires.gerer`
(pilotage). Un intervenant inconnu de l'organisation (ni membre d'une équipe active, ni attaché à une
unité) est introuvable. Actes journalisés : `FIXER_UN_HORAIRE`, `PREVOIR_UNE_EXCEPTION_D_HORAIRE`,
`ANNULER_UNE_EXCEPTION_D_HORAIRE`, `DECLARER_UNE_ABSENCE`, `ANNULER_UNE_ABSENCE` (non cliniques).

**Adresses** : `GET /api/horaires/mon-horaire`, `POST /api/horaires/mon-horaire/absences`,
`GET /api/horaires/intervenants`, `GET /api/horaires/intervenants/{intervenant}`,
`POST /api/horaires/intervenants/{intervenant}/versions`, `…/exceptions`, `…/absences`,
`POST /api/horaires/exceptions/{id}/annulation`, `POST /api/horaires/absences/{id}/annulation`,
`GET /api/horaires/equipes`, `GET /api/horaires/equipes/{equipe}/semaine`. Écrans : `/mon-horaire`,
`/disponibilites-de-l-equipe` (une liste par jour, lisible à 390 px), `/horaires`. Les vues portent
les heures locales déjà mises en forme et un statut de jour écrit (« Disponible », « Disponible en
partie », « Absent », « Aucun quart prévu »).

## Conséquences

- Positives : 5.1 démontrable — horaires, quarts, pauses, absences, disponibilités, secteurs (territoires)
  et ports d'attache (lot A1) —, éprouvé sur PostgreSQL (ajout seul, journal, cloisonnement) et de bout
  en bout. E2 reçoit une disponibilité calculée et testée (changement d'heure, minuit, absence partielle,
  horaire qui change en cours de semaine) sans rien relire lui-même.
- Négatives : une exception remplace les quarts *qui commencent* ce jour-là, non le quart de nuit de la
  veille qui y déborde (règle simple, documentée à l'écran d'aide). Une pause d'exception se saisit en
  deux plages. Une seule pause par quart à l'écran (le modèle en admet plusieurs). Pas d'import depuis
  un système de paie ou d'horaires (aucune interface identifiée). Pas d'approbation des absences ni de
  solde de congés. La vue d'équipe montre le type d'absence (« Maladie ») au pilotage : à confirmer au
  regard de la vie privée des employés.
- Option A2 écartée : réécrire l'horaire en place rend inexplicable ce qui a été planifié dessus. Option
  A3 écartée : des milliers de lignes générées à l'avance, à régénérer à chaque changement.
- Option B2 écartée : faux deux nuits par an (9 h ou 7 h). Option B3 écartée : saisir en UTC est une
  source d'erreurs pour l'utilisateur.
- Option C2 écartée : un échange de quart n'est pas une absence; les confondre fausserait les absences
  par type. Option C3 écartée : non demandée par le Devis; aucune règle de l'organisme connue.
- Option D2 écartée : un second découpage du territoire, à tenir en parallèle de celui des usagers et des
  charges de cas.
- Option E2 écartée : un appel réseau interne pour une lecture de domaine. Option E3 écartée : chaque lot
  recoderait le calcul des fuseaux.
