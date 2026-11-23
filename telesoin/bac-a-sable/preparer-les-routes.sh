#!/bin/sh
# Prépare le graphe routier OSRM du bac à sable à partir de l'extrait versionné des essais (Rimouski, OpenStreetMap,
# ODbL). Aucune donnée de la plateforme n'y figure.
set -eu
ICI=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$ICI/donnees"
cp "$ICI/../telesoin-api/telesoin-infrastructure/src/test/resources/bac-a-sable/rimouski.osm.bz2" "$ICI/donnees/"
IMAGE=ghcr.io/project-osrm/osrm-backend:v5.27.1
docker run --rm -v "$ICI/donnees:/data" "$IMAGE" osrm-extract -p /opt/car.lua /data/rimouski.osm.bz2
docker run --rm -v "$ICI/donnees:/data" "$IMAGE" osrm-partition /data/rimouski.osrm
docker run --rm -v "$ICI/donnees:/data" "$IMAGE" osrm-customize /data/rimouski.osrm
echo "Graphe prêt : docker compose up -d"
