# US-301 — Journaliser opérations et accès (≥ 12 mois, inaltérable, consultable par l'organisme)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `audit` (socle, toujours actif — non désactivable) |
| Force | SOURCE — Contrat 10.12.01, 10.12.02; Mandat DYN-SA-09 |
| Priorité | P0 |
| Release | R2 |
| Dépend de | US-101 |
| ADR | [ADR-0013](../../05_gouvernance/adr/ADR-0013-journal-audit-inalterable.md) |
| Maquette | CO-01 |
| Écarts couverts | G-40 |

## 1. Récit

**En tant que** représentant autorisé de l'établissement (auditeur, responsable de l'accès à l'information),
**je veux** consulter et exporter le journal de toutes les opérations faites sur les données de mon établissement,
**afin de** démontrer, pour chaque opération, sa date et son auteur, comme l'exige le Contrat.

## 2. Analyse

**Clause source.** Contrat 10.12.01 : « Des journaux ou registres doivent consigner les opérations,
événements ou autres faits relatifs aux données et permettre notamment de démontrer leur date et
d'identifier leurs auteurs. Ces journaux ou registres doivent être conservés pour une période minimale
de DOUZE (12) mois suivant l'opération ». 10.12.02 : « L'ORGANISME PUBLIC doit, sur demande, avoir
accès à ces journaux ou registres. » L'annexe 10.23.06 A impose en outre des **journaux d'effacement**
conservés 3 ans (traités par US-305).

**État actuel** (`gitnexus query "journal utilisation acte journalisé"`, `gitnexus context AspectJournalisation`) :
- `infrastructure/journal/AspectJournalisation.java` intercepte les cas d'utilisation annotés
  `application/journal/Journalise.java` et écrit un `domain/journal/EntreeJournal` (établissement,
  auteur, rôles, acte, usager concerné, instant, durée, réussite) dans `journal_utilisation`
  (changelog `005-journal-utilisation.sql`).
- `domain/journal/ActeJournalise` : énumération de **51 actes** codés avec libellés en dur.
- Consultation : `UtilisationController` (`GET /api/utilisation`, `/api/utilisation/licences`), écran
  `fonctionnalites/utilisation`.

