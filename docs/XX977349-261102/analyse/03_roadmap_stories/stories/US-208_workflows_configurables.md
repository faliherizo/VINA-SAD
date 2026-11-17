# US-208 — Configurer des cycles de vie (workflows) versionnés

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `workflow` |
| Force | MANDAT (DYN-08) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-202 |
| ADR | ADR-0011 |
| Maquette | TA-07 (éditeur de cycle de vie) |
| Écarts couverts | G-22 (et `EtatSuivi`, `EtatTache`, `EtatAlerte`, `EtatAppareil`) |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux définir les états d'un objet (demande, épisode,
visite, tâche…), les transitions permises, qui peut les déclencher, avec quels motifs et quelles
échéances, afin que les processus suivent nos règles sans modifier le logiciel.

## 2. Analyse

- **Existant** : cycles de vie codés — `domain/suivi/TransitionSuivi.java` + `EtatSuivi` (15 fichiers
  API), `domain/tache/EtatTache.java`, `domain/alerte/EtatAlerte.java`, `domain/parc/EtatAppareil.java`.
  Impact gitnexus `TransitionSuivi` : 15 symboles, 6 directs, **10 flux — CRITICAL**.
- **Manque** : machine à états déclarative interne (ADR-0011) : `workflow_definition`,
  `workflow_instance`, `workflow_transition` (06 §6.7); **états = valeurs de référentiel** du type
  déclaré par le module (`etat-demande-sad`, `etat-episode`, `etat-visite`, `etat-tache`…) portant
  `est_initial`, `est_terminal`, `est_actif` et attributs propres; gardes déclaratives; minuteries
  (échéances); événements de domaine `TransitionEffectuee` consommés par notifications (US-209) et
  indicateurs.

## 3. Règles métier

- **RG-208-1** Une définition publiée est immuable; une instance garde la version avec laquelle elle a démarré (migration explicite d'instances proposée, jamais implicite).
- **RG-208-2** Exactement un état `est_initial`; au moins un `est_terminal`; tout état atteignable depuis l'initial (`DefinitionIncoherente`).
- **RG-208-3** Une transition déclare la permission requise, les motifs autorisés (type de référentiel), une garde déclarative optionnelle (ex. « formulaire X signé »), et les actions de sortie (événements).
- **RG-208-4** Transition non déclarée ou garde fausse → `TransitionInterdite` avec motif lisible.
- **RG-208-5** Minuterie : échéance calculée depuis un paramètre (US-205) ou un attribut de référentiel (ex. `priorite.delai_cible`); dépassement → événement `EcheanceDepassee`.
- **RG-208-6** Le code métier ne connaît que les attributs sémantiques des états (`est_terminal`, `compte_dans_liste_attente`), jamais leurs codes.
- **RG-208-7** Chaque transition est tracée (de, vers, par, à, motif) et auditée.

## 4. Données

`workflow_definition`, `workflow_instance`, `workflow_transition` (06 §6.7).
Types de référentiels d'états déclarés par chaque module (schéma minimal : `est_initial`, `est_terminal`, `est_actif` bool + attributs du module), motifs (`motif-transition-<objet>`, attribut `exige_commentaire`).
Permissions : `workflow.concevoir`, `workflow.publier`; les permissions de transition sont déclarées par les modules (ex. `demande.accepter`).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET / POST | `/api/admin/workflows` | `workflow.concevoir` | workflow | `DefinitionIncoherente` |
| PUT | `/api/admin/workflows/{id}` | idem | workflow | `VersionPubliee`, `ConflitDeVersion` |
| POST | `/api/admin/workflows/{id}/publication` | `workflow.publier` | workflow | `DefinitionIncoherente` |
| GET | `/api/workflows/instances/{id}/transitions-possibles` | lecture de l'objet | workflow | — |
| POST | `/api/workflows/instances/{id}/transitions` | permission de la transition | module de l'objet | `TransitionInterdite`, `MotifRequis`, `ConflitDeVersion` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Choisir l'objet (ex. demande SAD) | TA-07 | lit définitions | `workflow.concevoir` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Choisir les états (valeurs du référentiel) | TA-07 | lit référentiel d'états | idem | 3 |
| 3 | Admin tenant | Tâche utilisateur | Déclarer transitions, permissions, motifs, gardes, échéances | TA-07 | — | idem | 4 |
| 4 | Système | Tâche service | Vérifier cohérence (initial, terminal, atteignabilité) | — | — | — | 5 |
| 5 | Publieur | Tâche utilisateur | Publier la version | TA-07 | écrit définition | `workflow.publier` | 6 |
| 6 | Intervenant | Tâche utilisateur | Déclencher une transition sur un objet | Écran métier | écrit transition | permission de transition | 7 |
| 7 | Système | Événement minuterie | Échéance atteinte → `EcheanceDepassee` | — | lit instance | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Ajouter un état "En attente d'information"
  Quand j'ajoute la valeur au référentiel etat-demande-sad, la transition "Reçue → En attente d'information" puis publie v2
  Alors les nouvelles demandes peuvent y passer et les demandes v1 conservent leur cycle

Scénario: Définition incohérente
  Quand je publie un cycle dont un état terminal n'est pas atteignable
  Alors "DefinitionIncoherente" nomme l'état

Scénario: Permission de transition
  Quand un agent sans "demande.accepter" tente d'accepter une demande
  Alors la réponse est 403 et aucune transition n'est enregistrée

Scénario: Migration des états du suivi
  Alors les épisodes de suivi existants sont repris dans le cycle "cycle-suivi" v1 avec leurs états actuels

Scénario: Accessibilité TA-07
  Alors l'éditeur offre une vue tableau des transitions équivalente au diagramme (le diagramme seul ne suffit pas), aucune violation axe-core, 4 largeurs sans chevauchement
```

## 8. Tests

- Unitaires : machine à états, vérificateur de cohérence, gardes, minuteries (horloge injectée) — 100 %; PIT ≥ 90 %.
- Intégration Testcontainers : transition concurrente (verrou optimiste), migration de `EtatSuivi`.
- Contrat : `DepotWorkflows` JPA + double. E2E TA-07 + une transition métier.

## 9. Impact gitnexus

```bash
gitnexus impact TransitionSuivi -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/suivi/TransitionSuivi.java   # 15 symboles, 10 flux — CRITICAL
gitnexus query "état de la tâche"
gitnexus detect-changes
```

Migrer `EtatSuivi` en dernier, derrière un adaptateur qui traduit les attributs sémantiques vers l'API actuelle.

## 10. Risques et questions ouvertes

- Un moteur BPMN embarqué (Flowable) a été écarté (ADR-0011) : à réévaluer si le Devis exige des processus inter-organisations longs.
- ADR requis : ADR-0011.
