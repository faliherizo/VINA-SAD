# US-204 — Gérer des rôles dynamiques composés de permissions de modules

| Champ | Valeur |
|---|---|
| Épopée | EP-2 Paramétrage dynamique du tenant |
| Module | `identite` (socle) |
| Force | MANDAT (DYN-TA-05) + SOURCE (Contrat 10.23.03 d i : accès limité aux personnes qui doivent connaître) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-103 |
| ADR | ADR-0007 |
| Maquette | TA-03 (rôles et attributions) |
| Écarts couverts | G-12, et l'énumération `Role` (63 fichiers API, 8 UI) |

## 1. Récit

En tant qu'**administrateur du tenant**, je veux composer les rôles de mon établissement à partir des
permissions des modules actifs et les attribuer avec une portée (équipe, territoire), afin que chaque
personne n'accède qu'à ce que sa fonction exige.

## 2. Analyse

- **Existant** : `domain/partage/Role.java` — énumération de 10 rôles (`ROLE_TS_INTERVENANT` …
  `ROLE_TS_SUPER_ADMIN`) avec règle de licence codée; `ContexteAutorisation.exigerUnDes(Role...)`;
  UI : `ROLES_ACCORDABLES` (`fonctionnalites/administration/administration.ts:15`), `ROLES_CONNUS`
  (`noyau/session.ts:272`). Aucune portée : un intervenant voit selon d'autres règles (équipes,
  consentements).
- **Manque** : `permission_catalogue` (déclaré par modules), `role`, `libelle_role`, `role_permission`,
  `attribution_role` avec portée (06 §6.5); garde `Exigence.de(module, permission, portée)`; rôles
  modèles fournis par US-106 reproduisant les 9 rôles de tenant actuels (transition sans rupture).

## 3. Règles métier

- **RG-204-1** Un rôle ne contient que des permissions de modules actifs; activer une permission d'un module inactif → `PermissionDeModuleInactif`.
- **RG-204-2** Désactiver un module suspend (sans supprimer) ses permissions dans les rôles; la réactivation les restaure.
- **RG-204-3** La permission plateforme `plateforme.administrer` n'est attribuable à aucun rôle de tenant.
- **RG-204-4** Une attribution porte une portée (`type-portee`) et une période; hors période elle n'accorde rien.
- **RG-204-5** Un admin ne peut s'attribuer à lui-même une permission qu'il ne détient pas (anti-escalade, `EscaladeDePrivilege`).
- **RG-204-6** Les permissions marquées `sensible` (accès à des renseignements de santé) exigent un motif d'attribution consigné.
- **RG-204-7** Toute modification de rôle/attribution est journalisée (US-301) et effective à la requête suivante (cache invalidé).
- **RG-204-8** Un rôle utilisé ne se supprime pas : il se désactive.

## 4. Données

`permission_catalogue`, `role`, `libelle_role`, `role_permission`, `attribution_role` (06 §6.5). Attributs de rôle : `consomme_licence`, `est_administration`, `est_modele`.

Permissions déclarées par `identite` : `compte.administrer`, `role.administrer`, `role.attribuer`.
Type de référentiel : `type-portee` (US-201) ; `motif-attribution` (attribut `exige_justificatif` bool).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/admin/permissions` | `role.administrer` | identite | — (permissions des modules actifs, groupées par module) |
| GET / POST | `/api/admin/roles` | `role.administrer` | identite | `CodeDejaUtilise`, `PermissionDeModuleInactif`, `PermissionPlateformeInterdite` |
| PUT | `/api/admin/roles/{id}` | idem | identite | `ConflitDeVersion`, `EscaladeDePrivilege` |
| POST | `/api/admin/roles/{id}/desactivation` | idem | identite | `RoleAdministrationRequis` |
| GET / POST | `/api/admin/comptes/{id}/attributions` | `role.attribuer` | identite | `PorteeInvalide`, `PlafondDeLicencesAtteint`, `MotifRequis` |
| DELETE | `/api/admin/comptes/{id}/attributions/{aid}` | idem | identite | `DernierAdministrateur` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Admin tenant | Événement début | Ouvrir « Rôles » | TA-03 | lit rôles | `role.administrer` | 2 |
| 2 | Admin tenant | Tâche utilisateur | Créer / modifier un rôle : libellés, permissions par module | TA-03 | — | idem | 3 |
| 3 | Système | Tâche service | Vérifier modules actifs, anti-escalade | — | lit catalogue | — | 4 |
| 4 | Système | Tâche service | Enregistrer, versionner, journaliser | — | écrit `role`, `role_permission` | — | 5 |
| 5 | Admin tenant | Tâche utilisateur | Attribuer le rôle à un compte avec portée, période, motif | TA-03 | — | `role.attribuer` | 6 |
| 6 | Système | Passerelle XOR | Plafond de licences / motif requis ? | — | — | — | 7 / erreur |
| 7 | Système | Événement fin | Permissions effectives recalculées | — | écrit `attribution_role` | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Créer un rôle "Infirmière SAD"
  Étant donné les modules "sad-planification" et "sad-notes" actifs
  Quand je compose un rôle avec "visite.consulter", "note.rediger", "note.signer"
  Alors un compte qui reçoit ce rôle sur l'équipe "SAD Rimouski" voit les visites de cette équipe seulement

Scénario: Portée respectée
  Quand ce compte demande une visite de l'équipe "SAD Matane"
  Alors l'API répond 403 "HorsPortee"

Scénario: Anti-escalade
  Quand un admin sans "note.signer" ajoute cette permission à son propre rôle
  Alors l'erreur "EscaladeDePrivilege" est retournée

Scénario: Transition sans rupture
  Étant donné le modèle de rôles reproduisant ROLE_TS_INTERVENANT … ROLE_TS_ADMINISTRATION
  Alors les 553 scénarios E2E existants restent verts après migration

Scénario: Accessibilité TA-03
  Alors la matrice permissions × modules est un tableau à en-têtes de ligne et de colonne, cases à cocher nommées, aucune violation axe-core, 4 largeurs sans débordement horizontal (bascule en liste sous 768 px)
```

## 8. Tests

- Unitaires : `Role`, `AttributionDeRole`, calcul des permissions effectives par portée — 100 %.
- Intégration Testcontainers : 3 portées × 2 tenants; invalidation du cache.
- ArchUnit : l'énumération `Role` n'est plus référencée (fin de migration); aucun cas d'utilisation sans `exiger`.
- Test de LSP : `DepotRoles` JPA + double. E2E TA-03. PIT ≥ 90 % sur la garde.

## 9. Impact gitnexus

```bash
gitnexus impact ContexteAutorisation -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/partage/ContexteAutorisation.java   # 13 symboles, 90 flux — CRITICAL
gitnexus impact Role -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/partage/Role.java   # résultat 0/UNKNOWN : énumération non résolue — 63 fichiers API par grep
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Migration progressive obligatoire (90 flux) : coexistence `exigerUnDes(Role)` / `exiger(Exigence)` le temps de migrer.
- Q : l'établissement souhaite-t-il des rôles fournis par le réseau (gabarits provinciaux) ?
- ADR requis : ADR-0007.
