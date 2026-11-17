# US-413 — Suivre les indicateurs SAD (attente, délais, charge)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `tableaux-bord` (indicateurs fournis par chaque module SAD actif) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R5 |
| Dépend de | US-401, US-405, US-407, US-404 |
| ADR | ADR-0004, ADR-0005 |
| Maquette | SAD-08 — Tableau de bord du gestionnaire |
| Écarts couverts | G-30, G-33 (indicateurs) |

> **À confirmer par le Devis**
> - H1 : indicateurs attendus par l'établissement et ceux exigés par le MSSS (ex. délais d'accès SAD, heures de services).
> - H2 : granularité (installation, territoire, équipe, intervenant) et fréquence.
> - H3 : besoin d'un entrepôt de données ou d'un export vers l'outil décisionnel de l'établissement.

## 1. Récit

**En tant que** gestionnaire,
**je veux** voir la liste d'attente, le respect des délais cibles, les visites réalisées et non réalisées et la charge par intervenant,
**afin de** répartir le travail et rendre compte.

## 2. Analyse

**État actuel.** `application/tableaubord/ConsulterFileAlertes.java` (impact 4, LOW) est un tableau de
bord **d'alertes** de télésurveillance; `ConsulterVolumetrie` compte les épisodes par état.
`gitnexus query "tableau de bord indicateurs"` ne remonte que `e2e/scenarios/tableau-bord.spec.ts` et
`ParcoursHttpCompletTest` : pas de catalogue d'indicateurs. Les périodes sont codées en dur côté UI
(`PERIODES` dans `fonctionnalites/rapports/service-rapports.ts:100`, écart G-11).

**Écart.** Catalogue d'indicateurs **déclarés par les modules** (comme les permissions, ADR-0005);
calculs exprimés sur des **attributs sémantiques** (`compte_dans_liste_attente`, `compte_comme_realisee`),
jamais sur des codes; périodes en paramètres.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-413-1 | Un indicateur est déclaré par un module (clé, libellé i18n, dimensions, permission); il n'apparaît que si son module est actif. |
| RG-413-2 | Liste d'attente = demandes dont l'état a `compte_dans_liste_attente = true`, ventilées par priorité et unité. |
| RG-413-3 | Respect du délai = part des demandes prises en charge avant `echeance_a` (US-401). |
| RG-413-4 | Visites réalisées / non réalisées selon `compte_comme_realisee` et les motifs `imputable_usager`. |
| RG-413-5 | Charge = durée planifiée par intervenant et par semaine, comparée à `tableaux-bord.capacite-hebdo-heures` (paramètre de tenant, surchargeable par unité). |
| RG-413-6 | La portée filtre les données : un chef d'équipe ne voit que ses unités; les petits effectifs (< `tableaux-bord.seuil-anonymat`) sont masqués dans les exports agrégés. |
| RG-413-7 | Les indicateurs sont calculés sur projection rafraîchie toutes les `tableaux-bord.frequence-rafraichissement-min`; l'heure du calcul est affichée. |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `indicateur_catalogue` (clé, module_cle, dimensions — produit par le code), `projection_indicateur` (tenant_id, cle, dimensions jsonb, periode, valeur, calcule_a) |
| Référentiels | `periode-tableau-bord` (attr. `nb_jours`) remplace `PERIODES` |
| Paramètres | `tableaux-bord.capacite-hebdo-heures`, `tableaux-bord.seuil-anonymat` (défaut 5), `tableaux-bord.frequence-rafraichissement-min` (5..1440, défaut 15) |
| Permissions | `indicateurs.consulter`, `indicateurs.exporter` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/indicateurs` | `indicateurs.consulter` | `tableaux-bord` | `ModuleInactif` |
| GET | `/api/indicateurs/{cle}?periode=&unite=&dimension=` | `indicateurs.consulter` | `tableaux-bord` + module de l'indicateur | `IndicateurIndisponible`, `HorsPortee` |
| GET | `/api/indicateurs/{cle}/export?format=csv` | `indicateurs.exporter` | `tableaux-bord` | `HorsPortee` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (minuterie) | Rafraîchissement des projections | — | `projection_indicateur` | — | 2 |
| 2 | Gestionnaire | Tâche utilisateur | Ouvre le tableau de bord, choisit période et unité | SAD-08 | — | `indicateurs.consulter` | 3 |
| 3 | Système | Tâche service | Filtre par modules actifs et portée | — | — | — | 4 |
| 4 | Gestionnaire | Tâche utilisateur | Explore une tuile (liste nominative si permission) | SAD-08 | — | `demande.consulter` | 5 |
| 5 | Gestionnaire | Tâche utilisateur (facultative) | Exporte en CSV | SAD-08 | fichier | `indicateurs.exporter` | 6 |
| 6 | Système | Événement fin | Consultation journalisée | — | audit | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Indicateur d'un module inactif
  Étant donné que sad-planification est désactivé
  Alors les tuiles « Visites réalisées » et « Charge » n'apparaissent pas

Scénario: Calcul par attributs
  Étant donné que l'admin ajoute l'état « En attente d'évaluation » avec compte_dans_liste_attente vrai
  Alors les demandes dans cet état sont comptées dans la liste d'attente au prochain rafraîchissement

Scénario: Petits effectifs
  Quand j'exporte un indicateur ventilé par intervenant pour une équipe de 3 personnes avec un seuil de 5
  Alors les valeurs sont masquées avec la mention « effectif trop petit »

Scénario: Accessibilité
  Alors chaque graphique a une table de données équivalente, des couleurs au contraste ≥ 3:1 et une légende textuelle
```

## 8. Tests

- Domaine : formules par attributs (jeux de valeurs fictives), seuil d'anonymat.
- Intégration : projection sous RLS (aucune fuite inter-tenant), performance sur 2 000 épisodes simulés.
- E2E : tuiles par module actif, export; axe-core, 4 largeurs sans chevauchement de tuiles.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "tableau de bord indicateurs"` | `e2e/scenarios/tableau-bord.spec.ts`, `ParcoursHttpCompletTest` — aucun catalogue existant |
| `gitnexus impact ConsulterFileAlertes --summary-only` | 4 symboles, LOW — conservé comme indicateur du module `telesurveillance` |
| `gitnexus impact ConsulterVolumetrie --summary-only` | 4 symboles, LOW |

## 10. Risques et questions

- Liste des indicateurs MSSS obligatoires et définitions officielles ?
- Alimentation d'un entrepôt de l'établissement : format et fréquence ?
