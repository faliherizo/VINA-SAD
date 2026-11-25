#!/bin/sh
# ---------------------------------------------------------------------------
# Sauvegarde de la base vers le coffre immuable (ADR-0107), à lancer dans le conteneur de la base :
#
#   docker compose exec base sauvegarder.sh            complète (par défaut)
#   docker compose exec base sauvegarder.sh diff       différentielle depuis la dernière complète
#
# Le dépôt est créé au premier appel. « check » vérifie avant chaque sauvegarde que l'archivage des
# journaux aboutit réellement au coffre : une sauvegarde sans ses journaux ne se restaure pas.
# La rétention (PGBACKREST_REPO1_RETENTION_FULL*) expire les sauvegardes du point de vue de pgBackRest;
# le coffre, lui, en garde chaque version jusqu'à l'échéance de son verrou.
# ---------------------------------------------------------------------------
set -eu

if [ "$(id -u)" = "0" ]; then
    exec su-exec postgres "$0" "$@"
fi

. /usr/local/bin/environnement-pgbackrest.sh
exiger_le_chiffrement

type="${1:-full}"
case "$type" in
    full|diff|incr) ;;
    *) echo "Type de sauvegarde inconnu : $type (full, diff ou incr)." >&2; exit 64 ;;
esac

pgbackrest stanza-create
pgbackrest check
pgbackrest backup "--type=$type"
pgbackrest info
