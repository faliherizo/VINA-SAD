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
#   TELESOIN_BD_TLS=actif                 TLS 1.2 au moins exigé de toute connexion réseau (Devis 16.9, ADR-0116) :
#                                         certificat TELESOIN_BD_CERTIFICAT et clé TELESOIN_BD_CLE (PEM), une
#                                         connexion en clair est rejetée par pg_hba; le connecteur local reste
#                                         ouvert aux outils de la base (sauvegarde, compte d'exécution).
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

if [ "${1:-}" = "postgres" ] && [ "${TELESOIN_BD_TLS:-inactif}" = "actif" ]; then
    certificat="${TELESOIN_BD_CERTIFICAT:-/certificats/public.crt}"
    cle="${TELESOIN_BD_CLE:-/certificats/private.key}"
    if [ ! -s "$certificat" ] || [ ! -s "$cle" ]; then
        echo "TLS exigé (TELESOIN_BD_TLS=actif) sans certificat ni clé lisibles ($certificat, $cle) : la base ne" \
             "démarre pas en clair à la place." >&2
        exit 64
    fi
    # PostgreSQL refuse une clé lisible par d'autres que lui : copie privée, hors du volume des certificats.
    tls=/var/lib/postgresql/tls
    install -d -o postgres -g postgres -m 0700 "$tls"
    install -o postgres -g postgres -m 0600 "$certificat" "$tls/serveur.crt"
    install -o postgres -g postgres -m 0600 "$cle" "$tls/serveur.key"
    cat > "$tls/pg_hba.conf" <<'HBA'
# Devis 16.9 (ADR-0116) : le connecteur local sert les outils de la base; toute connexion réseau est chiffrée.
local     all  all                trust
hostnossl all  all  all           reject
hostssl   all  all  all           scram-sha-256
HBA
    chown postgres:postgres "$tls/pg_hba.conf"
    shift
    set -- postgres -c ssl=on -c "ssl_cert_file=$tls/serveur.crt" -c "ssl_key_file=$tls/serveur.key" \
        -c ssl_min_protocol_version=TLSv1.2 -c "hba_file=$tls/pg_hba.conf" -c password_encryption=scram-sha-256 "$@"
fi

exec docker-entrypoint.sh "$@"
