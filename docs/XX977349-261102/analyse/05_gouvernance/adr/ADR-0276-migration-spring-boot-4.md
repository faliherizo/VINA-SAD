# ADR-0276 — L'API passe de Spring Boot 3.5 à Spring Boot 4.0

- **Statut** : Accepté
- **Date** : 2026-12-18
- **Exigences** : Devis 13.11, 16.3, 16.4 (correctifs et vulnérabilités), 16.5 (délais des correctifs)
- **S'appuie sur** : ADR-0046 (chaîne de livraison, gestion des vulnérabilités), ADR-0106 (porte de sécurité et registre
  des exceptions), ADR-0035 (scénarios BDD), ADR-0183 (catégories d'essais)
- **Story** : US-655 · **Migration** : aucune (schéma, Liquibase et contrat JSON inchangés)

## Contexte et problème

L'API tournait sur Spring Boot 3.5.16 (Spring Framework 6.2.19, Spring Security 6.5.11), dernière révision libre de la
ligne 3.5. Les révisions 6.2.20 et 6.5.12, qui corrigent les CVE relevées par Trivy et Dependency-Check, ne sont
publiées que sous support commercial. Le registre des exceptions acceptait donc 35 lignes (C-2026-003 et la part
Spring de C-2026-007) jusqu'au 2027-01-31, au motif que le code vulnérable n'était pas atteignable. Passé cette date, la
porte de sécurité redevenait rouge, et la soumission ne pouvait pas dire que la plateforme reposait sur une branche
soutenue.

## Options envisagées

1. **Garder Spring Boot 3.5 et renouveler les exceptions.** Écartée : la branche n'a plus de correctif libre; chaque
   nouvelle CVE de Spring s'ajouterait au registre sans échéance de correction.
2. **Acheter le support commercial de la ligne 6.2.** Écartée : coût récurrent, et dépendance à un canal de
   distribution que l'organisme ne contrôle pas pour un correctif qu'une version libre apporte.
3. **Spring Boot 4.1 ou 4.2.** Écartée pour l'instant : springdoc 3.1 et 3.2 suivent ces lignes, mais Spring Boot 4.0
   est la ligne soutenue la plus éprouvée par les bibliothèques de l'API (ShedLock 7, springdoc 3.0, Testcontainers 2).
4. **Spring Boot 4.0.11, dernière 4.0 publiée (retenue).** Spring Framework 7.0.12, Spring Security 7.0.10,
   Hibernate 7.2, Jackson 3.1, Tomcat 11, JUnit 6, Testcontainers 2.

Pour Jackson, deux sous-options :

- **Garder Jackson 2 par le module de compatibilité de Spring Boot 4.** Écartée : module déprécié, appelé à disparaître;
  il aurait fallu le retirer à la prochaine montée.
- **Passer à Jackson 3 en gardant les défauts de Jackson 2 (retenue).** Jackson 3 change ses défauts : propriétés
  triées par ordre alphabétique, énumérations lues et écrites par `toString`, champs inconnus admis, `null` refusé pour
  un type primitif. Le contrat JSON de l'API (interface web, mobile, partenaires, manifestes scellés des archives) ne
  doit pas bouger : `spring.jackson.use-jackson2-defaults: true` pour l'API, `JsonMapper.builderWithJackson2Defaults()`
  pour les lecteurs et rédacteurs autonomes de l'infrastructure et des essais.

## Décision

- **Versions.** Parent `spring-boot-starter-parent` 4.0.11. Démarreurs renommés : `webmvc`, `aspectj`,
  `security-oauth2-resource-server`, `liquibase`, `session-jdbc`; aides d'essai par technologie (`webmvc-test`,
  `resttestclient`, `micrometer-metrics-test`). springdoc 3.0.3, ShedLock 7.12.0, Testcontainers 2 (artefacts
  `testcontainers-*`), lanceur JUnit de PIT aligné sur la version gérée par Spring Boot.
