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

Voir la section ajoutée par US-583 ci-dessous.

## Conséquences

- Positives : une compétence échue ne qualifie plus en silence; la planification voit venir les renouvellements;
  la règle reste celle de l'établissement, et le blocage se lève par la dérogation tracée.
- Négatives : la composition des routes (`PlanifierLesRoutes`) lit encore toutes les compétences reconnues, échues
  comprises, pour proposer des intervenants : la vérification à l'assignation reste le garde-fou.
