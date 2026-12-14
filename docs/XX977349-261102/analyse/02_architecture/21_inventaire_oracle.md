# 21. Inventaire Oracle : ce qui attend un pendant Oracle Database 23ai

> US-609-i, décision [ADR-0260](../05_gouvernance/adr/ADR-0260-oracle-23ai-socle-types-chaine-vide-et-vpd.md) du
> 2026-12-13. Relevé du 2026-12-13 sur la branche `us-609-i1-oracle-socle` (partie de `develop` 43bc50d75, après le
> lot h). Fait suite aux inventaires [19](19_inventaire_sql_propre_a_postgresql.md) (SQL propre à PostgreSQL) et
> [20](20_inventaire_jdbc_vers_jpa.md) (JDBC vers Spring Data JPA). Base d'essai : `gvenzl/oracle-free:23-slim-faststart`,
> soit *Oracle AI Database 26ai Free* 23.26.4.0.0 (`compatible` 23.6.0, `max_string_size = STANDARD`, AL32UTF8).

## 1. En bref

| | État au sous-lot i-1 |
|---|---|
| Schéma (tables, colonnes, clés, contraintes, index) | **Fait** : généré depuis PostgreSQL, 346 tables, 718 changesets (400 à 403), appliqué sur base vierge |
| Données de référence et de démonstration | **Fait** : 401 (2 changesets) et 402 (42, contexte `demo`) |
| Validation Hibernate (`ddl-auto: validate`) | **Fait** : `DialecteHibernateOracle` (varchar ↔ clob) |
| Dialecte SQL de la couche par SGBD | **Fait** : `DialecteOracle` (pagination, dictionnaire, UUID, upserts, instantané) |
| Démarrage de l'API et parcours HTTP | **Fait en essai** (cloisonnement substitué) — **refusé hors essai** jusqu'à la VPD |
| Cloisonnement (VPD), compte d'exécution séparé | i-2 |
| Ajout seul, inaltérabilité, gardes conditionnelles | i-2 |
| Vues analytiques, pseudonymisation, comptes de lecture | i-3 |
| Couche SQL par SGBD : SQL propre restant | i-4 |
| Destruction, export de réversibilité | i-5 |
| Suites de contrat JPA | 16 sur 45 vertes hors cloisonnement (versionnées); 67 écarts relevés (§ 3) : i-2 à i-6 |
| Travail de CI | proposé (§ 5), non appliqué |

