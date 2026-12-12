# ---------------------------------------------------------------------------
# Client de relevé quotidien des horaires (Devis 17.6, US-622, ADR-0231).
#
# Construit depuis le dossier telesoin/outils/releve-des-horaires :
#
#   docker build -t telesoin-releve-des-horaires:1.0 outils/releve-des-horaires
#
# Node seul, aucune dépendance tierce : rien à télécharger d'un registre npm, rien à auditer au-delà de l'image de
# base. Le client tourne sans privilège, en lecture seule hors du volume /releves qu'il remplit.
# ---------------------------------------------------------------------------
FROM node:22-alpine
RUN apk upgrade --no-cache
WORKDIR /opt/releve
# COPY puis chmod plutôt que COPY --chmod : les essais construisent l'image sans BuildKit.
COPY api.mjs configuration.mjs depot.mjs html.mjs releve.mjs ./
RUN chmod 0444 ./*.mjs && install -d -o 65532 -g 65532 -m 0750 /releves
USER 65532:65532
ENV TELESOIN_RELEVE_DOSSIER=/releves
VOLUME ["/releves"]
# La santé se lit dans etat.json : le conteneur est sain tant qu'un relevé a réussi dans les 26 dernières heures
# (24 h et la marge des reprises), ou qu'il vient de démarrer.
HEALTHCHECK --interval=5m --timeout=10s --start-period=30m \
  CMD node -e "const e=JSON.parse(require('fs').readFileSync('/releves/etat.json','utf8'));process.exit(Date.now()-Date.parse(e.dernierSucces)<26*3600e3?0:1)"
ENTRYPOINT ["node", "releve.mjs"]