- **Surcharges retirées**, Spring Boot 4.0.11 gérant déjà une version corrigée : pgjdbc (42.7.15), Tomcat (11.0.30),
  Jackson 2 (2.21.9), Netty (4.2.22), Log4j (2.25.6), Testcontainers. **Surcharges gardées**, Spring Boot gérant encore
  une version vulnérable ou plus ancienne : HttpClient 5.6.5, HttpCore 5.4.4, mssql-jdbc 13.6.3, ojdbc11 23.26.4,
  nomenclature Azure 1.3.9, Bouncy Castle 1.87. La nomenclature Netty reste importée en tête (C-2026-008), à la version
  de Spring Boot.
- **Liquibase reste en 4.31.1.** Spring Boot 4.0 gère Liquibase 5.0, publiée sous Functional Source License
  (FSL-1.1-ALv2), licence non libre au sens de l'OSI. Elle n'entre pas dans un livrable remis à un organisme public.
  Mêmes fichiers et mêmes sommes de contrôle qu'avant.
- **Code.** Imports `com.fasterxml.jackson.databind|core` → `tools.jackson.*` (les annotations restent
  `com.fasterxml.jackson.annotation`). Les exceptions de Jackson ne sont plus des `IOException` : là où une réponse
  illisible d'un tiers (moteur d'itinéraires, passerelles de poussée, coffre de clés) devait finir en « injoignable »,
  le `catch` nomme aussi `JacksonException`. `AntPathRequestMatcher`, retiré de Spring Security 7, est remplacé par
  `PathPatternRequestMatcher`. Les classes déplacées de Spring Boot (`ServerProperties`, `EntityScan`, contextes du
  serveur web, `TestRestTemplate`, `AutoConfigureMockMvc`) sont importées de leur nouveau module.
- **Essais.** Spring Framework 7 rend `422` sous la constante `UNPROCESSABLE_CONTENT` (RFC 9110) : les essais HTTP
  comparent désormais à celle-ci; le code de réponse ne change pas. Tomcat 11 refuse une adresse démesurée par une
  page 414 statique, là où Tomcat 10.1 rendait 400 : le balayage d'intrusion la compte comme un rejet du connecteur,
  au même titre que la page 400.
- **Configuration.** Exclusion des sessions partagées dans les profils de développement et d'essai : les deux classes
  d'autoconfiguration de Spring Boot 4 (`SessionAutoConfiguration`, `JdbcSessionAutoConfiguration`).
- **Registre des exceptions.** Les 35 lignes Spring de C-2026-003 et C-2026-007 sont retirées de
  `telesoin/outils/securite/exceptions.tsv`. La ligne Kotlin de C-2026-007 (CVE-2026-53914, cache de construction du
  compilateur) suit les nouvelles bibliothèques : `kotlin-stdlib` 2.2.21, gérée par Spring Boot 4, et
  `kotlin-stdlib-common` 1.9.10, tirée par okio. Même justification, aucune compilation Kotlin.

## Conséquences

- **Positives** : la plateforme repose sur une ligne soutenue; les CVE Spring ne sont plus acceptées mais corrigées;
  six surcharges de version de moins à suivre.
- **Négatives** : Netty passe en 4.2 pour le client HTTP du SDK Azure, qui le déclare en 4.1; Liquibase est figé sur
  la dernière ligne Apache 2.0 et ses futures CVE devront être corrigées par une 4.x ou par un autre outil de
  migration.
- **Risque résiduel** : les nœuds JSON de Jackson 3 sont plus stricts (`asString()` d'un objet, `asInt()` d'un texte
  non numérique lèvent une exception là où Jackson 2 rendait une valeur vide). Une réponse de tiers mal formée échoue
  donc plus tôt; les adaptateurs qui doivent la tolérer donnent une valeur par défaut explicite.

## Vérification

Compilation des cinq modules; essais unitaires, BDD, d'architecture et d'intégration (Testcontainers sur PostgreSQL
réel) rejoués un à un; porte JaCoCo (96 % global et par classe). Résultats chiffrés : entrée US-655 de
[05_stories_restantes.md](../../03_roadmap_stories/05_stories_restantes.md).
