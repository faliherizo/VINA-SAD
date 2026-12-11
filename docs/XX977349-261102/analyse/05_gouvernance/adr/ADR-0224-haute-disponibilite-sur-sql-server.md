# ADR-0224 — Haute disponibilité sur SQL Server : sessions, verrou des tâches, frein du flux et présence portés

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-609-c (base de données multi-SGBD, lot c)
- **S'appuie sur** : ADR-0049 (haute disponibilité : sessions partagées, verrous, quotas), ADR-0191 (présence partagée
  entre les instances), ADR-0210 (plusieurs instances, frein du flux analytique partagé), ADR-0213 (multi-SGBD, SQL
  Server d'abord, `SqlParSgbd` près de l'adaptateur), ADR-0223 (cloisonnement sur SQL Server)
- **Plateforme** : `~/project/vhp-socle`, `vhp-persistance`, lu pour la forme des upserts (`merge … with (holdlock)`),
  pas de dépendance
- **Migrations** : Liquibase 275, 276, 277 (journal SQL Server, `dbms:mssql`, au-dessus de
  `270-cloisonnement-en-dernier.sql`)
- **Attente externe** : aucune

## Contexte et problème

Plusieurs instances de l'API servent ensemble grâce à quatre briques en base (ADR-0049, ADR-0191, ADR-0210) : les
sessions HTTP (Spring Session JDBC, tables de la 093), le verrou des tâches planifiées (ShedLock, 093), les échecs du
flux analytique (249) et la présence temps réel (243). Le compteur de débit, cinquième brique, a été porté au lot a.

Sur SQL Server, il faut décider :

1. quels noms de tables pour Spring Session, dont les requêtes écrivent les identifiants en capitales et nomment la
   table des attributs `%TABLE_NAME%_ATTRIBUTES`, alors que la base SQL Server a un classement sensible à la casse
   (`French_100_CS_AS_SC_UTF8`, ADR-0213) qui s'applique aussi aux identifiants;
2. comment écrire un attribut de session sans collision : l'application remplaçait l'`insert` de la bibliothèque par
   l'`insert … on conflict` de `PostgreSqlJdbcIndexedSessionRepositoryCustomizer`, choisi en dur;
3. l'horloge de la présence : `RegistreDePresenceEnBase` écrivait `now()` et `make_interval(secs => ?)` (5
   occurrences, inventaire 19) pour faire de la base la seule horloge commune, et ouvrait une connexion par
   `on conflict`;
4. ce qu'il faut changer à ShedLock et à `EchecsDuFluxJdbc`.

## Options considérées

### Q1. Noms des tables de session

1. **Garder `spring_session` en configuration**, et créer sur SQL Server `spring_session` et
   `spring_session_ATTRIBUTES`, colonnes en capitales : un nom de table à casse mêlée, propre à SQL Server.
2. **Réécrire toutes les requêtes de Spring Session** (une dizaine de `set…Query`) en minuscules.
3. **Nommer la table `SPRING_SESSION` en configuration**, comme la bibliothèque, et créer sur SQL Server son schéma
   `schema-sqlserver.sql` sous ces noms. PostgreSQL replie tout identifiant non cité en minuscules et sert la même
   table `spring_session` qu'avant.

### Q2. Écriture d'un attribut

1. **Les personnalisateurs de la bibliothèque**, `PostgreSql…` ou `SqlServerJdbcIndexedSessionRepositoryCustomizer`,
   choisis par une condition sur le SGBD.
2. **Un personnalisateur de l'application, `EcritureDesAttributsDeSession`**, qui tient l'instruction par SGBD en
   `SqlParSgbd` et la prend au `DialecteSql` servi (comme `CompteurParFenetreJdbc`) : `on conflict` de la bibliothèque
   sur PostgreSQL, `merge` de la bibliothèque **plus `with (holdlock)`** sur SQL Server.

### Q3. Horloge de la présence

1. **Traduire `now()`** par `sysdatetimeoffset()` et `make_interval` par `dateadd` dans une version SQL Server.
2. **Horloge injectée** : l'instance calcule l'instant de renouvellement et le seuil de validité, et les lie en
   paramètres; tout le SQL devient commun, sauf l'upsert.

### Q4. ShedLock et frein du flux

1. **Un fournisseur par SGBD** dans la configuration.
2. **Rien à changer dans le code** : `JdbcTemplateLockProvider` reconnaît le SGBD au nom de produit du pilote et prend
   l'heure de la base dans sa langue (`SYSUTCDATETIME()`); les instructions d'`EchecsDuFluxJdbc` sont déjà communes.
   Seules les tables manquent.

## Décision

**Q1 : option 3.** `spring.session.jdbc.table-name: SPRING_SESSION`. La 275 crée `SPRING_SESSION` et
`SPRING_SESSION_ATTRIBUTES` avec les noms de la bibliothèque, aux écarts près de la 093 (créées par Liquibase,
titulaire à 320 caractères) et un de plus : `varbinary(max)` au lieu d'`image`, type déprécié. Une seule valeur de
configuration pour les deux SGBD; aucune requête réécrite.

