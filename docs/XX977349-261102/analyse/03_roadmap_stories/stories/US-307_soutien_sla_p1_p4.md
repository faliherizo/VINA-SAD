# US-307 — Gérer les demandes de soutien P1-P4 et mesurer les délais

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `soutien` (socle) — vue tenant + console fournisseur |
| Force | SOURCE — Contrat 10.18, 10.19.01-10.19.05, 10.03 e) f), 13.02 d) |
| Priorité | P0 |
| Release | R2 |
| Dépend de | US-101 |
| ADR | — |
| Maquette | CO-04 |
| Écarts couverts | G-45 |

## 1. Récit

**En tant qu'**utilisateur désigné de l'établissement,
**je veux** ouvrir une demande de soutien depuis la solution, voir la priorité attribuée, la contester, et suivre les délais de réponse et de résolution,
**afin que** les engagements de soutien du Contrat soient mesurés et prouvés.

## 2. Analyse

**Clauses.** 10.19.01 : priorités attribuées **par le service de soutien** selon gravité et impact;
contestation auprès du directeur du soutien « sur-le-champ ». Niveaux : 1 = solution inopérante ou
intégrité des données compromise; 2 = fonctionnalité/module essentiel inopérant ou sauvegarde/récupération
affectée; 3 = fonction non essentielle avec contournement; 4 = autre / demande d'information. 10.19.02 :
seuls 1 et 2 sont des urgences hors heures. 10.19.03 :

| Niveau | Réponse (heures de soutien) | Réponse (hors heures) | Résolution |
|---|---|---|---|
| 1 | 30 min | 3 h | 3 h |
| 2 | 30 min | 3 h | 3 h |
| 3 | 12 h | — | 12 h |
| 4 | 48 h | — | 48 h |

10.19.04 : délai de réponse = transmission d'une demande suffisamment décrite → **retour d'appel du
technicien**. 10.19.05 : délai de résolution = retour d'appel → correction appliquée avec succès **ou**
contournement acceptable appliqué. Heures de soutien : **dans le Devis** (10.18). 10.03 e) : soutien en
français. 13.02 d) : interruption des opérations du fournisseur ≥ 5 jours consécutifs = fin du contrat.

**État actuel.** Rien dans `telesoin` (`gitnexus query "demande de soutien priorité"` : résultats sans
rapport — `Connexion`, `ContratDuGuideTest`). L'aide existante (`fonctionnalites/aide`, `AideController`,
`domain/assistance/GuideDeLApplication`) est une aide d'usage, pas un soutien contractuel.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-307-1 | Les niveaux de priorité sont un référentiel **plateforme** dont les attributs `delai_reponse_heures_ouvrees`, `delai_reponse_hors_heures`, `delai_resolution`, `est_urgence` sont **initialisés aux valeurs contractuelles** et verrouillés à la baisse (un contrat ne peut être rendu moins exigeant). | 10.19.03 |
| RG-307-2 | Les heures de soutien sont un calendrier plateforme paramétrable (en attente du Devis); jours fériés = référentiel `jour-ferie`. | 10.18 |
| RG-307-3 | La priorité est attribuée par le technicien; le demandeur peut la **contester**, ce qui notifie immédiatement le directeur du soutien. | 10.19.01 |
| RG-307-4 | Chronomètres : réponse (création complète → premier retour du technicien) et résolution (retour → correction ou contournement **confirmé** par le demandeur). Les niveaux 3-4 ne décomptent que pendant les heures de soutien. | 10.19.04-05 |
| RG-307-5 | Mode de résolution (correction / contournement) = référentiel; un contournement exige l'acceptation explicite de l'établissement. | 10.19.05 b) |
| RG-307-6 | Rapport mensuel par tenant : volumes, respect des délais par niveau, dépassements motivés (fréquence = paramètre). | 10.18, Q 39 |
| RG-307-7 | Aucune donnée de santé dans une demande de soutien : avertissement et filtre de détection (NAM, dates de naissance) avant envoi; pièces jointes masquées. | 10.23.03 a), annexe 10.23.06 A (billetterie) |
| RG-307-8 | Si un outil de billetterie tiers est utilisé, il est hébergé au Canada et inscrit au registre US-311. | 10.23.04 |

