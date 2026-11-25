#!/bin/sh
# ---------------------------------------------------------------------------
# Sauvegardes automatiques (Devis 17.4, ADR-0107) : une complète au démarrage, puis une toutes les
# TELESOIN_SAUVEGARDE_PERIODE_SECONDES secondes (86400 par défaut). Entre deux complètes, l'archivage
# continu des journaux borne la perte de données; la complète borne la durée de la restauration.
#
# Un échec arrête le conteneur en erreur plutôt que d'attendre la période suivante : Docker le relance
# (avec un délai croissant) et l'échec se lit dans son état et ses journaux.
# ---------------------------------------------------------------------------
set -eu

periode="${TELESOIN_SAUVEGARDE_PERIODE_SECONDES:-86400}"
while :; do
    sauvegarder.sh full
    sleep "$periode"
done
