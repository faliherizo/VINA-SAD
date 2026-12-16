# US-311 — Tenir le registre d'hébergement et de sous-traitance (Canada)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `plateforme` (espace super-admin) + vue tenant en lecture |
| Force | SOURCE — Contrat 10.23.04, 10.23.07 d), 10.13.01-10.13.09, 13.03 e), annexe 10.13.02; Régie 1.06.02 |
| Priorité | P0 |
| Release | R2 |
| Dépend de | US-101 |
| ADR | — |
| Maquette | SA-08 |
| Écarts couverts | G-04, G-47 |

## 1. Récit

**En tant que** super-administrateur,
**je veux** tenir un registre des lieux d'hébergement (primaire, relève, sauvegarde, outils) et des sous-contractants, avec leurs approbations par l'établissement,
**afin de** prouver à tout moment que les renseignements restent au Canada et qu'aucun changement n'a été fait sans consentement.

## 2. Analyse

**Clauses.** 10.23.04 : infrastructures **au Canada**, y compris « environnements de redondance/sites de
relève et de sauvegarde »; changement de lieu = **consentement préalable** écrit pour chaque lieu proposé;
si la législation du lieu change, aviser immédiatement et proposer un autre lieu; démonstration du régime
juridique; EFVP possible. 13.03 e) : changement de lieu sans autorisation = **résiliation**. 10.13.02 : liste
des sous-contractants (annexe) à **J+15** de l'adjudication, approuvée; toute modification préalablement
autorisée. 10.13.03 : vérifier le **RENA** avant tout sous-contrat. 10.13.08 e) : sous-contractants liés aux
mêmes obligations de sécurité (10.23). Régie 1.06.02 : adresses exactes et hébergeurs déclarés **au dépôt**,
sous peine de rejet. Annexe 10.23.06 A : la destruction couvre billetterie, messagerie, outils de partage.

