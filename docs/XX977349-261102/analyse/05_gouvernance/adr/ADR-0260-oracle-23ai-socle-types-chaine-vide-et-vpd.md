# ADR-0260 — Oracle Database 23ai, troisième SGBD : types, chaîne vide, cloisonnement par VPD et image d'essai

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : US-609-i-1 (socle Oracle du lot i, inventaire 21)
- **S'appuie sur** : ADR-0213 (multi-SGBD), ADR-0229 (accès ordinaires par Spring Data JPA, couche SQL par SGBD
  limitée), ADR-0246 (upserts portables, pas de `merge … on k1 or k2`), ADR-0252 (`LocalTime` en horodatage),
  ADR-0258 (export de réversibilité par instantané), ADR-0259 (requêtes analytiques en HQL 6)
- **Migrations** : journal `db/oracle/db.changelog-oracle.yaml`, changesets 400 à 403 (`dbms: oracle`)
- **Attente externe** : aucune pour le socle; une base Oracle hébergée pour la production n'est pas demandée à ce stade

## Contexte et problème

L'ADR-0213 a ouvert la porte à plusieurs SGBD; PostgreSQL et SQL Server sont pris en charge (lots a à h). Le lot i
ajoute Oracle Database 23ai. Plusieurs différences d'Oracle touchent la représentation des données et non le seul
texte SQL, et doivent être tranchées avant d'écrire la moindre migration :

