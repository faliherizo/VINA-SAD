# US-105 — Calculer la navigation et les gardes côté serveur

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `identite` (socle) |
| Force | MANDAT (DYN-TX-04) |
| Priorité / Release | P0 / R1 |
| Dépend de | US-104, US-204 |
| ADR | ADR-0008 |
| Maquette | Toutes (menu principal), page « Module indisponible » |
| Écarts couverts | G-07, G-12 |

## 1. Récit

En tant qu'**utilisateur d'un établissement**, je veux ne voir dans le menu que les écrans des modules
actifs de mon établissement que mes rôles m'ouvrent, afin de ne jamais tomber sur une fonction refusée
— et en tant qu'**équipe produit**, je veux une seule source de vérité des droits, celle du serveur.

## 2. Analyse

- **Existant** : `telesoin-ui/src/app/noyau/plan-de-navigation.ts` déclare `PLAN_DE_NAVIGATION`
  constant dont les rôles « reproduisent ceux qu'applique le serveur » (double source de vérité);
  `noyau/garde-role.ts` et `noyau/a-un-role.ts` testent des rôles en dur; `noyau/session.ts:272`
  `ROLES_CONNUS`; type `Role` dans `noyau/contexte-utilisateur.ts:4`. Côté serveur,
  `infrastructure/securite/ConfigurationSecurite.java` (l. ~213) filtre par `hasAuthority`.
- **Manque** : `GET /api/moi/navigation` construit à partir des `EntreeDeNavigation` déclarées par
  chaque `DescripteurDeModule` (US-103), filtrées par modules actifs (US-104) et permissions effectives
  (US-204); directive UI `*tsSiPermission="'cle'"` alimentée par `GET /api/moi/permissions`; garde de
  route générique lisant la permission exigée dans les données de la route, pas un rôle.

## 3. Règles métier

- **RG-105-1** Une entrée de menu apparaît ssi son module est actif **et** l'utilisateur détient sa permission dans au moins une portée.
- **RG-105-2** Les libellés et précisions sont des clés i18n résolues dans la langue de l'utilisateur.
- **RG-105-3** Le regroupement et l'ordre des entrées sont déclarés par le module (`groupe_cle`, `ordre`); le tenant peut réordonner les groupes via le paramètre `interface.ordre-groupes-menu` (US-205).
- **RG-105-4** Une URL d'un module inactif affiche la page « Module indisponible » (pas d'écran blanc, pas d'erreur technique).
- **RG-105-5** Le masquage UI n'est **jamais** la sécurité : l'API refuse indépendamment (US-104).
- **RG-105-6** Le menu est recalculé à chaque changement de session, de rôle ou d'activation (ETag).

## 4. Données

Aucune table nouvelle : lecture de `module_catalogue` (entrées déclarées), `tenant_module`, `attribution_role`, `role_permission`.

| Paramètre | Type | Défaut |
|---|---|---|
| `interface.ordre-groupes-menu` | TEXTE (liste de clés de groupe) | ordre déclaré par les modules |

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET | `/api/moi/navigation` | session | identite | `NonAuthentifie`, `TenantSuspendu` |
| GET | `/api/moi/permissions` | session | identite | idem |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Utilisateur | Événement début | Se connecter | Connexion | — | — | 2 |
| 2 | UI | Tâche service | Demander navigation + permissions | — | — | session | 3 |
| 3 | Serveur | Tâche service | Intersecter entrées déclarées × modules actifs × permissions | — | lit catalogue, tenant_module, rôles | — | 4 |
| 4 | UI | Tâche service | Construire le menu, enregistrer les gardes de route | Menu | — | — | 5 |
| 5 | Utilisateur | Tâche utilisateur | Naviguer | Écran cible | — | permission de l'écran | 6 |
| 6 | UI | Passerelle XOR | Route autorisée ? | — | — | — | Écran / « Module indisponible » |

## 7. Critères d'acceptation

```gherkin
Scénario: Menu filtré par module
  Étant donné "parc" inactif pour mon tenant
  Quand je me connecte avec un rôle qui contient "appareil.attribuer"
  Alors l'entrée "Parc d'appareils" n'apparaît pas

Scénario: URL directe d'un module inactif
  Quand j'ouvre /parc
  Alors la page "Module indisponible" s'affiche avec un lien vers l'accueil, titre de page explicite

Scénario: Aucune liste de rôles côté UI
  Alors le code de telesoin-ui/src/app ne contient ni PLAN_DE_NAVIGATION, ni ROLES_CONNUS, ni ROLES_ACCORDABLES (test de source)

Scénario: Accessibilité du menu
  Alors le menu est un nav nommé, les groupes sont des boutons d'ouverture avec aria-expanded, navigation clavier complète, menu déployé sans chevauchement à 390 px, aucune violation axe-core menu ouvert et fermé
```

## 8. Tests

- Unitaires : calcul de l'intersection (service applicatif) — 100 %.
- Intégration : `/api/moi/navigation` pour 3 profils × 2 tenants.
- Karma/Jasmine : garde de route générique, directive `tsSiPermission`.
- Test de source UI : absence des constantes de rôles. ArchUnit : aucun `hasAuthority("ROLE_TS_` restant.
- E2E Playwright : menu de chaque profil, 4 largeurs. PIT sur l'intersection.

## 9. Impact gitnexus

```bash
gitnexus context PLAN_DE_NAVIGATION    # importeurs du plan statique (impact non résolu par l'index : compléter par grep)
gitnexus query "garde de rôle"
gitnexus impact ConfigurationSecurite -f telesoin-api/telesoin-infrastructure/src/main/java/ca/vinaitsolution/telesoin/infrastructure/securite/ConfigurationSecurite.java
gitnexus detect-changes
```

Résultat obtenu : les constantes TypeScript (`PLAN_DE_NAVIGATION`, `ROLES_ACCORDABLES`) et `ConfigurationSecurite` renvoient un impact `UNKNOWN` — l'index ne résout pas ces usages; vérification complémentaire par `grep -rn PLAN_DE_NAVIGATION telesoin-ui/src`.

## 10. Risques et questions ouvertes

- Clignotement du menu au chargement : afficher un squelette annoncé (`aria-busy`).
- ADR requis : ADR-0008.
