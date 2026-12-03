# ADR-0185 — Compétences à échéance et règles de travail paramétrables, contrôlées à l'assignation

- **Statut** : Accepté (2026-12-02); **réalisé** par US-582 (compétences à échéance, 2026-12-02) et US-583 (règles de
  travail, 2026-12-02).
- **Date** : 2026-12-02
- **Exigences** : Devis 5.3 (assignation incompatible avec les qualifications, habilitations ou compétences), 5.1
  (horaires, quarts), 4.1 (profil de l'intervenant)
- **Origine** : réponses d'Urgences-santé à l'appel d'offres 26-015-DO — addenda 8, **M-04** (compétences et leurs
  échéances : permis, RCR, PDSB, formations; règle paramétrable; relevé des échéances) et addenda 7, **Q8** et **Q15**,
  addenda 4 (convention, art. 14.06 et 16.02 : repos minimal, heures maximales).
- **S'appuie sur** : ADR-0040 (contrôles à l'assignation, une nature de conflit par contrôle, gravité réglée par
  l'établissement), ADR-0055 (une nature porte sa vérification), ADR-0184 (dérogation tracée), DYN-05 (paramètres
  typés et datés), ADR-0024 (paramètres surchargés par territoire ou unité)
- **Modèle repris** : `effectifs/domaine/Competences` d'Urgences-santé (`~/project/urgences-sante`, AD-09 : échéance
  incluse, états échue / à échoir, horizon de deux mois par défaut) et ses seuils de temps de travail
  (`TempsEffectifs`, AD-01/AD-03) — la **sémantique** seulement; le code est écrit pour Télésoin (occurrences,
  participants, natures de conflit), sans transplantation du modèle de quarts.

## Contexte et problème

Une compétence reconnue à un intervenant (`competence_intervenant`, ADR-0040) n'avait pas de fin : un permis ou une
RCR échus continuaient de qualifier. Et rien ne contrôlait la **charge** d'un intervenant à l'assignation : on pouvait
lui donner quatorze heures dans la journée ou ne lui laisser que six heures de repos entre deux journées, sans que
l'écran le dise.

## Options envisagées

### Compétences

1. **Retirer la compétence à son échéance** (traitement de fond). Écartée : effacer en silence ce qu'on a reconnu;
   l'assignation dirait « manquante » au lieu d'« échue ».
2. **Une date de validité facultative, jugée au jour de l'occurrence, et une nature de conflit propre** (retenue).
3. Tenir l'échue pour manquante (même nature). Écartée : la règle de l'établissement doit pouvoir **signaler** une
   échue (renouvellement en cours) tout en **bloquant** une manquante.

### Règles de travail

1. **Un moteur de règles** (conventions, groupes, primes). Écartée : hors de l'appel d'offres (gestion des
   effectifs), et rien de ce que le SAD contrôle ne l'exige.
2. **Trois seuils numériques, paramètres du module, surchargeables par territoire ou unité** (retenue) : la portée
   « groupe / convention » est celle qui existe déjà (ADR-0024) — l'unité de l'équipe de l'occurrence.
3. Des seuils par intervenant. Écartée : une saisie par personne, sans source; la convention vaut pour un groupe.

## Décision

### Compétences à échéance (US-582)

1. `CompetenceDIntervenant` porte `valideJusquau` (`Optional<LocalDate>`, date **incluse**, au calendrier de
   l'établissement); `estValideLe(jour)`. Reconnue déjà échue, elle est acceptée (elle se signalera). Reconnaître de
   nouveau une compétence la **renouvelle** (nouvelle date). Liquibase **226** : `competence_intervenant.valide_jusqu_au`.
2. À l'assignation, les compétences se jugent **au jour de chaque occurrence** (une série peut franchir l'échéance) :
   la `Situation` sépare les valides des **échues**; nature `COMPETENCE_ECHUE` (paramètre `conflitCompetenceEchue`,
   **avertissement** par défaut = signaler; **blocage** = exiger une dérogation, ADR-0184). Une échue n'est jamais
   « manquante ».
