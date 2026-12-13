# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# VINA TÉLÉSOIN — image du serveur
#
# Construction en deux étapes : l'image finale ne contient ni Maven, ni sources,
# ni cache de compilation — seulement un JRE et l'exécutable.
# ---------------------------------------------------------------------------

# Dépôt Maven fourni par l'appelant, en lecture seule : vide par défaut. La porte de sécurité de la CI le remplace par
# le dépôt du poste d'exécution (docker build --build-context depot-maven-du-poste=…, ADR-0257), pour ne pas
# retélécharger de Maven Central, qui répond 429 aux exécuteurs partagés, ce que le cache de Maven vient d'y ranger.
FROM scratch AS depot-maven-du-poste

FROM maven:3.9-eclipse-temurin-21 AS construction

WORKDIR /construction

COPY pom.xml .
COPY telesoin-domain/pom.xml telesoin-domain/
COPY telesoin-application/pom.xml telesoin-application/
COPY telesoin-infrastructure/pom.xml telesoin-infrastructure/
COPY telesoin-bootstrap/pom.xml telesoin-bootstrap/
# Module d'agrégation de couverture : sans logique ni source, mais déclaré dans le
# réacteur — son descripteur doit exister, sinon Maven refuse de lire le projet.
COPY telesoin-couverture/pom.xml telesoin-couverture/
# Les réessais du résolveur sur 429 et 5xx (voir .mvn/LISEZMOI.md) valent aussi dans l'image.
COPY .mvn/maven.config .mvn/

COPY telesoin-domain/src telesoin-domain/src
COPY telesoin-application/src telesoin-application/src
COPY telesoin-infrastructure/src telesoin-infrastructure/src
COPY telesoin-bootstrap/src telesoin-bootstrap/src

# Une seule résolution, celle de l'empaquetage (ADR-0257). L'ancienne étape « dependency:go-offline » ne gardait rien
# dans la couche (les dépendances vont au cache monté) et demandait deux fois plus d'artefacts à Maven Central (2 250
# contre 1 062 mesurés le 2026-12-13) : elle tombait la première sur ses 429.
# -pl … -am : seule la chaîne menant à l'exécutable est construite. L'agrégation de couverture relève de l'intégration
# continue, pas de la construction d'image. Les tests aussi : la construction d'image doit rester reproductible et
# rapide.
# maven.repo.local.tail : le dépôt de l'appelant est consulté avant le réseau, sans y écrire (Maven 3.9). Vide, il ne
# change rien; fourni, il ne change pas le résultat : les versions sont fixées par les pom, les octets identiques.
RUN --mount=type=cache,target=/root/.m2 \
    --mount=type=bind,from=depot-maven-du-poste,target=/depot-maven-du-poste \
    mvn -B -q -Dmaven.repo.local.tail=/depot-maven-du-poste -pl telesoin-bootstrap -am package -DskipTests

# ---------------------------------------------------------------------------

FROM eclipse-temurin:21-jre-alpine AS execution

# Les correctifs Alpine (OpenSSL notamment) paraissent avant l'image de base reconstruite : la porte de sécurité
# (ADR-0106) bloque une vulnérabilité élevée corrigeable, on prend donc les paquets corrigés à la construction.
RUN apk upgrade --no-cache

# Aucun processus applicatif ne tourne sous root.
RUN addgroup --system telesoin && adduser --system --ingroup telesoin telesoin

WORKDIR /application

COPY --from=construction --chown=telesoin:telesoin \
     /construction/telesoin-bootstrap/target/telesoin-bootstrap-*.jar application.jar

USER telesoin

EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport -Duser.timezone=America/Toronto" \
    SPRING_PROFILES_ACTIVE=prod

# La sonde interroge l'indicateur de disponibilité d'Actuator : le conteneur n'est
# déclaré prêt qu'une fois les migrations Liquibase appliquées.
# Période de grâce de 240 s : sur un hôte chargé, démarrage et migrations ont dépassé 160 s, et la
# pile entière tombait (« dependency failed to start ») alors que l'API allait répondre. La période
# ne retarde rien quand le démarrage est rapide : la première sonde réussie déclare le conteneur sain.
HEALTHCHECK --interval=15s --timeout=5s --start-period=240s --retries=5 \
    CMD wget --quiet --tries=1 --spider http://127.0.0.1:8080/actuator/health/readiness || exit 1

ENTRYPOINT ["java", "-jar", "application.jar"]
