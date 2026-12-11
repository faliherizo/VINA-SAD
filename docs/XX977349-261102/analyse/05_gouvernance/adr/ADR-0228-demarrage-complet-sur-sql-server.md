# ADR-0228 — Démarrage complet de l'API sur SQL Server : schéma métier, gardes, profil et tranche d'intégration

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-g (base de données multi-SGBD, lot g)
- **S'appuie sur** : ADR-0013 (inaltérabilité), ADR-0090 et ADR-0114 (rôle applicatif, compte d'exécution),
  ADR-0183 (chaîne d'intégration), ADR-0213 (multi-SGBD), ADR-0223 (Security Policy), ADR-0225 (lectures
  portables), ADR-0226 (upserts), ADR-0227 (migrations procédurales)
- **Migrations** : SQL Server seulement, `db/sqlserver/` 300 à 308 (`dbms:mssql`, au-dessus de 293, sous le bloc
  « toujours en dernier » de la 270); PostgreSQL inchangé (aucun changeset appliqué modifié)
- **Attente externe** : aucune

## Contexte et problème

À la fin du lot f, le journal SQL Server ne portait que le socle (format portable, cloisonnement, sessions, verrou,
registres des clés et des incidents, pseudonyme, comptes de lecture). Les 300 et quelques tables métier, leurs
données de référence, leurs gardes d'inaltérabilité, les neuf vues analytiques et les deux gardes de démarrage
(cloisonnement actif, compte d'exécution sans droits en trop) restaient propres à PostgreSQL : l'application ne
démarrait pas sur SQL Server, et rien dans la chaîne d'intégration ne l'aurait remarqué.

Le lot g doit : poser tout le schéma métier sur SQL Server, avec ses gardes; démarrer l'API sous le profil
`sqlserver` (Hibernate en validation, gardes exigées); jouer en HTTP réel un parcours de fumée (session, usager,
demande, tâche, relecture, isolement entre deux établissements); et ajouter une tranche « sqlserver » à la chaîne.

## Options considérées

### Q1. Comment obtenir le schéma métier sur SQL Server

1. **Traduire les 271 changesets PostgreSQL un à un** : rejouer sur SQL Server l'évolution d'une base qui n'a jamais
   existé sur ce SGBD (colonnes ajoutées puis retirées, tables renommées); des milliers de lignes à relire.
2. **Rédiger le journal depuis l'état final** que l'historique PostgreSQL laisse au catalogue (tables, clés,
   unicités, `check`, valeurs par défaut, descriptions, données de référence et de démonstration, clés étrangères,
   index), par un rédacteur relu et versionné; un essai confronte ensuite les deux bases à chaque passe.
3. **`ddl-auto` de Hibernate** : ne pose ni `check`, ni unicités filtrées, ni descriptions, ni données, et Hibernate
   ne connaît pas la moitié des tables (JDBC).

### Q2. Chaînes de caractères

1. `nvarchar` partout, avec `use_nationalized_character_data` : les lectures passent par `getNString`, que le pilote
   refuse sur une colonne `varchar` (« conversion de varchar en NCHAR »), et le format portable (251) en a.
2. **`nvarchar(n)` jusqu'à 4 000, `varchar(max)` au-delà** (collation UTF-8 de la base : l'Unicode est conservé),
   sans option nationale : Hibernate tient `nvarchar` et `varchar` pour équivalents à la validation, et une colonne
   de plus de 8 000 caractères en `nvarchar` serait refusée comme `clob`.

### Q3. UUID liés par nom

Les dépôts JDBC liaient leurs UUID par `Types.OTHER`, que `mssql-jdbc` refuse (« conversion de GUID en OTHER »).

1. Une branche par SGBD dans chaque dépôt : interdite (ADR-0213, le choix du SGBD est une configuration).
2. **`DialecteSql.typeUuid()`** : `Types.OTHER` sur PostgreSQL (le texte et la liaison d'avant, à l'identique),
   `Types.VARCHAR` sur SQL Server, avec la valeur déjà passée par `versBase()`.

### Q4. La garde du cloisonnement ne voit pas la politique

