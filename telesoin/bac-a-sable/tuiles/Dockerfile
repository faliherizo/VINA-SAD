# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# Fond de carte vectoriel du bac à sable (ADR-0097), produit à la construction à partir de l'extrait OpenStreetMap
# versionné des essais (Rimouski, voies carrossables, ODbL) — le même que le graphe OSRM du bac à sable.
#
#   osmium     : XML compressé  -> PBF (tilemaker ne lit que le PBF)
#   tilemaker  : PBF            -> une archive PMTiles (couche « voies », zooms 9 à 14; config.json, process.lua)
#   glyphes    : paquet npm smp-noto-glyphs 2.0.0 (MIT; glyphes SDF de Noto Sans, SIL OFL 1.1) -> glyphes/<police>/<plage>.pbf,
#                servis à côté de l'archive pour les noms de voies (ADR-0124). Empreinte du paquet vérifiée : une
#                publication modifiée sous le même numéro fait échouer la construction.
#
# Deux cibles :
#   fichier       l'archive et ses glyphes, exportés sur le poste par generer-les-tuiles.sh (docker build --output)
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

# Les plages sont livrées décompressées : nginx les sert telles quelles, comme l'archive, sans module gzip_static.
FROM node:22-alpine@sha256:1314fb30ec37592d5845e5a160d522c0e680972aa534549940b8d73bde88481a AS glyphes
WORKDIR /travail
COPY LICENCE-DES-GLYPHES.md /glyphes/LICENCE-DES-GLYPHES.md
RUN npm pack smp-noto-glyphs@2.0.0 --silent \
 && echo "bd45ba89643c152f8d5e9ea68b9ec43bd39c6b34da90bcf730fa12105666c881  smp-noto-glyphs-2.0.0.tgz" | sha256sum -c - \
 && tar xzf smp-noto-glyphs-2.0.0.tgz \
 && mkdir -p "/glyphes/Noto Sans Regular" \
 && for plage in package/fixtures/glyphs/*.pbf.gz; do \
      gunzip -c "$plage" > "/glyphes/Noto Sans Regular/$(basename "$plage" .gz)"; \
    done

FROM scratch AS fichier
COPY --from=tuiles /travail/rimouski.pmtiles /rimouski.pmtiles
COPY --from=glyphes /glyphes /glyphes

FROM busybox:1.37 AS distribution
COPY --from=tuiles /travail/rimouski.pmtiles /fond-de-carte/rimouski.pmtiles
COPY --from=glyphes /glyphes /fond-de-carte/glyphes
# Recopie à chaque démarrage : le volume reçoit l'archive et les glyphes de l'image courante, lisibles par nginx.
CMD ["sh", "-c", "cp /fond-de-carte/rimouski.pmtiles /tuiles/rimouski.pmtiles && rm -rf /tuiles/glyphes && cp -R /fond-de-carte/glyphes /tuiles/glyphes && chmod -R a+rX /tuiles && chmod 0644 /tuiles/rimouski.pmtiles"]
