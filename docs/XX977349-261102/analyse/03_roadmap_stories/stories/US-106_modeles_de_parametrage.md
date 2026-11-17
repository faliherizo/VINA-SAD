# US-106 — Gérer les modèles de paramétrage et les appliquer à un tenant

| Champ | Valeur |
|---|---|
| Épopée | EP-1 Plateforme et espace super-administrateur |
| Module | `plateforme` |
| Force | MANDAT (DYN-SA-07, DYN-TX-03) |
| Priorité / Release | P1 / R2 |
| Dépend de | US-201, US-204 |
| ADR | ADR-0009 |
| Maquette | SA-04 (modèles) |
| Écarts couverts | G-08 |

## 1. Récit

En tant que **super-administrateur**, je veux préparer des modèles (jeux de référentiels, rôles,
paramètres, formulaires, workflows) et les appliquer à un tenant à son ouverture, afin qu'un
établissement démarre avec un paramétrage cohérent qu'il pourra ensuite modifier librement.

## 2. Analyse

- **Existant** : le contenu de référence est inséré **par migration Liquibase** :
  `telesoin-bootstrap/src/main/resources/db/changelog/003-donnees-reference.sql` (règles d'alerte,
  questionnaires), et la démonstration par 004, 014, 019, 020, 022, 024, 026. Tout tenant hérite du
  même contenu, et la démonstration est mêlée au schéma.
- **Manque** : tables `modele_parametrage`, `application_modele` (06 §6.8); format de contenu jsonb
  versionné et validé; application **idempotente** par `(type, code)`; rapport d'application;
  conversion des changelogs de données en deux modèles : `socle-sad-quebec` (production) et
  `demonstration` (jamais appliqué en production); export d'un tenant **en modèle** (réutiliser un
  paramétrage validé chez un autre établissement).

## 3. Règles métier

- **RG-106-1** Un modèle publié est immuable; toute modification crée une nouvelle version.
- **RG-106-2** L'application est idempotente : une valeur existante `(type, code)` n'est pas écrasée, sauf option « aligner » qui crée une nouvelle version de la valeur et la trace.
- **RG-106-3** Seuls les éléments des **modules actifs** du tenant sont appliqués; les autres sont listés « ignorés » au rapport.
- **RG-106-4** Le modèle est validé avant application (schémas d'attributs, permissions existantes au catalogue, références internes résolues); invalide → `ModeleInvalide` avec liste d'erreurs.
- **RG-106-5** Un modèle marqué `demonstration` ne peut être appliqué qu'à un tenant dont l'attribut d'état `est_demonstration = true` (sinon `ModeleDeDemonstrationInterdit`).
- **RG-106-6** Un modèle ne contient **aucune donnée de santé**, ni compte nominatif.

## 4. Données

| Table | Colonnes |
|---|---|
| `modele_parametrage` | `id`, `code`, `version`, `description`, `est_demonstration`, `contenu` jsonb, `publie_a`, `publie_par` |
| `application_modele` | `tenant_id`, `modele_id`, `modele_version`, `mode` (`AJOUTER`/`ALIGNER`), `applique_par`, `applique_a`, `rapport` jsonb |

Contenu jsonb : `referentiels[]`, `roles[]` (permissions par clé), `parametres[]`, `formulaires[]`, `workflows[]`, `gabarits_notification[]`. Attribut ajouté au référentiel `etat-tenant` : `est_demonstration` bool.

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| GET / POST | `/api/plateforme/modeles` | `plateforme.administrer` | plateforme | `ModeleInvalide` |
| POST | `/api/plateforme/modeles/{id}/publication` | idem | plateforme | `ModeleDejaPublie` |
| POST | `/api/plateforme/tenants/{id}/applications-modele?simulation=true` | idem | plateforme | `ModeleInvalide`, `ModeleDeDemonstrationInterdit` |
| GET | `/api/plateforme/tenants/{id}/applications-modele` | idem | plateforme | — |
| POST | `/api/plateforme/tenants/{id}/export-modele` | idem | plateforme | — (paramétrage seulement, sans données) |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Super-admin | Événement début | Choisir un modèle publié pour un tenant | SA-04 | lit modèles | `plateforme.administrer` | 2 |
| 2 | Système | Tâche service | Simuler : valider, calculer ajouts / ignorés / conflits | SA-04 | lit tenant, catalogue | — | 3 |
| 3 | Super-admin | Tâche utilisateur | Lire l'aperçu, choisir AJOUTER ou ALIGNER | SA-04 | — | idem | 4 |
| 4 | Super-admin | Passerelle XOR | Confirmer ? | — | — | — | 5 / Fin |
| 5 | Système | Tâche service | Appliquer en une transaction, enregistrer le rapport | — | écrit référentiels, rôles, paramètres, définitions | — | 6 |
| 6 | Système | Événement fin | Caches invalidés, journal plateforme | — | audit | — | Fin |

## 7. Critères d'acceptation

```gherkin
Scénario: Application idempotente
  Étant donné le modèle "socle-sad-quebec" v1 appliqué au tenant A
  Quand il est appliqué une seconde fois en mode AJOUTER
  Alors le rapport indique 0 ajout et aucune valeur n'est modifiée

Scénario: Modules inactifs ignorés
  Étant donné "parc" inactif pour le tenant
  Alors les référentiels du module "parc" apparaissent "ignorés" dans l'aperçu

Scénario: Démonstration interdite en production
  Quand j'applique "demonstration" à un tenant de production
  Alors l'erreur "ModeleDeDemonstrationInterdit" est affichée

Scénario: Liquibase sans données
  Alors aucun changelog ne contient d'instruction insert (test de source)

Scénario: Accessibilité SA-04
  Alors l'aperçu (tableau ajouts/ignorés/conflits) n'a aucune violation axe-core, résumé annoncé par une région live, 4 largeurs
```

## 8. Tests

- Unitaires : `ApplicationDeModele` (idempotence, modes, filtrage par module) — 100 %.
- Intégration Testcontainers : application transactionnelle (échec partiel = annulation complète).
- Contrat : lecteur de contenu de modèle versionné (v1 lisible après v2).
- Test de source sur les changelogs. E2E SA-04. PIT ≥ 90 %.

## 9. Impact gitnexus

```bash
gitnexus query "données de référence règles d'alerte"   # consommateurs des données de 003-donnees-reference.sql
gitnexus context GererLesEtablissements                 # point d'appel après inscription
gitnexus detect-changes
```

## 10. Risques et questions ouvertes

- Les bases déjà initialisées par les changelogs 003/004 : prévoir un changelog de **retrait** conditionnel et une application du modèle équivalente pour l'existant.
- Q : les deux établissements partageront-ils un modèle commun « Est-du-Québec » ?
- ADR requis : ADR-0009.