`GardeDuCloisonnement` vérifie au démarrage, sous le rôle applicatif, que le filtre est actif. Le catalogue
(`sys.security_policies`) ne montre une politique qu'à qui en a la définition, et la 270 refuse au rôle applicatif
tout droit sur le schéma du cloisonnement (`deny control`, qui emporte `view definition`).

1. Lever le refus de la 270 : ouvrirait au rôle applicatif la définition du prédicat.
2. Lire sous un autre compte : la garde doit vérifier la connexion de l'application, pas une autre.
3. **Une fonction `dbo.filtre_de_cloisonnement_actif(@table)`, `with execute as owner`** (308), qui répond par oui
   ou non sans rien montrer de la définition.

### Q5. Tranche « sqlserver » de la chaîne

1. Un profil Maven de plus, avec sa liste de classes : à tenir à jour à la main.
2. **Une étiquette JUnit `sqlserver`** posée par `SurSqlServerReel` (héritée par chaque essai sur SQL Server réel),
   et trois propriétés du profil `essais-integration` (`telesoin.essais.groupes`, `telesoin.essais.exclus`,
   `telesoin.essais.couverture`); `CategoriesDesEssaisTest` exige l'étiquette sur toute classe qui démarre
   `MSSQLServerContainer`.

## Décision

**Q1 : option 2.** `RedacteurDuJournalSqlServer` (essai, hors de l'application) lit une base PostgreSQL migrée et
écrit 300 (322 tables, unicités sur colonnes facultatives en index uniques filtrés — même règle que PostgreSQL, qui
admet plusieurs nuls), 301 (référentiels), 302 (cohorte de démonstration, contexte `demo`), 303 (clés étrangères et
index, après les données; index d'expression `lower(…) text_pattern_ops` en index sur la colonne,
`coalesce(colonne, valeur)` unique en deux index filtrés). `TraductionVersSqlServer` porte la table des types et des
expressions; les mots réservés de T-SQL sont mis entre crochets. `PariteDuSchemaSurLesDeuxSgbdTest` confronte, à
chaque passe, colonnes, nullabilité, clés primaires et étrangères des deux bases : une migration PostgreSQL sans son
pendant SQL Server fait échouer la chaîne.

Les mécanismes procéduraux ne se dérivent pas d'un catalogue; ils sont écrits à la main :

- **304** — `mettre_en_ajout_seul` réécrite avec le mode `fin-de-contrat` (refusé au lot f en attendant les tables) :
  une suppression n'est admise que si une destruction est annoncée en `SESSION_CONTEXT`
  (`telesoin.destruction_en_cours`), en cours, non close par son journal d'effacement, pour l'établissement de la
  ligne (lu chez un ou deux parents quand la ligne ne le porte pas), et selon la table pour son usager ou sa pièce.
  La procédure vérifie la clé primaire **avant** d'inscrire quoi que ce soit, et s'exécute dans une transaction avec
  `xact_abort` : un refus ne laisse aucun demi-état. Chaque table en ajout seul de PostgreSQL reçoit son appel.
- **305** — les gardes à condition (« se clôt une seule fois » par `mettre_en_cloture_unique`, colonnes de clôture
  prises au catalogue; « figé une fois clos », « répondue une fois », « figée une fois publiée » écrits table par
  table), le journal d'utilisation (épuration admise dans la transaction qui a posé son ancre,
  `current_transaction_id()`), les tentatives sur compte inconnu (suppression passé treize mois) et l'historisation
  des rattachements.
- **306, 307** — les neuf vues analytiques et `analytique.libelle`, mêmes colonnes et même filtre que PostgreSQL,
  avec leurs descriptions.
- **303** — la clé étrangère `acces_analytique → etablissement` attendue depuis le lot f.

**Q2 : option 2.** **Q3 : option 2** (23 liaisons dans 14 dépôts; contrat `uuidFacultatifLieParNom` ×2 SGBD).
**Q4 : option 3.** **Q5 : option 2.**

