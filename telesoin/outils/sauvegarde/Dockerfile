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
# 2026-12-05 (C-2026-009) : reconstruction avec golang.org/x/net 0.62 (CVE corrigées dans le client).
ARG IMAGE_CLIENT_OBJET=cgr.dev/chainguard/minio-client@sha256:6e5e793e3197a0a5135a3f8fcbddfdef3fb7bdcaf43b1da742387ada1f6c7a98

FROM ${IMAGE_CLIENT_OBJET} AS client-objet

FROM postgres:16-alpine AS base
# Paquets d'Alpine mis à niveau à la construction : l'image officielle tarde sur les correctifs (OpenSSL, libxml2,
# BusyBox). gosu, compilé avec un Go obsolète (CVE de la bibliothèque standard, C-2026-009), cède la place à su-exec,
# paquet signé d'Alpine écrit en C : le point d'entrée officiel ne l'appelle que sous la forme « gosu postgres
# <commande> », que su-exec accepte telle quelle. Retrait et lien en deux couches : remplacé dans la même couche, le
# binaire resterait dans la couche inférieure, livré et signalé.
RUN rm /usr/local/bin/gosu
RUN apk upgrade --no-cache \
    && apk add --no-cache pgbackrest su-exec \
    && ln -s /sbin/su-exec /usr/local/bin/gosu \
    && install -d -o postgres -g postgres -m 0750 /tmp/pgbackrest /var/spool/pgbackrest /var/log/pgbackrest
# COPY puis chmod plutôt que COPY --chmod : les essais construisent l'image sans BuildKit.
COPY sauvegarde/base/*.sh /usr/local/bin/
RUN chmod 0755 /usr/local/bin/*.sh
# Le démarrage passe par l'enveloppe : elle restaure d'abord si on le lui demande, puis rend la main au
# point d'entrée officiel, inchangé.
ENTRYPOINT ["demarrer-la-base.sh"]
CMD ["postgres"]

FROM alpine:3.20 AS outillage
RUN apk upgrade --no-cache && apk add --no-cache openssl jq
COPY --from=client-objet /usr/bin/mc /usr/local/bin/mc
COPY sauvegarde/outillage/*.sh tls/generer-certificats-d-essai.sh /usr/local/bin/
RUN chmod 0755 /usr/local/bin/*.sh
ENV MC_CONFIG_DIR=/tmp/mc
USER 65532:65532
