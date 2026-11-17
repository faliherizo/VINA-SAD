# US-104 — Activer / désactiver un module par tenant

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` |
| Force | MANDAT (DYN-SA-05, DYN-SA-06) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-101, US-103 |
| ADR | ADR-0005 |
| Maquette | SA-02 (onglet « Modules ») |
| Écarts couverts | G-06 |

> **Statut (2026-11-17)** : incrément 1 livré — activation datée par établissement, garde unique par aspect (module déduit du paquet), continuité des établissements existants, panneau « Modules » de SA-02. Reste : configuration par JSON Schema, autorisation IA, garde des traitements système et planifiés, historique avec motif, cache. Chemins réels : `/api/exploitation/etablissements/{code}/modules`. Voir le [journal de réalisation](../03_journal_realisation.md).

## 1. Récit

En tant que **super-administrateur**, je veux activer ou désactiver un module pour un tenant, avec une
date d'effet et une configuration propre, afin que chaque établissement n'ait que les fonctions
prévues à son contrat — sans perdre de données lorsqu'un module est retiré.

## 2. Analyse

- **Existant** : l'accès ne dépend que des rôles (`domain/partage/ContexteAutorisation.java`,
  `exigerUnDes(...)`); toutes les fonctions sont ouvertes à tous les établissements.
  `ContexteAutorisation` : impact gitnexus 13 symboles, **90 flux**, CRITICAL — toute modification
  de la garde touche l'ensemble des cas d'utilisation.
- **Manque** : table `tenant_module`; garde `Exigence.de(module, permission, portée)` (06 §6.3)
  vérifiant le module actif à la date du jour; erreur typée `ModuleInactif` (404); validation de la
  `configuration` contre `module_catalogue.schema_configuration`; contrôle des dépendances dans les
  deux sens; événement `ModuleActive` / `ModuleDesactive` consommé par la navigation (US-105), les
  rôles (US-204, suspension des permissions) et le cache des référentiels.

## 3. Règles métier

- **RG-104-1** Activer un module exige que toutes ses dépendances soient actives à la même date d'effet (`DependanceInactive`, message nommant le module manquant).
- **RG-104-2** Désactiver un module dont dépend un module actif est refusé (`ModuleRequisParUnAutre`).
- **RG-104-3** Un module est actif pour un tenant ssi `actif = true` et `aujourd'hui ∈ [effectif_du, effectif_au]` (horloge injectée).
- **RG-104-4** La désactivation **ne supprime aucune donnée** : API refusées (`ModuleInactif`), écrans masqués, export toujours possible (US-303).
- **RG-104-5** Réactiver restitue les données à l'identique.
- **RG-104-6** La configuration est validée par le JSON Schema du module; invalide → `ConfigurationInvalide` avec chemin du champ fautif.
- **RG-104-7** Le module `ia-assistance` ne peut être activé sans `AUTORISATION_IA` en vigueur pour ce tenant (US-310).
- **RG-104-8** Les modules socle (`plateforme`, `identite`) sont toujours actifs et non désactivables.

## 4. Données

| Table | Colonnes |
|---|---|
| `tenant_module` | `tenant_id`, `module_cle`, `actif`, `effectif_du`, `effectif_au`, `configuration` jsonb, `modifie_par`, `modifie_a`, `version` |
| `historique_tenant_module` | instantané par changement (auteur, motif) |

Attribut de catalogue : `socle` bool (déclaré par le `DescripteurDeModule`).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/plateforme/tenants/{id}/modules` | `plateforme.administrer` | plateforme | `TenantIntrouvable` |
| PUT | `/api/plateforme/tenants/{id}/modules/{cle}` | idem | plateforme | `DependanceInactive`, `ModuleRequisParUnAutre`, `ConfigurationInvalide`, `AutorisationIAManquante`, `ModuleSocle`, `ConflitDeVersion` |
| GET | `/api/moi/modules` | session | identite | — (modules actifs du tenant courant) |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Super-admin | Événement début | Ouvrir l'onglet Modules du tenant | SA-02 | lit `tenant_module`, catalogue | `plateforme.administrer` | 2 |
| 2 | Super-admin | Tâche utilisateur | Basculer un module, fixer date d'effet, configuration | SA-02 | — | idem | 3 |
| 3 | Système | Tâche service | Vérifier dépendances, schéma, autorisation IA | — | lit catalogue, `autorisation_ia` | — | 4 |
| 4 | Système | Passerelle XOR | Conforme ? | — | — | — | 5 / 2 (erreurs affichées) |
| 5 | Super-admin | Tâche utilisateur | Confirmer (dialogue récapitulant permissions suspendues) | SA-02 | — | idem | 6 |
| 6 | Système | Tâche service | Enregistrer, historiser, publier l'événement | — | écrit `tenant_module`, audit | — | 7 |
| 7 | Système | Événement fin (message) | Navigation, rôles et caches recalculés | — | — | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Activation avec dépendance manquante
  Étant donné un tenant où "sad-planification" est inactif
  Quand le super-admin active "sad-terrain"
  Alors l'erreur "DependanceInactive" nomme "sad-planification"

Scénario: Désactivation sans perte
  Étant donné 12 visites enregistrées dans "sad-planification"
  Quand le module est désactivé puis réactivé
  Alors les 12 visites sont restituées à l'identique

Scénario: API d'un module inactif
  Étant donné "telesurveillance" inactif pour le tenant A
  Quand un intervenant du tenant A appelle /api/mesures
  Alors la réponse est 404 avec la clé "erreur.module-indisponible"

Scénario: Autre tenant non affecté
  Alors le module reste actif pour le tenant B

Scénario: Accessibilité
  Alors les interrupteurs ont un nom accessible et un état annoncé, dialogue de confirmation au focus piégé puis restitué, aucune violation axe-core, 4 largeurs
```

## 8. Tests

- Unitaires : `ActivationDeModule` (dépendances, dates, socle) — 100 %.
- Intégration Testcontainers : garde sur un cas d'utilisation réel de chaque module existant.
- ArchUnit : `ToutCasDUtilisationDeclareSonExigence` (incluant le module).
- Contrat de port : `DepotModulesDuTenant` (JPA + double).
- E2E : bascule et disparition de l'entrée de menu (avec US-105). PIT ≥ 90 % sur la garde.

## 9. Impact gitnexus

```bash
gitnexus impact ContexteAutorisation -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/partage/ContexteAutorisation.java   # 13 symboles, 90 flux — CRITICAL
gitnexus detect-changes
```

Stratégie : ajouter `exiger(Exigence)` à côté de `exigerUnDes(Role...)`, migrer les cas d'utilisation module par module, puis supprimer l'ancienne méthode (ArchUnit l'interdit en fin de migration).

## 10. Risques et questions ouvertes

- Performance : la vérification par requête doit passer par un cache invalidé par événement.
- Q : la désactivation d'un module en cours de contrat est-elle un « retrait de fonctionnalité » au sens du Contrat 13.03 d ? (Non si demandée par l'établissement — tracer la demande.)
- ADR requis : ADR-0005.
