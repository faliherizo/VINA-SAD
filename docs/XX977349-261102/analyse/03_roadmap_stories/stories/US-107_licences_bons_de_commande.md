# US-107 — Suivre licences, bons de commande et plafonds par tenant

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` |
| Force | SOURCE (Contrat 9.04 bons de commande, 3.01 facturation, 3.02 paiement annuel) + MANDAT (DYN-SA-08) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-101 |
| ADR | — |
| Maquette | SA-05 (licences) |
| Écarts couverts | G-03 |

## 1. Récit

En tant que **super-administrateur**, je veux enregistrer les bons de commande d'un établissement et
suivre la consommation de licences d'intervenant en temps réel, afin de facturer ce qui est commandé
(Contrat 3.01) et d'empêcher un dépassement non autorisé.

## 2. Analyse

- **Existant** : `domain/identite/DecompteDeLicences.java` compte les comptes consommant une licence
  selon `Role.consommeUneLicenceDIntervenant()` (codé : usager, proche, super-admin exclus). Aucun lien
  avec un bon de commande ni plafond. Impact gitnexus : 3 symboles, 1 flux, LOW.
- **Manque** : `bon_de_commande` lié à `contrat_tenant`; plafond = somme des licences des bons en
  vigueur; règle « consomme une licence » portée par l'attribut `consomme_licence` du **rôle dynamique**
  (US-204); alerte à un seuil paramétrable; dérogation tracée; vue consolidée pour la facture annuelle
  (n° de bon de commande obligatoire sur la facture, Contrat 3.01 a iv).

## 3. Règles métier

- **RG-107-1** Plafond du tenant = Σ `licences_intervenant` des bons dont la période couvre la date du jour.
- **RG-107-2** Un compte consomme une licence s'il détient au moins un rôle actif dont `consomme_licence = true`; un compte = une licence quel que soit le nombre de rôles.
- **RG-107-3** Attribuer un rôle consommateur au-delà du plafond est refusé (`PlafondDeLicencesAtteint`) sauf dérogation accordée par le super-admin, datée, motivée et bornée.
- **RG-107-4** Alerte au tenant et au super-admin quand la consommation atteint `parametre(licences.seuil-alerte)` %.
- **RG-107-5** Le relevé annuel liste, par bon de commande, licences commandées et maximum consommé.

## 4. Données

| Table | Colonnes |
|---|---|
| `bon_de_commande` | `id`, `contrat_id`, `numero`, `licences_intervenant`, `emis_le`, `valide_du`, `valide_au` |
| `derogation_licence` | `id`, `tenant_id`, `nombre`, `motif`, `jusqu_au`, `accordee_par` |
| `consommation_licence_jour` | `tenant_id`, `jour`, `consommees` (instantané quotidien) |

| Paramètre | Type | Défaut |
|---|---|---|
| `licences.seuil-alerte` | ENTIER (50..100 %) | 90 |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET / POST | `/api/plateforme/tenants/{id}/bons-de-commande` | `plateforme.administrer` | plateforme | `BonDeCommandeInvalide` |
| GET | `/api/plateforme/tenants/{id}/licences` | idem | plateforme | — |
| POST | `/api/plateforme/tenants/{id}/derogations-licence` | idem | plateforme | `DerogationInvalide` |
| GET | `/api/admin/licences` | `compte.administrer` | identite | — (vue du tenant) |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Organisme | Événement message | Émettre un bon de commande | — | — | — | 2 |
| 2 | Super-admin | Tâche utilisateur | Saisir le bon (numéro, licences, période) | SA-05 | écrit `bon_de_commande` | `plateforme.administrer` | 3 |
| 3 | Admin tenant | Tâche utilisateur | Attribuer un rôle consommateur | TA-03 | — | `compte.administrer` | 4 |
| 4 | Système | Passerelle XOR | Plafond atteint ? | — | lit consommation | — | 5 / 6 |
| 5 | Système | Événement fin (erreur) | Refuser, proposer de contacter l'exploitant | TA-03 | — | — | Fin |
| 6 | Système | Tâche service | Attribuer, recalculer, alerter si seuil | — | écrit attribution | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Plafond atteint
  Étant donné un bon de 120 licences et 120 comptes consommateurs
  Quand l'admin attribue le rôle "Infirmière" à un 121e compte
  Alors l'erreur "PlafondDeLicencesAtteint" explique le plafond et la marche à suivre

Scénario: Rôle non consommateur
  Quand il attribue un rôle dont consomme_licence = false
  Alors l'attribution réussit sans changer le décompte

Scénario: Dérogation
  Étant donné une dérogation de 5 licences jusqu'au 2027-06-30
  Alors 5 attributions supplémentaires sont acceptées jusqu'à cette date

Scénario: Accessibilité SA-05
  Alors la jauge de consommation a un équivalent textuel, aucune information par la seule couleur, aucune violation axe-core
```

## 8. Tests

- Unitaires : `PlafondDeLicences`, `DecompteDeLicences` réécrit sur l'attribut — 100 %.
- Intégration : concurrence (deux attributions simultanées au plafond) — verrou optimiste.
- E2E SA-05, TA-03 (erreur). PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus impact DecompteDeLicences -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/identite/DecompteDeLicences.java   # 3 symboles, 1 flux — LOW
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Unité de licence réelle inconnue (Bordereau absent) : utilisateurs nommés, simultanés, sites ? Le modèle permet de changer l'attribut, pas l'unité — à confirmer (question P2 « droits de licence »).
