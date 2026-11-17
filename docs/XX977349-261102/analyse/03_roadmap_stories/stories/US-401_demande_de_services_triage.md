# US-401 — Recevoir, trier et prioriser une demande de services

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-demande` (dépend de `usager`, `organisation`, `formulaires`, `workflows`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R3 |
| Dépend de | US-207 (formulaires), US-208 (workflows), US-402 (usager), US-206 (organisation) |
| ADR | ADR-0004, ADR-0006, ADR-0011 |
| Maquette | SAD-01 — File des demandes et fiche de triage |
| Écarts couverts | G-30 |

> **À confirmer par le Devis**
> - H1 : la solution reçoit les demandes de services SAD (référence hospitalière, GMF, usager, proche, partenaire communautaire).
> - H2 : un triage priorise selon un niveau (ex. urgent / prioritaire / régulier) associé à un délai cible.
> - H3 : la demande est rattachée à un programme (usuellement SAPA, DP-DI-TSA, santé physique) — liste propre à chaque établissement.
> - H4 : aucune interface entrante imposée (ex. référence électronique depuis le CH) n'est connue; la saisie manuelle est le scénario de base.

## 1. Récit

**En tant qu'** agent d'accueil ou professionnel au guichet d'accès SAD,
**je veux** enregistrer une demande, en vérifier la complétude, la trier et lui attribuer une priorité,
**afin que** chaque usager soit pris en charge dans le délai cible fixé par mon établissement.

## 2. Analyse

**Besoin.** Point d'entrée de tout épisode SAD : sans demande tracée, aucune liste d'attente ni
indicateur de délai (US-413) n'est possible.

**État actuel (`telesoin`).** `gitnexus query "inscription usager rapprochement"` remonte les flux
`Rapatrier → PossedeUnDes`, `Rapatrier → ParNam` : le seul point d'entrée est l'**inscription au
télésuivi** (`application/suivi/InscrireUsagerAuSuivi.java`, impact gitnexus : 2 symboles, LOW) et le
rapprochement d'usager (`domain/usager/RapprochementUsager.java`, `SourceUsager.java` — énumérations).
Aucune notion de demande, de triage, de priorité ni de liste d'attente.

**Réutilisation.** Rapprochement par NAM (US-402), garde de session/tenant, journal.
**Écart.** Agrégat `DemandeService` à créer; sources, priorités, programmes, motifs de refus et états
deviennent des référentiels de tenant; le cycle de vie est un workflow publié par le tenant.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-401-1 | Une demande porte : usager (existant ou provisoire), source, programme, motif de la demande, demandeur, date de réception. Les champs supplémentaires viennent du formulaire de contexte `demande-sad` publié par le tenant (US-207). |
| RG-401-2 | La priorité est une valeur du référentiel `priorite-demande-sad` portant l'attribut `delai_cible_jours`; l'échéance = réception + délai cible, recalculée si la priorité change (motif obligatoire). |
| RG-401-3 | Le cycle de vie suit le workflow `demande-sad` du tenant; le code ne connaît que les attributs `est_initial`, `est_terminal`, `compte_dans_liste_attente`, `exige_motif`. |
| RG-401-4 | Un refus ou une annulation exige un motif du référentiel `motif-refus-demande`. |
| RG-401-5 | L'acceptation ouvre un `EPISODE_SAD` (une seule fois; idempotent sur l'identifiant de demande). |
| RG-401-6 | Une demande en doublon (même usager, même programme, non terminale) déclenche un avertissement, pas un blocage. |
| RG-401-7 | La portée : un agent ne voit que les demandes des unités organisationnelles couvertes par son attribution de rôle. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `demande_service` (id, tenant_id, usager_id, source_id, programme_id, priorite_id, etat_id, unite_id, recue_a, echeance_a, demandeur jsonb, formulaire_instance_id, workflow_instance_id, version) |
| Référentiels déclarés | `source-demande` (attr. `exige_demandeur_externe`) · `programme-sad` (attr. `code_iclsc`) · `priorite-demande-sad` (attr. `delai_cible_jours`, `rang`) · `motif-refus-demande` · `etat-demande-sad` (attr. `est_initial`, `est_terminal`, `compte_dans_liste_attente`, `exige_motif`) |
| Paramètres | `demande.alerte-echeance-jours` (ENTIER, 0..30, défaut 2) |
| Permissions | `demande.creer`, `demande.consulter`, `demande.trier`, `demande.decider` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/sad/demandes` | `demande.creer` | `sad-demande` | `ModuleInactif`, `PermissionRefusee`, `ValeurReferentielInactive`, `FormulaireInvalide` |
| GET | `/api/sad/demandes?etat=&priorite=&unite=&page=` | `demande.consulter` | `sad-demande` | `HorsPortee` |
| GET | `/api/sad/demandes/{id}` | `demande.consulter` | `sad-demande` | `DemandeIntrouvable`, `HorsPortee` |
| POST | `/api/sad/demandes/{id}/triage` | `demande.trier` | `sad-demande` | `MotifObligatoire`, `ConflitDeVersion` |
| POST | `/api/sad/demandes/{id}/transitions` | `demande.decider` | `sad-demande` | `TransitionNonPermise`, `MotifObligatoire` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Demandeur | Événement début (message) | Transmet une demande (téléphone, formulaire, télécopie) | — | — | — | 2 |
| 2 | Agent d'accueil | Tâche utilisateur | Recherche l'usager, sinon fiche provisoire (US-402) | SAD-02 | `usager` | `usager.rechercher` | 3 |
| 3 | Agent d'accueil | Tâche utilisateur | Saisit la demande (source, programme, formulaire de contexte) | SAD-01 | `demande_service` | `demande.creer` | 4 |
| 4 | Système | Tâche service | Valide le formulaire, détecte un doublon, calcule l'échéance | — | référentiels | — | 5 |
| 5 | Système | Passerelle XOR | Complète ? | — | — | — | 6 / 7 |
| 6 | Agent d'accueil | Tâche utilisateur | Demande un complément au demandeur (état `exige_complement`) | SAD-01 | transition | `demande.trier` | 3 |
| 7 | Professionnel au guichet | Tâche utilisateur | Trie : priorité, unité responsable | SAD-01 | priorité, unité | `demande.trier` | 8 |
| 8 | Professionnel au guichet | Passerelle XOR | Recevable ? | — | — | — | 9 / 10 |
| 9 | Système | Tâche service | Ouvre l'épisode SAD, crée la tâche d'évaluation (US-403) | — | `episode_sad` | — | 11 |
| 10 | Professionnel au guichet | Tâche utilisateur | Refuse avec motif, informe le demandeur | SAD-01 | motif | `demande.decider` | 11 |
| 11 | Système | Événement fin | Demande à l'état terminal, journalisée | — | audit | — | — |
| T | Système | Événement minuterie (bordure sur 7) | Échéance − `demande.alerte-echeance-jours` atteinte : notifie le coordonnateur (US-209) | — | notification | — | 7 |

