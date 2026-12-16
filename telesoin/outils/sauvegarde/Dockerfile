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

# Client objet (mc), compilé depuis ses sources (C-2026-011). MinIO ne publie plus d'image, et la reconstruction de
# Chainguard garde golang.org/x/net 0.60, vulnérable : on compile ici la même révision avec les bibliothèques corrigées.
# Révision, bibliothèques et compilateur figés; Go vérifie chaque module contre sa base publique d'empreintes. Une mise à
# jour est une décision, non un effet de bord de la construction. Étape placée après « base », qui n'en dépend pas.
FROM golang:1.27.5-alpine@sha256:5f45016684b61f62471a0fb44e9f5db16a4583df2cd2897c8e601123415c124d AS client-objet
ARG REVISION_MC=v0.0.0-20251106162529-77f82e18b540
WORKDIR /src
RUN go mod download "github.com/minio/mc@${REVISION_MC}" \
    && cp -r "/go/pkg/mod/github.com/minio/mc@${REVISION_MC}/." . \
    && chmod -R u+w .
RUN go get golang.org/x/net@v0.65.0 golang.org/x/crypto@v0.62.0 github.com/klauspost/compress@v1.20.2 \
        github.com/prometheus/prometheus@v0.311.3 google.golang.org/grpc@v1.83.2 \
    && go mod tidy
RUN CGO_ENABLED=0 go build -trimpath -ldflags "-s -w" -o /usr/bin/mc .

FROM alpine:3.20 AS outillage
RUN apk upgrade --no-cache && apk add --no-cache openssl jq
COPY --from=client-objet /usr/bin/mc /usr/local/bin/mc
COPY sauvegarde/outillage/*.sh tls/generer-certificats-d-essai.sh /usr/local/bin/
RUN chmod 0755 /usr/local/bin/*.sh
ENV MC_CONFIG_DIR=/tmp/mc
USER 65532:65532
