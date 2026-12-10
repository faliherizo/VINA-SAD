#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Deux instances de l'API sur une même base et un même courtier temps réel, au poste local, pour l'essai de charge à
# deux instances (Devis 17.5, ADR-0210, plan jmeter/telesoin-deux-instances.jmx).
#
#   performance/outils/deux-instances.sh demarrer    PostgreSQL et ActiveMQ Artemis (conteneurs), API A puis API B
#   performance/outils/deux-instances.sh arreter     arrête les deux API et retire les deux conteneurs
#
# Rien ne relie A et B que la base (sessions Spring Session JDBC, compteurs, verrous, présence) et le courtier (diffusions
# temps réel) : c'est ce que l'essai éprouve. Les deux instances tournent sous le profil « test-postgres » (cohorte de
# démonstration), avec les réglages de la production pour ce qui se partage : sessions en base
# (spring.autoconfigure.exclude vide), compteur « partage », en-têtes de développement refusés, quotas de production.
#
# Variables :
#   TELESOIN_JAR              archive de l'API (défaut : telesoin-api/telesoin-bootstrap/target/telesoin-bootstrap-*.jar)
#   TELESOIN_PORT_A, _B       ports des deux instances (défaut 18081, 18082)
#   TELESOIN_DEUX_INSTANCES   dossier d'état : mots de passe tirés au démarrage, journaux, PID (défaut $TMPDIR/…)
# ---------------------------------------------------------------------------
set -euo pipefail

RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ETAT="${TELESOIN_DEUX_INSTANCES:-${TMPDIR:-/tmp}/telesoin-deux-instances}"
PORT_A="${TELESOIN_PORT_A:-18081}"
PORT_B="${TELESOIN_PORT_B:-18082}"
PORT_BASE=15433
PORT_STOMP=16613
BASE=telesoin-deux-instances-base
COURTIER=telesoin-deux-instances-courtier

archive() {
    if [ -n "${TELESOIN_JAR:-}" ]; then echo "$TELESOIN_JAR"; return; fi
    local jar
    for jar in "$RACINE"/telesoin-api/telesoin-bootstrap/target/telesoin-bootstrap-*.jar; do
        case "$jar" in *plain*) continue ;; esac
        [ -f "$jar" ] && { echo "$jar"; return; }
    done
}

attendre() {
    local nom="$1" adresse="$2"
    for _ in $(seq 1 90); do
        curl -fsS "$adresse" 2>/dev/null | grep -q '"UP"' && { echo "  $nom prête : $adresse"; return 0; }
        sleep 2
    done
    echo "  $nom n'est pas prête après 180 s (journal : $ETAT/$nom.log)" >&2
    return 1
}

instance() {
    local nom="$1" port="$2"; shift 2
    # Les mots de passe sont lus du dossier d'état : ils n'apparaissent pas dans la liste des processus.
    SPRING_DATASOURCE_PASSWORD="$(cat "$ETAT/base.mdp")" \
    TELESOIN_TEMPSREEL_COURTIER_MOT_DE_PASSE="$(cat "$ETAT/courtier.mdp")" \
    nohup java -Xmx768m -jar "$(archive)" \
        --spring.profiles.active=test-postgres \
        --spring.datasource.url="jdbc:postgresql://127.0.0.1:$PORT_BASE/telesoin" \
        --spring.datasource.username=telesoin \
        --spring.datasource.driver-class-name=org.postgresql.Driver \
        --spring.autoconfigure.exclude= \
        --telesoin.debit.compteur=partage \
        --telesoin.securite.entetes-de-developpement=false \
        --telesoin.quota.compte-requetes=1200 \
        --telesoin.quota.adresse-requetes=600 \
        --telesoin.tempsreel.courtier.hote=127.0.0.1 \
        --telesoin.tempsreel.courtier.port="$PORT_STOMP" \
        --telesoin.tempsreel.courtier.utilisateur=telesoin \
        --server.port="$port" "$@" >"$ETAT/$nom.log" 2>&1 &
    echo $! >"$ETAT/$nom.pid"
}

demarrer() {
    [ -n "$(archive)" ] || { echo "Archive de l'API absente : mvn -o -pl telesoin-bootstrap -am package -DskipTests" >&2; exit 66; }
    mkdir -p "$ETAT" && chmod 0700 "$ETAT"
    openssl rand -hex 24 >"$ETAT/base.mdp"
    openssl rand -hex 24 >"$ETAT/courtier.mdp"
    docker run -d --rm --name "$BASE" -p "127.0.0.1:$PORT_BASE:5432" -e POSTGRES_DB=telesoin -e POSTGRES_USER=telesoin \
        -e POSTGRES_PASSWORD="$(cat "$ETAT/base.mdp")" postgres:16-alpine -c max_connections=200 >/dev/null
    docker run -d --rm --name "$COURTIER" -p "127.0.0.1:$PORT_STOMP:61613" -e ARTEMIS_USER=telesoin \
        -e ARTEMIS_PASSWORD="$(cat "$ETAT/courtier.mdp")" apache/activemq-artemis:2.40.0 >/dev/null
    until docker exec "$BASE" pg_isready -U telesoin -d telesoin >/dev/null 2>&1; do sleep 1; done
    echo "Base et courtier démarrés ($BASE, $COURTIER)."
    instance api-a "$PORT_A"
    attendre api-a "http://127.0.0.1:$PORT_A/actuator/health/readiness"
    # B ne rejoue pas les migrations : A les a jouées, comme le travail préalable du chart (ADR-0136).
    instance api-b "$PORT_B" --spring.liquibase.enabled=false
    attendre api-b "http://127.0.0.1:$PORT_B/actuator/health/readiness"
    echo "Deux instances prêtes : A http://127.0.0.1:$PORT_A, B http://127.0.0.1:$PORT_B (état : $ETAT)."
}

arreter() {
    for nom in api-b api-a; do
        [ -f "$ETAT/$nom.pid" ] && kill "$(cat "$ETAT/$nom.pid")" 2>/dev/null || true
        rm -f "$ETAT/$nom.pid"
    done
    docker rm -f "$BASE" "$COURTIER" >/dev/null 2>&1 || true
    rm -f "$ETAT/base.mdp" "$ETAT/courtier.mdp"
    echo "Deux instances arrêtées; base et courtier retirés."
}

case "${1:-}" in
    demarrer) demarrer ;;
    arreter) arreter ;;
    *) echo "usage : $0 demarrer|arreter" >&2; exit 64 ;;
esac
