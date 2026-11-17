# US-405 — Planifier et affecter les visites (agenda, récurrence, conflits)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-planification` (dépend de `usager`, `organisation`, `sad-plan` facultatif) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-206 (organisation datée), US-205 (paramètres), US-404 |
| ADR | ADR-0004 |
| Maquette | SAD-05 — Agenda d'équipe |
| Écarts couverts | G-33 |

> **À confirmer par le Devis**
> - H1 : planification manuelle assistée (détection de conflits) — l'optimisation automatique de tournées n'est pas supposée.
> - H2 : contraintes à respecter : territoires, compétences, disponibilités, temps de déplacement.
> - H3 : source des horaires de travail (logiciel RH / horaires de l'établissement ?).

## 1. Récit

**En tant que** coordonnateur ou assistant(e) au supérieur immédiat,
**je veux** planifier les visites d'un épisode, les affecter à un intervenant disponible et compétent, et les replanifier,
**afin que** chaque usager reçoive les services prévus à son plan.

## 2. Analyse

**État actuel.** Seule existe la planification de **mesures attendues** de télésurveillance :
`domain/mesure/PlanificationMesure.java` et `MesureAttendue.java` (`gitnexus query "planification mesure
attendue"`; `impact PlanificationMesure` : 3 symboles, LOW). Rien pour les agendas d'intervenants.
L'organisation (`domain/organisation/Equipe`, `Territoire`, `PointDeService`) est à plat (G-24).

**Réutilisation.** Logique de récurrence et d'occurrences de `PlanificationMesure` comme référence de
conception (pas de couplage). **Écart.** Agrégats `Visite`, `AffectationVisite`, `DisponibiliteIntervenant`.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-405-1 | Une visite porte : épisode, type d'intervention (référentiel `type-intervention`, remplace l'énumération `TypeIntervention`), début prévu, durée, lieu, état. |
| RG-405-2 | La durée par défaut vient de l'attribut `duree_defaut_min` du type, sinon du paramètre `visite.duree-defaut`. |
| RG-405-3 | Récurrence : règle RFC 5545 (RRULE) limitée par `visite.horizon-recurrence-jours`; chaque occurrence est une visite modifiable individuellement. |
| RG-405-4 | Conflit = chevauchement d'affectations d'un intervenant, en tenant compte de `visite.battement-deplacement-min`. Le conflit est signalé; le forcer exige `visite.forcer-conflit` et un motif. |
| RG-405-5 | Compétence : un type d'intervention peut exiger des professions (attr. `professions_habilitees`); une affectation hors compétence est refusée. |
| RG-405-6 | Annulation ou report : motif du référentiel `motif-annulation-visite` (attr. `imputable_usager`, `compte_comme_tentative`). |
| RG-405-7 | Fuseau horaire de l'établissement (paramètre `organisation.fuseau`, défaut `America/Toronto`) — affichage et calculs. |
| RG-405-8 | Toute modification incrémente `version` (contrôle optimiste, requis par la synchronisation hors ligne US-406). |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `visite` (MCD), `affectation_visite`, `recurrence_visite`, `disponibilite_intervenant` |
| Référentiels | `type-intervention` (attr. `duree_defaut_min`, `professions_habilitees`, `code_iclsc`, `compte_comme_visite`) · `etat-visite` (attr. `compte_comme_realisee`, `est_terminal`, `est_planifiee`) · `motif-annulation-visite` · `type-lieu-visite` |
| Paramètres | `visite.duree-defaut` (DUREE 5..480 min), `visite.horizon-recurrence-jours` (30..365), `visite.battement-deplacement-min` (0..120), `organisation.fuseau` (FUSEAU) |
| Permissions | `visite.planifier`, `visite.affecter`, `visite.forcer-conflit`, `visite.consulter-agenda` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/sad/agenda?unite=&du=&au=&intervenant=` | `visite.consulter-agenda` | `sad-planification` | `HorsPortee`, `PeriodeTropLongue` |
| POST | `/api/sad/episodes/{id}/visites` | `visite.planifier` | `sad-planification` | `ModuleInactif`, `RecurrenceInvalide` |
| PUT | `/api/sad/visites/{id}` | `visite.planifier` | `sad-planification` | `ConflitDeVersion`, `VisiteTerminee` |
| POST | `/api/sad/visites/{id}/affectation` | `visite.affecter` | `sad-planification` | `ConflitDHoraire`, `CompetenceManquante` |
| POST | `/api/sad/visites/{id}/annulation` | `visite.planifier` | `sad-planification` | `MotifObligatoire` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début | Moyen du plan approuvé ou demande ponctuelle | — | `moyen` | — | 2 |
| 2 | Coordonnateur | Tâche utilisateur | Ouvre l'agenda de l'équipe, filtre territoire | SAD-05 | agenda | `visite.consulter-agenda` | 3 |
| 3 | Coordonnateur | Tâche utilisateur | Crée la visite (type, durée, récurrence) | SAD-05 | `visite` | `visite.planifier` | 4 |
| 4 | Système | Tâche service | Propose les intervenants disponibles et habilités | — | disponibilités | — | 5 |
| 5 | Coordonnateur | Tâche utilisateur | Choisit l'intervenant | SAD-05 | `affectation_visite` | `visite.affecter` | 6 |
| 6 | Système | Passerelle XOR | Conflit ? | — | — | — | 7 / 9 |
| 7 | Coordonnateur | Tâche utilisateur | Modifie ou force avec motif | SAD-05 | motif | `visite.forcer-conflit` | 9 |
| 9 | Système | Tâche d'envoi | Notifie l'intervenant; tournée mise à jour (US-406) | — | notification | — | 10 |
| 10 | Système | Événement fin | Visite planifiée | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Conflit signalé
  Étant donné que Julie a une visite de 9 h à 10 h et un battement de 15 min
  Quand j'affecte à Julie une visite à 10 h 05
  Alors le conflit « Chevauchement avec la visite de 9 h (déplacement compris) » est affiché

Scénario: Compétence manquante
  Étant donné le type « Soins de plaie » habilité aux infirmières
  Quand j'affecte une auxiliaire
  Alors l'affectation est refusée avec CompetenceManquante

Scénario: Récurrence
  Quand je crée une visite hebdomadaire le mardi sur un horizon de 60 jours
  Alors 9 occurrences modifiables individuellement sont créées

Scénario: Accessibilité
  Alors l'agenda offre une vue liste équivalente à la grille, utilisable au clavier et par lecteur d'écran
  Et aucune visite ne chevauche visuellement une autre à 390, 768, 1280 et 1680 px
```

## 8. Tests

- Domaine : chevauchement (bornes, fuseaux, changement d'heure de mars et novembre), récurrence, compétence.
- Intégration : concurrence (deux coordonnateurs affectent la même plage) → un seul gagne, l'autre reçoit `ConflitDeVersion`.
- E2E : agenda grille + liste; axe-core; test de non-chevauchement aux 4 largeurs.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "planification mesure attendue"` | `MesureAttendue`, `PlanificationMesure`, test `InvariantesDeLaMesureTest` |
| `gitnexus impact PlanificationMesure --summary-only` | 3 symboles, 2 directs, 1 flux, LOW — non modifié |
| `gitnexus impact TypeIntervention -f …/intervention/TypeIntervention.java` | Non résolu (énumération, limite de l'index); grep : 5 fichiers API |

## 10. Risques et questions

- Intégration des horaires de travail (logiciel RH de l'établissement) ?
- Calcul des temps de déplacement : service cartographique hébergé au Canada requis (10.23.04).
- L'optimisation de tournées est-elle attendue ? Elle changerait l'effort de manière importante.
