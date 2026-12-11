# 19. Inventaire du SQL propre à PostgreSQL

> US-609 (base de données multi-SGBD), décision [ADR-0213](../05_gouvernance/adr/ADR-0213-base-de-donnees-multi-sgbd-sql-server-d-abord.md).
> Relevé du 2026-12-10 sur `develop`, par `telesoin/outils/sgbd/inventorier-sql-postgresql.py`, à relancer après chaque
> lot. Annexes régénérées le 2026-12-11 après US-609-c (elles comptent aussi le SQL des stories US-613 à 620 fusionnées
> depuis; le tableau « En bref » garde le relevé du 2026-12-10, sauf la ligne de l'horloge). Les annexes sont la sortie
> brute du script. Les chiffres sont des **occurrences de motifs** : ils mesurent
> l'ampleur et désignent les fichiers, mais ne remplacent pas la lecture de chaque instruction au moment de la porter.

## 1. En bref

| Surface | Chiffre | Ce qu'il faut pour SQL Server |
|---|---:|---|
| Classes Java à SQL natif (JDBC) | **148**, dont 120 avec au moins un trait propre à PostgreSQL | une version `SqlParSgbd` des instructions qui divergent |
| Instructions SQL natives relevées | **≈ 710** | la plupart déjà portables (`select … where … order by`) |
| UUID lus en objet (`getObject(…, UUID.class)`) | **388** dans 103 classes | `DialecteSql.lireUuid` : le pilote Microsoft rend du texte |
| `limit` / `offset` | **42** dans 28 classes | `offset ? rows fetch next ? rows only`, avec un `order by` obligatoire |
| `on conflict` (upserts) | **32** dans 22 classes | `merge … with (holdlock)`, comme le compteur de débit |
| Booléens littéraux dans le SQL (`= true`, `:tous = true`) | **33** dans 8 classes | paramètre lié ou `= 1` (`bit`) |
| Catalogue `pg_*`, variables de session, `set role` | **15** dans 7 classes | `sys.*`, `SESSION_CONTEXT`, Security Policy |
| Agrégats et fonctions propres (`string_agg … filter`, `date_trunc`) | **11** dans 6 classes (les 5 `now()` de `RegistreDePresenceEnBase` remplacés par l'horloge injectée, US-609-c) | `string_agg … within group`, `datetrunc` (2022) |
| `returning`, conversions `::` | **5** dans 4 classes | `output inserted.…`, `cast(… as …)` |
| `jsonb`, tableaux, `ilike`, `skip locked`, séquences, `interval` | **0** | rien, ce qui allège beaucoup le portage |
| Entités JPA | **56**; 67 requêtes JPQL (`@Query`); 4 `columnDefinition = "text"` | Hibernate traduit; `text` devient `nvarchar(max)` |
| Migrations Liquibase | **192** fichiers, **333** `create table`, 268 colonnes `etablissement` | historique gelé; une base SQL Server part du schéma actuel, en fichiers portables (ADR-0213) |
| Politiques RLS | **75** occurrences dans 37 fichiers (fonction `telesoin_cloisonner`, 130) | Security Policy à prédicat sur `SESSION_CONTEXT` |
| Fonctions et `plpgsql` | **157** dans 55 fichiers (85 fonctions, surtout les gardes « en ajout » des journaux) | déclencheurs `instead of` ou `after` en T-SQL |
| Déclencheurs | **342** occurrences dans 77 fichiers | réécrits par SGBD (`sqlFile` + `dbms:`) |
| Vues, rôles et droits | 6 vues analytiques; 29 `grant`/`create role` dans 4 fichiers | vues T-SQL; utilisateurs contenus d'Azure SQL |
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
| US-609-d | **Lectures portables** : UUID par le dialecte, `limit/offset`, booléens littéraux, dans les modules sans upsert ni déclencheur (partage, plan, horaire, rapport, intervention…) | ≈ 70 | essais `*SurPostgresTest` des modules rejoués sur SQL Server | à faire |
| US-609-e | **Upserts** : les 22 classes à `on conflict` (communication 7, donnees 3, route 3, notification 3, partage, partenaire, interfacage…) | 22 | idem, plus concurrence là où l'upsert sert un compteur | à faire |
| US-609-f | **Migrations procédurales** : déclencheurs « en ajout » (journal, interfaces, signatures, registre de sécurité, pièces), vues analytiques (120, 139, 266 — six vues SAD de US-619, ADR-0222), comptes de lecture, catalogue `pg_*` (`donnees`, `analytique`) | 11 + 77 migrations | inaltérabilité et comptes de lecture sur SQL Server | à faire |
| US-609-g | **Démarrage complet** sur SQL Server : profil, journal complet, fumée e2e; la suite d'intégration jouée aussi sur SQL Server dans la chaîne (ADR-0183) | — | une tranche « sqlserver » de la chaîne | à faire |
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
| tempsreel | `RegistreDePresenceEnBase` | ouverture (`on conflict` / `merge … with (holdlock)`); `now()` remplacé partout par l'horloge injectée | 277 (`presence_temps_reel`, sans valeur par défaut) | `RegistreDePresenceEnBaseSurSqlServerTest` (12) |

Les cinq tables de la haute disponibilité n'ont pas de colonne `etablissement` : `cloisonner_tout` (270) les laisse hors
de la Security Policy, ce que vérifie `SessionsPartageesSurSqlServerTest.horsCloisonnement`; le rôle
`telesoin_application` les sert par son droit sur le schéma `dbo`.

Reste propre à PostgreSQL dans le cloisonnement : les adaptateurs qui posent eux-mêmes une variable de session (`EffaceurDeDonneesJdbc`, `EpurateurDuJournalJdbc`, lot f) et `GardeDuCloisonnement` (lot g). La liste des contournements vit dans `MotifDeContournement`, la 167 et les prédicats de la 270; le contrat d'isolation essaie chaque motif sur les deux SGBD.

## Annexes — sortie du script

Module : paquet d'infrastructure, ou, pour le paquet plat `persistance`, le contexte métier que la classe importe le
plus. « Instr. » : instructions SQL relevées (approximatif, JPQL compris). « Traits » : somme des traits propres à
PostgreSQL. Migrations : les seuls traits « lourds », ceux qui ne se traduisent pas par un type.

### Totaux Java

Classes à SQL natif : 155; instructions SQL relevées : 723; classes avec au moins un trait : 125

| Trait | Occurrences | Fichiers |
|---|---|---|
| on conflict | 32 | 22 |
| returning | 2 | 2 |
| jsonb / json | 0 | 0 |
| conversion :: | 3 | 2 |
| tableaux | 0 | 0 |
| ilike | 0 | 0 |
| skip locked | 0 | 0 |
| limit / offset | 47 | 33 |
| interval | 0 | 0 |
| now() / horloge | 0 | 0 |
| fonctions de date | 2 | 1 |
| agrégats propres | 9 | 5 |
| séquences / uuid | 0 | 0 |
| session / RLS | 5 | 3 |
| uuid lu en objet | 390 | 107 |
| verrous propres | 0 | 0 |
| catalogue pg_ | 10 | 4 |
| booléen littéral | 36 | 11 |

### Java par module

| Module | Classes | Instr. | Traits | on conflict | returning | jsonb / json | conversion :: | tableaux | ilike | skip locked | limit / offset | interval | now() / horloge | fonctions de date | agrégats propres | séquences / uuid | session / RLS | uuid lu en objet | verrous propres | catalogue pg_ | booléen littéral |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| partage | 27 | 93 | 110 | 2 |  |  |  |  |  |  | 14 |  |  |  |  |  |  | 91 |  |  | 3 |
| partenaire | 7 | 47 | 48 | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  | 45 |  |  | 1 |
| interfacage | 5 | 34 | 28 | 2 |  |  |  |  |  |  | 6 |  |  | 2 | 5 |  |  | 13 |  |  |  |
| parc | 1 | 60 | 27 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 26 |
| communication | 2 | 23 | 25 | 7 |  |  |  |  |  |  |  |  |  |  | 1 |  |  | 17 |  |  |  |
| facturation | 5 | 27 | 25 |  |  |  |  |  |  |  | 1 |  |  |  | 1 |  |  | 23 |  |  |  |
| rapport | 10 | 28 | 25 |  |  |  |  |  |  |  | 8 |  |  |  |  |  |  | 13 |  |  | 4 |
| donnees | 9 | 32 | 23 | 3 |  |  | 2 |  |  |  | 2 |  |  |  | 1 |  | 1 | 7 |  | 6 | 1 |
| servicerendu | 4 | 18 | 22 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  | 21 |  |  |  |
| planification | 2 | 25 | 20 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 20 |  |  |  |
| conservation | 7 | 37 | 19 |  |  |  |  |  |  |  | 1 |  |  |  |  |  | 1 | 17 |  |  |  |
| plan | 2 | 17 | 17 |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 16 |  |  |  |
| route | 4 | 22 | 14 | 3 |  |  |  |  |  |  | 3 |  |  |  | 1 |  |  | 7 |  |  |  |
| usager | 4 | 26 | 14 | 1 |  |  |  |  |  |  | 2 |  |  |  |  |  |  | 11 |  |  |  |
| continuite | 1 | 11 | 11 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 11 |  |  |  |
| demande | 1 | 5 | 9 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 8 |  |  | 1 |
| horaire | 3 | 18 | 9 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 9 |  |  |  |
| intervention | 2 | 13 | 9 |  |  |  |  |  |  |  | 2 |  |  |  |  |  |  | 7 |  |  |  |
| signature | 5 | 20 | 9 |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 8 |  |  |  |
| analytique | 8 | 22 | 7 |  |  |  | 1 |  |  |  |  |  |  |  |  |  |  | 2 |  | 4 |  |
| notification | 3 | 11 | 7 | 3 |  |  |  |  |  |  | 2 |  |  |  |  |  |  | 2 |  |  |  |
| billetterie | 1 | 7 | 6 | 2 | 1 |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |
| dictionnaire | 1 | 6 | 6 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 6 |  |  |  |
| tournee | 2 | 4 | 6 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 6 |  |  |  |
| exercice | 2 | 7 | 4 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 4 |  |  |  |
| questionnaire | 1 | 4 | 4 |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 3 |  |  |  |
| charge | 1 | 4 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |
| cloisonnement | 2 | 1 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |  |
| demarrage | 1 | 4 | 3 |  |  |  |  |  |  |  | 1 |  |  |  |  |  |  | 2 |  |  |  |
| identite | 6 | 16 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |
| journal | 1 | 6 | 3 |  |  |  |  |  |  |  | 2 |  |  |  |  |  |  | 1 |  |  |  |
| plateforme | 6 | 16 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |
| soutien | 2 | 8 | 3 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 3 |  |  |  |
| cles | 2 | 4 | 2 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |
| cyclevie | 1 | 6 | 2 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |
| debit | 1 | 2 | 2 | 1 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| travaux | 2 | 8 | 2 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 2 |  |  |  |
| clientexterne | 1 | 6 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  | 1 |  |  |  |
| incident | 1 | 2 | 1 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| tempsreel | 1 | 8 | 1 | 1 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| bootstrap | 3 | 0 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| libelle | 2 | 4 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| organisation | 2 | 8 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |
| tenant | 1 | 3 | 0 |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |  |

### Java par fichier (au moins un trait)

| Fichier | Module | Instr. | Traits | Détail |
|---|---|---|---|---|
| `LecteurAnalytiqueJdbc.java` | analytique | 1 | 4 | conversion :: 1, catalogue pg_ 3 |
| `RegistreDesComptesDeLectureJdbc.java` | analytique | 6 | 1 | catalogue pg_ 1 |
| `ContexteSessionPostgres.java` | cloisonnement | 1 | 3 | session / RLS 3 |
| `DepotArchivesJdbc.java` | conservation | 4 | 3 | uuid lu en objet 3 |
| `DepotCalendrierDeConservationJdbc.java` | conservation | 2 | 2 | uuid lu en objet 2 |
| `DepotEpurationsJdbc.java` | conservation | 12 | 5 | uuid lu en objet 5 |
| `DepotGelsDeConservationJdbc.java` | conservation | 3 | 3 | uuid lu en objet 3 |
| `EpurateurDuJournalJdbc.java` | conservation | 8 | 2 | limit / offset 1, session / RLS 1 |
| `FaitsDeConservationJdbc.java` | conservation | 7 | 4 | uuid lu en objet 4 |
| `EffaceurDeDonneesJdbc.java` | donnees | 5 | 7 | conversion :: 2, agrégats propres 1, session / RLS 1, catalogue pg_ 3 |
| `SchemaDeLaBase.java` | donnees | 2 | 4 | limit / offset 1, catalogue pg_ 3 |
| `RegistreDesTentativesInconnues.java` | journal | 6 | 3 | limit / offset 2, uuid lu en objet 1 |
| `AnomaliesReleveesJdbc.java` | partage | 3 | 1 | on conflict 1 |
| `AppelsDesOccurrencesJdbc.java` | servicerendu | 3 | 5 | on conflict 1, uuid lu en objet 4 |
| `AutorisationsDesServicesJdbc.java` | servicerendu | 3 | 2 | uuid lu en objet 2 |
| `BilletterieJdbc.java` | billetterie | 7 | 6 | on conflict 2, returning 1, uuid lu en objet 3 |
| `BoiteDEnvoiJdbc.java` | notification | 5 | 4 | on conflict 2, limit / offset 1, uuid lu en objet 1 |
| `BrouillonsATerminerJdbc.java` | partage | 5 | 7 | limit / offset 4, uuid lu en objet 2, booléen littéral 1 |
| `ComptesEnVigueurJdbc.java` | donnees | 3 | 1 | booléen littéral 1 |
| `CompteurParFenetreJdbc.java` | debit | 2 | 2 | on conflict 1, returning 1 |
| `DepotAbsencesJdbc.java` | horaire | 4 | 2 | uuid lu en objet 2 |
| `DepotAdministrationsDeMedicamentJdbc.java` | partage | 2 | 6 | uuid lu en objet 6 |
| `DepotAppelsDeFilJdbc.java` | communication | 4 | 5 | on conflict 2, uuid lu en objet 3 |
| `DepotAttestationsDeSignatureHorsLigneJdbc.java` | partage | 2 | 4 | uuid lu en objet 4 |
| `DepotAttributionsDeCasJdbc.java` | charge | 4 | 3 | uuid lu en objet 3 |
| `DepotAutorisationsDHeuresJdbc.java` | partage | 2 | 4 | uuid lu en objet 4 |
| `DepotAvisDAffectationJdbc.java` | partage | 5 | 2 | uuid lu en objet 2 |
| `DepotChampsDExerciceJdbc.java` | exercice | 2 | 1 | uuid lu en objet 1 |
| `DepotChangementsDeSituationJdbc.java` | interfacage | 5 | 6 | limit / offset 1, uuid lu en objet 5 |
| `DepotCiblagesDesTypesDePlanJdbc.java` | partage | 5 | 3 | uuid lu en objet 3 |
| `DepotCiblesDIndicateursJdbc.java` | rapport | 2 | 2 | uuid lu en objet 2 |
| `DepotClesDuDestinataireJdbc.java` | donnees | 2 | 1 | limit / offset 1 |
| `DepotClientsExternesJdbc.java` | clientexterne | 6 | 1 | uuid lu en objet 1 |
| `DepotCompetencesDesIntervenantsJdbc.java` | planification | 4 | 1 | uuid lu en objet 1 |
| `DepotConflitsDeTerrainJdbc.java` | tournee | 2 | 1 | uuid lu en objet 1 |
| `DepotConsignesDeSecuriteJdbc.java` | partage | 3 | 3 | uuid lu en objet 3 |
| `DepotContinuiteJdbc.java` | continuite | 11 | 11 | uuid lu en objet 11 |
| `DepotCorrectionsDeFichesJdbc.java` | partage | 2 | 4 | uuid lu en objet 4 |
| `DepotCyclesDeVieJdbc.java` | cyclevie | 6 | 2 | on conflict 1, uuid lu en objet 1 |
| `DepotDeclarationsDeConsentementJdbc.java` | partage | 2 | 4 | uuid lu en objet 4 |
| `DepotDemandesDeTransmissionJdbc.java` | donnees | 2 | 2 | uuid lu en objet 2 |
| `DepotDemandesJdbc.java` | partage | 10 | 11 | limit / offset 2, uuid lu en objet 8, booléen littéral 1 |
| `DepotDestructionsJdbc.java` | donnees | 8 | 2 | uuid lu en objet 2 |
| `DepotDictionnaireJdbc.java` | dictionnaire | 6 | 6 | uuid lu en objet 6 |
| `DepotDisponibilitesDesPartenairesJdbc.java` | partage | 2 | 2 | uuid lu en objet 2 |
| `DepotDoublonsDUsagersJdbc.java` | partage | 5 | 7 | limit / offset 2, uuid lu en objet 5 |
| `DepotEchangesJdbc.java` | communication | 19 | 20 | on conflict 5, agrégats propres 1, uuid lu en objet 14 |
| `DepotEvaluationsRsipaJdbc.java` | usager | 3 | 3 | on conflict 1, uuid lu en objet 2 |
| `DepotExceptionsDHoraireJdbc.java` | horaire | 6 | 2 | uuid lu en objet 2 |
| `DepotFacturationJdbc.java` | facturation | 7 | 8 | limit / offset 1, uuid lu en objet 7 |
| `DepotFaitsICLSCJdbc.java` | interfacage | 3 | 5 | on conflict 1, limit / offset 1, uuid lu en objet 3 |
| `DepotFichesUsagerJdbc.java` | usager | 16 | 9 | limit / offset 2, uuid lu en objet 7 |
| `DepotFinsDeContratJdbc.java` | donnees | 4 | 4 | on conflict 3, uuid lu en objet 1 |
| `DepotFormatsDeFactureJdbc.java` | facturation | 6 | 5 | uuid lu en objet 5 |
| `DepotGabaritsDePlanJdbc.java` | plan | 5 | 3 | limit / offset 1, uuid lu en objet 2 |
| `DepotGrillesTarifairesJdbc.java` | facturation | 3 | 2 | uuid lu en objet 2 |
| `DepotHistoriqueDeLaFicheJdbc.java` | usager | 5 | 2 | uuid lu en objet 2 |
| `DepotHorairesTypesJdbc.java` | horaire | 8 | 5 | uuid lu en objet 5 |
| `DepotIncompatibilitesDePermissionsJdbc.java` | identite | 3 | 1 | uuid lu en objet 1 |
| `DepotInterventionsJpa.java` | partage | 2 | 3 | uuid lu en objet 3 |
| `DepotInterventionsPlanifieesJdbc.java` | planification | 21 | 19 | uuid lu en objet 19 |
| `DepotInvitationsAuPortailJdbc.java` | partenaire | 3 | 1 | uuid lu en objet 1 |
| `DepotJetonsDAppareilJdbc.java` | notification | 3 | 1 | on conflict 1 |
| `DepotJustificationsDEcartJdbc.java` | partage | 2 | 3 | uuid lu en objet 3 |
| `DepotLieuxJdbc.java` | route | 2 | 1 | on conflict 1 |
| `DepotListesDAttenteJdbc.java` | partage | 9 | 12 | limit / offset 2, uuid lu en objet 9, booléen littéral 1 |
| `DepotMandatsJdbc.java` | partenaire | 8 | 14 | uuid lu en objet 13, booléen littéral 1 |
| `DepotMessagesDInterfaceJdbc.java` | interfacage | 10 | 12 | on conflict 1, limit / offset 2, fonctions de date 2, agrégats propres 5, uuid lu en objet 2 |
| `DepotMilieuxDeVieJdbc.java` | partage | 2 | 4 | uuid lu en objet 4 |
| `DepotNotesProgressivesJdbc.java` | intervention | 10 | 9 | limit / offset 2, uuid lu en objet 7 |
| `DepotObservationsDeLaMedicationJdbc.java` | partage | 2 | 7 | uuid lu en objet 7 |
| `DepotOperationsDeTerrainJdbc.java` | tournee | 2 | 5 | uuid lu en objet 5 |
| `DepotOrientationsJdbc.java` | demande | 5 | 9 | uuid lu en objet 8, booléen littéral 1 |
| `DepotPaquetsDeDonneesJdbc.java` | donnees | 4 | 2 | uuid lu en objet 2 |
| `DepotPartagesDePiecesJdbc.java` | partage | 3 | 5 | uuid lu en objet 5 |
| `DepotPartenairesJdbc.java` | partenaire | 18 | 11 | uuid lu en objet 11 |
| `DepotPiecesDeposeesJdbc.java` | partenaire | 3 | 6 | uuid lu en objet 6 |
| `DepotPiecesJointesJdbc.java` | partage | 3 | 3 | uuid lu en objet 3 |
| `DepotPlansDInterventionJdbc.java` | plan | 12 | 14 | uuid lu en objet 14 |
| `DepotPlansPartagesJdbc.java` | partenaire | 8 | 11 | on conflict 2, uuid lu en objet 9 |
| `DepotRapportsAnalytiquesJdbc.java` | analytique | 5 | 1 | uuid lu en objet 1 |
| `DepotRapportsDeDemarrageJdbc.java` | demarrage | 4 | 3 | limit / offset 1, uuid lu en objet 2 |
| `DepotRattachementsDesUsagersJdbc.java` | partage | 8 | 4 | uuid lu en objet 4 |
| `DepotReglesDeConsignationJdbc.java` | exercice | 5 | 3 | uuid lu en objet 3 |
| `DepotReglesDesTypesJdbc.java` | partenaire | 3 | 1 | uuid lu en objet 1 |
| `DepotRoutesJdbc.java` | route | 12 | 6 | limit / offset 2, agrégats propres 1, uuid lu en objet 3 |
| `DepotSaisiesEnCoursJdbc.java` | questionnaire | 4 | 4 | limit / offset 1, uuid lu en objet 3 |
| `DepotSelsEnveloppesJdbc.java` | cles | 2 | 1 | on conflict 1 |
| `DepotServicesDeclaresJdbc.java` | partenaire | 4 | 4 | uuid lu en objet 4 |
| `DepotServicesRendusJdbc.java` | servicerendu | 10 | 14 | uuid lu en objet 14 |
| `DepotTableauxDeBordJdbc.java` | analytique | 5 | 1 | uuid lu en objet 1 |
| `DepotTracesExecuteesJdbc.java` | route | 3 | 1 | on conflict 1 |
| `DepotTracesReconstitueesJdbc.java` | route | 5 | 6 | on conflict 1, limit / offset 1, uuid lu en objet 4 |
| `DepotVuesEnregistreesJdbc.java` | rapport | 9 | 2 | uuid lu en objet 2 |
| `DetailDeLActiviteCliniqueJdbc.java` | rapport | 1 | 3 | limit / offset 1, uuid lu en objet 1, booléen littéral 1 |
| `DetailDeLAdhesionJdbc.java` | rapport | 1 | 3 | limit / offset 1, uuid lu en objet 1, booléen littéral 1 |
| `DetailDeLUtilisationJdbc.java` | rapport | 1 | 2 | limit / offset 1, uuid lu en objet 1 |
| `DetailDesAlertesJdbc.java` | rapport | 1 | 3 | limit / offset 1, uuid lu en objet 1, booléen littéral 1 |
| `DetailDesDelaisDesDemandesJdbc.java` | rapport | 3 | 3 | limit / offset 1, uuid lu en objet 1, booléen littéral 1 |
| `DetailDuParcJdbc.java` | rapport | 1 | 1 | limit / offset 1 |
| `FaitsDeFacturationJdbc.java` | facturation | 9 | 8 | agrégats propres 1, uuid lu en objet 7 |
| `FaitsDesDemandesEnAttenteJdbc.java` | rapport | 7 | 6 | limit / offset 2, uuid lu en objet 4 |
| `HistoriqueDesRolesJdbc.java` | identite | 4 | 2 | uuid lu en objet 2 |
| `JournalDeLExploitationJdbc.java` | partage | 2 | 3 | limit / offset 2, uuid lu en objet 1 |
| `LiensDeConsultationJdbc.java` | partage | 2 | 3 | on conflict 1, uuid lu en objet 2 |
| `PreuvesDeConfirmationJdbc.java` | servicerendu | 2 | 1 | uuid lu en objet 1 |
| `RecusDeLivraisonJdbc.java` | notification | 3 | 2 | limit / offset 1, uuid lu en objet 1 |
| `RegistreDesClesJdbc.java` | cles | 2 | 1 | uuid lu en objet 1 |
| `RegistreDesIncidentsJdbc.java` | incident | 2 | 1 | on conflict 1 |
| `RepertoireRsipaDesUsagersJdbc.java` | partage | 2 | 1 | uuid lu en objet 1 |
| `Repositories.java` | parc | 60 | 27 | on conflict 1, booléen littéral 26 |
| `ServicesDeclaresReconnusJdbc.java` | facturation | 2 | 2 | uuid lu en objet 2 |
| `ServicesFacturesJdbc.java` | partage | 3 | 4 | limit / offset 2, uuid lu en objet 2 |
| `SourcesDCIJdbc.java` | interfacage | 3 | 3 | limit / offset 1, uuid lu en objet 2 |
| `SourcesICLSCJdbc.java` | interfacage | 13 | 2 | limit / offset 1, uuid lu en objet 1 |
| `DepotEmpreinteDEnvironnementJdbc.java` | plateforme | 2 | 1 | uuid lu en objet 1 |
| `DepotNotesDeVersionJdbc.java` | plateforme | 6 | 2 | uuid lu en objet 2 |
| `DepotDossiersDeSignatureJdbc.java` | signature | 8 | 3 | uuid lu en objet 3 |
| `DepotReglesDeSignatureJdbc.java` | signature | 4 | 2 | uuid lu en objet 2 |
| `DepotSceauxDeSignatureJdbc.java` | signature | 2 | 1 | uuid lu en objet 1 |
| `DepotSignaturesPersonnellesJdbc.java` | signature | 4 | 3 | limit / offset 1, uuid lu en objet 2 |
| `DepotAccesDeSoutienJdbc.java` | soutien | 6 | 1 | uuid lu en objet 1 |
| `RegistreDesActesDeSoutienJdbc.java` | soutien | 2 | 2 | uuid lu en objet 2 |
| `RegistreDePresenceEnBase.java` | tempsreel | 8 | 1 | on conflict 1 |
| `DepotFenetresDeTravauxJdbc.java` | travaux | 5 | 2 | uuid lu en objet 2 |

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
