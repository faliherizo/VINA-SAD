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
# écoute sur le port 8080, jamais sur un port réservé.
FROM nginxinc/nginx-unprivileged:1.27-alpine AS execution

COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf
COPY --chown=nginx:nginx entetes-securite.conf /etc/nginx/entetes-securite.conf
# Réécrit au démarrage pour y injecter l'origine du serveur média. Le fichier doit
# exister et appartenir à nginx : le conteneur tourne sans privilèges.
COPY --chown=nginx:nginx politique-contenu.conf /etc/nginx/politique-contenu.conf
COPY --from=construction --chown=nginx:nginx /construction/dist/telesoin-ui/browser /usr/share/nginx/html
COPY --chown=nginx:nginx point-entree.sh /docker-entrypoint.d/40-configuration-telesoin.sh

USER root
RUN chmod +x /docker-entrypoint.d/40-configuration-telesoin.sh
USER nginx

EXPOSE 8080

ENV TELESOIN_RACINE_API="" \
    TELESOIN_ENVIRONNEMENT="production" \
    TELESOIN_VERSION="0.1.0"

HEALTHCHECK --interval=15s --timeout=5s --start-period=10s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://127.0.0.1:8080/ || exit 1
