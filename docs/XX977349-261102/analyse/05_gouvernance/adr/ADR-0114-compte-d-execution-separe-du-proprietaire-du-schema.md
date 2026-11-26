# ADR-0114 — Compte d'exécution de l'API séparé du compte propriétaire du schéma

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **18.11** (inventaire des comptes; Q-18.11b), en appui de **13.9** (RLS, ADR-0090) et
  **16.14** (journal en ajout seul, ADR-0013)
- **S'appuie sur** : ADR-0090 (rôle `telesoin_application` endossé à chaque connexion), ADR-0053, ADR-0107
- **Migration** : aucune (le rôle applicatif vient de la Liquibase 130; le compte d'exécution, d'un script)
- **Story** : US-470

## Contexte et problème

L'API se connectait sous le compte qui possède le schéma, lui-même super-utilisateur dans la pile Docker
(`POSTGRES_USER`). ADR-0090 lui fait endosser `telesoin_application` à chaque emprunt (`set role`), mais une injection
SQL qui exécuterait `reset role` retrouverait les droits du compte de **connexion** : modifier le schéma, lever la RLS,
désactiver les déclencheurs d'ajout seul du journal et des registres.

## Facteurs de décision

- Le compte que l'API présente à la base ne doit rien posséder ni rien pouvoir créer.
- Les migrations Liquibase au démarrage restent possibles (un seul geste de déploiement).
- Une base existante se convertit sans export ni restauration, de façon rejouable.
- La séparation se vérifie au démarrage, pas seulement dans un guide.

## Décision

1. **Deux comptes**. Le propriétaire (`TELESOIN_BD_UTILISATEUR`) n'exécute que les migrations
   (`spring.liquibase.url/user/password` du profil `prod`, sans repli). L'API se connecte sous le compte d'exécution
   (`TELESOIN_BD_EXECUTION_UTILISATEUR`, `telesoin_execution` par défaut) : `LOGIN`, ni super-utilisateur, ni
   `CREATEROLE`/`CREATEDB`/`REPLICATION`/`BYPASSRLS`, membre du seul `telesoin_application`, sans `CREATE` sur la base
   ni sur le schéma `public`, sans `TEMPORARY` (une table temporaire masquerait une table de l'application).
2. **Script rejouable** `outils/sauvegarde/base/compte-d-execution.sh` (dans l'image de la base), exécuté par le service
   Compose `compte-d-execution` avant l'API à chaque démarrage : crée ou remet en conformité le compte (retire toute
   autre appartenance), change son mot de passe s'il a changé, refuse un compte qui possède déjà des objets, un nom ou
   un mot de passe égal à ceux du propriétaire (code 64). Le mot de passe passe par l'environnement (`\getenv`), jamais
   par la ligne de commande, et n'est pas consigné au journal du serveur.
3. **Garde au démarrage** `GardeDuCompteDExecution` (`telesoin.cloisonnement.compte-d-execution-separe`, vrai en
   `prod`) : sur une connexion de l'application, `session_user` ne doit avoir aucun des droits énumérés ci-dessus ni
   être membre d'un propriétaire d'objet; sinon l'API refuse de démarrer en nommant chaque droit en trop.
4. Le contournement `MIGRATION` (« droits du propriétaire ») ne rend plus, sur la source de l'application, que les
   droits du compte d'exécution : il ne sert plus qu'aux migrations, qui ont leur propre connexion.

## Options écartées

- **Migrations hors de l'API** (tâche Liquibase distincte, l'API ignorant le secret du propriétaire) : meilleure
  séparation des secrets, mais une seconde image ou un second mode de démarrage; laissée en évolution (ci-dessous).
- **`FORCE ROW LEVEL SECURITY`** sur le propriétaire : ne retire pas le DDL ni la désactivation des déclencheurs.
- **Révoquer les droits du propriétaire après migration** : la migration suivante échouerait.

## Conséquences

- Positives : preuve sur PostgreSQL (`ComptesDeLaBaseSeparesSurPostgresTest`, 30 essais) que l'application entière
  démarre et travaille sous le compte d'exécution, et que ce compte ne peut ni DDL (table, temporaire, schéma, rôle,
  base, fonction, colonne), ni lever la RLS ou une politique, ni désactiver **aucun** déclencheur, ni tronquer une table
  à déclencheur, ni modifier ou supprimer une entrée du journal, ni endosser le propriétaire, ni
  `session_replication_role`, ni réécrire `databasechangelog`, ni lire le sel de pseudonymisation; BDD US-470.
- Négatives : l'API détient encore le secret du propriétaire pour les migrations du démarrage; une compromission de
  l'hôte de l'API le livre. Une installation existante doit ajouter `TELESOIN_BD_EXECUTION_MOTDEPASSE` à son `.env`
  (la pile refuse de démarrer sans lui).
- Migration d'une base existante : `docs/deploiement/01-ovh-vps.md` § 7.1.

## Décisions à faire valider

1. Garder les migrations au démarrage de l'API (secret du propriétaire présent dans son environnement) ou les sortir
   dans une tâche de déploiement distincte.
