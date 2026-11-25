# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# Fond de carte vectoriel du bac à sable (ADR-0097), produit à la construction à partir de l'extrait OpenStreetMap
# versionné des essais (Rimouski, voies carrossables, ODbL) — le même que le graphe OSRM du bac à sable.
#
#   osmium     : XML compressé  -> PBF (tilemaker ne lit que le PBF)
#   tilemaker  : PBF            -> une archive PMTiles (couche « voies », zooms 9 à 14; config.json, process.lua)
#
# Deux cibles :
#   fichier       l'archive seule, exportée sur le poste par generer-les-tuiles.sh (docker build --output)
#   distribution  copie l'archive dans le volume que l'interface sert sous /tuiles/ (docker-compose.yml)
#
# Le contexte « extrait » désigne le répertoire de l'extrait (telesoin-api/.../test/resources/bac-a-sable). Images
# épinglées par condensé : deux constructions produisent la même archive.
# ---------------------------------------------------------------------------

FROM iboates/osmium@sha256:c69aa085c8fcb48dfe48adc894816c92530484ed918907e2b979c34d290f8216 AS pbf
COPY --from=extrait rimouski.osm.bz2 /travail/rimouski.osm.bz2
RUN osmium cat /travail/rimouski.osm.bz2 -o /travail/rimouski.osm.pbf

FROM ghcr.io/systemed/tilemaker@sha256:71f65be841445a69bae9bbb1fd30cd2809686d705d3f47682508f8a33851d51c AS tuiles
COPY --from=pbf /travail/rimouski.osm.pbf /travail/rimouski.osm.pbf
COPY config.json process.lua /travail/
RUN /usr/src/app/tilemaker --input /travail/rimouski.osm.pbf --output /travail/rimouski.pmtiles \
      --config /travail/config.json --process /travail/process.lua

FROM scratch AS fichier
COPY --from=tuiles /travail/rimouski.pmtiles /rimouski.pmtiles

FROM busybox:1.37 AS distribution
COPY --from=tuiles /travail/rimouski.pmtiles /fond-de-carte/rimouski.pmtiles
# Recopie à chaque démarrage : le volume reçoit l'archive de l'image courante, lisible par l'utilisateur de nginx.
CMD ["sh", "-c", "cp /fond-de-carte/rimouski.pmtiles /tuiles/rimouski.pmtiles && chmod 0644 /tuiles/rimouski.pmtiles"]