1. le type des identifiants `uuid` (Oracle n'a pas de type UUID);
2. la **chaîne vide**, qu'Oracle confond avec `NULL` (`''` inséré dans une colonne `varchar2` donne `NULL`) —
   ce qui viole un `not null` qui accepte `''` sur PostgreSQL et SQL Server, et change le résultat d'un `= ''`;
3. le cloisonnement par établissement : sécurité au niveau des lignes (PostgreSQL), Security Policy (SQL Server),
   et sur Oracle la *Virtual Private Database* (VPD, `DBMS_RLS`) avec un contexte d'application;
4. l'image Oracle utilisée par les essais et par la CI.

## Options considérées

### 1. Identifiants `uuid`

| Option | Retenue | Motif |
|---|---|---|
| `RAW(16)` | **oui** | Type attendu par Hibernate 6.6 pour `java.util.UUID` sur Oracle (`SqlTypes.UUID` → `raw(16)`), donc validé par `ddl-auto: validate` sans conversion; 16 octets comme `uuid` et `uniqueidentifier`; même choix que le socle VHP (`vhp-socle`, `DialecteOracle`). |
| `VARCHAR2(36)` | non | 36 octets par clé et par index, comparaison sensible à la casse du texte, et un convertisseur JPA sur chaque attribut `UUID` — c'est-à-dire une différence de mappage entre SGBD, contraire à l'ADR-0229. |
| `CHAR(32)` hexadécimal | non | Mêmes défauts que `VARCHAR2(36)`, sans la lisibilité. |

Côté JDBC, `DialecteOracle.versBase` convertit l'`UUID` en 16 octets (gros-boutiste, l'ordre d'Hibernate) et
`lireUuid` refuse une colonne qui n'en porte pas 16, par une `SQLException` nommant la colonne.

### 2. Chaîne vide

| Option | Retenue | Motif |
|---|---|---|
| **Politique de domaine : une chaîne vide n'est pas une valeur.** Les colonnes `not null` ne reçoivent jamais `''`; les gardes `<> ''` deviennent `is not null` et `= ''` devient `is null` dans les migrations Oracle; tout écart est relevé par le générateur du journal. | **oui** | Le relevé du générateur (`RedacteurDuJournalOracle.releveDesChainesVides`) ne trouve qu'**un** défaut `''` sur une colonne `not null` (`changement_de_situation.sejour`) et **aucune** donnée de référence ou de démonstration vide dans une colonne `not null`. Le coût est donc borné et visible. |
| Remplacer `''` par un caractère sentinelle (espace) à l'écriture | non | Donnée altérée, visible à l'export de réversibilité et à l'affichage; un convertisseur par attribut `String`. |
| Rendre nullables les colonnes concernées sur Oracle seulement | non | Schéma divergent entre SGBD, que la parité des schémas refuserait, et contrainte métier perdue sur un seul SGBD. |

Conséquence : le sous-lot i-6 (inventaire 21, § 4) règle `changement_de_situation.sejour` et ajoute aux suites de
contrat une vérification « aucune écriture de `''` » sur les colonnes `not null`.

### 3. Cloisonnement par établissement

| Option | Retenue | Motif |
|---|---|---|
| **VPD (`DBMS_RLS.ADD_POLICY`) avec un contexte d'application** (`create context … using <paquet>`), alimenté par un paquet PL/SQL appelé par `ContexteSessionOracle` au début de chaque transaction — patron du socle VHP (`VHP_CTX_PKG.DEFINIR_LOCATAIRE`, `DEFINIR_TRANSVERSE`, `EFFACER`). | **oui**, au sous-lot i-2 | Même garantie que la sécurité au niveau des lignes et la Security Policy : prédicat ajouté par la base à toute requête, y compris en écriture (`update_check => true`); le compte applicatif n'est pas propriétaire des tables, donc soumis à la politique. |
| Filtrage applicatif (clause `where` ajoutée par Hibernate, `@Filter`) | non | Ne protège ni le SQL de la couche par SGBD ni un compte compromis; contraire à l'ADR-0213, qui place le cloisonnement dans la base. |
| *Oracle Label Security* / *Real Application Security* | non | Options sous licence distincte, absentes d'Oracle Free; surdimensionnées pour un prédicat par établissement. |

En attendant i-2, **l'API refuse de démarrer sur Oracle** : `CatalogueDesContextesDeSession.pour(Sgbd.ORACLE)` lève
`SgbdNonPrisEnCharge`, et le profil `oracle` ne peut donc servir qu'aux essais qui substituent explicitement le
cloisonnement (`ApplicationSurOracle.cloisonnementSansVpd`, code d'essai). Aucune configuration de production ne
peut démarrer une API non cloisonnée.

### 4. Image d'essai et de CI

| Option | Retenue | Motif |
|---|---|---|
| **`gvenzl/oracle-free:23-slim-faststart`** par `GenericContainer` (attente du journal « DATABASE IS READY TO USE! ») | **oui** | Base préinstallée (démarrage < 1 min sur le poste), compte applicatif créé par `APP_USER`; seule image déjà présente localement. Le module Testcontainers `oracle-free` de la version 1.20.4 n'est pas dans le dépôt Maven du poste (seul celui de Testcontainers 2.x y est) : `GenericContainer` évite tout téléchargement (ADR-0257). |
| `container-registry.oracle.com/database/free` | non | Démarrage de plusieurs minutes (base créée au premier lancement), authentification au registre. |
| Oracle XE 21c | non | Pas de type `boolean` SQL, identifiants limités à 128 octets mais sans `if not exists`; version de fin de vie. |

L'étiquette `23-slim-faststart` désigne aujourd'hui *Oracle AI Database 26ai Free* **23.26.4.0.0** (`compatible`
23.6.0, `max_string_size = STANDARD`, AL32UTF8). Une étiquette mobile ne garantit pas la reproductibilité : la CI
épinglera l'image **par condensé** (`@sha256:…`) quand le travail Oracle y sera ajouté (inventaire 21, § 5).

Pilote JDBC : `ojdbc11` **23.26.4.0.0**, fixé par la propriété `oracle-database.version` (la version gérée par
Spring Boot 3.5.16, 23.7.0.25.01, n'est pas dans le dépôt du poste).

## Décision

- Oracle 23ai est le troisième `Sgbd` (`ORACLE`) avec son `DialecteOracle` (pagination `offset … fetch`, dictionnaire
  `user_tab_columns`, upserts par `merge` sur clé unique et `insert … select … where not exists` sur plusieurs clés,
  instantané en `SERIALIZABLE`) et un dialecte Hibernate `DialecteHibernateOracle` qui tient `varchar` et `clob`
  pour équivalents à la validation (les `text` PostgreSQL de plus de 4 000 octets sont des `clob`).
- Le schéma Oracle est **généré** depuis le schéma PostgreSQL migré (`GenerationDuJournalOracleTest`, sur le patron
  du journal SQL Server) : 346 tables, clés, contraintes, index et données en changesets 400 à 403, jamais édités à
  la main; les objets procéduraux (VPD, déclencheurs d'ajout seul et d'inaltérabilité, vues analytiques) seront
  écrits à la main en changesets 404 et suivants.
- Types : `uuid` → `raw(16)`; `timestamptz` → `timestamp(6) with time zone`, et `timestamp(6) with local time zone`
  dans une clé (ORA-02329 interdit le fuseau explicite dans une clé primaire ou unique); `text` → `clob`, ou
  `varchar2(1000 char)` dans une clé; `varchar(n)` → `varchar2(n char)` (`clob` au-delà de 4 000); `boolean` →
  `boolean` (23ai).
- La chaîne vide n'est pas une valeur du domaine (option 2).
- Les essais Oracle forment le groupe JUnit `oracle`, **sur demande seulement** : `@EnabledIf` exige
  `-Dtelesoin.essais.groupes` contenant `oracle`, si bien que les tranches PostgreSQL (`-Dtelesoin.essais.exclus=sqlserver`)
  et le groupe `sqlserver` ne les lancent pas.

## Conséquences

- Positives : le schéma complet s'applique sur une base Oracle vierge; le dialecte et la validation Hibernate sont en
  place; chaque écart restant est nommé et chiffré dans l'inventaire 21, avec ses sous-lots.
- Négatives : l'API ne démarre pas sur Oracle avant i-2 (voulu); une étiquette d'image mobile tant que la CI n'épingle
  pas de condensé; un `merge` concurrent sur une clé absente peut perdre la course par ORA-00001 (Oracle ne verrouille
  pas une clé absente) — la reprise appartient au sous-lot i-4.
- Aucune modification du comportement sur PostgreSQL ni sur SQL Server : seule `EffaceurDeDonneesJdbc` résout
  désormais sa stratégie de destruction à l'usage et non à la construction, avec le même résultat sur ces deux SGBD.
