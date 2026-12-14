# ADR-0229 — Accès ordinaires par Spring Data JPA, SQL par SGBD réservé à la couche sécurité

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-h (base de données multi-SGBD, lot h), décision de l'utilisateur du 2026-12-11; lot h-0 (cadre
  et pilote)
- **S'appuie sur** : ADR-0013 (inaltérabilité), ADR-0090 et ADR-0223 (cloisonnement), ADR-0183 (catégories d'essais),
  ADR-0213 (multi-SGBD), ADR-0225 (lectures portables), ADR-0226 (upserts), ADR-0227 (migrations procédurales),
  ADR-0228 (démarrage sur SQL Server)
- **Remplace en partie** : ADR-0213, Q1 option 3, pour les accès ordinaires (la couche `sgbd` reste pour la couche
  sécurité); le lot « US-609-h » de l'ADR-0213 (montée Java 25 / Spring Boot 4.1) est repoussé, il ne précède plus
  ce lot
- **Inventaire** : [20_inventaire_jdbc_vers_jpa.md](../../02_architecture/20_inventaire_jdbc_vers_jpa.md)
- **Migrations** : aucune au lot h-0
- **Attente externe** : aucune

## Contexte et problème

À la fin du lot g, Télésoin démarre sur PostgreSQL et sur SQL Server. Ses 151 classes de production qui emploient
`JdbcTemplate`, `NamedParameterJdbcTemplate` ou `JdbcClient` (148 dans `telesoin-infrastructure`, dont 121 dans
`infrastructure.persistance`, plus 3 classes de configuration; ≈ 17 600 lignes) écrivent leur SQL à la main. Les lots
d et e l'ont rendu portable par le dialecte (`lireUuid`, `paginer`, `upsert`, `typeUuid`). Chaque nouveau SGBD (Oracle
au lot i) demanderait pourtant de revisiter chacune de ces instructions, et chaque module de les écrire deux fois.

Le SQL des accès ordinaires — insérer, relire, filtrer, paginer, compter — n'a rien de propre à Télésoin. Ce qui l'est,
c'est la couche de sécurité de la base : cloisonnement par établissement (RLS sur PostgreSQL, Security Policy sur SQL
Server), déclencheurs d'ajout seul, comptes et vues de lecture analytique, contexte de session, destruction et
épuration qui franchissent ces gardes. Cette couche ne s'exprime en aucun langage portable.

Il faut décider comment écrire les accès ordinaires pour qu'ils servent tous les SGBD, et où passe la frontière avec la
couche de sécurité.

## Options considérées

1. **Statu quo : JDBC et dialecte** (lots a à g). Le SQL reste lisible et maîtrisé. Mais chaque SGBD ajouté fait
   repasser sur ≈ 710 instructions; le dialecte grossit à chaque trait (pagination, upsert, UUID, booléens, dates); la
   correspondance des lignes est écrite à la main dans 151 classes; aucun outil ne vérifie le SQL contre le schéma
   avant l'exécution.
2. **jOOQ**. Requêtes typées, générées depuis le schéma, rendues dans le dialecte de chaque SGBD; le SQL reste
   visible. Mais les dialectes SQL Server et Oracle de jOOQ sont sous licence commerciale; il faut un générateur de
   code branché sur une base migrée à chaque construction; il s'ajoute à Hibernate, déjà présent (95 entités), au lieu
   de le remplacer.
3. **Spring Data JDBC**. Plus simple que JPA (pas de contexte de persistance, pas de chargement paresseux). Mais ses
   agrégats imposent leur forme (une racine, des enfants possédés, une table par classe), que les tables existantes ne
   suivent pas; les requêtes dérivées et `@Query` restent du SQL natif, donc par SGBD; et l'application aurait deux
   cadres de persistance à côté de JPA.
4. **Spring Data JPA / Hibernate** (retenue). Hibernate connaît les dialectes de PostgreSQL, SQL Server, Oracle et H2;
   JPQL est portable; Hibernate valide déjà le mapping contre le schéma au démarrage (`ddl-auto: validate`), sur les
   deux SGBD depuis le lot g; 95 entités et une centaine de dépôts Spring Data existent déjà, avec leurs conventions.

## Décision

**Option 4.** Tout accès ordinaire aux données passe par une entité JPA et un dépôt Spring Data : requêtes dérivées,
JPQL (`@Query`), Criteria, projections (constructeur ou interface). Le SQL écrit à la main, par SGBD, est réservé à la
**couche de sécurité de la base**, liste fermée :

| Motif | Exemples |
|---|---|
| Contexte de session et cloisonnement | `ContexteSessionPostgres`, `ContexteSessionSqlServer` (hors JDBC Spring), administration et vérification des politiques |
| Comptes et vues de lecture analytique | `RegistreDesComptesDeLectureJdbc`, `LecteurAnalytiqueJdbc`, `AgregateurAnalytiqueJdbc` |
| Destruction et épuration face aux gardes d'ajout seul | `EffaceurDeDonneesJdbc`, `EpurateurDuJournalJdbc` |
| Chaîne d'empreintes du journal | `AmorceDeLaTeteDeChaineJdbc` |
| Verrouillage, compteurs atomiques, schéma d'une bibliothèque | `CompteurParFenetreJdbc`, ShedLock (`ConfigurationHauteDisponibilite`) |

