# ADR-0072 — Signaler aux responsables les anomalies de planification

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **6.7** (détecter les interventions impossibles à planifier, demeurées non assignées ou avec
  chevauchement impossible, et les signaler aux responsables)
- **Story** : US-428 (lot H, partie H5)
- **S'appuie sur** : ADR-0040 (assignations et contrôles, critère 5.3), ADR-0062 (plans de routes)
- **Migration** : aucune

## Contexte et problème

Les interventions qu'aucune route n'accueillait étaient listées dans le plan (ADR-0062), et un chevauchement était
contrôlé à l'assignation (5.3) — mais un chevauchement accepté comme avertissement, ou une intervention restée sans
intervenant hors de toute route, n'étaient signalés nulle part. Le critère 6.7 demande qu'ils le soient aux responsables.

## Options considérées

1. **Relever, à la demande des responsables, les anomalies d'une équipe sur une période** (non assignée, impossible
   à placer avec la raison du dernier plan, chevauchement d'un même intervenant), par un calcul pur (retenue).
2. Les enregistrer comme alertes au fil des écritures : écartée — une alerte se périme dès que l'agenda change; un
   relevé calculé dit toujours l'état présent.
3. Une notification poussée (courriel, mobile) : reportée — le canal et son contenu sans renseignement de santé restent
   à décider avec l'organisme (même question qu'à ADR-0069).

## Décision

Option 1.

- **Domaine** : `D/planification/AnomaliesDePlanification.detecter` — parmi les occurrences prévues (ni annulées ni
  suspendues), celles sans intervenant, et pour chaque intervenant, chaque occurrence qui chevauche une précédente
  (dite une fois, avec l'autre occurrence).
- **Application** : `SignalerLesAnomaliesDePlanification` — permission de planifier l'équipe; période d'au plus 31
  jours, sept jours à compter d'aujourd'hui par défaut; une non-assignée que le dernier plan de routes du jour n'a pas
  pu placer devient « impossible à placer » avec la raison du plan.
- **Infrastructure** : `GET /api/planification/equipes/{equipe}/anomalies?du=&au=`; section « Anomalies de
  planification » de l'écran des routes.

## Conséquences

- Positives : ce qui menace la journée se voit d'un coup d'œil, avec sa cause (`AnomaliesDePlanificationTest`,
  `RoutesApplicationTest` › anomalies, BDD US-428, Karma, e2e `routes.spec.ts`).
- Négatives : le responsable doit relever; rien n'est poussé hors de l'application.

## Décisions à faire valider

1. Le canal d'une notification poussée au répartiteur, et son déclencheur.