Règle tenue : **aucun changement de comportement sur PostgreSQL ni SQL Server**. Le seul code de production
partagé qui change, `EffaceurDeDonneesJdbc`, résout sa stratégie de destruction à l'usage plutôt qu'à la
construction (même résultat sur les deux SGBD; sur Oracle, refus nommé au lieu d'un démarrage impossible).

## 2. Inventaire par famille

### 2.1 Migrations : les 36 fichiers de `db/sqlserver`

Les fichiers 300 à 303 sont générés (`GenerationDuJournalSqlServerTest`); leur pendant Oracle, 400 à 403, l'est aussi
(`GenerationDuJournalOracleTest`). Les autres sont écrits à la main et attendent leur pendant Oracle, numéroté 404 et
suivants.

| Fichier SQL Server | Changesets | Objet | Pendant Oracle | Sous-lot |
|---|---:|---|---|---|
| 270-cloisonnement-par-security-policy | 6 | Prédicats et Security Policy par établissement | VPD : `DBMS_RLS.ADD_POLICY`, fonction de prédicat, `update_check` | i-2 |
| 270-cloisonnement-en-dernier | 1 | Politique activée après les données | `DBMS_RLS.ENABLE_POLICY` en dernier changeset | i-2 |
| 275-sessions-et-verrou-des-taches | 2 | `spring_session`, ShedLock | Tables déjà dans 400; index et droits à vérifier | i-4 |
| 276-echecs-du-flux-analytique | 1 | Journal des échecs | Généré dans 400; droits | i-3 |
| 277-presence-temps-reel | 1 | Présence | Généré dans 400; droits | i-4 |
| 290-inalterabilite-en-ajout-seul | 4 | Déclencheurs « ajout seul » du journal | Déclencheurs `before update or delete` levant `raise_application_error` | i-2 |
| 291-registres-des-cles-et-des-incidents | 4 | Ajout seul des registres | Idem | i-2 |
| 292-pseudonymisation-analytique | 4 | Sel et fonctions de pseudonymisation | Fonction PL/SQL `standard_hash` (SHA-256) | i-3 |
| 293-comptes-de-lecture-analytique | 11 | Procédures d'ouverture et de révocation de comptes | `create user` / `grant` par procédure à droits du définisseur | i-3 |
| 304-inalterabilite-du-schema-metier | 189 | Ajout seul table par table | 189 déclencheurs générés (même générateur, gabarit PL/SQL) | i-2 |
| 305-gardes-conditionnelles-et-historisation | 28 | Gardes conditionnelles, historisation | Déclencheurs composés (`compound trigger`) | i-2 |
| 306-vues-analytiques | 10 | Vues du schéma `analytique` | Vues; schéma = utilisateur `analytique` | i-3 |
| 307-descriptions-des-vues-analytiques | 9 | Descriptions | `comment on table/column` | i-3 |
| 308-politique-visible-de-l-application | 2 | Politique visible | Prédicat VPD | i-2 |
| 309-libelle-analytique-en-francais-canadien | 1 | Libellé fr-CA | `nlssort(…, 'NLS_SORT=FRENCH_M')` | i-3 |
| 310-rang-du-journal-unique-hors-nuls | 1 | Unicité filtrée | Index fonctionnel `case when … end` (patron déjà dans 403) | i-2 |
| 311-index-uniques-filtres-de-la-medication | 1 | Unicité filtrée | Idem | i-2 |
| 331, 340, 351, 371, 373, 375, 379, 381, 383, 385, 387, 391, 393 | 25 | Gardes et prédicats ajoutés story par story | Pendants un à un (déclencheurs, prédicats VPD, index fonctionnels) | i-2 / i-3 |
| 389-isolation-par-instantane | 1 | `ALLOW_SNAPSHOT_ISOLATION` | Aucun : la lecture cohérente d'Oracle est native (§ 2.6) | — |

Dans l'historique générique (`db/changelog`), 127 changesets portent `dbms:postgresql` (fonctions, déclencheurs,
RLS, vues) et 16 `dbms:h2`. Comme pour SQL Server, le journal Oracle n'inclut pas cet historique : son état final est
traduit par le générateur, et ses objets procéduraux sont réécrits à la main. Aucun changeset générique n'a donc à
recevoir de filtre `dbms`. Le seul fichier générique inclus, 251 (`compteur_de_debit`, YAML portable), déclare déjà
sa propriété `horodatage` pour `postgresql,oracle` et `mssql`; le journal Oracle déclare avant lui la propriété `horodatage = timestamp(6) with local time zone`
(Liquibase retient la première déclaration), sans éditer 251 : ORA-02329 refuse un fuseau explicite dans une clé
primaire.

### 2.2 Classes de la couche sécurité (`securite-sgbd.txt`)