## 4. Données

`DEMANDE_SOUTIEN` (MCD) : `id`, `tenant_id`, `demandeur_id`, `priorite_id`, `priorite_contestee` bool,
`ouverte_a`, `complete_a`, `reponse_a`, `resolution_a`, `mode_resolution_id`, `accepte_par`,
`etat_id` (workflow), `module_cle`. Calendrier `heures_soutien` (plateforme).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/soutien/demandes` | `soutien.demander` | `soutien` | `DonneeDeSanteDetectee`, `DescriptionInsuffisante` |
| GET | `/api/soutien/demandes` | `soutien.demander` | `soutien` | — |
| POST | `/api/soutien/demandes/{id}/contestation` | `soutien.demander` | `soutien` | `DejaContestee` |
| POST | `/api/soutien/demandes/{id}/acceptation-contournement` | `soutien.demander` | `soutien` | `AucunContournementPropose` |
| GET | `/api/soutien/rapports?mois=` | `soutien.rapport` | `soutien` | — |
| POST | `/api/exploitation/soutien/demandes/{id}/priorite` | `plateforme.soutien` | plateforme | `PrioriteInconnue` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Utilisateur | Événement début | Ouvrir « Demander du soutien » | CO-04 | — | `soutien.demander` | 2 |
| 2 | Utilisateur | Tâche utilisateur | Décrire le problème, module, impact | CO-04 | Demande | idem | 3 |
| 3 | Système | Tâche règle métier | Détecter une donnée de santé | — | — | — | 4 / 2 |
| 4 | Technicien | Tâche utilisateur | Attribuer la priorité, rappeler (fin du chrono réponse) | Console | Priorité | `plateforme.soutien` | 5 |
| 5 | Système | Événement minuterie (limite) | Délai de réponse ou résolution du niveau atteint − marge | — | — | — | Escalade |
| 6 | Utilisateur | Passerelle XOR | Contester la priorité ? | CO-04 | — | — | 7 / 8 |
| 7 | Directeur du soutien | Tâche utilisateur | Statuer sur la contestation | Console | — | `plateforme.soutien` | 8 |
| 8 | Technicien | Tâche utilisateur | Proposer correction ou contournement | Console | Mode | idem | 9 |
| 9 | Utilisateur | Tâche utilisateur | Confirmer l'application (fin du chrono résolution) | CO-04 | Acceptation | `soutien.demander` | 10 |
| 10 | Système | Événement fin | Clore, alimenter le rapport mensuel | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Délais contractuels non abaissables
  Quand le super-admin règle le délai de résolution P1 à 4 heures
  Alors le refus indique "Ne peut excéder 3 heures (Contrat 10.19.03)"

Scénario: P3 ne décompte pas hors heures
  Étant donné une demande P3 ouverte 1 heure avant la fin des heures de soutien
  Alors le chrono de réponse reprend à l'ouverture suivante

Scénario: Donnée de santé bloquée
  Quand l'utilisateur colle un NAM dans la description
  Alors l'envoi est bloqué avec "Retirez le numéro d'assurance maladie : le soutien n'en a pas besoin"

Scénario: Accessibilité CO-04
  Alors l'état de la demande et les échéances sont annoncés aux lecteurs d'écran et ne reposent pas sur la seule couleur
```

## 8. Tests

- Domaine : calcul des chronos en heures ouvrées (calendrier + jours fériés), verrou à la baisse, contournement.
- Horloge injectée; cas limites aux bornes de plage horaire et aux jours fériés.
- Intégration : port `Billetterie` (adaptateur interne + double), contrat de port.
- E2E CO-04 : création, contestation, axe-core.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "demande de soutien priorité"` (2026-11-16) | Résultats sans rapport : aucune capacité de soutien |
| À exécuter | `gitnexus context AideController` si l'entrée « Demander du soutien » est ajoutée à l'écran d'aide existant |

## 10. Risques et questions ouvertes

- Heures de soutien et canal (téléphone obligatoire ?) : Devis (Q 35, 38).
- Méthode de calcul (heures ouvrables ou écoulées) pour P1/P2 hors heures (Q 36).
- Capacité 24/7 pour P1/P2 : dimensionnement de l'équipe, risque R5.
