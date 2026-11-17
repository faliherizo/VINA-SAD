# US-304 — Produire le paquet de réversibilité de fin de contrat (≤ 30 jours)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `reversibilite` (socle) — piloté depuis l'espace super-admin |
| Force | SOURCE — Contrat 10.05, 10.06, 2.03, 15.01-15.02 |
| Priorité | P0 |
| Release | R3 |
| Dépend de | US-303, US-101 (état « en clôture ») |
| ADR | [ADR-0014](../../05_gouvernance/adr/ADR-0014-format-reversibilite.md) |
| Maquette | SA-06 |
| Écarts couverts | G-02, G-42 |

## 1. Récit

**En tant que** super-administrateur,
**je veux** conduire la sortie d'un tenant en fin de contrat — extraction complète, remise vérifiée dans les 30 jours, puis passage à la destruction,
**afin de** respecter la stratégie de sortie et l'obligation d'extraction du Contrat.

## 2. Analyse

**Clauses.** 10.06 : « À l'expiration du Contrat, le FOURNISSEUR doit procéder à l'extraction des données
et les remettre à l'ORGANISME PUBLIC dans un délai de TRENTE (30) jours suivant la date d'expiration du
Contrat […] dans un format lisible, exploitable et couramment utilisé dans l'industrie. » 10.05 : stratégie
de sortie selon le Devis, **incluse dans le prix**; tout accompagnement excédentaire = offre de services.
2.03 : licences maintenues jusqu'à 6 mois si le nouveau fournisseur n'est pas prêt. 15.02 : option
exercée au moins 30 jours avant l'expiration.

**État actuel.** `domain/tenant/Etablissement` et `domain/identite/Locataire` ne connaissent que
`actif`/suspendu (gitnexus `impact Etablissement` : 17 symboles, risque CRITICAL). Aucune notion de
contrat, d'expiration, de clôture ni d'extraction de fin.

**Écart.** Créer l'état « en clôture » du cycle de vie du tenant (US-101), l'échéancier contractuel
(expiration, prolongation de transition), et l'opération `EXTRACTION_FIN` qui s'appuie sur l'export
complet d'US-303 avec accusé de réception de l'organisme.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-304-1 | La date d'expiration se calcule depuis `CONTRAT_TENANT` (début + durée initiale + options exercées). Lot 1 : 4 ans + 1 option; lot 2 : 3 ans + 3 options. | 15.01, 15.02 |
| RG-304-2 | 30 jours avant l'expiration, si aucune option n'est exercée, une alerte « option non exercée » est envoyée au super-admin et au représentant. | 15.02 |
| RG-304-3 | Une prolongation de transition (≤ 6 mois) repousse l'expiration effective; au-delà de 6 mois, refus. | 2.03 |
| RG-304-4 | À l'expiration effective, le tenant passe « en clôture » : sessions cliniques fermées, comptes du représentant et de l'auditeur conservés en lecture. | 10.06 |
| RG-304-5 | Échéance de remise = expiration effective + **30 jours civils** (règle de calcul Contrat 0.03.01 b : report au jour ouvrable suivant si non ouvrable, jours fériés = référentiel plateforme `jour-ferie`). | 10.06, 0.03.01 |
| RG-304-6 | Le paquet est un export **complet** (US-303) incluant configuration, référentiels, formulaires, workflows, journal d'audit ≥ 12 mois. | 10.06, 10.12 |
| RG-304-7 | La remise n'est close que sur **accusé de réception** du représentant (vérification du manifeste); un rejet relance une génération. | 10.06 « exploitable » |
| RG-304-8 | La destruction (US-305) ne peut démarrer qu'après accusé de réception **ou** constat écrit de l'organisme qu'il renonce. | 10.23.06 b) |

## 4. Données

