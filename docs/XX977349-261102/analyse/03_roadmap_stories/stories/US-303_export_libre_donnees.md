# US-303 — Exporter librement les données du tenant (structuré, dictionnaire, manifeste)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `reversibilite` (socle, toujours actif) |
| Force | SOURCE — Contrat 10.09, 10.23.03 d) vi) |
| Priorité | P0 |
| Release | R2 |
| Dépend de | US-203 (les valeurs exportées sont des référentiels résolus) |
| ADR | [ADR-0014](../../05_gouvernance/adr/ADR-0014-format-reversibilite.md) |
| Maquette | CO-02 |
| Écarts couverts | G-41 |

## 1. Récit

**En tant que** représentant autorisé de l'établissement,
**je veux** obtenir à tout moment, sans frais, l'export complet ou partiel des données de mon établissement dans un format structuré et documenté,
**afin d'**exercer la propriété des données que me reconnaît le Contrat.

## 2. Analyse

**Clauses.** 10.09 : « L'ORGANISME PUBLIC est le seul propriétaire des données. La Solution doit permettre
à l'ORGANISME PUBLIC d'accéder librement aux données dans un format lisible et exploitable, sans
contrepartie, qu'elle soit monétaire ou autre. » 10.23.03 d) vi) : transmettre « sans frais et dans le
délai indiqué par celui-ci, tout Renseignement […] chaque fois que l'ORGANISME PUBLIC le requiert, dans un
format technologique structuré et couramment utilisé ».

**État actuel.** `ExtractionController` (`/api/extraction/{jeu}.csv|.xlsx|.pdf|.json`, `/dictionnaire`)
produit des **jeux d'évaluation pseudonymisés** (`ExtraireJeuDeDonnees`) avec dictionnaire — bon patron,
mais périmètre restreint à l'évaluation du télésuivi.

**Écarts.** Pas d'export **complet** du tenant (tous modules, y compris configuration, référentiels,
formulaires, pièces jointes, historique, journal); pas de manifeste ni d'empreintes; pas de suivi du
« délai indiqué » par l'organisme; un module désactivé n'est pas exportable.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-303-1 | L'export couvre, au choix : tout le tenant, un ou plusieurs modules, une période, un usager (droit d'accès). Les modules **désactivés** restent exportables. | 10.09, FONC-T06 |
| RG-303-2 | Format : paquet ZIP chiffré contenant JSON Lines par entité, CSV UTF-8 équivalents, `dictionnaire.json` (entités, champs, types, référentiels), `referentiels/` (valeurs + libellés + codes externes), `documents/`, `manifeste.json` (inventaire, comptes de lignes, SHA-256 par fichier, version du schéma). | 10.23.03 d) vi), ADR-0014 |
| RG-303-3 | Les clés étrangères vers les référentiels sont exportées **avec** le code et le libellé résolus (lisible sans la plateforme). | 10.09 « lisible et exploitable » |
| RG-303-4 | Aucun frais, aucune limite de fréquence contractuelle; un plafond technique de concurrence (paramètre plateforme `export.concurrence-max`) ne fait que mettre en file. | 10.09 |
| RG-303-5 | L'organisme fixe un **délai** à la demande; la plateforme suit l'échéance et alerte le super-admin à `export.alerte-avant-echeance` (paramètre). | 10.23.03 d) vi) |
| RG-303-6 | Le paquet est chiffré avec une clé remise au demandeur hors bande; lien de téléchargement à usage unique, durée de vie = paramètre `export.validite-lien-heures`. | 10.23.02 |
| RG-303-7 | Le super-admin peut lancer un export pour le compte du tenant mais **ne peut pas** l'ouvrir (clé détenue par le représentant). | DYN-SA-10 |
| RG-303-8 | Toute demande, génération et remise est journalisée (US-301). | 10.12 |

## 4. Données

