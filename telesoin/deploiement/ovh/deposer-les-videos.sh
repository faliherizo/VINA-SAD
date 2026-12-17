#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Publication des vidéos de démonstration de la vitrine sur un palier OVH (US-611, ADR-0201).
#
#   deploiement/ovh/deposer-les-videos.sh [--sans-demarrage] <utilisateur@hôte> <racine du palier>
#   ex. : deploiement/ovh/deposer-les-videos.sh deploy@hote.exemple telesoin
#
# Exécuté depuis un POSTE — jamais par la chaîne de livraison, qui ne livre que des images et des fichiers de
# composition. Les vidéos se produisent d'abord sur le poste, hors git :
#   npm run e2e:ovh, puis npm run videos:ovh     (telesoin-ui/src/assets/videos-ovh)
#
# Le script :
#   1. refuse de partir sans manifeste de vitrine ni film (rien n'est publié à moitié);
#   2. remplace ~/<racine>/videos-des-exigences, hors des livraisons, par le manifeste, le film, les critères et les
#      cas — pas le dossier de travail du montage. Le nouveau dossier est monté à côté puis échangé : la vitrine ne
#      lit jamais un mélange de deux campagnes;
#   3. ajoute au .env du palier le dossier que l'interface monte (docker-compose.production.yml), sans toucher à une
#      valeur posée à la main;
#   4. recrée l'interface (sauf --sans-demarrage) : un montage suit le dossier remplacé, pas son nom.
#
# Aucune donnée de santé réelle : les vidéos filment la démonstration et ses données fictives.
# TELESOIN_VIDEOS_SOURCE : dossier des vidéos assemblées (défaut : telesoin-ui/src/assets/videos-ovh).
# TELESOIN_SSH : commande de connexion (défaut : ssh -o BatchMode=yes); les essais la remplacent.
# ---------------------------------------------------------------------------
set -euo pipefail

ICI=$(cd "$(dirname "$0")" && pwd)
SOURCE=${TELESOIN_VIDEOS_SOURCE:-"$ICI/../../telesoin-ui/src/assets/videos-ovh"}
read -r -a SSH <<< "${TELESOIN_SSH:-ssh -o BatchMode=yes}"

usage() {
    echo "Usage : $0 [--sans-demarrage] <utilisateur@hôte> <racine du palier>" >&2
    exit 64
}

demarrer=oui
if [ "${1:-}" = "--sans-demarrage" ]; then demarrer=non; shift; fi
[ "$#" -eq 2 ] || usage
hote="$1" racine="$2"
[[ "$hote" =~ ^[a-z_][a-z0-9_-]*@[A-Za-z0-9.-]+$ ]] || { echo "hôte invalide « $hote »" >&2; exit 64; }
[[ "$racine" =~ ^[a-z0-9][a-z0-9-]*$ ]] || { echo "racine invalide « $racine »" >&2; exit 64; }

# La vitrine lit manifeste.json (forme « version 1 ») et le film; sans eux elle dirait « aucune vidéo ».
attendus=(manifeste.json film/film-complet.mp4 film/film-complet.jpg criteres cas)
manquants=()
for f in "${attendus[@]}"; do [ -e "$SOURCE/$f" ] || manquants+=("$f"); done
if [ "${#manquants[@]}" -gt 0 ]; then
    echo "Vidéos absentes de $SOURCE : ${manquants[*]}" >&2
    echo "Produire d'abord : npm run e2e:ovh puis npm run videos:ovh (telesoin-ui)" >&2
    exit 66
fi
grep -q '"version": 1' "$SOURCE/manifeste.json" \
    || { echo "$SOURCE/manifeste.json n'est pas un manifeste de vitrine (version 1) : relancer npm run videos:ovh" >&2; exit 65; }

echo "Publication des vidéos dans ~/$racine/videos-des-exigences sur ${hote}…"
# COPYFILE_DISABLE : sans lui, le tar de macOS joint un « ._<nom> » (attributs AppleDouble) à chaque fichier, que la
# vitrine servirait comme s'il s'agissait de vidéos.
COPYFILE_DISABLE=1 tar --no-xattrs -C "$SOURCE" -cf - manifeste.json film criteres cas \
    | "${SSH[@]}" "$hote" "set -e; r=~/$racine; test -f \$r/.env || { echo 'palier non préparé : ~/$racine/.env absent' >&2; exit 3; }; rm -rf \$r/videos-des-exigences.nouveau; mkdir -p \$r/videos-des-exigences.nouveau \$r/videos-des-exigences; tar -xf - -C \$r/videos-des-exigences.nouveau; chmod -R a+rX \$r/videos-des-exigences.nouveau; rm -rf \$r/videos-des-exigences.ancien; mv \$r/videos-des-exigences \$r/videos-des-exigences.ancien; mv \$r/videos-des-exigences.nouveau \$r/videos-des-exigences; rm -rf \$r/videos-des-exigences.ancien"

# Réglage du palier : ajouté seulement s'il est absent — une valeur posée à la main l'emporte.
"${SSH[@]}" "$hote" "bash -s -- $racine" <<'DISTANT'
set -eu
racine="$1"
env="$HOME/$racine/.env"
grep -q '^TELESOIN_DOSSIER_DES_VIDEOS=' "$env" \
    || printf '\n# Vidéos de démonstration de la vitrine (US-611)\nTELESOIN_DOSSIER_DES_VIDEOS=%s\n' "$HOME/$racine/videos-des-exigences" >> "$env"
DISTANT

if [ "$demarrer" = non ]; then
    echo "Vidéos publiées; la vitrine les montrera à la prochaine livraison du palier."
    exit 0
fi

# La même composition que la livraison (deploiement/pipeline/ovh.mjs, compose()).
"${SSH[@]}" "$hote" "r=\$HOME/$racine; docker compose -p $racine --project-directory \$r/courante --env-file \$r/.env --env-file \$r/.env.livraison -f \$r/courante/docker-compose.yml -f \$r/courante/deploiement/ovh/docker-compose.production.yml -f \$r/courante/deploiement/ovh/docker-compose.livraison.yml \$(test -f \$r/surcharge.yml && echo -f \$r/surcharge.yml) --profile auto-heberge up -d --no-build --force-recreate ui"
echo "Vidéos publiées : la vitrine les montre."
