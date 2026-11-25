#!/bin/sh
# ---------------------------------------------------------------------------
# Point d'entrée de la base sauvegardée (ADR-0107) : enveloppe le point d'entrée officiel de PostgreSQL.
#
#   TELESOIN_SAUVEGARDE_ARCHIVAGE=actif   chaque journal de transactions (WAL) part au coffre dès qu'il est
#                                         plein, et au plus tard après TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE
#                                         secondes (60 par défaut) : c'est la borne de la perte de données (RPO)
#                                         en cas de perte totale du serveur.
#   TELESOIN_RESTAURATION=derniere        sur un répertoire de données vide, restaure d'abord la dernière
#                                         sauvegarde et rejoue tous les journaux archivés;
#   TELESOIN_RESTAURATION=<horodatage>    … ou s'arrête à cet instant (« 2026-11-24 10:15:00+00 ») : restauration
#                                         à un instant donné, celle d'une corruption logique.
#
# Sans ces variables, rien ne change : l'image se comporte comme postgres:16-alpine.
# ---------------------------------------------------------------------------
set -eu

. /usr/local/bin/environnement-pgbackrest.sh

donnees="${PGDATA:-/var/lib/postgresql/data}"

restaurer() {
    exiger_le_chiffrement
    if [ -s "$donnees/PG_VERSION" ]; then
        echo "Restauration ignorée : $donnees contient déjà une base." >&2
        return
    fi
    if [ "$TELESOIN_RESTAURATION" = "derniere" ]; then
        set -- restore
    else
        set -- restore --type=time "--target=$TELESOIN_RESTAURATION" --target-action=promote
    fi
    echo "Restauration ($TELESOIN_RESTAURATION) depuis le coffre ${PGBACKREST_REPO1_S3_BUCKET}…"
    if [ "$(id -u)" = "0" ]; then
        install -d -o postgres -g postgres -m 0700 "$donnees"
        su-exec postgres pgbackrest "$@"
    else
        pgbackrest "$@"
    fi
}

if [ -n "${TELESOIN_RESTAURATION:-}" ]; then
    restaurer
fi

if [ "${1:-}" = "postgres" ] && [ "${TELESOIN_SAUVEGARDE_ARCHIVAGE:-inactif}" = "actif" ]; then
    exiger_le_chiffrement
    shift
    set -- postgres \
        -c wal_level=replica \
        -c archive_mode=on \
        -c "archive_command=pgbackrest --stanza=${PGBACKREST_STANZA} archive-push %p" \
        -c "archive_timeout=${TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE:-60}" \
        "$@"
fi

exec docker-entrypoint.sh "$@"