`CONTRAT_TENANT` (début, fin_initiale, options_restantes, avis_option_avant, prolongation_transition_au),
`OPERATION_REVERSIBILITE` (type `EXTRACTION_FIN`, echeance_a = expiration + 30 j, accuse_reception_a,
accuse_par). Référentiel plateforme `jour-ferie` (géré par le super-admin, pas en dur).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/exploitation/tenants/{id}/contrat/options` | `plateforme.administrer` | plateforme | `AvisHorsDelai` (< 30 j), `AucuneOptionRestante` |
| POST | `/api/exploitation/tenants/{id}/contrat/transition` (fin ≤ 6 mois) | `plateforme.administrer` | plateforme | `TransitionTropLongue` |
| POST | `/api/exploitation/tenants/{id}/cloture` | `plateforme.administrer` | plateforme | `ContratNonExpire`, `TransitionInvalide` |
| POST | `/api/reversibilite/extractions-fin/{id}/accuse` | `donnees.exporter` | `reversibilite` | `ManifesteNonVerifie` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement minuterie | Expiration − 30 j sans option exercée | — | Contrat | — | 2 |
| 2 | Système | Tâche d'envoi | Alerter super-admin et représentant | — | — | — | 3 |
| 3 | Super-admin | Passerelle XOR | Option exercée / transition / clôture ? | SA-02 | Contrat | `plateforme.administrer` | 4 / 5 / 6 |
| 4 | Super-admin | Tâche utilisateur | Enregistrer l'option (prix +3 %, 2.02) | SA-02 | Contrat | idem | Fin |
| 5 | Super-admin | Tâche utilisateur | Enregistrer la transition (≤ 6 mois) | SA-02 | Contrat | idem | 1 |
| 6 | Système | Événement minuterie | Expiration effective atteinte | — | — | — | 7 |
| 7 | Système | Tâche service | Passer le tenant « en clôture »; lancer l'extraction complète | SA-06 | Opération | — | 8 |
| 8 | Système | Événement minuterie (limite) | Échéance J+30 − `alerte-avant-echeance` | — | — | — | 9 |
| 9 | Représentant | Tâche utilisateur | Télécharger et vérifier le manifeste | CO-02 | Paquet | `donnees.exporter` | 10 |
| 10 | Représentant | Passerelle XOR | Conforme ? | CO-02 | — | — | 11 / 7 |
| 11 | Représentant | Tâche utilisateur | Accuser réception | CO-02 | Accusé | `donnees.exporter` | 12 |
| 12 | Système | Événement fin (message) | Déclencher US-305 (destruction) | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Échéance calculée selon le Contrat
  Étant donné un contrat de lot 2 expirant le 2029-12-31 sans option exercée
  Alors l'échéance de remise est le 2030-01-30

Scénario: Transition limitée à six mois
  Quand le super-admin saisit une transition de 7 mois
  Alors le refus indique "La transition ne peut excéder six mois (Contrat 2.03)"

Scénario: La destruction attend l'accusé de réception
  Étant donné une extraction de fin remise mais non accusée
  Quand le super-admin lance la destruction
  Alors elle est refusée avec "L'accusé de réception de l'organisme est requis"

Scénario: Accessibilité SA-06
  Alors la frise d'échéances est lisible au clavier et n'utilise pas la couleur seule pour signaler un retard
```

## 8. Tests

- Domaine : calcul d'échéance (jours fériés, report), automate du cycle de vie du tenant, garde de destruction.
- Horloge injectée (`Clock`) pour les minuteries; tests déterministes aux bornes (J+29, J+30, J+31).
- Intégration : bascule « en clôture » ferme les sessions cliniques et conserve l'accès représentant.
- E2E SA-06 : parcours complet sur tenant de démonstration.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus impact Etablissement -f …/tenant/Etablissement.java` | 17 symboles, 5 directs, 5 flux, **CRITICAL** |
| `gitnexus impact Locataire -f …/identite/Locataire.java` | 12 symboles, 5 directs, MEDIUM |
| `gitnexus context GererLesEtablissements` | Appelé par `ConfigurationCasDUtilisation`, `GardesDeRoleTest` |

## 10. Risques et questions ouvertes

- Contenu de la « stratégie de sortie » : dans le Devis (10.05) — l'accompagnement au-delà est facturable.
- Dépôt intermédiaire chez l'organisme avant destruction (Q 53).
