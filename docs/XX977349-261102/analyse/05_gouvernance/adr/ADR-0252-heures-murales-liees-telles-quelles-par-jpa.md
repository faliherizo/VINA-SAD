# ADR-0252 — Heures murales liées telles quelles par JPA, indépendamment du fuseau de la JVM

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : correctif du lot h (US-609-h4, US-609-h5), relevé par `PartenairesSurPostgresTest.deBoutEnBout` et le
  scénario BDD CE-17 sous le fuseau du poste
- **S'appuie sur** : ADR-0019 (fuseau des rappels), ADR-0213 (multi-SGBD), ADR-0229 (accès ordinaires par Spring Data
  JPA)
- **Migrations** : aucune (voir « Données déjà rangées »)
- **Attente externe** : aucune

## Contexte et problème

`application.yml` fixe `hibernate.jdbc.time_zone: UTC` : les `Instant` sont rangés en UTC dans des colonnes sans
fuseau (`timestamp` sur PostgreSQL, `datetime2(6)` sur SQL Server), et toute la couche JDBC lit ces colonnes avec la
même convention (`InstantsEnBase`). Les JVM de service tournent sous `-Duser.timezone=America/Toronto` (`Dockerfile`
de l'API, gabarit Helm `migration.yaml`).

Sous Hibernate 6.6, par défaut (`hibernate.type.java_time_use_direct_jdbc: false`), un `LocalTime` passe par
`TimeJdbcType` : il devient un `java.sql.Time` construit dans le fuseau de la JVM, puis il est lié avec un calendrier
UTC (`setTime(i, t, Calendar UTC)`) parce que `hibernate.jdbc.time_zone` est réglé. La lecture fait l'inverse. Une heure
murale de 08:00 était donc rangée **13:00** l'hiver et **12:00** l'été, puis ramenée à 08:00 à la relecture.

Les allers-retours JPA paraissaient justes, mais :

- la valeur en base était fausse pour quiconque la lit en SQL (rapports, exports, couche JDBC, exploitation);
- toute heure écrite en SQL — semences, données Liquibase, essais — était relue décalée : la fenêtre `00:00`–`23:59`
  d'une intervention planifiée insérée par `PartenairesSurPostgresTest` se relisait `19:00`–`18:59`, et
  `/api/services-rendus/partenaire/occurrences` refusait la fenêtre en 422 (« La fenêtre horaire finit après son
  début, le même jour. »). Le même défaut faisait échouer le scénario BDD CE-17. Les deux passaient sous `TZ=UTC`, ce
  qui masquait le défaut sur une chaîne réglée en UTC.

Champs touchés, seuls `LocalTime` mappés de l'API (inventaire de toutes les classes `@Entity`, `@Embeddable` et
`@MappedSuperclass`) :

| Entité | Champs | Mappée par JPA depuis |
|---|---|---|
| `ReglageDesRappelsJpa` | `debutJournee`, `finJournee` | le premier commit (2026-11-16) |
| `QuartDHoraireTypeJpa` | `debut`, `fin` | US-609-h4 |
| `PauseDHoraireTypeJpa` | `debut`, `fin` | US-609-h4 |
| `PlageDExceptionDHoraireJpa` | `debut`, `fin` | US-609-h4 |
| `InterventionPlanifieeJpa` | `fenetreDebut`, `fenetreFin` | US-609-h5 |

Autres types temporels vérifiés :

