# ADR-0003 — Cloisonnement par colonne tenant + Row Level Security PostgreSQL

- **Statut** : Accepté — réalisé et précisé par [ADR-0090](ADR-0090-securite-au-niveau-des-lignes-realisee.md) (colonne `etablissement`, variable `telesoin.etablissement`, rôle `telesoin_application` endossé par `set role`, contournements nommés)
- **Date** : 2026-11-16
- **Stories** : US-101, toutes les stories créant des tables

## Contexte et problème

Contrat 10.23.03 d) i) : communiquer les renseignements de santé uniquement aux personnes qui
doivent en prendre connaissance. Exigence DYN-TX-05 : le tenant vient de la session et la base
l'applique en défense en profondeur. Dans `telesoin`, le filtre est **applicatif** : chaque requête
des adaptateurs `infrastructure/persistance/*Jpa.java` filtre l'établissement. Un oubli dans une
seule requête suffit à exposer un autre tenant (ADR-0001, conséquence négative).

## Facteurs de décision

- Défense en profondeur sans dépendre de la discipline de chaque requête.
- Compatibilité Spring Data JPA et pool de connexions.
- Coût de performance acceptable.
- Testabilité sur la vraie base (Testcontainers).

## Options envisagées

1. **Colonne `tenant_id` + politiques RLS PostgreSQL alimentées par `SET LOCAL app.tenant_id`** (retenue).
2. Filtre applicatif seul (actuel), renforcé par des tests.
3. Filtre Hibernate (`@Filter`) activé par intercepteur.
4. Schéma par tenant (`search_path`).

## Décision

Option 1, en complément du filtre applicatif existant (qui reste pour la lisibilité et les index) :

- chaque table de tenant a `tenant_id uuid not null` et `ENABLE ROW LEVEL SECURITY` +
  `FORCE ROW LEVEL SECURITY`, politique `tenant_id = current_setting('app.tenant_id')::uuid`;
- un intercepteur transactionnel exécute `SET LOCAL app.tenant_id` à partir du contexte de session;
- l'application se connecte avec un rôle **non propriétaire** des tables (la RLS ne s'applique pas au
  propriétaire);
- les traitements plateforme (catalogue, registre) utilisent un rôle distinct, sans accès aux tables
  cliniques.

## Conséquences

**Positives** : une requête sans tenant positionné ne lit rien; une erreur de code ne devient pas une fuite.
**Négatives** : chaque migration doit déclarer sa politique; requêtes multi-tenant du super-admin
limitées aux tables plateforme; légère surcharge (index sur `tenant_id` en tête des index composites).

## Conformité

- Test de schéma : toute table possédant `tenant_id` a `relrowsecurity = true` et `relforcerowsecurity = true`.
- Test Testcontainers : connexion applicative sans `app.tenant_id` → 0 ligne; avec tenant A → aucune ligne de B.
- ArchUnit : aucun appel `@Query(nativeQuery=true)` sans paramètre de tenant hors liste blanche commentée.

## Liens

ADR-0001 · Contrat 10.23.03 · DYN-TX-05.