Une classe n'y entre qu'avec son motif, écrit dans la liste blanche de `AccesJdbcReserveArchitectureTest`. Les
migrations des tables nouvelles s'écrivent en changements Liquibase génériques (`createTable`, `addColumn`,
`createIndex`, `remarks`), joués par les deux journaux; le procédural (politiques, déclencheurs, fonctions) reste en
SQL par SGBD (ADR-0213, Q2 option C). Un changeset appliqué ne se modifie jamais.

### Conventions des dépôts portés

- **Le port du domaine ne change pas**; seul l'adaptateur change, et l'adaptateur JDBC est supprimé dans le même lot.
- **Une entité par table**, dans `infrastructure.persistance`, avec ses fabriques `de(objetDuDomaine)` et sa
  restitution `versDomaine()` : la correspondance est portée par l'entité, non par un `RowMapper` dispersé.
- **Un dépôt Spring Data par fichier**, à côté de son entité (`CiblesDIndicateursRepository`…), et non plus dans la
  classe `Repositories` : deux lots ne touchent pas le même fichier. Le balayage de `ApplicationTelesoin` (paquet
  `infrastructure.persistance`) les trouve sans configuration.
- **Identifiant attribué par l'application** : l'entité étend `EntiteAIdentifiantAttribue` (`Persistable`), pour que
  Spring Data insère sans relire la ligne. **Table en ajout seul** : l'entité porte en plus `@Immutable`.
