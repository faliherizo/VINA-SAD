# ADR-0073 — Modifier une route à la main

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **6.2** (le répartiteur peut modifier une route, verrouiller certaines interventions et relancer
  l'optimisation)
- **Story** : US-429 (lot H, partie H6)
- **S'appuie sur** : ADR-0062 (plans de routes versionnés, verrous)
- **Migration** : Liquibase 115

## Contexte et problème

Le répartiteur pouvait verrouiller une intervention et relancer l'optimisation (ADR-0062), mais pas changer lui-même
l'ordre d'une route ni y amener une visite : le critère 6.2 demande qu'il puisse **modifier une route**.

## Options considérées

1. **Modifier l'ordre d'une route et y amener des visites, les heures recalculées sur la même matrice que
   l'optimiseur, la modification refusée si elle viole une fenêtre, un quart ou une compétence** (retenue). À l'écran,
   des boutons « Monter », « Descendre » et une liste « Déplacer vers » — utilisables au clavier et d'un seul pointeur
   (WCAG 2.5.7), là où un glisser-déposer seul ne le serait pas.
2. Accepter toute modification et signaler les violations : écartée — une route qui fait arriver une visite hors de sa
   fenêtre ne peut pas être suivie.
3. Glisser-déposer seul : écarté (WCAG 2.5.7); il pourra s'ajouter par-dessus les boutons.

## Décision

Option 1.

- **Domaine** : `D/route/ModificationDeRoute.modifier` — l'ordre nomme chaque visite une fois et garde celles que la
  route avait (une visite ne la quitte qu'en entrant dans une autre); chaque arrivée au plus tôt, en attendant
  l'ouverture de la fenêtre; refus si une visite arrive après sa fenêtre, si la route finit après le quart, si
  l'intervenant ne tient pas les compétences, ou si une visite n'est plus à placer. La route qui cède une visite se
  recalcule; vidée, elle disparaît; une visite non affectée amenée quitte la liste. Origine `MODIFICATION`.
- **Application** : `PlanifierLesRoutes.modifier` — permission de planifier; dernière version requise; ajoute une
  version « Modification à la main », avec le motif s'il est écrit.
- **Infrastructure** : `POST /api/planification/equipes/{equipe}/routes/modification`; Liquibase 115 (origine admise);
  colonne « Modifier » de l'écran des routes.

## Conséquences

- Positives : le répartiteur garde la main, sans jamais produire une route intenable (`ModificationDeRouteTest`,
  `RoutesApplicationTest` › modification, `RoutesControllerTest`, BDD US-429, Karma et e2e `routes.spec.ts`).
- Négatives : une modification redemande la matrice des déplacements au moteur (bac à sable OSRM ici); le verrou n'est
  pas posé automatiquement sur les visites déplacées — une relance pourrait les rebouger.

## Décisions à faire valider

1. Verrouiller d'office une visite déplacée à la main.
