# US-410 — Gérer services d'aide, équipements et fournitures

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-services` (dépend de `sad-plan`) |
| Force | PROPOSITION |
| Priorité | P2 |
| Release | R5 |
| Dépend de | US-404, US-203, US-205 |
| ADR | ADR-0004 |
| Maquette | — (onglet « Services » du dossier, gabarit SAD-04) |
| Écarts couverts | — (nouveau périmètre) |

> **À confirmer par le Devis**
> - H1 : services d'aide usuels : aide à domicile par l'établissement, entreprises d'économie sociale en aide à domicile (**EÉSAD**), **chèque emploi-service** (CES), organismes communautaires.
> - H2 : prêt d'équipements (aides techniques) et fournitures médicales.
> - H3 : la solution ne gère **pas** la paie du CES ni la facturation des EÉSAD (systèmes tiers).

## 1. Récit

**En tant qu'** intervenant pivot ou gestionnaire,
**je veux** attribuer à un usager des services d'aide et des équipements selon son plan, et en suivre les heures et les prêts,
**afin de** connaître ce qui est fourni, par qui, et à quel coût autorisé.

## 2. Analyse

**État actuel.** Le parc d'appareils de télésurveillance existe (`domain/parc/*`, énumérations
`FamilleAppareil` — 12 fichiers API — et `EtatAppareil`) avec attribution, états et logistique : modèle
réutilisable pour le **prêt d'équipements**, à condition de remplacer ses énumérations par des
référentiels (US-203). Aucun service d'aide ni prestataire externe.

**Écart.** Agrégats `ServiceAide` (allocation d'heures), `Prestataire`, `PretEquipement`; types et
fournisseurs en référentiels; workflow d'autorisation.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-410-1 | Le type de service est un référentiel `type-service-aide` (attr. `unite` = heures/visites/forfait, `exige_prestataire`, `exige_autorisation`). |
| RG-410-2 | Une allocation porte une quantité par période, des dates, un prestataire (référentiel `prestataire` de tenant : nom, type, entente) et découle d'un moyen du plan. |
| RG-410-3 | Si `exige_autorisation`, l'allocation suit le workflow `autorisation-service` (seuil de quantité au-delà duquel l'approbateur change : paramètre). |
| RG-410-4 | Les heures réalisées sont saisies ou importées (CSV) et comparées à l'allocation; un dépassement alerte le gestionnaire. |
| RG-410-5 | Un prêt d'équipement suit le cycle `etat-pret` (attr. `est_en_possession_usager`, `est_terminal`); retour en retard après `services.delai-rappel-pret-jours`. |
| RG-410-6 | Aucune donnée de santé n'est transmise au prestataire hors des canaux autorisés (10.23.03 d iii). |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `allocation_service` (episode_id, moyen_id, type_id, prestataire_id, quantite, periode_id, du, au, etat_id), `realisation_service`, `pret_equipement` (episode_id, equipement_id, etat_id, prete_le, retour_prevu) |
| Référentiels | `type-service-aide`, `prestataire`, `periode-allocation`, `type-equipement` (attr. `exige_numero_serie`), `etat-pret`, `etat-autorisation-service` |
| Paramètres | `services.seuil-autorisation-chef` (ENTIER heures/semaine), `services.delai-rappel-pret-jours` (1..60, défaut 7) |
| Permissions | `service.allouer`, `service.autoriser`, `service.saisir-realisation`, `equipement.preter` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/sad/episodes/{id}/allocations` | `service.allouer` | `sad-services` | `ModuleInactif`, `PrestataireRequis` |
| POST | `/api/sad/allocations/{id}/transitions` | `service.autoriser` | `sad-services` | `TransitionNonPermise`, `SeuilAutorisationDepasse` |
| POST | `/api/sad/allocations/{id}/realisations[/import]` | `service.saisir-realisation` | `sad-services` | `ImportInvalide` |
| POST | `/api/sad/episodes/{id}/prets` | `equipement.preter` | `sad-services` | `EquipementIndisponible` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant pivot | Événement début | Moyen « service d'aide » au plan approuvé | — | `moyen` | — | 2 |
| 2 | Intervenant pivot | Tâche utilisateur | Propose l'allocation (type, quantité, prestataire) | Onglet Services | `allocation_service` | `service.allouer` | 3 |
| 3 | Système | Passerelle XOR | Autorisation requise ? | — | attributs | — | 4 / 5 |
| 4 | Gestionnaire | Tâche utilisateur | Autorise ou refuse | Onglet Services | transition | `service.autoriser` | 5 |
| 5 | Agent administratif | Tâche utilisateur | Saisit ou importe les heures réalisées | Onglet Services | `realisation_service` | `service.saisir-realisation` | 6 |
| 6 | Système | Tâche de règle | Compare à l'allocation, alerte si dépassement | — | — | — | 7 |
| 7 | Système | Événement fin | Période close | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Autorisation selon le seuil
  Étant donné un seuil de 10 heures/semaine
  Quand j'alloue 14 heures/semaine de CES
  Alors l'allocation attend l'autorisation du gestionnaire

Scénario: Prestataire désactivé
  Quand l'admin désactive une EÉSAD
  Alors elle n'est plus proposée pour une nouvelle allocation et les allocations en cours restent lisibles

Scénario: Accessibilité
  Alors le tableau allocation / réalisé a des en-têtes de colonnes et de lignes et un résumé textuel des dépassements
```

## 8. Tests

- Domaine : calcul des écarts par période, seuil d'autorisation, cycle de prêt par attributs.
- Import CSV : rapport ligne à ligne, aperçu avant application.
- E2E : allocation → autorisation → réalisation; axe-core.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| grep `FamilleAppareil` (énumération non résolue par l'index) | 12 fichiers API, 2 UI — à migrer en référentiel dans US-203 avant réutilisation du parc |

## 10. Risques et questions

- Le CES et les ententes EÉSAD sont-ils dans le périmètre fonctionnel du Devis ?
- Import des heures réalisées depuis quel système (centre de traitement du CES, prestataires) ?
