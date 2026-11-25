# ---------------------------------------------------------------------------
# Sauvegardes immuables de PostgreSQL (Devis 13.7, 17.2 à 17.4 — ADR-0107).
#
# Deux cibles, construites depuis le dossier telesoin/outils :
#
#   base       PostgreSQL 16 + pgBackRest : la base elle-même, qui archive ses journaux de transactions
#              (WAL) au coffre et y pousse ses sauvegardes complètes. Sans réglage TELESOIN_SAUVEGARDE_*,
#              elle se comporte exactement comme l'image officielle.
#   outillage  client objet (mc) et OpenSSL : prépare le coffre (verrou d'objet en mode conformité),
#              éprouve son immuabilité, produit les certificats d'essai. Jamais dans le conteneur de la base.
#
# pgBackRest vient des paquets signés d'Alpine, à la même révision que la base : aucun binaire téléchargé.
# ---------------------------------------------------------------------------

# Le dépôt « minio/minio » n'est plus publié sur Docker Hub; Chainguard reconstruit le client depuis ses sources.
# Empreinte figée : une mise à jour est une décision, non un effet de bord de la construction.
ARG IMAGE_CLIENT_OBJET=cgr.dev/chainguard/minio-client@sha256:017f9a45640fe29a11fa9c98b22ffe3ff4783114e09c53cc1cba5854a452595f

FROM ${IMAGE_CLIENT_OBJET} AS client-objet

FROM postgres:16-alpine AS base
RUN apk add --no-cache pgbackrest \
    && install -d -o postgres -g postgres -m 0750 /tmp/pgbackrest /var/spool/pgbackrest /var/log/pgbackrest
# COPY puis chmod plutôt que COPY --chmod : les essais construisent l'image sans BuildKit.
COPY sauvegarde/base/*.sh /usr/local/bin/
RUN chmod 0755 /usr/local/bin/*.sh
# Le démarrage passe par l'enveloppe : elle restaure d'abord si on le lui demande, puis rend la main au
# point d'entrée officiel, inchangé.
ENTRYPOINT ["demarrer-la-base.sh"]
CMD ["postgres"]

FROM alpine:3.20 AS outillage
RUN apk add --no-cache openssl jq
COPY --from=client-objet /usr/bin/mc /usr/local/bin/mc
COPY sauvegarde/outillage/*.sh tls/generer-certificats-d-essai.sh /usr/local/bin/
RUN chmod 0755 /usr/local/bin/*.sh
ENV MC_CONFIG_DIR=/tmp/mc
USER 65532:65532
