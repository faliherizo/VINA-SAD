# US-102 — Ouvrir et déléguer le premier compte administrateur d'un tenant

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` |
| Force | MANDAT (DYN-SA-03) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-101 |
| ADR | — (s'appuie sur ADR-0007) |
| Maquette | SA-02 (onglet « Administrateurs ») |
| Écarts couverts | G-12 (partiel) |

> **Statut (2026-11-16)** : incrément 1 livré — ouverture par l'exploitant, mot de passe provisoire, écran SA-02 « Administrateurs ». Reste : invitation par lien (RG-102-3), rôle dynamique, dernier administrateur, journal plateforme. Voir le [journal de réalisation](../03_journal_realisation.md#us-102--premier-compte-dadministration-dun-tenant-incrément-1-fait-2026-11-16).

> Chemins abrégés : `domain/…`, `application/…`, `infrastructure/…` sous `telesoin-api/telesoin-<couche>/src/main/java/ca/vinaitsolution/telesoin/`.

## 1. Récit

En tant que **super-administrateur**, je veux créer le premier compte administrateur d'un tenant
nouvellement inscrit et lui transmettre un lien d'activation, afin que l'établissement gère ensuite
lui-même ses comptes, rôles et référentiels sans que l'exploitant y ait accès.

## 2. Analyse

- **Existant** : `application/identite/GererLesComptes.java` (l. ~194-201) empêche d'accorder
  `ROLE_TS_SUPER_ADMIN` sans le détenir et permet au super-admin d'ouvrir un compte
  `ROLE_TS_ADMINISTRATION`; `infrastructure/web/AdministrationComptesController.java` expose
  `/api/administration/comptes` (création, réinitialisation, désactivation, réactivation).
  Le mot de passe initial est saisi; MFA TOTP disponible (`domain/identite/SecondFacteur.java`).
- **Manque** : le rôle « administrateur du tenant » devient un **rôle dynamique** créé par le modèle
  appliqué (US-106) avec la permission `compte.administrer`; le super-admin choisit ce rôle parmi
  ceux marqués `est_modele` + attribut `est_administration`; invitation par lien à usage unique
  plutôt que mot de passe saisi; possibilité d'ouvrir **plusieurs** administrateurs (continuité).

## 3. Règles métier

- **RG-102-1** Le super-admin ne peut attribuer qu'un rôle de tenant dont l'attribut `est_administration = true`; tout autre rôle → `RoleNonAttribuableParLaPlateforme`.
- **RG-102-2** Le super-admin ne peut se créer de compte dans un tenant, ni s'attribuer un rôle de tenant.
- **RG-102-3** Le lien d'activation est à usage unique, expire après `parametre(plateforme.duree-invitation)` (défaut 72 h) et impose l'enrôlement MFA.
- **RG-102-4** Le tenant doit être dans un état dont `ouvre_sessions = true` ou `est_initial = true`.
- **RG-102-5** Un tenant doit conserver au moins un administrateur actif; la désactivation du dernier est refusée (`DernierAdministrateur`).
- **RG-102-6** Chaque ouverture est inscrite au journal plateforme, visible par le tenant (DYN-SA-09).

## 4. Données

| Table | Colonnes |
|---|---|
| `compte` (existant `CompteUtilisateur`) | `tenant_id`, `identifiant`, `courriel`, `etat`, `invitation_jeton_empreinte`, `invitation_expire_a` |
| `attribution_role` | `compte_id`, `role_id`, `portee_type_id` (valeur `tenant`), `valide_du`, `attribue_par` |
| `role` | attribut `est_administration` (dans `attributs` du rôle modèle) |

| Paramètre | Type | Défaut |
|---|---|---|
| `plateforme.duree-invitation` | DUREE (1..168 h) | 72 h |

Permissions : `plateforme.administrer` (plateforme), `compte.administrer` (déclarée par le module `identite`).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/plateforme/tenants/{id}/administrateurs` | `plateforme.administrer` | plateforme | `TenantIntrouvable` |
| POST | `/api/plateforme/tenants/{id}/administrateurs` | idem | plateforme | `RoleNonAttribuableParLaPlateforme`, `TenantNonOuvert`, `CourrielDejaUtilise` |
| POST | `/api/plateforme/tenants/{id}/administrateurs/{cid}/invitation` | idem | plateforme | `CompteDejaActive` |
| POST | `/api/activation/{jeton}` | publique (jeton) | identite | `InvitationExpiree`, `InvitationDejaUtilisee` |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Super-admin | Événement début | Ouvrir onglet Administrateurs | SA-02 | lit comptes admin | `plateforme.administrer` | 2 |
| 2 | Super-admin | Tâche utilisateur | Saisir nom, courriel, rôle d'administration | SA-02 | — | idem | 3 |
| 3 | Système | Tâche service | Créer compte + jeton, journaliser | — | écrit `compte`, `attribution_role`, audit | — | 4 |
| 4 | Système | Tâche d'envoi | Envoyer le lien d'activation | — | gabarit US-209 | — | 5 |
| 5 | Admin tenant | Événement message | Ouvrir le lien | Activation | lit jeton | — | 6 |
| 6 | Admin tenant | Tâche utilisateur | Définir mot de passe, enrôler MFA | Activation | écrit compte, second facteur | — | 7 |
| 7 | Système | Passerelle XOR | Jeton valide et non expiré ? | — | — | — | Fin / 4 (réémission) |

## 7. Critères d'acceptation

```gherkin
Scénario: Ouverture du premier administrateur
  Étant donné un tenant "SQ-BSL" à l'état initial et le rôle modèle "Administrateur" (est_administration)
  Quand le super-admin ouvre le compte "admin.bsl" avec ce rôle
  Alors un lien d'activation à usage unique est envoyé et le journal plateforme l'indique

Scénario: Rôle clinique refusé
  Quand le super-admin tente d'attribuer le rôle "Infirmière"
  Alors l'erreur "RoleNonAttribuableParLaPlateforme" est retournée (403)

Scénario: Lien expiré
  Étant donné une invitation émise il y a 73 h
  Quand l'administrateur ouvre le lien
  Alors un message explique l'expiration et comment en demander un nouveau

Scénario: Dernier administrateur
  Quand on désactive l'unique administrateur actif
  Alors l'erreur "DernierAdministrateur" est affichée

Scénario: Accessibilité
  Alors l'onglet Administrateurs et l'écran d'activation n'ont aucune violation axe-core, clavier complet, 4 largeurs sans chevauchement
```

## 8. Tests

- Unitaires : règles RG-102-1..5 (domaine 100 %), horloge injectée pour l'expiration.
- Intégration Testcontainers : jeton stocké uniquement sous forme d'empreinte; RLS sur `compte`.
- ArchUnit : `GererLesComptes` n'importe plus l'énumération `Role` (remplacée par permissions).
- E2E : parcours complet super-admin → activation. Mutation PIT sur la validation de jeton.

## 9. Impact gitnexus

```bash
gitnexus impact CompteUtilisateur -f telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/identite/CompteUtilisateur.java   # 18 symboles, 6 directs, 6 flux — CRITICAL
gitnexus context GererLesComptes
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Canal d'envoi du lien : courriel institutionnel du réseau autorisé ? (Contrat 10.23.03 d iii — produits autorisés.)
- Q : l'établissement veut-il fédérer l'identité (IdP du réseau) dès l'ouverture ? Si oui, l'invitation devient une liaison de compte fédéré.