`OPERATION_REVERSIBILITE` (type `EXPORT`) : `id`, `tenant_id`, `demandeur_id`, `perimetre` jsonb,
`demandee_a`, `echeance_a` (délai fixé par l'organisme), `terminee_a`, `manifeste_ref`, `etat_id`
(référentiel `etat-operation-reversibilite`, attributs `est_terminal`). Stockage objet chiffré au Canada (US-311).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/reversibilite/exports` (périmètre, échéance) | `donnees.exporter` | `reversibilite` | `PerimetreInvalide`, `EcheanceDansLePasse` |
| GET | `/api/reversibilite/exports/{id}` | `donnees.exporter` | `reversibilite` | `RessourceIntrouvable` |
| GET | `/api/reversibilite/exports/{id}/paquet` (lien unique) | `donnees.exporter` | `reversibilite` | `LienExpire`, `LienDejaUtilise` |
| GET | `/api/reversibilite/dictionnaire` | `donnees.exporter` | `reversibilite` | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Représentant autorisé | Événement début | Demander un export | CO-02 | — | `donnees.exporter` | 2 |
| 2 | Représentant autorisé | Tâche utilisateur | Choisir périmètre, format, échéance | CO-02 | Demande | `donnees.exporter` | 3 |
| 3 | Système | Tâche service | Mettre en file, journaliser la demande | — | Opération | — | 4 |
| 4 | Système | Tâche service | Extraire par module (y compris inactifs), résoudre les référentiels | — | Données | — | 5 |
| 5 | Système | Tâche service | Générer dictionnaire, manifeste, empreintes; chiffrer | — | Paquet | — | 6 |
| 6 | Système | Événement minuterie (limite) | Échéance − `alerte-avant-echeance` atteinte sans fin | — | — | — | 7 |
| 7 | Super-admin | Tâche utilisateur | Traiter le retard (escalade) | SA-06 | — | `plateforme.administrer` | 4 |
| 8 | Système | Tâche d'envoi | Notifier le demandeur (lien unique) | — | — | — | 9 |
| 9 | Représentant autorisé | Tâche utilisateur | Télécharger, vérifier le manifeste | CO-02 | Paquet | `donnees.exporter` | 10 |
| 10 | Représentant autorisé | Événement fin | Export remis (journalisé) | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Export complet lisible sans la plateforme
  Quand le représentant du tenant GASPESIE exporte tout le tenant
  Alors le paquet contient un manifeste dont chaque empreinte SHA-256 correspond au fichier
  Et chaque valeur de référentiel est accompagnée de son code et de son libellé français

Scénario: Un module désactivé reste exportable
  Étant donné le module "telesurveillance" désactivé pour BSL
  Quand le représentant de BSL exporte le module "telesurveillance"
  Alors l'export réussit

Scénario: Le super-admin ne lit pas le paquet
  Quand le super-admin lance un export pour BSL
  Alors il ne reçoit ni lien de téléchargement ni clé

Scénario: Lien à usage unique
  Quand le lien est utilisé une seconde fois
  Alors la réponse est "Ce lien a déjà été utilisé; demandez un nouvel envoi"
```

## 8. Tests

- Domaine : construction du manifeste, résolution des référentiels, règles de périmètre.
- Intégration Testcontainers : export d'un jeu représentatif, ré-import dans une base vide et comparaison ligne à ligne (test de réversibilité).
- Contrat du port `StockageDePaquets` (adaptateur objet + double).
- E2E CO-02 : formulaire, suivi d'état annoncé (`aria-live`), axe-core, 4 largeurs.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus context ExtraireJeuDeDonnees` | Appelants : `ExtractionController.extractionEnFlux/extractionAutorisee/extractionRefusee`; dépendance `depotExtraction` |
| À exécuter | `gitnexus impact ExtractionController`, `gitnexus impact ConsulterDictionnaire` — le dictionnaire existant est étendu, pas remplacé |

## 10. Risques et questions ouvertes

- Formats attendus par l'organisme (Q 52) : CSV/JSON proposé; FHIR en option si exigé par le Devis.
- Volume des pièces jointes : export incrémental possible (paramètre).