- **Tri total** de toute liste paginée (une colonne métier, puis l'identifiant) : `uniqueidentifier` ne se trie pas
  comme `uuid` (ADR-0213), et une page ne doit ni répéter ni sauter de ligne.
- **Projection calculée par la base** pour les agrégats (`select new …(…, count(…)) … group by`), jamais en chargeant
  les lignes une à une.

### Requêtes natives

`@Query(nativeQuery = true)`, `createNativeQuery` et `@NativeQuery` sont interdits hors de la couche de sécurité. Une
requête que JPQL n'exprime pas (`distinct on`, CTE récursive, fonctions fenêtrées complexes) est d'abord réécrite en
HQL 6 (qui connaît `row_number() over`, les CTE, `cast`, `coalesce`), ou portée par une vue créée par migration et
lue par une entité `@Immutable`; à défaut, la classe va en « à arbitrer » de l'inventaire, et l'arbitrage décide.
Les six classes « à arbitrer » de l'inventaire sont dans ce cas.

### Cloisonnement : la RLS et la Security Policy s'appliquent toujours

Hibernate n'ouvre pas ses propres connexions : il emprunte celles de la source de données de l'application,
`SourceDeDonneesCloisonnee`, qui pose la portée du fil (établissement ou contournement nommé) dans la session de
chaque connexion empruntée, avant toute requête — `set_config` et `set role` sur PostgreSQL, `sp_set_session_context`
sur SQL Server. `JpaTransactionManager` lie la connexion de la transaction à cette source (`ConnectionHolder`), et
`CloisonnementDeLaBase` y reporte un changement de portée survenu pendant la transaction : la même règle vaut pour JDBC
et pour JPA. `AspectDuCloisonnement`, de précédence la plus haute, pose la portée **avant** l'ouverture de la
transaction de l'adaptateur. Le socle des contrats le prouve sur les deux SGBD : sous JPA, une requête qui nomme
explicitement un autre établissement ne rend rien, et une écriture pour un autre établissement est refusée par la
politique (`row-level security` sur PostgreSQL, `block predicate` sur SQL Server).

### Transactions

- Une transaction par méthode d'adaptateur (`@Transactional`, `readOnly = true` en lecture), comme avant; le cas
  d'utilisation qui enchaîne plusieurs ports ouvre la sienne, et les adaptateurs s'y joignent.
- Un adaptateur JPA et une classe JDBC de la couche sécurité appelés dans la même transaction partagent la même
  connexion, donc la même portée et le même instant de validation (exemple déjà en service :
  `DepotConfigurationsDesModulesJpa` et `HistoriqueDesReglagesJdbc`).
- `open-in-view` reste à `false` : aucune entité ne sort d'une transaction; l'adaptateur rend des objets du domaine.

## Conséquences

**Positives**

- Un SGBD de plus (Oracle, lot i) ne touche plus aux accès ordinaires : Hibernate en a le dialecte, et le contrat de
  chaque dépôt le vérifie. Le dialecte maison ne sert plus qu'à la couche de sécurité.
- Le mapping est validé contre le schéma au démarrage, sur chaque SGBD, au lieu d'échouer à la première exécution.
- Chaque dépôt porté reçoit une suite de contrat jouée sur PostgreSQL et SQL Server réels, cloisonnement actif.
- La liste blanche ne fait que raccourcir : une classe portée dont la ligne reste fait échouer la chaîne.

**Négatives et risques**

- **Performance** : un contexte de persistance par transaction (mémoire, vérification des changements à la
  validation). Les lectures se font en `readOnly = true` (Hibernate n'y vérifie pas les changements); les listes
  passent par des projections ou des entités sans association; les écritures en masse (import, purge) restent à
  mesurer, et vont en « à arbitrer » si JPA y est trop lent.
- **Requêtes N+1** : aucune association `@OneToMany` ou `@ManyToOne` n'est ajoutée sans `join fetch` ou graphe
  d'entité dans la requête qui la lit; les entités portées gardent des colonnes d'identifiants (`usagerId`,
  `prioriteValeurId`), comme les tables, plutôt que des associations. Une association chargée paresseusement hors
  transaction échouerait (`open-in-view: false`) : c'est voulu.
- **Upserts** : `save` d'une entité connue fait une lecture puis une écriture, sans l'atomicité d'un `merge … with
  (holdlock)`. Un upsert dont l'atomicité sous concurrence est le contrat (compteur, jeton unique) reste dans la
  couche sécurité, sur le patron de `CompteurParFenetreJdbc` (ADR-0226).
- **Instants** : les entités rangent des `Instant` en UTC (`hibernate.jdbc.time_zone: UTC`), comme les 95 entités
  existantes; un lecteur JDBC de la couche sécurité qui lit les mêmes colonnes garde la convention `InstantsEnBase`.
- **Deux cadres pendant la transition** : tant que tous les lots ne sont pas faits, JDBC et JPA coexistent; l'inventaire
  ordonne les lots, et la liste blanche dit où en est la transition.
- La montée Java 25 / Spring Boot 4.1 et l'adoption de `vhp-persistance` (ADR-0213) restent à faire. `vhp-socle` est
  compilé en Java 25 pour Spring Boot 4.1 : aucune dépendance n'y est ajoutée. Ses idées sont reprises sans son code :
  identifiant attribué par l'application et contrat joué sur chaque SGBD (`ContratAccesDonnees`), portée posée à
  chaque emprunt de connexion (`DataSourcePortee`, déjà calqué par `SourceDeDonneesCloisonnee`). Son `EntiteLocataire`
  (clé composite locataire + identifiant, verrou optimiste) n'est pas repris : les tables de Télésoin ont une clé
  simple, et changer les clés primaires serait une migration de toutes les tables.

## Lot h-0 : cadre et pilote

- **Cadre d'essai** : `BaseDuContratJpa` (socle des suites, preuve du cloisonnement sous JPA), `ContratJpaSurPostgres`
  (application sur PostgreSQL réel) et `ContratJpaSurSqlServer` (application sur SQL Server réel, profil `sqlserver`,
  étiquette `sqlserver` héritée de `SurSqlServerReel` : tranche SQL Server de la chaîne, écartée des tranches
  PostgreSQL), `PorteeDesAppels` (chaque appel au dépôt sous l'établissement qu'il vise, comme sous son cas
  d'utilisation).
- **Pilote**, trois dépôts représentatifs : `DepotCiblesDIndicateursJpa` (CRUD simple, en ajout seul, contrat commun
  avec le double en mémoire), `DepotListesDAttenteJpa` (liste filtrée par portée, rangée par un attribut de
  référentiel, paginée avec total; historique en ajout seul), `DepotPortsDAttacheJpa` (CRUD et agrégat par
  projection `group by`). Les trois adaptateurs JDBC sont supprimés.
- **Garde** : `AccesJdbcReserveArchitectureTest`, liste blanche en fichiers par lot
  (`src/test/resources/architecture/acces-jdbc-admis/`).
- Aucune migration : les tables existent sur les deux SGBD; `PariteDuSchemaSurLesDeuxSgbdTest` reste vert.

## Lots suivants

Voir l'inventaire, § 3 : onze lots de portage (h-1 à h-11) de 8 à 14 classes, groupés par contexte métier, puis
l'arbitrage des six classes « à arbitrer » (h-12). À la fin, la liste blanche ne compte que la couche sécurité.

## Amendement du 2026-12-14 — liste fermée finale (ADR-0267)

Le lot h-13 ([ADR-0267](ADR-0267-residu-sql-en-jpql-et-liste-fermee-finale-de-la-couche-sql-par-sgbd.md)) porte en
JPQL les compteurs (quotas, numéros des demandes de soutien), l'épuration du
journal hors son annonce et les codes des autres établissements. Le motif « verrouillage, compteurs atomiques » se réduit
à l'amorce de la tête de chaîne du journal (seul `merge … with (updlock, holdlock)` sérialise ses premiers actes sur
SQL Server) : un incrément sous concurrence s'écrit `update … set n = n + 1` puis lecture, et une ligne absente se
crée par `insert … on conflict do nothing`, dans la même transaction. La couche SQL par SGBD est arrêtée à douze classes
(variables de session des gardes en ajout seul, catalogue de la base, rôles et vues analytiques, amorce du journal,
ShedLock), bornée par
`AccesJdbcReserveArchitectureTest`.
