# US-411 — Clore un épisode, transférer un dossier

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-4 Soins à domicile |
| Module | `sad-fin` (dépend de `sad-demande`, `sad-planification`, `workflows`) |
| Force | PROPOSITION |
| Priorité | P1 |
| Release | R4 |
| Dépend de | US-208, US-404, US-405 |
| ADR | ADR-0004, ADR-0011 |
| Maquette | — (action du dossier, gabarit SAD-04) |
| Écarts couverts | G-37 |

> **À confirmer par le Devis**
> - H1 : motifs de fin d'épisode (objectifs atteints, hébergement, décès, déménagement, refus…) propres à chaque établissement.
> - H2 : transfert entre équipes ou territoires d'un même établissement; transfert entre établissements (Gaspésie ↔ Bas-Saint-Laurent) **hors** périmètre sauf indication contraire, chaque tenant étant cloisonné.

## 1. Récit

**En tant qu'** intervenant pivot,
**je veux** clore un épisode avec un motif ou le transférer à une autre équipe sans rupture de services,
**afin que** les visites, plans et tâches en cours soient soldés ou repris proprement.

## 2. Analyse

**État actuel.** `domain/suivi/EpisodeSuivi.java` porte le cycle de vie du télésuivi (gitnexus impact :
**37 symboles, 19 directs, 10 flux, CRITICAL**); `TransitionSuivi` (impact **15 symboles, 10 flux,
CRITICAL**) et l'énumération `EtatSuivi` (15 fichiers API) codent les transitions.
`application/suivi/GererEpisodeSuivi.java` (impact 4, LOW) expose suspendre / fermer
(`gitnexus query "fermeture suivi episode"` → flux `Suspendre → Enregistrer`, `Suspendre → Identifiant`).

**Écart.** L'épisode SAD est un agrégat distinct (`EpisodeSad`) dont le cycle de vie est un workflow
de tenant; **ne pas** étendre `EpisodeSuivi` (CRITICAL). La migration d'`EtatSuivi` vers un workflow
relève de US-208.

## 3. Règles métier

| ID | Règle |
|---|---|
| RG-411-1 | La fin exige un motif `motif-fin-episode` (attr. `exige_date_deces`, `exige_destination`, `compte_comme_objectifs_atteints`). |
| RG-411-2 | Avant la fin, le système liste les éléments ouverts : visites futures, notes non signées, cosignatures en attente, allocations, prêts, tâches. Les visites futures sont annulées avec le motif lié (attribut `motif_annulation_associe`). |
| RG-411-3 | Une note non signée bloque la fin (sauf permission `episode.forcer-fin` + motif). |
| RG-411-4 | Le transfert change l'unité responsable et l'intervenant pivot à une date d'effet; l'historique des affectations est conservé; les visites postérieures sont désaffectées et signalées au coordonnateur de l'unité d'arrivée. |
| RG-411-5 | Après la fin, l'épisode est en lecture seule; une réouverture exige `episode.rouvrir` dans `sad.delai-reouverture-jours`, sinon une nouvelle demande (US-401). |
| RG-411-6 | Les délais de conservation commencent à la date de fin (paramètre de tenant, utilisé par US-305). |

## 4. Données

| Élément | Détail |
|---|---|
| Tables | `fin_episode` (episode_id, motif_id, date_fin, destination, auteur), `transfert_episode` (episode_id, unite_de, unite_vers, pivot_de, pivot_vers, effectif_le, motif_id) |
| Référentiels | `motif-fin-episode`, `motif-transfert`, `etat-episode` (attr. `est_actif`, `est_terminal`, `est_lecture_seule`), `destination-fin` (attr. `est_hebergement`) |
| Paramètres | `sad.delai-reouverture-jours` (0..90, défaut 30), `sad.conservation-annees` (valeur fixée par l'établissement) |
| Permissions | `episode.clore`, `episode.transferer`, `episode.forcer-fin`, `episode.rouvrir` |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/sad/episodes/{id}/elements-ouverts` | `episode.clore` | `sad-fin` | `ModuleInactif`, `HorsPortee` |
| POST | `/api/sad/episodes/{id}/fin` | `episode.clore` | `sad-fin` | `NotesNonSignees`, `MotifObligatoire`, `DateDecesRequise` |
| POST | `/api/sad/episodes/{id}/transfert` | `episode.transferer` | `sad-fin` | `UniteInactive`, `PivotNonHabilite` |
| POST | `/api/sad/episodes/{id}/reouverture` | `episode.rouvrir` | `sad-fin` | `DelaiReouvertureDepasse` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Intervenant pivot | Événement début | Décide de clore ou de transférer | Dossier | — | — | 2 |
| 2 | Intervenant pivot | Passerelle XOR | Fin ou transfert ? | — | — | — | 3 / 7 |
| 3 | Système | Tâche service | Liste les éléments ouverts | Dialogue de fin | — | `episode.clore` | 4 |
| 4 | Intervenant pivot | Tâche utilisateur | Solde les éléments, choisit motif et date | Dialogue de fin | `fin_episode` | `episode.clore` | 5 |
| 5 | Système | Tâche service | Annule les visites futures, clôt plan et allocations, journalise | — | — | — | 6 |
| 6 | Système | Événement fin | Épisode terminé, statistiques de fin produites (US-409) | — | — | — | — |
| 7 | Intervenant pivot | Tâche utilisateur | Choisit unité et pivot d'arrivée, date d'effet | Dialogue de transfert | `transfert_episode` | `episode.transferer` | 8 |
| 8 | Système | Tâche d'envoi | Notifie le coordonnateur d'arrivée des visites à réaffecter | — | notification | — | 9 |
| 9 | Coordonnateur d'arrivée | Tâche utilisateur | Réaffecte (US-405) | SAD-05 | — | `visite.affecter` | 10 |
| 10 | Système | Événement fin | Transfert effectif | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Note non signée bloquante
  Étant donné une note en brouillon dans l'épisode
  Quand je clos l'épisode
  Alors la fin est refusée et la note est listée avec un lien direct

Scénario: Motif exigeant une date de décès
  Étant donné le motif « Décès » avec exige_date_deces vrai
  Quand je clos sans date
  Alors l'erreur « Indiquez la date du décès » est associée au champ

Scénario: Transfert
  Quand je transfère l'épisode à l'équipe « Mont-Joli » au 2027-06-01
  Alors les 4 visites postérieures sont désaffectées et signalées à sa coordonnatrice

Scénario: Accessibilité
  Alors le dialogue de fin piège le focus jusqu'à sa fermeture, se ferme avec Échap et rend le focus au bouton déclencheur
```

## 8. Tests

- Domaine 100 % : inventaire des éléments ouverts, règles par attributs, délai de réouverture.
- Intégration : fin atomique (tout ou rien) sur visites, plan, allocations.
- E2E : fin, transfert, réouverture; axe-core sur les dialogues.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "fermeture suivi episode"` | Flux `Suspendre → IdentifiantUtilisateur / Enregistrer / Identifiant`; `GererEpisodeSuivi.charger` |
| `gitnexus impact EpisodeSuivi --summary-only` | 37 symboles, 19 directs, 10 flux, **CRITICAL** — non modifié |
| `gitnexus impact TransitionSuivi --summary-only` | 15 symboles, 10 flux, **CRITICAL** — non modifié |
| `gitnexus impact GererEpisodeSuivi --summary-only` | 4 symboles, LOW |

## 10. Risques et questions

- Transfert entre établissements (lots 1 et 2) : attendu ? Il exigerait un échange inter-tenant explicite et consenti.
- Durées de conservation par type de dossier (calendrier de conservation de l'établissement).
