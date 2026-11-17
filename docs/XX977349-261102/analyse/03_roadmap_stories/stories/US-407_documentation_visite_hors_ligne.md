# US-407 — Documenter une visite hors ligne et synchroniser sans perte

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-terrain` (dépend de `formulaires`, `sad-notes`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-406, US-207, US-408 |
| ADR | ADR-0012, ADR-0010 |
| Maquette | SAD-06 — Application intervenant (écran Visite) |
| Écarts couverts | G-34, G-35 (partiel) |

> **À confirmer par le Devis**
> - H1 : la documentation de visite (note évolutive, statistiques, signes vitaux) se fait au domicile.
> - H2 : la signature peut être apposée hors ligne et horodatée par l'appareil, puis confirmée à la synchronisation.

## 1. Récit

**En tant qu'** intervenant à domicile,
**je veux** marquer l'arrivée, documenter la visite et la terminer, même sans réseau,
**afin que** rien de ce que j'ai saisi ne soit perdu ni attribué au mauvais moment.

## 2. Analyse

**État actuel.** `application/intervention/DocumenterUneIntervention.java` (gitnexus `impact` : 4 symboles,
LOW) documente une intervention en ligne via `domain/intervention/NoteIntervention.java` (impact
**10 symboles, 3 directs, 3 flux, 4 modules, HIGH**). `gitnexus query "note intervention documenter"`
→ flux `Rectifier → Etablissement`, test `DocumenterUneInterventionTest`, parcours HTTP
`ParcoursHttpCompletTest`. Le patron de file hors connexion (`telesoin-mobile/src/services/file-envoi.ts`)
conserve l'heure réelle et purge à l'accusé.

**Écart.** Saisie hors ligne de formulaires versionnés; opérations idempotentes; résolution de conflits;
la note n'est pas créée dans `NoteIntervention` (HIGH) mais dans le nouveau module `sad-notes` (US-408).

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-407-1 | Chaque action hors ligne est une **opération** (arrivée, départ, réponses, signature, statistiques) portant un identifiant unique généré sur l'appareil, l'heure réelle, la version de la visite lue. |
| RG-407-2 | Le serveur applique les opérations de façon **idempotente** (identifiant d'opération), dans l'ordre de l'appareil. |
| RG-407-3 | Conflit : si la visite a changé côté serveur (version supérieure) sur un champ que l'opération modifie, l'opération est mise en **quarantaine** et une tâche de résolution est créée; rien n'est écrasé silencieusement. |
| RG-407-4 | Les heures d'arrivée/départ hors ligne sont conservées; un écart d'horloge appareil > `terrain.ecart-horloge-max-min` est signalé dans la note. |
| RG-407-5 | Le formulaire utilisé est celui de la version embarquée; une version publiée entre-temps n'invalide pas la saisie. |
| RG-407-6 | La visite terminée passe à un état dont l'attribut `compte_comme_realisee` est vrai; une visite non réalisée exige un motif (`motif-visite-non-realisee`). |
| RG-407-7 | Une file non vidée depuis `terrain.alerte-file-heures` déclenche un avertissement visible à l'intervenant. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `operation_terrain` (id appareil, compte_id, visite_id, type, charge jsonb, realisee_a, recue_a, statut, motif_quarantaine), `presence_visite` (arrivee_a, depart_a, source) |
| Référentiels | `motif-visite-non-realisee` (attr. `imputable_usager`), `etat-visite` (US-405), `statut-operation-terrain` est un état **du moteur de synchronisation** (capacité, reste en code) |
| Paramètres | `terrain.ecart-horloge-max-min` (1..60, défaut 5), `terrain.alerte-file-heures` (1..48, défaut 8) |
| Permissions | `visite.documenter`, `visite.resoudre-conflit` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/terrain/operations` (lot) | `visite.documenter` | `sad-terrain` | `OperationDejaAppliquee` (200, idempotent), `ConflitDeVersion` (quarantaine), `ModuleInactif` |
| GET | `/api/terrain/operations/quarantaine` | `visite.resoudre-conflit` | `sad-terrain` | `HorsPortee` |
| POST | `/api/terrain/operations/{id}/resolution` | `visite.resoudre-conflit` | `sad-terrain` | `ResolutionInvalide` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant | Événement début | Arrive chez l'usager | SAD-06 | — | — | 2 |
| 2 | Intervenant | Tâche utilisateur | Touche « Je suis arrivé(e) » | SAD-06 | opération arrivée | `visite.documenter` | 3 |
| 3 | Intervenant | Tâche utilisateur | Remplit la note et les statistiques (formulaire embarqué) | SAD-06 | opérations réponses | `visite.documenter` | 4 |
| 4 | Intervenant | Tâche utilisateur | Signe et termine (ou déclare non réalisée + motif) | SAD-06 | opérations | `visite.documenter` | 5 |
| 5 | Application | Passerelle basée sur événement | Réseau revenu | — | — | — | 6 |
| 6 | Application | Tâche service | Envoie la file par lots | — | `operation_terrain` | — | 7 |
| 7 | Serveur | Passerelle XOR | Conflit ? | — | — | — | 8 / 9 |
| 8 | Coordonnateur | Tâche utilisateur | Résout la quarantaine | Console | résolution | `visite.resoudre-conflit` | 9 |
| 9 | Serveur | Tâche service | Applique, journalise, accuse réception; l'appareil purge | — | — | — | 10 |
| 10 | Système | Événement fin | Visite documentée | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Aucune perte hors ligne
  Étant donné l'appareil hors ligne
  Quand je documente et termine 3 visites puis retrouve le réseau
  Alors les 3 visites sont réalisées côté serveur avec les heures saisies hors ligne

Scénario: Idempotence
  Quand le même lot d'opérations est envoyé deux fois
  Alors il n'est appliqué qu'une fois

Scénario: Conflit
  Étant donné que la coordonnatrice a annulé la visite pendant que j'étais hors ligne
  Quand mes opérations arrivent
  Alors elles sont mises en quarantaine et une tâche de résolution est créée
  Et je vois « 1 saisie à vérifier par votre coordonnatrice »

Scénario: Accessibilité terrain
  Alors les boutons Arrivée / Terminer mesurent au moins 44 × 44 px et sont annoncés par le lecteur d'écran avec l'état de la file
```

## 8. Tests

- Domaine serveur 100 % : application ordonnée, idempotence, détection de conflit par version.
- Tests de propriété : toute permutation d'envois dupliqués converge vers le même état.
- Intégration Testcontainers : lots concurrents de deux appareils.
- Mobile : mode avion, redémarrage de l'application en cours de file (la file survit), purge après accusé.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "note intervention documenter"` | Flux `Rectifier → Etablissement / Identifiant`; `DocumenterUneInterventionTest`; `ParcoursHttpCompletTest` |
| `gitnexus impact DocumenterUneIntervention --summary-only` | 4 symboles, LOW |
| `gitnexus impact NoteIntervention --summary-only` | 10 symboles, 3 flux, 4 modules, **HIGH** — non modifié par cette story |

## 10. Risques et questions

- Signature hors ligne recevable juridiquement pour l'établissement ?
- Volume de pièces jointes (photos de plaie) hors ligne : limite de stockage et chiffrement.