`GardeDuCompteDExecution` reçoit la requête SQL Server des droits en trop : administrateur du serveur, propriété de
la base, administration du schéma, création de tables, modification des schémas, levée du cloisonnement
(`ALTER ANY SECURITY POLICY`). Un SGBD inconnu n'est pas vérifié (aucun n'est configurable hors des deux).

Le profil `sqlserver` (`application.yml`) choisit le pilote, le journal `db.changelog-sqlserver.yaml`,
`preferred_instant_jdbc_type: TIMESTAMP` et `telesoin.persistance.sgbd: sqlserver` — rien d'autre ne change.

## Corrections apportées en chemin

- `destruction_annoncee()` et la garde d'épuration testaient la forme de l'UUID annoncé par
  `patindex('%[^0123456789abcdef-]%')` : en T-SQL, `f-]` se lit comme un intervalle, la lettre `f` était refusée et
  aucune destruction n'était jamais admise. Le tiret est désormais en tête de la classe.
- `mettre_en_cloture_unique` comparait des noms du catalogue (collation du catalogue) à une table variable (collation
  de la base contenue) : `collate catalog_default`.

## Vérification

Voir 05_stories_restantes.md, ligne « 8 g », pour les chiffres de la passe.

- `DemarrageSurSqlServerTest` : l'API démarre sur SQL Server 2022 (Testcontainers) sous le compte applicatif,
  Liquibase sous l'administrateur, Hibernate en validation, gardes du cloisonnement et du compte d'exécution
  exigées; session ouverte (et refusée sur mot de passe faux); usager, demande, tâche créés et relus en HTTP réel;
  depuis un autre établissement, usager et demande en 404, tâche absente; l'administrateur sans portée ne lit aucun
  usager.
- `GardesDuDemarrageSurSqlServerTest` : le compte applicatif passe les deux gardes; `sa` est refusé en nommant ses
  droits en trop; une politique désactivée est signalée.
- `GardesDuSchemaMetierSurSqlServerTest` : fin de contrat (annonce en majuscules, destruction prématurée ou déjà
  journalisée refusées), destruction d'un usager, de pièces, établissement lu chez le parent, clôture unique,
  journal d'utilisation, tentatives, historisation, neuf vues, `libelle`.
- `PariteDuSchemaSurLesDeuxSgbdTest`, `MigrationsProceduralesParSgbdArchitectureTest` (vues, ajout seul, gardes à
  condition, troncature : PostgreSQL et SQL Server doivent nommer les mêmes tables).

## Conséquences

**Positives**

- L'API démarre et sert un parcours métier complet sur SQL Server, sans une ligne de code métier propre au SGBD.
- Une migration PostgreSQL sans pendant SQL Server, une table en ajout seul sans refus, une vue sans sa traduction
  font échouer la chaîne (parité, architecture).
- La tranche « sqlserver » rejoue à chaque PR tout essai étiqueté, et alimente la couverture agrégée.

**Négatives et dettes**

- Le journal SQL Server part d'un état figé : toute migration PostgreSQL ultérieure doit être écrite deux fois
  (la parité l'exige, elle ne la rédige pas).
- La cohorte de démonstration (302) porte des instants figés à la rédaction, là où PostgreSQL les calcule.
- ~~`libelle()` lit la langue `fr`, alors que les libellés de démonstration sont en `fr-CA`~~ : corrigé des deux côtés
  par de nouveaux changesets (272, 309), [ADR-0230](ADR-0230-destruction-export-et-transport-portables-sur-sql-server.md).
- La tranche « sqlserver » ne joue que les essais écrits pour SQL Server; la suite d'intégration complète de
  PostgreSQL n'y est pas rejouée. ~~Restent propres à PostgreSQL `EffaceurDeDonneesJdbc`, la liste d'UUID liée de
  `RetenueDuJournal` et `GardeDuTransportVersLaBase`~~ : portés par
  [ADR-0230](ADR-0230-destruction-export-et-transport-portables-sur-sql-server.md), avec l'export de l'établissement
  que la fin de contrat produit. Le reste du SQL propre à PostgreSQL disparaît avec la migration des dépôts JDBC vers
  Spring Data JPA (lot h).
