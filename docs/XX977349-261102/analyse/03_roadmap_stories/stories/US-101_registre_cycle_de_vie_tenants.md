# US-101 — Gérer le registre et le cycle de vie des tenants

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` (socle, toujours actif) |
| Force | MANDAT + SOURCE (Contrat 16.00 ajout d'établissements, préambule D, 10.23.04 hébergement) |
| Priorité / Release | P0 / R1 |
| Dépend de | — |
| ADR | ADR-0001, ADR-0002, ADR-0003 |
| Maquette | SA-01 (liste des tenants), SA-02 (fiche tenant) |
| Écarts couverts | G-01, G-02, G-03, G-04 |

> **Statut (2026-11-16)** : incrément 1 livré — registre unique (`Locataire` supprimé, défauts D-5a/b/c corrigés). Reste : agrégat `Tenant`, état par référentiel, contrat, région, RLS. Voir le [journal de réalisation](../03_journal_realisation.md) et l'amendement d'ADR-0002.

> Chemins abrégés : `domain/…`, `application/…`, `infrastructure/…` = `telesoin-api/telesoin-<couche>/src/main/java/ca/vinaitsolution/telesoin/<couche>/…`.

## 1. Récit

En tant que **super-administrateur de la plateforme**, je veux inscrire un établissement client, lui
rattacher son contrat (lot, durée, options) et sa région d'hébergement, et piloter son cycle de vie
jusqu'à la clôture, afin d'ouvrir ou de fermer un établissement sans livraison logicielle ni accès à
ses données de santé.

## 2. Analyse

- **Existant** : deux agrégats pour une même notion — `domain/tenant/Etablissement.java` (record,
  `actif` booléen, utilisé par `application/tenant/GererLesEtablissements.java` et
  `infrastructure/web/EtablissementController.java` sous `/api/exploitation/etablissements`) et
  `domain/identite/Locataire.java` (classe mutable, `region` en texte libre, `DepotLocataires`).
  Le cas d'utilisation ne gère que inscrire / suspendre / réactiver / renommer, gardé par
  `exigerUnDes(Role.ROLE_TS_SUPER_ADMIN)`.
- **Manque** : agrégat unique `Tenant` (ADR-0002); états `en préparation → actif → suspendu → en
  clôture → clôturé` portés par le référentiel plateforme `etat-tenant`; entité `CONTRAT_TENANT`
  (numéro AO, lot, dates, options restantes, échéance d'avis d'option = fin − 30 j, Contrat 15.02);
  région d'hébergement comme valeur de référentiel plateforme `region-hebergement` (pays = Canada,
  Contrat 10.23.04); RLS PostgreSQL (ADR-0003).
- La sortie de l'état « en clôture » est pilotée par US-304 (extraction ≤ 30 j) puis US-305 (destruction ≤ 60 j).

## 3. Règles métier

- **RG-101-1** Le `code` du tenant est unique et **immuable** après inscription; le `nom` est modifiable.
- **RG-101-2** Un tenant naît dans l'état dont l'attribut `est_initial = true` du référentiel `etat-tenant`.
- **RG-101-3** Les transitions autorisées sont celles du workflow plateforme `cycle-tenant` (US-208); aucune transition codée en `switch`.
- **RG-101-4** Un tenant dont l'état porte `ouvre_sessions = false` n'ouvre aucune session (erreur `TenantSuspendu`); ses données restent intactes.
- **RG-101-5** Passer à un état `est_terminal = true` exige une opération de destruction attestée (US-305).
- **RG-101-6** La région d'hébergement est une valeur active de `region-hebergement` dont l'attribut `pays = CA`; tout changement est historisé et exige une référence d'autorisation écrite (Contrat 10.23.04).
- **RG-101-7** Un contrat porte un lot, une date de début, une fin initiale et un nombre d'options; une alerte est émise à `fin − parametre(plateforme.preavis-option)` (défaut 30 j).
- **RG-101-8** Le super-admin n'accède à aucune donnée de santé (DYN-SA-10) : aucun cas d'utilisation clinique n'accepte `plateforme.administrer`.

## 4. Données

| Table | Colonnes touchées |
|---|---|
| `tenant` | `id`, `code` UK, `nom`, `etat_id` FK, `region_hebergement_id` FK, `inscrit_a`, `inscrit_par` |
| `contrat_tenant` | `id`, `tenant_id`, `numero_ao`, `lot`, `debut`, `fin_initiale`, `options_restantes`, `avis_option_avant` |
| Migration | fusion `etablissement` + `locataire` → `tenant`; politique RLS `tenant_id = current_setting('app.tenant_id')` |

| Type de référentiel (portée PLATEFORME) | Schéma d'attributs sémantiques |
|---|---|
| `etat-tenant` | `est_initial` bool, `est_terminal` bool, `ouvre_sessions` bool, `exige_destruction` bool |
| `region-hebergement` | `pays` texte (ISO 3166), `province` texte |

| Paramètre | Type | Défaut |
|---|---|---|
| `plateforme.preavis-option` | DUREE (jours 1..180) | 30 j |

Permission plateforme : `plateforme.administrer` (hors catalogue tenant).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/plateforme/tenants` | `plateforme.administrer` | plateforme | `PermissionRefusee` |
| POST | `/api/plateforme/tenants` | idem | plateforme | `CodeTenantDejaUtilise`, `RegionNonAutorisee` |
| GET | `/api/plateforme/tenants/{id}` | idem | plateforme | `TenantIntrouvable` |
| PUT | `/api/plateforme/tenants/{id}` (nom, région) | idem | plateforme | `ConflitDeVersion`, `RegionNonAutorisee` |
| POST | `/api/plateforme/tenants/{id}/transitions` | idem | plateforme | `TransitionInterdite`, `DestructionNonAttestee` |
| POST / PUT | `/api/plateforme/tenants/{id}/contrats[/{cid}]` | idem | plateforme | `ContratInvalide` |

