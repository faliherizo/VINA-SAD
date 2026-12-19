# syntax=docker/dockerfile:1.7
# ---------------------------------------------------------------------------
# VINA TÉLÉSOIN — image de l'interface
#
# L'application est compilée une fois, puis servie en fichiers statiques. Sa
# configuration — racine de l'API, environnement, version — est écrite au
# DÉMARRAGE du conteneur et non à la compilation : le même artefact passe de la
# recette à la formation puis à la production sans être reconstruit.
# ---------------------------------------------------------------------------

FROM node:22-alpine AS construction

WORKDIR /construction

COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund

COPY angular.json tsconfig*.json ./
COPY src src

RUN npx ng build --configuration production

# ---------------------------------------------------------------------------

# Image nginx non privilégiée : le serveur tourne sous un compte sans droits et
# écoute sur le port 8080, jamais sur un port réservé. Ligne principale (« mainline »)
# 1.31 : la 1.27 n'est plus maintenue, et la 1.30 publiée portait encore quatre
# vulnérabilités critiques de nginx (Trivy, 2026-11-24; ADR-0106).
FROM nginxinc/nginx-unprivileged:1.31-alpine AS execution

COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf
COPY --chown=nginx:nginx entetes-securite.conf /etc/nginx/entetes-securite.conf
COPY --chown=nginx:nginx amont-api.conf /etc/nginx/amont-api.conf
# Réécrit au démarrage pour y injecter l'origine du serveur média. Le fichier doit
# exister et appartenir à nginx : le conteneur tourne sans privilèges.
COPY --chown=nginx:nginx politique-contenu.conf /etc/nginx/politique-contenu.conf
COPY --from=construction --chown=nginx:nginx /construction/dist/telesoin-ui/browser /usr/share/nginx/html
COPY --chown=nginx:nginx point-entree.sh /docker-entrypoint.d/40-configuration-telesoin.sh

# Les correctifs Alpine (OpenSSL, musl, zlib, expat…) paraissent avant l'image de base
# qui les embarque : sans cette mise à niveau, l'image publiée la plus récente portait
# des vulnérabilités critiques et élevées déjà corrigées (Trivy, 2026-11-24; ADR-0106).
# nginx vient du dépôt de nginx.org, plus récent que celui d'Alpine : il n'est pas touché.
USER root
RUN apk upgrade --no-cache \
 && chmod +x /docker-entrypoint.d/40-configuration-telesoin.sh
USER nginx

EXPOSE 8080

ENV TELESOIN_RACINE_API="" \
    TELESOIN_ENVIRONNEMENT="production" \
    TELESOIN_VERSION="0.1.0"

HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://127.0.0.1:8080/ || exit 1
