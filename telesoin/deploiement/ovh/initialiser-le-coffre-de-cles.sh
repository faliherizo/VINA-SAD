#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Initialisation UNIQUE du coffre de clés OpenBao du serveur OVH (ADR-0161; docs/deploiement/01-ovh-vps.md § 7.2).
#
#   deploiement/ovh/initialiser-le-coffre-de-cles.sh <fichier hors du dépôt>
#
# Depuis le dossier ~/telesoin (celui du docker-compose.yml). Le service « cles » doit tourner, scellé et vierge :
#   docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge up -d cles
#
# Écrit dans <fichier> (créé en 0600, refusé s'il existe déjà ou s'il est dans un dépôt git) le résultat de
# l'initialisation : la part de descellement et le jeton racine (révoqué aussitôt). Puis affiche la ligne à ajouter
# au .env : TELESOIN_CLES_PART_DE_DESCELLEMENT=…
#
# Ce fichier est le SÉQUESTRE du coffre : sans la part, un coffre redémarré ne se descelle plus, et toutes les données
# chiffrées deviennent illisibles. Le ranger hors du serveur (gestionnaire de secrets de l'équipe, support hors ligne),
# puis l'effacer du serveur.
#
# TELESOIN_COMPOSE : la commande Compose à employer (défaut : la composition du serveur OVH ci-dessus).
# ---------------------------------------------------------------------------
set -euo pipefail

if [ "$#" -ne 1 ]; then
    echo "Usage : $0 <fichier hors du dépôt>" >&2
    exit 64
fi
fichier="$1"
dossier="$(cd "$(dirname "$fichier")" && pwd)"
if [ -e "$fichier" ]; then
    echo "$fichier existe déjà : il contient peut-être la part d'un coffre initialisé. Rien n'est fait." >&2
    exit 73
fi
if git -C "$dossier" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    echo "$dossier est dans un dépôt git : la part de descellement n'y entre jamais. Choisissez un autre dossier." >&2
    exit 73
fi

read -r -a compose <<< "${TELESOIN_COMPOSE:-docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge}"

umask 077
temporaire="$(mktemp "$dossier/.initialisation-cles.XXXXXX")"
trap 'rm -f "$temporaire"' EXIT

if ! "${compose[@]}" exec -T cles sh /outils-cles/initialiser-le-coffre-de-cles.sh > "$temporaire"; then
    if [ -s "$temporaire" ]; then
        # L'initialisation a eu lieu mais la suite a échoué : la part DOIT être gardée.
        mv "$temporaire" "$fichier"
        trap - EXIT
        echo "Initialisation faite mais configuration incomplète : la part est gardée dans $fichier." >&2
    fi
    exit 1
fi
mv "$temporaire" "$fichier"
trap - EXIT

part="$(tr -d ' \n' < "$fichier" | sed -n 's/.*"unseal_keys_b64":\["\([^"]*\)".*/\1/p')"
echo "Coffre initialisé. Résultat (part de descellement, jeton racine révoqué) : $fichier"
echo "Ajoutez au .env du serveur, puis redémarrez la pile :"
echo "  TELESOIN_CLES_PART_DE_DESCELLEMENT=$part"