**Écarts.**
1. Aucune règle de rétention : rien ne garantit 12 mois, rien n'empêche une purge prématurée.
2. Aucune protection contre l'altération : `journal_utilisation` est une table ordinaire (UPDATE/DELETE possibles).
3. La ressource touchée n'est tracée que si c'est un usager (`usager_id`); pas d'identifiant de ressource générique, pas d'adresse d'origine.
4. Les actes sont une énumération figée : un nouveau module ne peut pas déclarer ses actes (contraire au mandat).
5. Pas de vue « organisme » distincte, ni d'export structuré du journal.
6. Les actions du super-admin (plateforme) ne sont pas visibles par le tenant concerné.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-301-1 | Toute opération (lecture comprise) sur une donnée de tenant produit une entrée : horodatage UTC, auteur (compte), rôles et permission utilisée, action, type + id de ressource, tenant, résultat (succès/refus/erreur), origine (adresse, appareil). | 10.12.01 |
| RG-301-2 | Les refus d'autorisation sont journalisés comme les succès. | 10.12.01 « événements » |
| RG-301-3 | Rétention = max(12 mois, paramètre `audit.retention-mois` du tenant). La borne inférieure 12 est la valeur contractuelle et ne peut être abaissée (validation `min = 12` du type de paramètre). | 10.12.01 |
| RG-301-4 | Les entrées sont **append-only** : chaînage d'empreintes SHA-256 (`empreinte = H(entrée ‖ empreinte_precedente)`) par tenant; un vérificateur détecte toute rupture. | ADR-0013 |
| RG-301-5 | Les actions sont déclarées par les modules (catalogue `action_audit`, libellés i18n), jamais par une énumération centrale. | Mandat DYN-TX-01 |
| RG-301-6 | Le journal n'embarque **aucun** contenu clinique (pas de valeur saisie), seulement des identifiants. | 10.23.03 a) minimisation |
| RG-301-7 | Les actions du super-admin visant un tenant figurent au journal de ce tenant (lecture seule). | DYN-SA-09 |
| RG-301-8 | La purge après rétention est elle-même journalisée (période purgée, nombre d'entrées, empreinte de clôture). | 10.12.01 |

## 4. Données

`EVENEMENT_AUDIT` (MCD zone Conformité) : `id`, `tenant_id`, `acteur_id`, `permission_cle`, `action_cle`,
`ressource_type`, `ressource_id`, `resultat`, `origine`, `horodatage`, `empreinte_precedente`, `empreinte`.
Table partitionnée par mois (purge par détachement de partition). Rôle PostgreSQL applicatif : `INSERT`
et `SELECT` seulement (`REVOKE UPDATE, DELETE`). Migration de `journal_utilisation` vers
`evenement_audit` avec conversion de `ActeJournalise` en clés d'action déclarées.
Paramètre déclaré : `audit.retention-mois` (ENTIER, min 12, max 120, défaut 12).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/audit/evenements?du=&au=&acteur=&action=&ressource=` (paginé) | `audit.consulter` | `audit` | `PermissionRefusee`, `PeriodeInvalide` |
| GET | `/api/audit/evenements/export?du=&au=&format=csv\|jsonl` | `audit.exporter` | `audit` | `PermissionRefusee`, `PeriodeTropLongue` (borne = paramètre `audit.export-max-jours`) |
| GET | `/api/audit/integrite?du=&au=` | `audit.consulter` | `audit` | `RuptureDeChaine` (renvoyée comme résultat, pas comme 500) |
| GET | `/api/exploitation/tenants/{id}/audit` | `plateforme.administrer` | plateforme | `HorsPortee` — n'expose que les actions plateforme, aucune entrée clinique |

## 6. Parcours BPMN 2.0 — consultation et rétention

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (message) | Un cas d'utilisation s'exécute | — | Contexte | — | 2 |
| 2 | Système | Tâche service | Écrire l'entrée chaînée | — | `evenement_audit` | — | 3 |
| 3 | Auditeur | Événement début | Ouvrir « Journal d'audit » | CO-01 | — | `audit.consulter` | 4 |
| 4 | Auditeur | Tâche utilisateur | Filtrer période, auteur, action, ressource | CO-01 | Lecture | `audit.consulter` | 5 |
| 5 | Auditeur | Passerelle XOR | Exporter ? | CO-01 | — | — | 6 / 7 |
| 6 | Auditeur | Tâche utilisateur | Exporter CSV/JSONL + vérifier l'intégrité | CO-01 | Fichier + rapport d'intégrité | `audit.exporter` | 7 |
| 7 | Auditeur | Événement fin | Fin de consultation (elle-même journalisée) | — | — | — | — |
| 8 | Système | Événement minuterie (quotidien) | Détecter les partitions de plus de `retention-mois` (≥ 12 mois) | — | Partitions | — | 9 |
| 9 | Système | Tâche service | Calculer empreinte de clôture, détacher la partition, journaliser la purge | — | `evenement_audit` | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Une lecture de dossier est journalisée avec date et auteur
  Étant donné l'intervenante "inf.tremblay" du tenant "GASPESIE"
  Quand elle consulte le dossier de l'usager U1
  Alors une entrée existe avec auteur "inf.tremblay", action "dossier.consulter", ressource U1 et un horodatage

Scénario: La rétention ne peut pas descendre sous 12 mois
  Quand l'administrateur règle "audit.retention-mois" à 6
  Alors l'enregistrement est refusé avec le message "La durée minimale contractuelle est de 12 mois"

Scénario: Une altération est détectée
  Étant donné une entrée modifiée directement en base
  Quand l'auditeur lance la vérification d'intégrité sur la période
  Alors le rapport signale la rupture à l'entrée concernée

Scénario: Cloisonnement
  Étant donné un auditeur du tenant "BSL"
  Quand il demande les événements du tenant "GASPESIE"
  Alors il n'obtient aucune entrée (RLS) et la tentative est journalisée chez "BSL"

Scénario: Accessibilité de l'écran CO-01
  Alors axe-core ne relève aucune violation, filtres ouverts, tableau chargé, erreur affichée, aux 4 largeurs
```

## 8. Tests

- Domaine (100 %) : calcul d'empreinte, chaînage, détection de rupture, borne de rétention.
- Intégration Testcontainers PostgreSQL : `UPDATE`/`DELETE` refusés au rôle applicatif; RLS par tenant; détachement de partition.
- Contrat de port `DepotAudit` exécuté contre l'adaptateur JPA.
- Architecture : tout cas d'utilisation exposé par un contrôleur est journalisé (extension de `GardesDeRoleTest`).
- E2E Playwright CO-01 : filtres, export, axe-core, 4 largeurs, chevauchement.

## 9. Impact gitnexus

| Commande | Résultat (2026-11-16) |
|---|---|
| `gitnexus query "journal utilisation acte journalisé"` | `DepotJournal`, `AspectJournalisation`, `ConsulterUtilisationTest`, `JournalUtilisationTest` |
| `gitnexus context AspectJournalisation` | Appelle `journaliser`, `consigner`, `annotationDe`, `premierArgumentDeType`; dépend de `depotJournal`, `horloge` |
| À exécuter avant modification | `gitnexus impact EntreeJournal`, `gitnexus impact DepotJournal`, `gitnexus impact ActeJournalise -f …/journal/ActeJournalise.java` (énumération : compléter par Grep, l'index ne la résout pas) |

## 10. Risques et questions ouvertes

- Volume : une entrée par lecture → estimer la volumétrie (Q-P1 « volumes ») avant de dimensionner les partitions.
- L'organisme veut-il un accès direct (compte auditeur) ou des exports sur demande ? 10.12.02 dit « sur demande » : on offre les deux.
- Liste précise des événements à journaliser : attendue dans le Devis (politiques 10.23.03 c).