## 7. Critères d'acceptation

```gherkin
Scénario: Priorité et échéance calculées depuis le référentiel
  Étant donné la priorité « Prioritaire » dont l'attribut delai_cible_jours vaut 7 dans mon tenant
  Quand je trie une demande reçue le 2027-04-01 avec cette priorité
  Alors son échéance est le 2027-04-08

Scénario: Motif de refus obligatoire
  Quand je refuse une demande sans motif
  Alors je reçois l'erreur « Indiquez le motif du refus » associée au champ motif
  Et la demande reste dans son état

Scénario: Module inactif
  Étant donné que le module sad-demande est désactivé pour mon tenant
  Quand j'appelle GET /api/sad/demandes
  Alors la réponse est 404 avec la clé erreur.module-indisponible
  Et l'entrée « Demandes » est absente du menu

Scénario: Hors portée
  Étant donné que mon rôle couvre l'équipe « Rimouski-Est »
  Quand je consulte une demande de l'équipe « Matane »
  Alors la réponse est 403 erreur.hors-portee

Scénario: Accessibilité
  Alors la file et la fiche de triage n'ont aucune violation axe-core, dans les états vide, liste, erreur et dialogue de refus, aux 4 largeurs
```

## 8. Tests

- Domaine (100 %) : calcul d'échéance, doublon, transitions par attributs sémantiques (valeurs fictives créées en test).
- Contrat de port `DepotDemandes` exécuté contre l'adaptateur JPA (Testcontainers PostgreSQL) et le double en mémoire.
- Intégration : RLS — une demande d'un autre tenant est invisible même par requête directe.
- E2E Playwright : création → triage → acceptation → épisode visible; axe-core par état.
- Mutation (PIT) ≥ 90 % sur l'agrégat `DemandeService`.

## 9. Impact gitnexus

| Commande | Résultat (2026-11-16) |
|---|---|
| `gitnexus query "inscription usager rapprochement"` | Flux `Rapatrier → PossedeUnDes / AccesRefuse / ParNam` — aucun flux de demande |
| `gitnexus impact InscrireUsagerAuSuivi --summary-only` | 2 symboles, risque LOW |
| `gitnexus impact RapprochementUsager --summary-only` | 5 symboles, 1 direct, 2 flux, LOW |

Nouveau module : pas de modification de symbole existant hormis l'enregistrement du descripteur.

## 10. Risques et questions

- Le Devis impose-t-il un outil de référence existant (ex. référence électronique CH → CLSC) ? Si oui, interface entrante à ajouter.
- Les niveaux de priorité et délais cibles sont-ils fixés par le MSSS ou par l'établissement ?
- La demande doit-elle être transmise au système statistique (I-CLSC) dès la réception ?