- **`LocalDate`** (31 entités) : **non touché**. `DateJdbcType` lie par `setDate(i, java.sql.Date)` sans calendrier
  (le calendrier n'est employé que si la valeur en est un) et lit par `getDate(i)` : `hibernate.jdbc.time_zone` ne
  s'y applique pas. Vérifié dans le code octet d'Hibernate 6.6.53 et en base par `ContratDesHeuresMurales`
  (`date_effet` relue `2026-12-14`).
- **`Instant`** : rangé en UTC, c'est l'effet voulu de `hibernate.jdbc.time_zone`; inchangé.
- **`LocalDateTime`, `OffsetTime`, `java.sql.Time`, `java.sql.Timestamp`, `java.util.Date`** : aucun champ mappé.
  `LocalDateTime` serait touché comme `LocalTime` (`TimestampJdbcType` applique le calendrier UTC).

## Options considérées

1. **Retirer `hibernate.jdbc.time_zone: UTC`.** Écartée : les `Instant` seraient rangés à l'heure de Toronto dans des
   colonnes sans fuseau, en contradiction avec tout l'historique et la couche JDBC (`InstantsEnBase`), et ambigus à
   l'heure reculée de novembre.
2. **`hibernate.type.java_time_use_direct_jdbc: true` (global).** Écartée : ce réglage change aussi la liaison des
   `Instant` et des `LocalDate` de toutes les entités, sur deux pilotes. Il faudrait prouver, sur PostgreSQL et SQL
   Server, que chaque colonne d'instant garde sa valeur UTC sans fuseau — un changement de portée sans commune mesure
   avec le défaut.
3. **Imposer le fuseau UTC à la JVM.** Écartée : le fuseau de service (`America/Toronto`) sert ailleurs (journaux,
   fuseau par défaut); et le défaut réapparaîtrait sur tout poste réglé autrement.
4. **Convertisseur JPA `LocalTime` ↔ texte ou secondes.** Écartée : il faudrait changer le type des colonnes `time`
   sur les deux SGBD, avec migration, et le schéma validé au démarrage s'y opposerait.
5. **`@JdbcType(LocalTimeJdbcType.class)` sur chaque champ `LocalTime` (retenue).** `LocalTimeJdbcType` lie par
   `setObject(i, LocalTime, Types.TIME)` et lit par `getObject(i, LocalTime.class)` : aucun `java.sql.Time`, aucun
   calendrier, aucun fuseau. Son type DDL reste `TIME`, donc la validation du schéma est inchangée. La portée est
   exactement celle du défaut.

## Décision

- Chaque champ `LocalTime` d'une entité porte `@JdbcType(LocalTimeJdbcType.class)`. `hibernate.jdbc.time_zone: UTC`
  est conservé.
- **Preuve par les pilotes** : `ContratDesHeuresMurales`, joué sur PostgreSQL réel (`HeuresMuralesJpaSurPostgresTest`)
  et sur SQL Server réel (`HeuresMuralesJpaSurSqlServerTest`), impose `America/Toronto` comme fuseau de la JVM le temps
  de chaque essai, puis le rend :
  - un réglage des rappels 08:00–23:59 écrit par JPA se lit `08:00:00` et `23:59:00` en SQL
    (`cast(... as varchar)`, sans conversion Java);
  - un réglage inséré en SQL `00:00`–`23:59` se relit par JPA `00:00`–`23:59`;
  - un quart 08:00–23:59 et sa pause 12:00 d'horaire type gardent leurs heures en base, et la date d'effet la sienne.

  Avant le correctif, ces essais échouaient sur PostgreSQL (`13:00:00` au lieu de `08:00:00`; « 19:00 » à « 18:59 »
  à la relecture).
- **Règle d'architecture** : `HeuresMuralesArchitectureTest` refuse tout champ `LocalTime` d'entité, d'embarqué ou de
  superclasse mappée sans `@JdbcType(LocalTimeJdbcType.class)`, et tout champ `LocalDateTime`, `OffsetTime`,
  `java.sql.Time`, `java.sql.Timestamp` ou `java.util.Date` : le premier qui en aura besoin tranchera sa liaison ici
  et la prouvera sur les deux SGBD.

## Données déjà rangées

Les heures écrites par JPA avant ce correctif sont décalées en base de l'écart entre UTC et Toronto **au moment de
l'écriture** : +5 h l'hiver, +4 h l'été. C'est le cas, sur la démonstration OVH, du réglage des rappels (depuis
toujours) et des horaires types, exceptions d'horaire et interventions planifiées écrits depuis le déploiement des
lots US-609-h4 et US-609-h5.

**Aucune migration de données n'est écrite.** Une colonne `time` ne garde pas la date de l'écriture : on ne peut pas
savoir si 13:00 vient de 08:00 l'hiver ou de 09:00 l'été. Un décalage uniforme corrigerait les unes et fausserait les
autres; et les heures écrites en SQL (semences, Liquibase), justes en base, seraient faussées à leur tour. Après
déploiement, ces lignes se liront **décalées** (08:00 lu 13:00) :

- démonstration OVH : réinitialiser les données de démonstration, ou corriger à l'écran les réglages concernés;
- tout autre environnement qui a servi ces versions : vérifier, avant déploiement, les réglages des rappels et les
  horaires saisis, et les ressaisir après; ne jamais les décaler en masse.

## Conséquences

**Positives**

- Une heure murale vaut la même chose en base, en SQL et en Java, quel que soit le fuseau de la JVM ou du poste.
- Les semences, données Liquibase et essais en SQL se relisent sans décalage : `PartenairesSurPostgresTest` et CE-17
  passent sous le fuseau du poste.
- Une entité future ne peut pas réintroduire le défaut : la règle d'architecture le refuse.

**Négatives et risques**

- Une annotation par champ, plutôt qu'un réglage global : la règle d'architecture tient lieu de réglage.
- Les données OVH écrites avant le correctif restent décalées (voir ci-dessus).
- Le jour où `hibernate.type.java_time_use_direct_jdbc` passerait à `true` (montée Hibernate 7, ADR-0213),
  l'annotation deviendrait redondante, sans être nuisible; la règle d'architecture serait alors à revoir.
