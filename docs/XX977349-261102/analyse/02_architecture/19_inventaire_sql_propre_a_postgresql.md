# 19. Inventaire du SQL propre à PostgreSQL

> US-609 (base de données multi-SGBD), décision [ADR-0213](../05_gouvernance/adr/ADR-0213-base-de-donnees-multi-sgbd-sql-server-d-abord.md).
> Relevé du 2026-12-10 sur `develop`, par `telesoin/outils/sgbd/inventorier-sql-postgresql.py`, à relancer après chaque
> lot. Annexes régénérées le 2026-12-11 après US-609-f, relancées après US-609-g sans changement de chiffres (le script ne relève
> pas la liaison `Types.OTHER` portée au lot g) (elles comptent aussi le SQL des stories US-613 à 620 fusionnées
> depuis; le tableau « En bref » garde le relevé du 2026-12-10, sauf la ligne de l'horloge). Les annexes sont la sortie
> brute du script. Les chiffres sont des **occurrences de motifs** : ils mesurent
> l'ampleur et désignent les fichiers, mais ne remplacent pas la lecture de chaque instruction au moment de la porter.

## 1. En bref

| Surface | Chiffre | Ce qu'il faut pour SQL Server |
|---|---:|---|
| Classes Java à SQL natif (JDBC) | **148**, dont 120 avec au moins un trait propre à PostgreSQL | une version `SqlParSgbd` des instructions qui divergent |
| Instructions SQL natives relevées | **≈ 710** | la plupart déjà portables (`select … where … order by`) |
| UUID lus en objet (`getObject(…, UUID.class)`) | **388** dans 103 classes (US-609-d : reste 49 dans 13 classes; US-609-e : 0) | `DialecteSql.lireUuid` : le pilote Microsoft rend du texte |
| `limit` / `offset` | **42** dans 28 classes (US-609-d : reste 7 dans 6 classes; US-609-e : reste 2, `EpurateurDuJournalJdbc` et `SchemaDeLaBase`; US-609-f : 0) | `offset ? rows fetch next ? rows only`, avec un `order by` obligatoire |
| `on conflict` (upserts) | **32** dans 22 classes (US-609-e : 0 hors du dialecte, ADR-0226) | `merge … with (holdlock)`, rédigé par `DialecteSql.upsert` à partir d'une description `Upsert` |
| Booléens littéraux dans le SQL (`= true`, `:tous = true`) | **33** dans 8 classes (US-609-d : reste 26 dans `Repositories`, du JPQL qu'Hibernate traduit; US-609-e : `Repositories` sans requête native, hors relevé) | paramètre lié ou `= 1` (`bit`) |
| Catalogue `pg_*`, variables de session, `set role` | **15** dans 7 classes (US-609-f : catalogue 10 → 4, dans `EffaceurDeDonneesJdbc` (lot g) et la branche PostgreSQL de `RegistreDesComptesDeLectureJdbc`; dictionnaire au dialecte, ADR-0227) | `sys.*`, `SESSION_CONTEXT`, Security Policy |
| Agrégats et fonctions propres (`string_agg … filter`, `date_trunc`) | **11** dans 6 classes (les 5 `now()` de `RegistreDePresenceEnBase` remplacés par l'horloge injectée, US-609-c) | `string_agg … within group`, `datetrunc` (2022) |
| `returning`, conversions `::` | **5** dans 4 classes (US-609-e : les 2 `returning` passent par l'upsert du dialecte) | `output inserted.…`, `cast(… as …)` |
| `jsonb`, tableaux, `ilike`, `skip locked`, séquences, `interval` | **0** | rien, ce qui allège beaucoup le portage |
| Entités JPA | **56**; 67 requêtes JPQL (`@Query`); 4 `columnDefinition = "text"` | Hibernate traduit; `text` devient `nvarchar(max)` |
| Migrations Liquibase | **192** fichiers, **333** `create table`, 268 colonnes `etablissement` | historique gelé; une base SQL Server part du schéma actuel, en fichiers portables (ADR-0213) |
| Politiques RLS | **75** occurrences dans 37 fichiers (fonction `telesoin_cloisonner`, 130) | Security Policy à prédicat sur `SESSION_CONTEXT` |
| Fonctions et `plpgsql` | **157** dans 55 fichiers (85 fonctions, surtout les gardes « en ajout » des journaux) | déclencheurs `after` en T-SQL; US-609-f : procédure `mettre_en_ajout_seul` (290), pseudonyme, comptes de lecture (292, 293), ADR-0227 |
| Déclencheurs | **342** occurrences dans 77 fichiers (56 fonctions « en ajout seul » : 3 pures, 23 pures avec fin de contrat, 29 conditionnelles, 1 du journal) | US-609-f : `mettre_en_ajout_seul` posé sur les 2 tables présentes (registres des clés et des incidents); les 54 autres avec leurs tables au lot g, exigé par `MigrationsProceduralesParSgbdArchitectureTest` |
| Vues, rôles et droits | 9 vues analytiques (120, 139, 266); 29 `grant`/`create role` dans 4 fichiers | utilisateurs contenus d'Azure SQL (US-609-f, 293); vues T-SQL au lot g avec leurs sources, plan dans `MigrationsProceduralesParSgbdArchitectureTest` |
| `uuid`, `text`, `bytea`, `timestamptz` | 665 / 55 / 4 / 4 | `uniqueidentifier`, `nvarchar(max)`, `varbinary(max)`, `datetimeoffset` |
| `comment on` | 3 121 dans 135 fichiers | `remarks` des types de changement portables |

### Ce que l'inventaire change au plan

- **Pas de `jsonb` ni de tableau dans le code.** La difficulté attendue (JSON, `any(?)`) n'existe pas : les
  définitions enrichies sont du texte, et les listes passent par `in (:liste)` de `NamedParameterJdbcTemplate`.
- **Le premier poste est la lecture des UUID** (388 lectures), un changement mécanique : le dialecte s'en charge.
- **Le second est l'upsert** (32), le plus délicat sous concurrence. Le compteur de débit en donne le patron vérifié.
- **Le gros du risque est dans les migrations** : cloisonnement (RLS), journaux inaltérables (déclencheurs), vues
  analytiques et comptes de lecture. Ce sont des lots à part, chacun avec ses essais d'isolation et d'inaltérabilité
  sur les deux SGBD.
- **Les booléens littéraux** (`:tous = true`) échouent sur SQL Server à l'exécution, pas à la compilation. Ils sont
  peu nombreux (8 classes), mais chaque requête doit passer par son essai sur SQL Server.

## 2. Découpage en lots

Le découpage suit la règle de l'ADR-0213. Un lot porte un module entier. Ses essais d'intégration tournent sur
PostgreSQL et sur SQL Server, et il s'arrête vert. L'ordre va du moins couplé au plus couplé.

| Lot | Périmètre (inventaire) | Classes | Essais ajoutés | État |
|---|---|---:|---|---|
| **US-609-a** | Socle `sgbd` + SQL Server en Testcontainers + journal SQL Server + format portable (251) + module **debit** (`CompteurParFenetreJdbc` : `on conflict`, `returning`) | 1 | `ContratDuDialecteSql` ×2 SGBD, `ContratDuCompteurParFenetre` ×3 implantations | ✅ 2026-12-10 |
| **US-609-b** | **Cloisonnement** : `CloisonnementDeLaBase` délègue à `ContexteSession` (PostgreSQL : `set_config`, `set role`, inchangés; SQL Server : `sp_set_session_context`), choisi par `CatalogueDesContextesDeSession`; Security Policy SQL Server (270) : prédicats `etablissement_lisible` / `_inscriptible`, procédure `cloisonner`, balayage `runAlways` en dernier du journal, qui couvrira les tables des 37 migrations à politique à mesure que leurs modules seront portés (ADR-0223) | 3 + 4 nouvelles | `ContratDuCloisonnementDeLaBase` (12) ×2 SGBD, `CloisonnementSurSqlServerTest` (+6), `CloisonnementSurPostgresTest` (+1) | ✅ 2026-12-11 |
| **US-609-c** | **Haute disponibilité** : sessions (Spring Session JDBC : `EcritureDesAttributsDeSession`, upsert par dialecte, table `SPRING_SESSION`), ShedLock (fournisseur inchangé, il reconnaît SQL Server), `EchecsDuFluxJdbc` (249, SQL déjà commun), `RegistreDePresenceEnBase` (`now()` → horloge injectée, `on conflict` / `merge … with (holdlock)`); tables SQL Server 275 à 277 (ADR-0224) | 4 (1 nouvelle) | `ContratDuVerrouDesTaches` (5), `ContratDesSessionsPartagees` (5), `ContratDesEchecsDuFluxPartages` (5), `ContratDuRegistreDePresencePartage` (11) ×2 SGBD, concurrence comprise | ✅ 2026-12-11 |
| **US-609-d** | **Lectures portables** : UUID lus par `DialecteSql.lireUuid` (95 classes), bornes par `DialecteSql.limiter` / `paginer` (27 classes; PostgreSQL garde `limit … offset …` à l'octet près, SQL Server `offset … rows fetch next … rows only`), booléens littéraux → paramètres liés (11 classes), dans toutes les classes JDBC sans upsert ni SQL de session ou de catalogue; garde `LecturesPortablesArchitectureTest` (ADR-0225) | 98 | `ContratDuDialecteSql` (+4 : bornes, sous-requête, booléen lié) ×2 SGBD, `SgbdTest` (+13), `LecturesPortablesArchitectureTest` (2); suite complète verte (7 365 unitaires, 1 242 intégration, 1 751 BDD). Aucune table de ces modules sur SQL Server avant le lot g : contrat du dialecte seulement | ✅ 2026-12-11 |
| **US-609-e** | **Upserts** : description `Upsert` rédigée par `DialecteSql.upsert` (`insert … on conflict` sur PostgreSQL, même cible et même geste qu'avant; `merge … with (holdlock)` sur SQL Server, chaque clé unique comparée en `or` pour un `on conflict` sans cible); 30 `on conflict` dans 20 classes, plus les deux upserts des lots a et c; amorce du journal sortie de `Repositories` (`AmorceDeLaTeteDeChaineJdbc`); lectures de ces classes portées (UUID, bornes, `distinct on` → `row_number()`); `ProducteurDePaquetZip` lit ses UUID par le dialecte (ADR-0226) | 23 (2 nouvelles) | `ContratDeLUpsert` (9, concurrence comprise) ×2 SGBD, `UpsertTest` (26), `LecturesPortablesArchitectureTest` étendue aux upserts (exceptions 19 → 2); essais PostgreSQL des 20 modules verts; bout en bout sur SQL Server : compteur de débit et présence seulement (tables des autres modules au lot g) | ✅ 2026-12-11 |
| **US-609-f** | **Migrations procédurales** : `mettre_en_ajout_seul` (290) sur les registres des clés et des incidents (291); pseudonyme identique (292); comptes de lecture en utilisateurs contenus, `ligne_lisible` (293); dictionnaire, bornes et refus d'identifiants au dialecte; `EpurateurDuJournalJdbc`, `SchemaDeLaBase`, lecteur et registre analytiques, `RequeteSqlAnalytique` / `RequeteSqlDeGraphique` portés (ADR-0227). Vues analytiques (120, 139, 266), 54 fonctions d'inaltérabilité, clé des comptes vers `etablissement` : lot g, plan exécutable | 12 (3 nouvelles) + 4 migrations | `ContratDeLInalterabilite` et `ContratDesComptesDeLecture` ×2 SGBD, `PseudonymeIdentiqueSurLesDeuxSgbdTest`, `ContratDuDialecteSql` (+3), `MigrationsProceduralesParSgbdArchitectureTest` (3); garde des lectures portables sans exception | 🟡 2026-12-11 |
| **US-609-g** | **Démarrage complet** sur SQL Server : schéma métier rédigé depuis l'état final de PostgreSQL (300 à 303, 322 tables, parité vérifiée), inaltérabilité et fin de contrat (304), gardes à condition, journal, historisation (305), neuf vues analytiques et `libelle` (306, 307), politique lisible de l'application (308); profil `sqlserver`; `DialecteSql.typeUuid` (23 liaisons, 14 dépôts); `GardeDuCloisonnement` et `GardeDuCompteDExecution` par SGBD (ADR-0228). Restent PostgreSQL seuls : `EffaceurDeDonneesJdbc`, la liste d'UUID de `RetenueDuJournal`, `GardeDuTransportVersLaBase` | 19 (14 dépôts, 3 du dialecte, 2 gardes) + 9 migrations | `DemarrageSurSqlServerTest` (fumée HTTP et isolement), `GardesDuDemarrageSurSqlServerTest`, `GardesDuSchemaMetierSurSqlServerTest`, `PariteDuSchemaSurLesDeuxSgbdTest`, `ContratDuDialecteSql` (+1); tranche « sqlserver » de la chaîne (étiquette JUnit) | 🟡 2026-12-11 |
| US-609-h | **Montée Java 25 / Spring Boot 4.1**, puis `vhp-persistance` à la place du paquet `sgbd` | — | contrat du socle | à faire |
| US-609-i | **Oracle 23ai** : `DialecteOracle`, propriétés de type, VPD | — | mêmes contrats ×3 SGBD | à faire |

## 3. Modules portés

| Module | Adaptateur | Instructions divergentes | Fichier portable | Essais SQL Server |
|---|---|---|---|---|
| debit | `CompteurParFenetreJdbc` | incrément (`on conflict … returning` / `merge … output`) | 251 | `CompteurParFenetreSurSqlServerTest` (7), `DialecteSurSqlServerTest` (3) |
| cloisonnement | `CloisonnementDeLaBase`, `SourceDeDonneesCloisonnee` (par `ContexteSessionSqlServer`) | pose de la portée (`set_config` / `sp_set_session_context`); politique (RLS / Security Policy) | 270 (procédural, `dbms:mssql`, journal SQL Server seul) | `CloisonnementSurSqlServerTest` (18) |
| haute disponibilité : sessions | `EcritureDesAttributsDeSession` (Spring Session JDBC) | écriture d'un attribut (`insert … on conflict` / `merge … with (holdlock)`) | 275 (`SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`, noms de la bibliothèque, `varbinary(max)`) | `SessionsPartageesSurSqlServerTest` (7) |
| haute disponibilité : verrou | `JdbcTemplateLockProvider` (ShedLock, `ConfigurationHauteDisponibilite`) | aucune : ShedLock prend l'heure de la base dans la langue du SGBD (`SYSUTCDATETIME()`) | 275 (`verrou_ordonnanceur`, `datetime2` UTC) | `VerrouDesTachesSurSqlServerTest` (5) |
| analytique (frein du flux) | `EchecsDuFluxJdbc` | aucune | 276 (`echec_du_flux_analytique`, `datetimeoffset(6)`) | `EchecsDuFluxSurSqlServerTest` (6) |
| tempsreel | `RegistreDePresenceEnBase` | ouverture (`on conflict` / `merge … with (holdlock)`, par `Upsert` depuis US-609-e); `now()` remplacé partout par l'horloge injectée | 277 (`presence_temps_reel`, sans valeur par défaut) | `RegistreDePresenceEnBaseSurSqlServerTest` (12) |
| inaltérabilité | `RegistreDesClesJdbc`, `RegistreDesIncidentsJdbc` (UUID liés par le dialecte) | refus d'altération (déclencheur `before` / `after` + garde de troncature par clé étrangère) | 290, 291 | `InalterabiliteSurSqlServerTest` (10) |
| analytique (comptes de lecture) | `RegistreDesComptesDeLectureJdbc`, `AccesParCompteDeLectureJdbc`, `LecteurAnalytiqueJdbc`, `SchemaDeLaBase` | ouverture et révocation (fonction / procédure), dictionnaire, refus d'identifiants | 292, 293 | `ComptesDeLectureSurSqlServerTest` (9), `PseudonymeIdentiqueSurLesDeuxSgbdTest` (2) |
| tous (upserts) | `DialecteSql.upsert` et les 20 adaptateurs du lot e | upsert (`insert … on conflict` / `merge … with (holdlock)`) | aucun | `UpsertSurSqlServerTest` (9, concurrence comprise); bout en bout : compteur de débit et présence seulement |

Les cinq tables de la haute disponibilité n'ont pas de colonne `etablissement` : `cloisonner_tout` (270) les laisse hors
de la Security Policy, ce que vérifie `SessionsPartageesSurSqlServerTest.horsCloisonnement`; le rôle
`telesoin_application` les sert par son droit sur le schéma `dbo`.

Lectures portables (US-609-d, ADR-0225) : les 98 classes portées n'ont pas encore leurs tables sur SQL Server (le schéma
métier arrive au lot g); ce qui se vérifie sur SQL Server réel est la couture (`ContratDuDialecteSql`, 7 essais) et, sur
le code, `LecturesPortablesArchitectureTest`, qui nommait 19 classes restantes avec leur lot. Après US-609-e (ADR-0226),
la garde refuse aussi un upsert écrit, et n'en nomme plus que 2 : `EpurateurDuJournalJdbc` et `SchemaDeLaBase` (lot f).
Les 20 adaptateurs à upsert n'ont pas non plus leurs tables sur SQL Server : leurs upserts y sont vérifiés par
`ContratDeLUpsert` (9 essais, concurrence comprise), et rejoués avec leurs modules au lot g. Reste propre à PostgreSQL
dans ces classes : le bilan des flux d'interface (`DepotMessagesDInterfaceJdbc`, `filter`, `extract(epoch …)`), lot g.
Écritures propres relevées en route et laissées au lot g, qui les éprouvera module par module sur SQL Server :
`cast(… as uuid)` (`FaitsDesDemandesEnAttenteJdbc`), concaténation `||` et colonne booléenne en prédicat nu
(`SourcesICLSCJdbc`), `exists(…)` rendu en colonne, `cast(… as varchar)` sans longueur (`DepotRoutesJdbc`), et les
constructeurs de requêtes analytiques (`RequeteSqlAnalytique`, `RequeteSqlDeGraphique`, portés au lot f par une stratégie d'expressions par SGBD, ADR-0227).

Migrations procédurales (US-609-f, ADR-0227) : la garde `LecturesPortablesArchitectureTest` n'a plus d'exception
(`EpurateurDuJournalJdbc` et `SchemaDeLaBase` portés, dictionnaire au dialecte). Sur SQL Server : procédure
`mettre_en_ajout_seul` (290) posée sur le registre des clés et le registre des incidents (291); pseudonyme identique à
celui de PostgreSQL (292); comptes de lecture en utilisateurs contenus, prédicat `ligne_lisible` à la place
d'`etablissement_lisible` (293). Les neuf vues analytiques, les 54 autres fonctions d'inaltérabilité (fin de contrat,
gardes conditionnelles, épuration du journal), la clé étrangère des comptes vers `etablissement`, `EffaceurDeDonneesJdbc`
et la liste d'UUID liée de `RetenueDuJournal` attendent leurs tables au lot g : `MigrationsProceduralesParSgbdArchitectureTest`
nomme chaque vue avec ses sources et échoue dès qu'une source, une table en ajout seul ou `etablissement` arrive sans
son pendant.

Démarrage complet (US-609-g, ADR-0228) : tout ce que le lot f renvoyait aux tables est posé (vues, 54 fonctions, clé des comptes), et `MigrationsProceduralesParSgbdArchitectureTest` exige désormais que PostgreSQL et SQL Server nomment les mêmes tables en ajout seul, à condition et sans troncature. L'API démarre sur SQL Server 2022 et sert un parcours HTTP complet. Restent propres à PostgreSQL : `EffaceurDeDonneesJdbc` (`delete … returning`, `string_agg`, `sha256`, `set_config`), la liste d'UUID liée de `RetenueDuJournal` et `GardeDuTransportVersLaBase` (`pg_stat_ssl`).

Reste propre à PostgreSQL dans le cloisonnement : les adaptateurs qui posent eux-mêmes une variable de session (`EffaceurDeDonneesJdbc`, après le lot g; `EpurateurDuJournalJdbc`, porté au lot f par `SqlParSgbd`); `GardeDuCloisonnement` est porté au lot g (fonction 308). La liste des contournements vit dans `MotifDeContournement`, la 167 et les prédicats de la 270; le contrat d'isolation essaie chaque motif sur les deux SGBD.

## Annexes — sortie du script

Module : paquet d'infrastructure, ou, pour le paquet plat `persistance`, le contexte métier que la classe importe le
plus. « Instr. » : instructions SQL relevées (approximatif, JPQL compris). « Traits » : somme des traits propres à
PostgreSQL. Migrations : les seuls traits « lourds », ceux qui ne se traduisent pas par un type.

### Totaux Java

Classes à SQL natif : 156; instructions SQL relevées : 636; classes avec au moins un trait : 7

| Trait | Occurrences | Fichiers |
|---|---|---|
| on conflict | 0 | 0 |
| returning | 0 | 0 |
| jsonb / json | 0 | 0 |
| conversion :: | 2 | 1 |
| tableaux | 0 | 0 |
| ilike | 0 | 0 |
| skip locked | 0 | 0 |
| limit / offset | 0 | 0 |
| interval | 0 | 0 |
| now() / horloge | 0 | 0 |
| fonctions de date | 2 | 1 |
| agrégats propres | 8 | 4 |
| séquences / uuid | 0 | 0 |
| session / RLS | 6 | 3 |
| uuid lu en objet | 0 | 0 |
| verrous propres | 0 | 0 |
| catalogue pg_ | 4 | 2 |
| booléen littéral | 0 | 0 |

### Java par module

| Module | Classes | Instr. | Traits | on conflict | returning | jsonb / json | conversion :: | tableaux | ilike | skip locked | limit / offset | interval | now() / horloge | fonctions de date | agrégats propres | séquences / uuid | session / RLS | uuid lu en objet | verrous propres | catalogue pg_ | booléen littéral |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| donnees | 9 | 28 | 7 |  |  |  | 2 |  |  |  |  |  |  |  | 1 |  | 1 |  |  | 3 |  |
| interfacage | 5 | 32 | 7 |  |  |  |  |  |  |  |  |  |  | 2 | 5 |  |  |  |  |  |  |
| cloisonnement | 2 | 1 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |  |
| conservation | 7 | 40 | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |  |
| analytique | 8 | 24 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |
| facturation | 5 | 27 | 1 |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  |
| route | 4 | 19 | 1 |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  |
| billetterie | 1 | 5 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| bootstrap | 3 | 0 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| charge | 1 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| cles | 2 | 3 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| clientexterne | 1 | 6 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| communication | 2 | 16 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| continuite | 1 | 11 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| cyclevie | 1 | 5 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| debit | 1 | 1 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| demande | 1 | 5 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| demarrage | 1 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| dictionnaire | 1 | 6 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| exercice | 2 | 7 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| horaire | 3 | 18 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| identite | 6 | 16 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| incident | 1 | 1 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| intervention | 2 | 13 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| journal | 1 | 6 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| libelle | 2 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| notification | 3 | 8 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| organisation | 2 | 8 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| partage | 27 | 91 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| partenaire | 7 | 45 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| persistance | 1 | 0 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| plan | 2 | 17 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| planification | 2 | 25 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| plateforme | 6 | 16 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| questionnaire | 1 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| rapport | 10 | 28 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| servicerendu | 4 | 17 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| sgbd | 1 | 0 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| signature | 5 | 20 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| soutien | 2 | 8 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| tempsreel | 1 | 7 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| tenant | 1 | 3 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| tournee | 2 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| travaux | 2 | 8 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| usager | 4 | 25 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

### Java par fichier (au moins un trait)

| Fichier | Module | Instr. | Traits | Détail |
|---|---|---|---|---|
| `RegistreDesComptesDeLectureJdbc.java` | analytique | 9 | 1 | catalogue pg_ 1 |
| `ContexteSessionPostgres.java` | cloisonnement | 1 | 3 | session / RLS 3 |
| `EpurateurDuJournalJdbc.java` | conservation | 11 | 2 | session / RLS 2 |
| `EffaceurDeDonneesJdbc.java` | donnees | 5 | 7 | conversion :: 2, agrégats propres 1, session / RLS 1, catalogue pg_ 3 |
| `DepotMessagesDInterfaceJdbc.java` | interfacage | 9 | 7 | fonctions de date 2, agrégats propres 5 |
| `DepotRoutesJdbc.java` | route | 12 | 1 | agrégats propres 1 |
| `FaitsDeFacturationJdbc.java` | facturation | 9 | 1 | agrégats propres 1 |

### Totaux Liquibase

Fichiers de migration : 196; fichiers avec au moins un trait lourd : 98

| Trait | Occurrences | Fichiers |
|---|---|---|
| politiques RLS | 76 | 38 |
| fonctions / plpgsql | 159 | 56 |
| blocs do $$ | 10 | 6 |
| déclencheurs | 344 | 78 |
| jsonb | 6 | 4 |
| uuid | 666 | 116 |
| timestamptz | 4 | 3 |
| text | 55 | 27 |
| bytea | 4 | 4 |
| tableaux | 5 | 2 |
| index gin / partiel | 7 | 6 |
| séquences / identité | 6 | 5 |
| on conflict | 11 | 2 |
| conversion :: | 42 | 14 |
| vues | 12 | 3 |
| rôles et droits | 31 | 5 |
| extensions | 0 | 0 |
| comment on | 3215 | 137 |

### Liquibase par fichier (traits lourds seulement)

| Fichier | politiques RLS | fonctions / plpgsql | blocs do $$ | déclencheurs | jsonb | tableaux | index gin / partiel | séquences / identité | on conflict | vues | rôles et droits | extensions |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `011-objets-connectes.sql` |  |  |  |  |  |  | 1 |  |  |  |  |  |
| `014-equipe-de-demonstration.sql` |  |  |  |  |  |  |  |  | 4 |  |  |  |
| `041-journal-inalterable.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `046-evenements-de-securite.sql` |  | 2 |  | 6 |  |  |  |  |  |  |  |  |
| `048-cycles-de-vie.sql` |  | 2 |  | 3 |  |  |  |  |  |  |  |  |
| `051-destruction-des-renseignements.sql` |  | 8 |  | 6 | 1 |  | 1 |  |  |  |  |  |
| `052-destruction-des-cycles-de-vie.sql` |  | 2 |  |  | 1 |  |  |  |  |  |  |  |
| `057-configuration-versionnee.sql` |  | 2 |  | 6 |  |  |  |  |  |  |  |  |
| `062-historique-clinique-en-ajout-seul.sql` |  | 4 |  | 12 | 1 |  |  |  |  |  |  |  |
| `067-historique-des-taches.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `073-fiche-usager.sql` |  | 4 |  | 6 |  |  |  |  |  |  |  |  |
| `075-consentements-par-finalite.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `076-demandes-de-services.sql` |  | 4 |  | 8 |  |  |  |  |  |  |  |  |
| `077-plans-d-intervention.sql` |  | 2 |  | 8 |  |  |  |  |  |  |  |  |
| `079-formulaires-enrichis.sql` |  | 4 |  | 4 |  |  |  |  |  |  |  |  |
| `080-horaires-et-absences.sql` |  | 4 |  | 14 |  |  |  |  |  |  |  |  |
| `082-conservation-gel-et-epuration.sql` |  | 6 |  | 18 |  |  |  |  |  |  |  |  |
| `083-acces-de-soutien.sql` |  | 2 |  | 8 |  |  |  |  |  |  |  |  |
| `084-notes-de-version.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `085-consignation-par-champ-d-exercice.sql` |  | 4 |  | 10 |  |  |  |  |  |  |  |  |
| `086-planification-des-interventions.sql` |  | 2 |  | 8 |  |  |  |  |  |  |  |  |
| `087-signature-des-documents.sql` |  | 2 |  | 6 |  |  |  |  |  |  |  |  |
| `089-services-rendus.sql` |  | 2 |  | 8 |  |  |  |  |  |  |  |  |
| `090-continuite-des-suivis.sql` |  | 2 |  | 12 |  |  |  |  |  |  |  |  |
| `091-charges-de-cas.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `092-partenaires-et-portail.sql` |  | 6 |  | 22 |  | 4 |  |  |  |  |  |  |
| `094-operations-de-terrain.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `099-consignation-des-plans-et-des-mesures.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `100-notes-progressives-et-gabarits.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `103-invitations-au-portail-partenaire.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `104-registre-des-cles.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `105-pieces-jointes.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `106-routes.sql` |  | 2 |  | 5 |  |  |  |  |  |  |  |  |
| `107-interfaces-hl7.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `108-transmission-iclsc.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `109-doublons-d-usagers.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `110-versement-au-dci.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `111-facturation-des-prestataires.sql` |  | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `113-avis-d-affectation.sql` |  |  |  | 2 |  |  |  |  |  |  |  |  |
| `114-justification-d-ecart-de-route.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `116-appels-des-occurrences.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `117-historique-des-rattachements.sql` |  | 8 |  | 4 |  |  |  | 2 |  |  |  |  |
| `118-consultations-des-occurrences.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `119-disponibilites-des-partenaires.sql` |  |  |  | 1 |  |  |  |  |  |  |  |  |
| `120-vues-analytiques.sql` |  | 3 | 1 |  |  |  |  |  |  | 3 | 4 |  |
| `121-partages-de-pieces.sql` |  |  |  | 4 |  |  |  |  |  |  |  |  |
| `122-services-declares-par-les-partenaires.sql` |  |  |  | 4 |  |  |  |  |  |  |  |  |
| `123-incompatibilites-de-permissions.sql` |  |  |  |  |  |  | 1 |  |  |  |  |  |
| `125-reconciliation-des-saisies-de-terrain.sql` |  |  |  | 2 |  |  |  |  |  |  |  |  |
| `127-surcharges-de-libelles.sql` |  |  |  | 2 |  |  |  | 1 |  |  |  |  |
| `129-pieces-deposees-par-les-partenaires.sql` |  |  |  | 4 |  |  |  |  |  |  |  |  |
| `130-cloisonnement-par-securite-au-niveau-des-lignes.sql` | 5 | 5 | 3 |  |  |  |  |  |  |  | 10 |  |
| `131-epuration-des-pieces-par-categorie.sql` |  | 6 |  | 8 |  |  |  |  |  |  |  |  |
| `132-archivage-semi-actif.sql` | 1 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `133-gardes-inter-etablissements.sql` |  | 3 | 1 |  |  |  |  |  |  |  | 4 |  |
| `134-sceaux-electroniques-des-signatures.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `136-notifications-poussees.sql` | 3 | 2 |  | 1 |  |  |  |  |  |  |  |  |
| `137-clients-de-l-api-externe.sql` | 2 |  |  | 4 |  |  |  | 1 |  |  |  |  |
| `139-exploitation-autonome-des-donnees.sql` | 1 | 7 | 2 |  |  |  |  |  |  | 3 | 11 |  |
| `140-registre-des-incidents.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `142-sel-de-pseudonymisation-au-coffre.sql` | 1 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `143-preuves-de-confirmation.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `145-billetterie-du-soutien.sql` | 2 | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `146-formats-des-factures.sql` | 3 |  |  | 6 |  |  |  | 1 |  |  |  |  |
| `148-recus-de-livraison.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
| `150-annulation-des-situations.sql` | 2 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `151-faits-recus-d-iclsc.sql` | 2 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `152-grilles-tarifaires.sql` | 2 |  |  | 4 |  |  |  |  |  |  |  |  |
| `155-tentatives-sur-compte-inconnu.sql` |  | 2 |  | 3 |  |  |  |  |  |  |  |  |
| `158-anomalies-relevees.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
| `167-signatures-personnelles.sql` | 3 | 3 |  | 4 |  |  |  |  |  |  |  |  |
| `170-imports-de-demarrage.sql` | 2 |  |  |  |  |  |  |  |  |  |  |  |
| `182-services-declares-rattaches.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `188-tableaux-de-bord.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
| `191-regles-par-type-de-partenaire.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `192-reprise-des-regles-par-type.sql` |  |  |  |  | 3 |  |  |  |  |  |  |  |
| `193-gabarits-de-plan.sql` | 2 |  |  | 4 |  |  |  | 1 |  |  |  |  |
| `194-registres-des-plans.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `196-traces-reconstituees.sql` | 2 |  |  | 4 |  |  |  |  |  |  |  |  |
| `198-contacts-des-etablissements.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
| `199-lecture-du-journal-de-l-exploitation.sql` |  |  |  |  |  |  | 1 |  |  |  |  |  |
| `202-liaisons-institutionnelles.sql` | 1 |  |  |  |  |  | 2 |  |  |  |  |  |
| `203-demonstration-des-routes-et-du-banc-hl7.sql` |  |  |  |  |  |  |  |  | 7 |  |  |  |
| `208-signatures-de-notes-hors-ligne.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `210-milieu-de-vie.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `212-circuit-de-signature-par-groupes.sql` | 2 | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `214-heures-autorisees-ces-aad.sql` | 1 |  |  | 2 |  |  |  |  |  |  |  |  |
| `216-cibles-des-indicateurs-d-attente.sql` | 1 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `218-medication-en-sad.sql` | 2 |  |  | 4 |  |  |  |  |  |  |  |  |
| `220-evaluations-du-rsipa.sql` | 2 | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `222-partenaires-au-plan.sql` | 5 |  |  | 10 |  |  |  |  |  |  |  |  |
| `224-echanges-entre-intervenants.sql` | 12 | 2 | 1 | 2 |  | 1 |  |  |  |  |  |  |
| `231-travaux-planifies.sql` | 2 | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `241-motif-des-deplacements.sql` | 2 | 2 |  | 4 |  |  |  |  |  |  |  |  |
| `247-trace-de-la-route-executee.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
| `258-cycle-des-gabarits-de-note.sql` |  | 2 |  | 2 |  |  |  |  |  |  |  |  |
| `266-extraction-pseudonymisee-sad-elargie.sql` |  |  | 2 |  |  |  | 1 |  |  | 6 | 2 |  |
| `271-cloisonnement-du-retrait-des-gabarits.sql` | 1 |  |  |  |  |  |  |  |  |  |  |  |