`/api/exploitation/etablissements` est retiré après migration (aucune adresse orpheline).

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Super-admin | Événement début | Ouvrir « Tenants » | SA-01 | lit `tenant` | `plateforme.administrer` | 2 |
| 2 | Super-admin | Tâche utilisateur | Saisir code, nom, région, contrat | SA-02 | — | idem | 3 |
| 3 | Système | Tâche service | Valider unicité, région (pays CA), contrat | — | lit référentiels | — | 4 |
| 4 | Système | Passerelle XOR | Valide ? | — | — | — | 5 / 2 |
| 5 | Système | Tâche service | Créer tenant (état initial) + journal plateforme | — | écrit `tenant`, `contrat_tenant`, audit | — | 6 |
| 6 | Super-admin | Tâche utilisateur | Activer modules (US-104), ouvrir admin (US-102) | SA-02 | — | idem | 7 |
| 7 | Super-admin | Tâche utilisateur | Appliquer transition « actif » | SA-02 | écrit `workflow_transition` | idem | 8 |
| 8 | Système | Événement minuterie | Préavis d'option atteint → notification | — | lit contrat | — | 9 |
| 9 | Super-admin | Tâche utilisateur | Transition « en clôture » → US-304/US-305 | SA-06 | — | idem | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Inscrire un tenant
  Étant donné un super-administrateur connecté
  Quand il inscrit "SQ-GASPESIE" "Santé Québec Gaspésie" région "Québec – Montréal" lot 1 du 2027-03-01 au 2031-02-28 avec 1 option
  Alors le tenant est créé dans l'état initial et le journal plateforme trace l'auteur

Scénario: Code immuable
  Quand il tente de modifier le code d'un tenant existant
  Alors l'API répond 400 et le code est inchangé

Scénario: Région hors Canada refusée
  Quand il choisit une région dont l'attribut pays vaut "US"
  Alors l'erreur "RegionNonAutorisee" est affichée et associée au champ

Scénario: Suspension
  Étant donné un tenant actif avec des sessions ouvertes
  Quand le super-admin le suspend
  Alors aucune nouvelle session ne s'ouvre et ses données sont intactes à la réactivation

Scénario: Pas d'accès santé
  Quand le super-admin appelle /api/usagers d'un tenant
  Alors la réponse est 403

Scénario: Accessibilité SA-01/SA-02
  Alors axe-core ne relève aucune violation (liste, formulaire ouvert, erreur affichée), navigation clavier complète, aucun chevauchement à 390/768/1280/1680 px
```

## 8. Tests

- Unitaires (domaine 100 %) : `Tenant` (code immuable, transitions via sémantique), `ContratTenant` (échéance d'avis).
- Intégration Testcontainers PostgreSQL : RLS — requête sans `app.tenant_id` ne lit rien; migration fusion sans perte.
- Contrat de port : `DepotTenants` exécuté contre JPA et double de test (mêmes erreurs).
- ArchUnit : aucun cas d'utilisation clinique n'accepte `plateforme.administrer`; plus aucune référence à `Locataire`/`Etablissement` après migration.
- E2E Playwright : SA-01, SA-02 dans chaque état, 4 largeurs. Mutation PIT ≥ 90 % sur le domaine.

## 9. Impact gitnexus

```bash
gitnexus impact Etablissement -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/tenant/Etablissement.java   # 17 symboles, 5 directs, 5 flux — CRITICAL
gitnexus impact Locataire -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/identite/Locataire.java         # 12 symboles, 5 directs — MEDIUM
gitnexus impact GererLesEtablissements -f telesoin-api/telesoin-application/src/main/java/ca/vinaitsolution/telesoin/application/tenant/GererLesEtablissements.java  # 4 — LOW
gitnexus detect-changes   # avant intégration; réindexer (gitnexus analyze --skip-git --skip-agents-md .) après la fusion
```

Risque CRITICAL sur `Etablissement` : migrer derrière une façade (`DepotTenants`) avant de supprimer les deux anciens dépôts.

## 10. Risques et questions ouvertes

- Migration des colonnes `etablissement` (code texte) vers `tenant_id` uuid dans toutes les tables : volumineuse; faire en deux temps (ajout + remplissage, puis contrainte).
- La valeur exacte de `lot` est contractuelle (Gaspésie = 1, BSL = 2) — saisie, jamais codée.
- Q : un établissement membre ajouté (Contrat 16.00) partage-t-il le contrat du lot ou en reçoit-il un nouveau ?

ADR requis : ADR-0001, ADR-0002, ADR-0003.