**Q2 : option 2.** `EcritureDesAttributsDeSession` remplace le bean `PostgreSqlJdbcIndexedSessionRepositoryCustomizer`.
Le `holdlock` n'est pas une précaution de principe : privé de lui, l'essai `ajoutsConcurrents` échoue sur SQL Server
réel par violation de `SPRING_SESSION_ATTRIBUTES_PK` (constaté le 2026-12-11). Le personnalisateur livré par Spring
Session pour SQL Server a donc le défaut que l'application corrigeait déjà pour PostgreSQL.

**Q3 : option 2.** `RegistreDePresenceEnBase(JdbcTemplate, DialecteSql, Clock, Reglage)`; `Reglage(instance, validite)`
porte les deux contrôles du constructeur d'avant. Instants tronqués à la microseconde, précision commune de
`timestamptz` et de `datetimeoffset(6)`. L'ouverture passe par `on conflict` / `merge … with (holdlock)`; l'essai
`ouverturesConcurrentes` échoue lui aussi sur SQL Server sans le verrou (violation de `pk_presence_temps_reel`). La
277 ne donne pas de valeur par défaut à `renouvelee_a` : l'instance la pose toujours.

La base cesse d'être l'horloge de la présence. Les instances sont tenues à l'heure par NTP (responsabilité de l'hébergeur); leur
écart, de l'ordre de la milliseconde, est négligeable devant la validité (60 s) et l'intervalle de renouvellement
(20 s). En échange, le SQL est commun et la validité s'éprouve sans attendre (horloge réglable dans les essais, au lieu
de `Thread.sleep`).

**Q4 : option 2.** La 275 crée `verrou_ordonnanceur` en `datetime2` (ShedLock y écrit l'heure UTC de la base), la 276
`echec_du_flux_analytique` en `datetimeoffset(6)`. ShedLock garde l'horloge de la base : c'est la bibliothèque qui la
lit, sans SQL de l'application.

Aucune des cinq tables n'a de colonne `etablissement` : `cloisonner_tout` (270) les laisse hors de la Security Policy,
et le rôle `telesoin_application` les sert par son droit sur `dbo`.

## Vérification

Quatre contrats, mêmes essais sur PostgreSQL et SQL Server réels (Testcontainers, `postgres:16-alpine` et
`mssql/server:2022-latest`), concurrence comprise :

| Contrat | Essais | PostgreSQL | SQL Server |
|---|---:|---|---|
| `ContratDuVerrouDesTaches` : un seul nœud à la fois, seize demandes simultanées de deux nœuds → un verrou, verrou échu repris, durée minimale, ligne du verrou en UTC | 5 | 5/5 | 5/5 |
| `ContratDesSessionsPartagees` : relue sur l'autre nœud, attributs, huit ajouts simultanés du même attribut ×10, fermeture en cascade, expiration | 5 | 5/5 | 5/5 (+2 : noms et types, hors cloisonnement) |
| `ContratDesEchecsDuFluxPartages` (étend `ContratDesEchecsDuFlux`) : frein commun à deux instances, instant à la microseconde quel que soit le décalage | 5 | 5/5 | 5/5 (+1 : `datetimeoffset`) |
| `ContratDuRegistreDePresencePartage` (étend `ContratDuRegistreDePresence`) : deux instances, validité, renouvellement, réouverture, arrêt ordonné, huit ouvertures simultanées ×20, réglages refusés | 11 | 11/11 | 11/11 (+1 : colonne sans défaut) |

`HauteDisponibiliteSurPostgresTest` (8/8, deux applications complètes sur PostgreSQL, sessions sous `SPRING_SESSION`)
et `TempsReelSurPlusieursInstancesTest` (7/7) restent verts. Classes touchées à 100 % de lignes.

## Conséquences

**Positives**

- Les cinq briques de la haute disponibilité servent SQL Server; PostgreSQL garde ses tables, son journal et son
  comportement.
- Le choix du SGBD reste une donnée de configuration jusque dans les sessions : aucune condition sur le produit.
- Un défaut de concurrence latent du personnalisateur SQL Server de Spring Session est écarté avant d'atteindre la
  production Azure.

**Négatives et dettes**

- La présence dépend désormais de la synchronisation des horloges des instances (NTP), qui relève de l'hébergeur.
- Le nom `SPRING_SESSION` en capitales vaut aussi pour Oracle (US-609-i), qui replie en capitales : sans effet, mais à
  vérifier par le même contrat.
- La purge du verrou échu (`verrouEchu`) attend 500 ms réelles : ShedLock lit l'heure de la base, que l'essai ne règle
  pas.
- L'application ne démarre pas encore sur SQL Server (US-609-g) : les contrats construisent les adaptateurs sur la
  source de données de l'essai, comme aux lots a et b.