3. **Relevé des échéances** (`EcheancesDesCompetences.releve`, fonction pure) : échues et à échoir dans l'horizon,
   par date; horizon de 1 à 365 jours, paramètre `echeancesDesCompetencesJours` (60 par défaut). Lecture
   `GET /api/planification/competences/echeances?jours=` et `…/echeances/csv` (permission
   `planification.competences.gerer`, portée d'équipe, journalisé comme une consultation des compétences). Écran :
   carte « Échéances des compétences » sous l'agenda d'une équipe; date « Valide jusqu'au » dans l'encart des
   compétences d'un intervenant.

### Règles de travail (US-583)

1. **Seuils** : paramètres entiers du module « planification », en heures, zéro = pas de règle —
   `regleReposMinimalHeures` (0–48), `regleHeuresMaximalesParJour` (0–24), `regleHeuresMaximalesParSemaine` (0–168);
   déclarés **localisables** : l'écran « Paramètres par territoire » les fixe pour un territoire ou une unité dont la
   convention diffère. `ReglesDeTravailDesLieux` les lit au lieu de l'**équipe responsable** de l'occurrence (unité →
   territoire → établissement). Domaine : `ReglesDeTravail` (durées positives ou absentes).
2. **Calcul** (`VerificationDesReglesDeTravail`, fonction pure) : le travail est la somme des occurrences actives de
   l'intervenant et de celles qu'on lui assigne **dans le même geste** (une série compte toute entière), comptées au
   **jour de leur début** au fuseau de l'établissement; semaine du lundi au dimanche; repos entre la dernière fin d'un
   jour précédent et la première période du jour visé, et symétriquement avec le jour suivant (le plus court des deux
   est dit). La lecture des occupations s'étend à la semaine et au jour qui la borde de chaque côté.
3. **Conflit** : nature `REGLE_DE_TRAVAIL` (paramètre `conflitRegleDeTravail`, avertir par défaut — signalé, jamais
   imposé en silence; bloquer = dérogation, ADR-0184). La preuve porte des `EcartALaRegleDeTravail` (règle, limite,
   constaté, jour), dits en clair à l'écran : « 9 h 30 prévues le 2026-11-24, maximum 8 h par jour : dépassement de
   1 h 30 », « repos de 9 h entre deux journées (le …), minimum 12 h : il manque 3 h ». Accepté ou levé, l'écart se
   consigne : Liquibase **227**, `avertissement_accepte.ecarts` (et la nature ajoutée à la contrainte).
4. Aucune nouvelle adresse : les seuils passent par les adresses de paramétrage existantes; l'écran de l'occurrence
   affiche l'écart comme tout conflit.

## Conséquences

- Positives : une compétence échue ne qualifie plus en silence; la planification voit venir les renouvellements;
  la règle reste celle de l'établissement, et le blocage se lève par la dérogation tracée.
- Les règles de travail ne s'appliquent qu'aux occurrences planifiées dans Télésoin : un quart saisi ailleurs (paie,
  autre outil) n'est pas compté. Le remplacement, le transfert de charge et l'application d'un plan de routes passent
  par le même contrôle : l'écart y est signalé de même.
- Négatives : la composition des routes (`PlanifierLesRoutes`) lit encore toutes les compétences reconnues, échues
  comprises, pour proposer des intervenants : la vérification à l'assignation reste le garde-fou.

## Note du 2026-12-02 — la composition des routes applique l'échéance des compétences

L'écart signalé aux conséquences (« la composition des routes lit encore toutes les compétences reconnues, échues
comprises ») est comblé : `PlanifierLesRoutes` lit les compétences par `reconnuesDeChacun` et ne garde, pour chaque
intervenant, que celles valides **au jour routé** (`CompetenceDIntervenant.estValideLe`, date de validité incluse) —
la règle même de l'assignation. Échue, une compétence ne propose plus l'intervenant : la visite qui l'exige reste hors
des routes, avec la raison `AUCUN_INTERVENANT_COMPETENT`. Le contrôle d'assignation demeure le garde-fou d'un plan
appliqué. La lecture `deChacun` (compétences sans date), devenue sans appelant, est retirée du port
`DepotCompetencesDesIntervenants` et de ses adaptateurs. Preuves : `RoutesApplicationTest` › compétences à échéance;
BDD CE-582-R1 à R3 (`competences-echues-aux-routes.feature`).
