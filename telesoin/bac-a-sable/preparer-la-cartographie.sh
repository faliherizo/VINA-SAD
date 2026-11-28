#!/bin/sh
# Prépare les données de la cartographie auto-hébergée (critère 6.1, ADR-0062, ADR-0164), hors git (./donnees) :
#
#   1. le graphe routier OSRM (preparer-les-routes.sh, extrait versionné des voies carrossables);
#   2. l'extrait OpenStreetMap complet de Rimouski — voies, lieux et adresses —, téléchargé de l'API Overpass, que
#      Nominatim importe au premier démarrage du service « geocodeur ».
#
# L'extrait versionné des essais ne porte que les voies : Nominatim n'y trouverait ni numéros ni lieux nommés. La
# boîte est celle de cet extrait (48,36 N à 48,52 N, 68,70 O à 68,40 O). © les contributeurs d'OpenStreetMap, ODbL.
# Le script ne télécharge que si le fichier manque : une préparation se rejoue sans retélécharger.
set -eu
ICI=$(cd "$(dirname "$0")" && pwd)
DONNEES="$ICI/donnees"
EXTRAIT="$DONNEES/rimouski-adresses.osm.bz2"
OVERPASS=${OVERPASS:-https://overpass-api.de/api/interpreter}
BOITE="48.36,-68.70,48.52,-68.40"

mkdir -p "$DONNEES"
if [ ! -f "$DONNEES/rimouski.osrm.mldgr" ]; then
  "$ICI/preparer-les-routes.sh"
fi

if [ ! -s "$EXTRAIT" ]; then
  # Client générique, aucun renseignement personnel (politique d'usage d'Overpass).
  curl --fail --silent --show-error --user-agent "telesoin-bac-a-sable/1.0" \
    --data-urlencode "data=[out:xml][timeout:300];(nwr(${BOITE}););(._;>;);out meta;" \
    "$OVERPASS" | bzip2 -9 > "$EXTRAIT.partiel"
  mv "$EXTRAIT.partiel" "$EXTRAIT"
fi
echo "Cartographie prête : $(du -h "$EXTRAIT" | cut -f1) d'extrait OpenStreetMap; docker compose --profile cartographie up -d"
