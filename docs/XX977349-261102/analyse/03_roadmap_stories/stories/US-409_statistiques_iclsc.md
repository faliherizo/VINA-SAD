# US-409 — Saisir les statistiques et alimenter I-CLSC

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-statistiques` (dépend de `sad-planification`, `sad-terrain`) |
| Force | PROPOSITION |
| Priorité | P2 |
| Release | R5 |
| Dépend de | US-203, US-405, US-407 |
| ADR | ADR-0004, ADR-0006 |
| Maquette | — (saisie intégrée à SAD-06 et SAD-07) |
| Écarts couverts | G-36 |

> **À confirmer par le Devis**
> - H1 : les établissements déclarent usuellement leurs activités CLSC au système provincial **I-CLSC** (cadre normatif MSSS). L'interface (fichier, service, saisie double) et son format sont inconnus.
> - H2 : la solution doit-elle produire l'extrant I-CLSC ou un autre système de l'établissement s'en charge-t-il ?

## 1. Récit

**En tant qu'** intervenant,
**je veux** que les statistiques de mes interventions soient produites à partir de ce que je documente déjà,
**afin de** ne pas saisir deux fois et que mon établissement déclare ses activités sans ressaisie.

## 2. Analyse

**État actuel.** Aucune statistique d'activité réglementaire dans `telesoin`. Le module
`application/volumetrie/ConsulterVolumetrie.java` (gitnexus impact : 4 symboles, LOW; test
`ConsulterVolumetrieTest.chaqueEtatDansSaColonne`) compte des épisodes par état — utile comme modèle
de projection, pas comme extrant réglementaire. `TypeIntervention` est une énumération sans code externe.

**Écart.** Codes I-CLSC portés par les référentiels (`codes_externes.iclsc`), jamais par le code;
projection statistique; lot d'extraction validé.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-409-1 | Une statistique est dérivée d'une visite à l'état `compte_comme_realisee` (ou d'une tentative si le motif porte `compte_comme_tentative`). |
| RG-409-2 | Les codes déclarés (programme, type d'intervention, lieu, mode) proviennent de `codes_externes.iclsc` des valeurs de référentiel; une valeur sans code bloque l'extraction avec un rapport nominatif. |
| RG-409-3 | La table de correspondance est versionnée : une visite garde le code valable à sa date. |
| RG-409-4 | Une fiche usager provisoire (sans NAM) est exclue et listée en anomalie. |
| RG-409-5 | Une extraction est un lot immuable (période, empreinte, nombre d'enregistrements), réémissible à l'identique. |
| RG-409-6 | Une correction de visite après extraction génère un enregistrement de correction au lot suivant. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `statistique_intervention` (visite_id, date, codes figés jsonb, intervenant_id, lot_id), `lot_statistique` (période, statut, empreinte, genere_par) |
| Référentiels | Attribut `codes_externes.iclsc` ajouté à `programme-sad`, `type-intervention`, `type-lieu-visite`, `mode-intervention` (nouveau, attr. `est_a_distance`) |
| Paramètres | `statistiques.jour-cloture-mensuelle` (1..28, défaut 5) |
| Permissions | `statistiques.consulter`, `statistiques.extraire` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/sad/statistiques/anomalies?periode=` | `statistiques.consulter` | `sad-statistiques` | `ModuleInactif` |
| POST | `/api/sad/statistiques/lots` | `statistiques.extraire` | `sad-statistiques` | `CorrespondanceIncomplete`, `PeriodeDejaExtraite` |
| GET | `/api/sad/statistiques/lots/{id}/fichier` | `statistiques.extraire` | `sad-statistiques` | `LotIntrouvable` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (minuterie mensuelle) | Jour de clôture atteint | — | — | — | 2 |
| 2 | Système | Tâche service | Calcule les anomalies (codes manquants, fiches provisoires) | — | projection | — | 3 |
| 3 | Agent statistiques | Tâche utilisateur | Corrige les anomalies (admin référentiels ou dossiers) | Liste d'anomalies | référentiels | `statistiques.consulter` | 4 |
| 4 | Agent statistiques | Tâche utilisateur | Lance l'extraction | — | `lot_statistique` | `statistiques.extraire` | 5 |
| 5 | Système | Tâche service | Produit le fichier, empreinte, journalise | — | fichier | — | 6 |
| 6 | Agent statistiques | Tâche d'envoi | Dépose le fichier selon la procédure de l'établissement | — | — | — | 7 |
| 7 | Système | Événement fin | Lot clos | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Code manquant bloquant
  Étant donné un type d'intervention sans code I-CLSC utilisé ce mois-ci
  Quand je lance l'extraction
  Alors elle est refusée et le rapport nomme le type et le nombre de visites concernées

Scénario: Code figé à la date de la visite
  Étant donné que le code d'un type a changé le 15 du mois
  Alors les visites du 1er au 14 portent l'ancien code dans le lot

Scénario: Module inactif
  Quand sad-statistiques est désactivé, les attributs iclsc restent éditables par l'admin mais aucun lot n'est produit
```

## 8. Tests

- Domaine : dérivation, versionnement des correspondances, corrections.
- Intégration : lot réémis identique (empreinte égale).
- Test de format : validé contre la spécification I-CLSC dès qu'elle est reçue.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus impact ConsulterVolumetrie --summary-only` | 4 symboles, LOW — modèle de projection, non modifié |
| `gitnexus query "tableau de bord indicateurs"` | Seulement `e2e/scenarios/tableau-bord.spec.ts` et `ParcoursHttpCompletTest` : aucune projection statistique réutilisable |

## 10. Risques et questions

- Spécification et version du format I-CLSC à respecter ? Transmission directe ou fichier remis à l'archiviste ?
- Les statistiques des intervenants hors SAD (autres programmes CLSC) sont-elles dans le périmètre ?