| Classe | Dépendance au SGBD | Sur Oracle aujourd'hui | Sous-lot |
|---|---|---|---|
| `ContexteSession*` / `CatalogueDesContextesDeSession` | Pose de l'établissement dans la session | **Absent : démarrage refusé** (voulu) | i-2 (`ContexteSessionOracle`, paquet `dbms_session.set_context`) |
| `GardeDuCloisonnement` | Vérifie que la politique est active | Laisse passer un produit inconnu | i-2 (lire `user_policies`) |
| `EcritureDesAttributsDeSession` | Upsert des attributs Spring Session | `SqlParSgbd` sans Oracle : refus à l'usage | i-4 |
| `EpurateurDuJournalJdbc` | Annonce de l'épuration (`set_config`, `sp_set_session_context`) | Refus à l'usage | i-2 (contexte d'application) |
| `AmorceDeLaTeteDeChaineJdbc` | Chaîne d'empreintes | À éprouver | i-2 |
| `CompteurDeBilletsJdbc` | Upsert incrémenter-et-renvoyer | `DialecteOracle` refuse `renvoyer` (pas de `returning` lisible sur `merge`) | i-4 (`merge` puis `select … for update`, ou bloc PL/SQL avec `returning into`) |
| `CompteurParFenetreJdbc` | Upsert incrémenter | `merge` mono-clé : course perdue par ORA-00001 possible | i-4 (reprise sur ORA-00001) |
| `RegistreDesComptesDeLectureJdbc` | Procédures de comptes, preuve SCRAM | Refus à l'usage | i-3 |
| `LecteurAnalytiqueJdbc`, `AgregateurAnalytiqueJdbc`, `ExpressionsAnalytiques` | Fragments SQL par SGBD | `ExpressionsAnalytiques.pour(ORACLE)` refuse | i-3 (`ExpressionsAnalytiquesOracle`) |
| `ConfigurationHauteDisponibilite` | Réplication | À décider avec l'hébergeur | hors lot |
| `EffacementParSgbd`, `EffacementSurPostgres`, `EffacementSurSqlServer`, `EffaceurDeDonneesJdbc` | Désactivation des gardes le temps d'une destruction | Refus nommé à l'usage | i-5 (`EffacementSurOracle`) |
| `CodesDesAutresEtablissements` | Contournement de l'unicité | À éprouver avec la VPD | i-2 |
| `ProducteurDePaquetZip`, `SchemaDeLaBase` | Export de réversibilité piloté par le catalogue | Dictionnaire en place (`DialecteOracle.tablesDuSchemaCourant`) | i-5 |
| `TransportVersLaBase` | TLS vers la base | **Fait** : `tcps`, `ssl_server_dn_match`, `sys_context('USERENV','NETWORK_PROTOCOL')` | — |

### 2.3 Types

| PostgreSQL | Oracle retenu | Motif |
|---|---|---|
| `uuid` | `raw(16)` | Type d'Hibernate pour `UUID`; 16 octets (ADR-0260, option 1) |
| `varchar(n)` | `varchar2(n char)`, `clob` si n > 4000 | Longueur en caractères, pas en octets (AL32UTF8) |
| `text` | `clob`; `varchar2(1000 char)` dans une clé ou un index | Un `clob` ne s'indexe pas |
| `char(n)` | `char(n char)` | |
| `boolean` | `boolean` | Type SQL natif depuis 23ai |
| `timestamp` | `timestamp(6)` | |
| `timestamptz` | `timestamp(6) with time zone`; `with local time zone` dans une clé | ORA-02329 |
| `time` (`LocalTime`, ADR-0252) | `timestamp(6)` | Oracle n'a pas de type heure; Hibernate lie `LocalTime` en horodatage |
| `date` | `date` | Porte aussi l'heure sur Oracle : toujours écrite à minuit |
| `integer` / `bigint` / `smallint` | `number(10)` / `number(19)` / `number(5)` | Types attendus par Hibernate |
| `double precision` | `float(53)` | |
| `numeric(p,s)` | `number(p,s)` | |
| `bytea` | `blob` | |
| `jsonb` | aucun dans le schéma courant | 23ai offre `json` le jour venu |

### 2.4 Chaîne vide = `NULL`

Oracle confond `''` et `NULL` (ADR-0260, option 2 : la chaîne vide n'est pas une valeur du domaine).

- Relevé du générateur : **un** défaut `''` sur une colonne `not null` — `changement_de_situation.sejour` — et
  **aucune** donnée de référence ou de démonstration vide dans une colonne `not null`.
- Les contraintes `<> ''` deviennent `is not null`, `= ''` devient `is null` (`TraductionVersOracle`).
- Reste à faire (i-6) : décider `changement_de_situation.sejour` (défaut retiré ou valeur métier), et une
  vérification des suites de contrat « aucune écriture de `''` dans une colonne obligatoire ».

### 2.5 Upserts (ADR-0246)

- Une clé : `merge into … using (select … from dual) source on (…)`, avec `when matched then update` selon la
  conduite (ignorer, remplacer, incrémenter).
- Plusieurs clés : `insert … select … from dual where not exists (…) and not exists (…)` — jamais
  `merge … on k1 or k2` (ADR-0246).
- **Écart de concurrence** : Oracle ne verrouille pas une clé absente; deux `merge` simultanés sur une clé neuve
  laissent l'un des deux sur ORA-00001. PostgreSQL (`on conflict`) et SQL Server (`holdlock`) n'ont pas cet écart.
  Reprise sur ORA-00001 au sous-lot i-4, éprouvée par un `InterblocagesDeLUpsertSurOracleTest`.
- `renvoyer` (incrémenter et renvoyer la valeur) : refusé par `DialecteOracle` (`SgbdNonPrisEnCharge`) — i-4.

### 2.6 Export de réversibilité (ADR-0258)

`isolationDeLaPhotographie` = `SERIALIZABLE` : sur Oracle, c'est une lecture cohérente au début de la transaction,
sans verrou de lecture (pas de migration 389). Le contrat `photographieSansVerrou` le prouve sur base réelle. Une
transaction très longue peut lever ORA-01555 (`snapshot too old`) : rétention d'annulation (`undo_retention`) à
dimensionner avec l'hébergeur (i-5).

### 2.7 Autres différences relevées

| Sujet | Constat | Suite |
|---|---|---|
| Casse des identifiants | Oracle range en majuscules; le dictionnaire de `DialecteOracle` rend les noms en minuscules (`lower()`) | Fait |
| Longueur des identifiants | 128 octets depuis 12.2; aucun nom du schéma ne dépasse | Fait (générateur : dédoublonnage `table__nom`) |
| Mots réservés | Aucun nom de colonne du schéma n'en est un | Fait |
| Pagination | `offset … rows fetch next … rows only` | Fait |
| `values (…) as t(n)` | Constructeur de valeurs de 23ai | Éprouvé par le contrat du dialecte (§ 3) |
| Défauts PostgreSQL | `now()` → `systimestamp`, `gen_random_uuid()` → `sys_guid()`; `txid_current()` → aucun (colonne `ancre_du_journal.transaction_de_pose`) | `txid_current()` : i-2 (`dbms_transaction.local_transaction_id`) |
| Expressions régulières des contraintes | `~ 'motif'` → `regexp_like(col, 'motif')` | Fait |
| Index partiels | Unicité partielle → index fonctionnel `case when … end`; index partiel non unique → index plein | Fait; parité des performances à mesurer (i-6) |
| Comparaison d'un `clob` | `=` interdit sur un `clob` (ORA-00932) : une requête JPQL qui compare un `text` long échouera | i-6, selon les suites de contrat |

## 3. Mesure des suites de contrat sur Oracle

Mesure du 2026-12-13 : les 45 suites de contrat JPA de SQL Server (`*SurSqlServerTest` héritant de
`ContratJpaSurSqlServer`) rejouées telles quelles sur Oracle par une base `ContratJpaSurOracle` (application entière,
profil `oracle`, cloisonnement substitué), copies jetables non versionnées.

| | Suites | Essais |
|---|---:|---:|
| Rejouées | 45 | 324 |
| Réussis | — | 212 (65 %) |
| En échec | 45 | 112 |
| dont **socle de cloisonnement** (`leCloisonnementTientSousJpa`, attendu sans VPD) | 45 | 45 |
| Suites vertes hors cloisonnement — **versionnées** (`*SurOracleTest`, socle suspendu par `@Disabled`) | **16** | 56 |

Les 16 suites versionnées : cycle de vie du compte, cibles d'indicateurs, demandes, listes d'attente, non-lus de la
messagerie, ports d'attache, services rendus, tâches à voir, groupes du fournisseur, compte à la fusion, règles de
consignation, facturation des usagers, fusion du dossier, horaires planifiés, lectures étroites des demandes et des
plans, signature au choix.

Les 67 autres échecs, par cause (carnet du sous-lot indiqué) :

| Cause | Essais | Exemples | Sous-lot |
|---|---:|---|---|
| ORA-00001 là où le contrat attend une `RegleMetierViolee` ou un refus d'ajout seul : les déclencheurs d'ajout seul et les gardes (290, 304, 305) n'existent pas encore, et un `merge` concurrent perd sa course | 18 | `revisionsConcurrentes`, `gelsEtLevees`, `calendrierEnAjoutSeul`, `publicationsSimultanees` | i-2, i-4 |
| `upsert … renvoyant` refusé par `DialecteOracle` (`CompteurDeBilletsJdbc`) | 9 | billetterie : `numeros`, `numerosSimultanes`, `ouverturesSimultanees` | i-4 |
| Chaîne vide devenue `NULL` dans une colonne obligatoire (ORA-01400, ORA-01407) : `federation_etablissement.portees`, `signal_d_alerte.resume`, `ligne_de_facture.ecarts`, `fait_recu_d_iclsc.detail`, `traitement_de_message.segment`, `note_brouillon.texte` | 10 | `fournisseursDIdentites`, `facturesEtDecisions`, `brouillonClos` | i-6 (ADR-0260, option 2) |
| Refus attendu d'une modification (ajout seul, troncature) qui n'a pas lieu : déclencheurs absents | 4 | `lApplicationNeModifiePas`, `lApplicationNeTronquePas`, `registreDesIncidents`, `finalisation` | i-2 |
| Isolation entre établissements vérifiée autrement que par le socle (sans VPD) | 4 | `rienNeFranchitLEtablissement`, `rienNeFranchitLeMandat`, `porteeCloisonnee` | i-2 |
| SQL propre à SQL Server dans les essais eux-mêmes (`exec`, `sys.triggers`, `INFORMATION_SCHEMA`, `cast(… as varchar(16))`, littéral d'heure) | 8 | `InalterabiliteSurSqlServerTest`, `HeuresMuralesJpaSurSqlServerTest`, `EchecsDuFluxSurSqlServerTest` | i-2 (version Oracle des essais) |
| UUID relu en texte par HQL (`cast(… as String)` d'un `raw(16)` rend l'hexadécimal sans tirets) | 3 | `statistiquesICLSC`, `faitsDuRapprochement`, `parIdentifiantSource` | i-6 (fonction HQL portable, ou conversion en Java) |
| Requêtes analytiques HQL (ADR-0259) vides ou décalées : dates, `date` qui porte l'heure, agrégats | 4 | `faitsDeLAttente`, `delaisDesDemandesAgreges`, `adhesionEtActiviteClinique`, `rattachementsDesUsagers` | i-6 |
| Ordre ou bornes de dates des horaires et des travaux planifiés | 4 | `horairesTypes`, `exceptionsDHoraire`, `planifieesEtRelues`, `avis` | i-6 |
| Destruction et export (`EffacementParSgbd` refusé, catalogue de l'export) | 2 | `instructionsEtJournaux`, `exhaustif` | i-5 |
| Divers | 1 | `activation` | i-6 |

Rejouer la mesure : copier chaque `*SurSqlServerTest` héritant de `ContratJpaSurSqlServer` en remplaçant la base par
`ContratJpaSurOracle`, puis `mvn -o -pl telesoin-bootstrap -am -P essais-integration test -Dtest='*SurOracle*Test'
-Dsurefire.failIfNoSpecifiedTests=false -Dtelesoin.essais.groupes=oracle -Dtelesoin.essais.couverture=oracle`.
Chaque suite qui passe au vert reçoit sa classe `*SurOracleTest` versionnée.

## 4. Découpage du reste du lot i

| Sous-lot | Contenu | Taille |
|---|---|---|
| **i-1** (fait) | `DialecteOracle`, `DialecteHibernateOracle`, transport `tcps`, journal 400 à 403 généré, profil `oracle`, refus de démarrer sans VPD, essais du groupe `oracle` | — |
| **i-2** | Cloisonnement : contexte d'application et paquet PL/SQL (patron `VHP_CTX_PKG` du socle VHP), `ContexteSessionOracle`, politiques VPD (270, 308 et prédicats story par story), compte d'exécution séparé, `GardeDuCloisonnement` Oracle; ajout seul et inaltérabilité (290, 291, 304 générés), gardes conditionnelles (305), index uniques filtrés (310, 311), `txid_current()`, annonce de l'épuration; `CloisonnementSurOracleTest`, `InalterabiliteSurOracleTest` | **L** (≈ 230 changesets, dont 189 générés) |
| **i-3** | Analytique : vues (306, 307, 309, 340), pseudonymisation (292), comptes de lecture (293, `RegistreDesComptesDeLectureJdbc`), `ExpressionsAnalytiquesOracle`, `LecteurAnalytiqueJdbc`; `ComptesDeLectureSurOracleTest` | **M** |
| **i-4** | Couche SQL par SGBD : reprise des upserts sur ORA-00001, `renvoyer` (`CompteurDeBilletsJdbc`), `CompteurParFenetreJdbc`, attributs Spring Session, présence, ShedLock; `UpsertSurOracleTest`, `InterblocagesDeLUpsertSurOracleTest` | **M** |
| **i-5** | Destruction (`EffacementSurOracle` : désactivation des déclencheurs le temps d'un lot) et export de réversibilité (`ExportExhaustifSurOracleTest`, `undo_retention`) | **M** |
| **i-6** | Écarts des suites de contrat JPA (§ 3), politique de la chaîne vide (`changement_de_situation.sejour`), comparaisons de `clob`; toutes les suites `*SurOracleTest` au vert, puis travail de CI | **M à L** selon § 3 |

Ordre : i-2 d'abord (sans lui, l'API ne démarre pas hors essai), puis i-4 et i-6 (fonctionnel), i-3 et i-5.

## 5. Travail de CI proposé (non appliqué)

Sur le patron de `api-integration-sqlserver` (`.github/workflows/gabarit-construction-et-essais.yml`), à ajouter
quand i-2 sera livré, l'image épinglée par condensé :

```yaml
  api-integration-oracle:
    name: API — essais d'intégration sur Oracle Database 23ai
    needs: api-construction
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "21"
          cache: maven
          cache-dependency-path: |
            telesoin/telesoin-api/**/pom.xml
            telesoin/telesoin-api/.mvn/version-du-cache-ci
      - uses: actions/download-artifact@v4
        with:
          name: api-classes
          path: telesoin/telesoin-api
      - name: Image Oracle Free, préchargée (environ 1,5 Go compressés)
        run: docker pull gvenzl/oracle-free:23-slim-faststart   # à remplacer par @sha256:… épinglé
      - name: Essais d'intégration sur Oracle (Testcontainers)
        working-directory: telesoin/telesoin-api
        run: >-
          mvn -B -ntp -P essais-integration
          -Dtelesoin.essais.groupes=oracle -Dtelesoin.essais.couverture=oracle test
      - uses: actions/upload-artifact@v4
        with:
          name: couverture-integration-oracle
          retention-days: 1
          if-no-files-found: error
          path: telesoin/telesoin-api/*/target/jacoco-integration-oracle.exec
      - uses: actions/upload-artifact@v4
        if: failure()
        with:
          name: rapports-integration-oracle
          retention-days: 7
          path: telesoin/telesoin-api/*/target/surefire-reports
```

Les tranches PostgreSQL n'ont rien à changer : elles écartent `sqlserver` et ne lancent pas les essais Oracle, que
la condition `OracleSurDemande` réserve à `-Dtelesoin.essais.groupes=oracle`. Le rapport agrégé de couverture
ajoutera `couverture-integration-oracle` à ses entrées.