**État actuel** (`gitnexus query "sous-traitant hébergement région"` : `LocataireDuSysteme`, `application.yml`
— sans registre). `domain/identite/Locataire.region` est une **chaîne libre**; l'hébergement est un
`docker-compose.yml` local. Les adaptateurs IA distants (US-310) sont des tiers non inscrits.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-311-1 | Chaque lieu porte : usage (référentiel plateforme `usage-hebergement` : primaire, relève, sauvegarde, journalisation, billetterie, messagerie, IA…), hébergeur, adresse exacte, pays, région, tenants servis, date d'approbation, référence de l'écrit. | 10.23.04, Régie 1.06.02 |
| RG-311-2 | Un lieu hors Canada est refusé par défaut; il n'est saisissable qu'avec l'autorisation écrite et le régime juridique joint. | 10.23.04 |
| RG-311-3 | Le déploiement vérifie que chaque ressource d'infrastructure déclarée (inventaire IaC) correspond à un lieu approuvé; tout écart bloque la mise en production. | 13.03 e) |
| RG-311-4 | Proposition de changement de lieu = workflow : proposé → approuvé / refusé par l'établissement → effectif; aucune bascule avant « approuvé ». | 10.23.04 « Modifications » |
| RG-311-5 | Sous-contractant : nom, NEQ, adresse, objet, montant, date (colonnes de l'annexe 10.13.02), vérification RENA datée, engagement écrit aux obligations 10.23, assurances équivalentes (10.01), statut d'approbation. | 10.13 |
| RG-311-6 | La liste initiale est produite au format de l'annexe 10.13.02 à **adjudication + 15 jours** (minuterie). | 10.13.02 |
| RG-311-7 | L'établissement consulte en lecture les lieux et sous-contractants qui le concernent et peut refuser un sous-contractant pour motif sérieux. | 10.13.09 |
| RG-311-8 | Le registre alimente l'annexe 7.00 « Infrastructures d'hébergement » de la soumission et la liste de portée de destruction (US-305). | Régie 1.06.02, annexe A |

## 4. Données

`LIEU_HEBERGEMENT` (MCD) : `id`, `sous_traitant_id`, `usage_id`, `adresse`, `pays`, `region_id`,
`approuve_le`, `reference_ecrit`, `etat_id` (workflow). `lieu_tenant` (lieu_id, tenant_id).
`SOUS_TRAITANT` : `id`, `nom`, `neq`, `adresse`, `objet`, `montant`, `date_contrat`, `rena_verifie_le`,
`engagement_securite_ref`, `assurances_ref`, `etat_id`.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET/POST | `/api/exploitation/hebergement/lieux` | `plateforme.administrer` | plateforme | `LieuHorsCanadaNonAutorise`, `AdresseIncomplete` |
| POST | `/api/exploitation/hebergement/lieux/{id}/propositions` | `plateforme.administrer` | plateforme | `ChangementDejaEnCours` |
| GET/POST | `/api/exploitation/sous-traitants` | `plateforme.administrer` | plateforme | `RenaNonVerifie`, `EngagementSecuriteManquant` |
| GET | `/api/exploitation/sous-traitants/annexe-10-13-02.pdf` | `plateforme.administrer` | plateforme | — |
| GET | `/api/admin/hebergement` (vue tenant) | `hebergement.consulter` | plateforme | — |
| POST | `/api/admin/hebergement/propositions/{id}/decision` | `hebergement.approuver` | plateforme | `MotifRefusObligatoire` |

## 6. Parcours BPMN 2.0 — changement de lieu

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Super-admin | Événement début | Besoin de changer de lieu (ou législation modifiée) | SA-08 | — | `plateforme.administrer` | 2 |
| 2 | Super-admin | Tâche utilisateur | Proposer le lieu, joindre régime juridique / EFVP | SA-08 | Proposition | idem | 3 |
| 3 | Système | Tâche d'envoi | Demande d'autorisation écrite aux tenants touchés | — | — | — | 4 |
| 4 | Représentant du tenant | Tâche utilisateur | Approuver ou refuser (motif) | Hébergement | Décision | `hebergement.approuver` | 5 |
| 5 | Système | Passerelle XOR | Tous les tenants touchés ont approuvé ? | — | — | — | 6 / 8 |
| 6 | Exploitation | Tâche utilisateur | Bascule de l'infrastructure | — | — | — | 7 |
| 7 | CI | Tâche service | Contrôle inventaire IaC ↔ registre | — | — | — | Fin |
| 8 | Super-admin | Événement fin | Proposition abandonnée, lieu actuel maintenu | — | — | — | — |

Minuterie complémentaire : adjudication + 15 j → production de l'annexe 10.13.02 (RG-311-6).

## 7. Critères d'acceptation

```gherkin
Scénario: Lieu hors Canada refusé
  Quand le super-admin ajoute une sauvegarde à "us-east-1"
  Alors le refus indique "Hors Canada : autorisation écrite de l'établissement requise (Contrat 10.23.04)"

Scénario: Pas de bascule sans approbation
  Étant donné une proposition approuvée par GASPESIE mais pas par BSL
  Alors l'état reste "en attente" et le contrôle de déploiement bloque toute ressource du nouveau lieu

Scénario: Annexe 10.13.02
  Quand le super-admin génère l'annexe
  Alors chaque sous-contractant figure avec NEQ, adresse, montant et date

Scénario: Accessibilité SA-08
  Alors le tableau des lieux a des en-têtes de colonnes et l'état n'est pas signalé par la couleur seule
```

## 8. Tests

- Domaine : validation des lieux, workflow d'approbation multi-tenant, complétude sous-traitant.
- Test CI : comparaison inventaire IaC (Terraform/OpenTofu) ↔ registre exporté.
- E2E SA-08 et vue tenant, axe-core, 4 largeurs.

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "sous-traitant hébergement région"` (2026-11-16) | `LocataireDuSysteme`, `CompteUtilisateurTest`, `application.yml` — aucun registre |
| À exécuter | `gitnexus impact Locataire -f …/identite/Locataire.java` (champ `region` remplacé par une référence) — 12 symboles, MEDIUM |

## 10. Risques et questions ouvertes

- Q 28 : la province suffit-elle ou le Canada? (le Contrat dit Canada).
- Q 34 : fournisseurs infonuagiques autorisés ou interdits.
- La soumission doit déclarer les lieux **au dépôt** : registre à constituer avant le 21 décembre 2026 (addenda no 4).
