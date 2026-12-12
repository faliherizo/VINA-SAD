# ADR-0213 — Base de données multi-SGBD : SQL Server d'abord, par une couche mince calquée sur vhp-persistance

- **Statut** : Accepté
- **Date** : 2026-12-10
- **Story** : US-609 (base de données multi-SGBD), demande du 2026-12-07
- **S'appuie sur** : ADR-0003 et ADR-0090 (cloisonnement par RLS PostgreSQL), ADR-0049 (compteur de débit partagé),
  ADR-0133 (hébergement de production sur Azure), ADR-0183 (catégories d'essais)
- **Plateforme** : `~/project/vhp-socle`, module `vhp-persistance` (lu, non modifié)
- **Migration** : Liquibase 251 (`251-compteur-de-debit-portable.yaml`), premier fichier portable
- **Inventaire** : [19_inventaire_sql_propre_a_postgresql.md](../../02_architecture/19_inventaire_sql_propre_a_postgresql.md)

## Contexte et problème

Télésoin tourne sur PostgreSQL seul. Son SQL natif est écrit pour PostgreSQL : `on conflict`, `limit`/`offset`,
booléens littéraux, UUID lus en objet. Le cloisonnement passe par la RLS PostgreSQL (variables de session, `set role`).
Les 192 migrations Liquibase sont du SQL PostgreSQL, avec fonctions `plpgsql`, déclencheurs et politiques.
L'organisme peut imposer SQL Server ou Oracle. La plateforme commune VINA (`vhp-socle`) sait déjà servir les trois SGBD :
`vhp-persistance` pose la portée par session (Security Policy SQL Server, VPD Oracle, RLS PostgreSQL) et offre un port
de dialecte. Un contrat d'accès aux données est vérifié sur les trois SGBD.

Il faut décider comment Télésoin devient multi-SGBD sans casser PostgreSQL, qui reste la base de démonstration (OVH) et
de production tant que l'organisme n'en a pas décidé autrement. Trois questions :

1. migrer vers `vhp-socle` module par module, ou écrire une couche d'abstraction maison;
2. comment Liquibase sert plusieurs SGBD;
3. quel second SGBD vient en premier.

### Contrainte mesurée

`vhp-socle` est compilé en **Java 25** pour **Spring Boot 4.1** (`maven.compiler.release` 25, parent
`spring-boot-starter-parent` 4.1.3). Télésoin est en **Java 21** sur **Spring Boot 3.5**. Une JVM 21 refuse les classes
de version 69, et l'autoconfiguration de `vhp-persistance` vise les API de Spring Boot 4. La dépendance directe est
donc impossible tant que Télésoin n'a pas fait sa montée de version, qui touche toute l'API (Spring Security 7,
Hibernate 7, Jackson 3) et dépasse cette story.

## Options considérées

### Q1. Abstraction

1. **Dépendre de `vhp-persistance` tout de suite**, module par module.
2. **Monter Télésoin en Java 25 / Spring Boot 4.1 d'abord**, puis adopter `vhp-persistance`.
3. **Couche maison mince, calquée sur les ports de `vhp-persistance`** (mêmes noms, même contrat, même nom de
   propriété), à remplacer par `vhp-persistance` à la montée de version.
4. **Couche maison complète et indépendante** : dialecte générique (pagination, upsert, dates…) avec un constructeur
   de requêtes.
5. **Tout passer par JPA / Hibernate**, qui connaît les dialectes, et retirer le SQL natif.

### Q2. Liquibase

- **A.** Un fichier SQL par SGBD pour chaque changement (`dbms:postgresql`, `dbms:mssql`), y compris l'historique.
- **B.** Rejouer l'historique PostgreSQL sur SQL Server après traduction automatique.
- **C.** **Historique PostgreSQL gelé, journal par SGBD, et format portable** (types de changement Liquibase en YAML,
  types divergents en propriétés par SGBD) pour chaque module porté, inclus dans les deux journaux.

### Q3. Second SGBD

- **SQL Server 2022 / Azure SQL Managed Instance**.
- **Oracle Database 23ai Free**.

## Décision

### Q1 : option 3, couche mince calquée sur `vhp-persistance`

Le paquet `ca.vinaitsolution.telesoin.infrastructure.sgbd` reprend la forme des ports du socle :

| Télésoin | `vhp-persistance` | Rôle |
|---|---|---|
| `DialecteSql` (`sgbd()`, `versBase(UUID)`, `lireUuid`) | `api.DialecteSql` | ce qui diffère pour tous les adaptateurs (UUID) |
| `DialectePostgres`, `DialecteSqlServer` | `postgresql.DialectePostgres`, `sqlserver.DialecteSqlServer` | une implantation par SGBD, même contrat |
| `telesoin.persistance.sgbd` = `postgresql` \| `sqlserver` | `vhp.persistance.sgbd` | le SGBD est une donnée de configuration |
| `ContratDuDialecteSql` (essai) | `ContratAccesDonnees` | une suite jouée sur chaque SGBD réel |

Deux ajouts propres à Télésoin, qui n'ont pas d'équivalent dans le socle :

- `SqlParSgbd` porte le SQL d'un adaptateur, en une version commune ou en une version par SGBD. Le SQL d'un module reste
  dans son adaptateur, et aucun dialecte central ne grossit à chaque module (OCP). Une instruction sans version pour le
  SGBD servi lève `SgbdNonPrisEnCharge` au lieu d'envoyer du SQL PostgreSQL à SQL Server.
- `CatalogueDesDialectes` sert de registre. Ajouter Oracle, c'est ajouter `DialecteOracle` à la liste, sans modifier
  les autres.

Le jour de la montée Java 25 / Boot 4 (lot US-609-h), `DialecteSql` et ses implantations sont remplacés par ceux du
socle. La propriété change de préfixe et garde sa valeur. `SqlParSgbd` reste, branché sur `DialecteSql.sgbd()` du
socle.

### Q2 : option C, historique gelé, journal par SGBD, format portable

- `db/changelog/db.changelog-master.yaml` reste le journal de PostgreSQL. Les migrations 001 à 250 ne changent pas :
  leurs sommes de contrôle sont celles des bases en service.
- `db/sqlserver/db.changelog-sqlserver.yaml` est le journal de SQL Server. Il ne rejoue pas l'histoire. Une base
  SQL Server part du **schéma actuel**, un module porté à la fois.
- Chaque module porté reçoit un fichier **portable** (`createTable`, `addPrimaryKey`, `createIndex` en YAML, avec
  `remarks` à la place de `comment on`). Il est numéroté dans la séquence commune (251 pour le débit) et **inclus dans
  les deux journaux**. Sur PostgreSQL, il est réservé aux SGBD portés par `dbms: mssql,oracle` (une liste positive, pour que la base H2 en mémoire
  du profil par défaut ne le joue pas non plus) quand l'historique a déjà créé l'objet.
  Un changement à venir sur un module porté s'écrit une seule fois, sans filtre, et vaut pour tous les SGBD.
- Les types qui divergent passent par une propriété Liquibase par SGBD, déclarée dans le 251 et reprise par les
  fichiers suivants. Par exemple, `horodatage` vaut `datetimeoffset(6)` sur SQL Server et `timestamp with time zone`
  ailleurs. `datetime2` est exclu : il perdrait le décalage.
- Le procédural reste du SQL par SGBD (`sqlFile` avec `dbms:`), parce qu'aucun format portable ne l'exprime :
  politiques de sécurité, fonctions, déclencheurs d'inaltérabilité.
- Le journal est choisi par `spring.liquibase.change-log`, à côté de `telesoin.persistance.sgbd`.

### Q3 : SQL Server d'abord

C'est le SGBD que `vhp-socle` sert le mieux :

- c'est la **cible de production** du socle. La configuration type de son README est `sgbd: sqlserver`. Son
  `ContexteSessionSqlServer` vise « SQL Server / Azure SQL MI ». `ScriptsSqlServer` rend le DDL Quartz de la
  planification, sans équivalent Oracle;
- son conteneur d'essai est épinglé (`ConteneursVhp.IMAGE_SQL_SERVER`) et sert de base unique d'essai (`BaseUniqueEssai`);
- la production de Télésoin est sur **Azure** (ADR-0133). Azure SQL est le SGBD géré natif d'Azure, au même titre
  qu'Azure Database for PostgreSQL. Oracle y passerait par Oracle Database@Azure, une offre à part;
- l'essai est plus léger : l'image SQL Server pèse 1,7 Go et démarre en une trentaine de secondes. Oracle Free pèse
  5,1 Go, et la VPD exige un paquet de confiance (`VHP.VHP_CTX_PKG`) créé par un administrateur.

Oracle reste prévu (lot US-609-i). Le format portable et le registre des dialectes sont faits pour l'accueillir sans
rien réécrire.

## Premier module porté : le compteur de débit

Le compteur de quotas partagé (`CompteurParFenetreJdbc`, table `compteur_de_debit`, ADR-0049) est porté en premier. Il
a une seule table, ni cloisonnement ni clé étrangère, et un contrat d'essai existait déjà
(`ContratDuCompteurParFenetre`). Il concentre pourtant le trait le plus délicat de l'inventaire : l'incrément atomique
sous concurrence.

- PostgreSQL : `insert … on conflict … do update … returning nombre`, inchangé.
- SQL Server : `merge compteur_de_debit with (holdlock) … output inserted.nombre`. Sans `holdlock`, deux sessions qui
  ouvrent la même fenêtre passent toutes deux la branche « absente », et la seconde heurte la clé primaire.

Le même contrat tourne contre trois implantations : la mémoire, PostgreSQL et SQL Server réels. Il porte sur la
concurrence (8 fils, 200 incréments, chaque rang rendu une fois) et l'oubli des fenêtres closes, bornes comprises.

## Conséquences

**Positives**

- PostgreSQL ne change pas : même journal, mêmes sommes de contrôle, même SQL pour les modules non portés. Le 251 y est
  filtré, et un essai le vérifie (`DialecteSurPostgresTest`).
- Chaque lot porte un module entier, avec ses essais sur les deux SGBD, et s'arrête vert. Un module non porté qui
  tournerait sur SQL Server le dit (`SgbdNonPrisEnCharge`, avec le nom de l'instruction) au lieu de produire une erreur
  de syntaxe.
- L'adoption de `vhp-persistance` est préparée : mêmes noms, même contrat, même valeur de propriété.

**Négatives et dettes**

- Tant que la couche maison vit à côté du socle, deux codes font la même chose. La dette se solde à la montée de version
  (US-609-h).
- **L'API entière ne démarre pas encore sur SQL Server.** Les essais SQL Server construisent les adaptateurs portés sur
  une source de données d'essai, sans contexte Spring. Le démarrage complet suppose tous les modules portés, le
  cloisonnement compris (US-609-b). *Mise à jour 2026-12-11 (US-609-g, ADR-0228)* : l'API démarre sur SQL Server
  2022 et sert un parcours HTTP complet; la suite d'intégration entière n'y est pas encore rejouée. *Mise à jour
  2026-12-11 (US-609-g, ADR-0230)* : destruction ciblée et de fin de contrat (avec l'export qu'elle produit), liste
  d'UUID du journal et garde du transport fonctionnent sur SQL Server; le SQL propre à PostgreSQL qui reste disparaît
  avec la migration des dépôts JDBC vers Spring Data JPA (lot h).
- Une base SQL Server partira du schéma actuel. Elle ne reprendra pas de données d'une base PostgreSQL. Un éventuel
  transfert de données entre SGBD serait un outil d'exploitation à part, hors de cette décision.
- Le **cloisonnement** (ADR-0090) est le plus gros lot (fait au lot b, décision détaillée dans [ADR-0223](ADR-0223-cloisonnement-sur-sql-server-par-security-policy.md)). Sur SQL Server, ce sera une Security Policy à prédicat sur
  `SESSION_CONTEXT`, comme `ContexteSessionSqlServer` du socle, et non `set role`. Le rôle applicatif sans
  `BYPASSRLS` devient un utilisateur sans `ALTER ANY SECURITY POLICY`.
- Les UUID se trient autrement sur SQL Server (`uniqueidentifier` compare d'abord les six derniers octets). Un
  `order by id` ne rend pas le même ordre que PostgreSQL : chaque module porté doit trier sur une colonne métier.

## Lots

| Lot | Contenu | État |
|---|---|---|
| US-609-a | Socle (`sgbd` : dialectes, `SqlParSgbd`, catalogue, propriété), SQL Server 2022 en Testcontainers, journal SQL Server, format portable (251), compteur de débit porté et vérifié sur les deux SGBD | ✅ 2026-12-10 |
| US-609-b | Cloisonnement sur SQL Server : Security Policy sur `SESSION_CONTEXT`, `ContexteSession` par SGBD, `CloisonnementDeLaBase` délégant au dialecte, essais d'isolation sur les deux SGBD ([ADR-0223](ADR-0223-cloisonnement-sur-sql-server-par-security-policy.md), Liquibase 270) | ✅ 2026-12-11 |
| US-609-c | Haute disponibilité : sessions Spring Session JDBC (table `SPRING_SESSION`, attribut écrit par `merge … with (holdlock)`), verrou ShedLock, échecs du flux (249), présence temps réel (`now()` → horloge injectée, upsert du dialecte); quatre contrats sur les deux SGBD ([ADR-0224](ADR-0224-haute-disponibilite-sur-sql-server.md), Liquibase 275 à 277) | ✅ 2026-12-11 |
| US-609-d | Lectures portables : UUID lus par `DialecteSql.lireUuid` (95 classes), bornes par `DialecteSql.limiter` / `paginer` (27 classes : `limit … offset …` inchangé sur PostgreSQL, `offset … rows fetch next … rows only` sur SQL Server), booléens littéraux → paramètres liés (11 classes); 98 classes JDBC sans upsert ni SQL de session, garde `LecturesPortablesArchitectureTest`; contrat du dialecte ×2 SGBD, suite PostgreSQL verte; tables de ces modules sur SQL Server au lot g ([ADR-0225](ADR-0225-lectures-portables-par-le-dialecte.md)) | ✅ 2026-12-11 |
| US-609-e | Upserts : une description `Upsert` que rédige `DialecteSql.upsert` (`on conflict` sur PostgreSQL, même cible et même geste; `merge … with (holdlock)` sur SQL Server); 30 `on conflict` de 20 classes plus les upserts des lots a et c, amorce du journal sortie de `Repositories`, lectures de ces classes portées; garde d'architecture étendue aux upserts (2 exceptions restantes, lot f); contrat de l'upsert ×2 SGBD, concurrence comprise ([ADR-0226](ADR-0226-upserts-rediges-par-le-dialecte.md)) | ✅ 2026-12-11 |
| US-609-f | Migrations procédurales : `mettre_en_ajout_seul` (refus d'altération et de troncature, propriétaire compris) sur les registres des clés et des incidents; pseudonyme identique aux deux SGBD; comptes de lecture en utilisateurs contenus, prédicat `ligne_lisible`; catalogue, bornes et requêtes analytiques au dialecte, garde d'architecture sans exception; migrations SQL Server 290 à 293; vues analytiques, fin de contrat et gardes conditionnelles au lot g, plan exécutable ([ADR-0227](ADR-0227-migrations-procedurales-sur-sql-server.md)) | 🟡 2026-12-11 (mécanisme et tables présentes; le reste attend les tables du lot g) |
| US-609-g | Démarrage complet de l'API sur SQL Server : schéma métier rédigé depuis l'état final de PostgreSQL (Liquibase 300 à 303, parité vérifiée à chaque passe), inaltérabilité avec fin de contrat, gardes à condition, journal, historisation, neuf vues analytiques (304 à 307), politique lisible de l'application (308); profil `sqlserver`; UUID liés par `DialecteSql.typeUuid`; gardes de démarrage par SGBD; fumée HTTP et isolement sur SQL Server 2022; tranche « sqlserver » de la chaîne (étiquette JUnit) ([ADR-0228](ADR-0228-demarrage-complet-sur-sql-server.md)) | ✅ 2026-12-11 (démarrage, fumée, destruction, export de fin de contrat, journal, garde du transport et libellés `fr-CA` verts sur SQL Server 2022; [ADR-0230](ADR-0230-destruction-export-et-transport-portables-sur-sql-server.md)) |
| US-609-h | *Redéfini le 2026-12-11 ([ADR-0229](ADR-0229-acces-ordinaires-par-spring-data-jpa.md))* : accès ordinaires en Spring Data JPA, SQL par SGBD réservé à la couche sécurité; la montée Java 25 / Spring Boot 4.1 et l'adoption de `vhp-persistance` sont repoussées après ce lot | 🟡 h-0 (cadre et pilote) 2026-12-11; h-1 (demandes, services rendus et médication, travaux planifiés : 10 classes, migration SQL Server 311) 2026-12-11; h-2 (documentation clinique : 11 classes, sans migration) 2026-12-11 |
| US-609-i | Oracle 23ai : `DialecteOracle`, propriétés de type, VPD par `VHP_CTX_PKG` | à faire |
