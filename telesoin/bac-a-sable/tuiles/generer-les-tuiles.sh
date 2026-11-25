#!/bin/sh
# Produit sur le poste le fond de carte vectoriel du bac à sable (ADR-0097) : une archive PMTiles des voies de Rimouski,
# tirée de l'extrait OpenStreetMap versionné des essais (ODbL), par la même construction que le service « tuiles » de
# telesoin/docker-compose.yml (Dockerfile voisin, cible « fichier »).
#
#   ./generer-les-tuiles.sh [répertoire de sortie]     # défaut : ../donnees (non versionné)
#
# par « ng serve », la copier dans telesoin-ui/src/tuiles/ n'est pas nécessaire : voir le LISEZ-MOI voisin.
set -eu
ICI=$(cd "$(dirname "$0")" && pwd)
SORTIE=${1:-"$ICI/../donnees"}
mkdir -p "$SORTIE"
docker build --target fichier \
  --build-context extrait="$ICI/../../telesoin-api/telesoin-infrastructure/src/test/resources/bac-a-sable" \
  --output "type=local,dest=$SORTIE" "$ICI"
echo "Fond de carte prêt : $SORTIE/rimouski.pmtiles ($(wc -c < "$SORTIE/rimouski.pmtiles") octets)"
