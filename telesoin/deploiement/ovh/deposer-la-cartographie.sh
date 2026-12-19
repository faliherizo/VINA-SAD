#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Dépôt UNIQUE de la cartographie de démonstration OpenStreetMap sur un palier OVH (US-612, ADR-0212).
#
#   deploiement/ovh/deposer-la-cartographie.sh [--sans-demarrage] <utilisateur@hôte> <racine du palier>
#   ex. : deploiement/ovh/deposer-la-cartographie.sh deploy@hote.exemple telesoin
#
# Exécuté depuis un POSTE, par la personne qui exploite l'hôte — jamais par la chaîne de livraison, qui ne livre que
# des images et des fichiers de composition. Les données se préparent d'abord sur le poste, hors git :
#   bac-a-sable/preparer-la-cartographie.sh                                  graphe OSRM et extrait des adresses
#   bac-a-sable/tuiles/generer-les-tuiles.sh bac-a-sable/donnees/tuiles     fond de carte et glyphes
#
# Le script :
#   1. refuse de partir si une donnée manque (rien n'est copié à moitié);
#   2. dépose le graphe, l'extrait des adresses et le fond de carte dans ~/<racine>/cartographie, hors des livraisons :
#      une nouvelle livraison ne les efface pas;
#   3. ajoute au .env du palier les réglages qui allument la cartographie, sans toucher à ceux qui y sont déjà;
#   4. démarre les services de cartographie, leurs relais TLS et leur autorité (ADR-0277), et recrée l'API et
#      l'interface, qui lisent ces réglages au démarrage (sauf --sans-demarrage). Le géocodeur importe l'extrait au
#      premier démarrage : quelques minutes.
#
# Les adresses des moteurs ne sont pas écrites au .env : la surcharge OVH les dérive de l'interrupteur
# (https://<moteur>:8443, autorité de certificats-cartographie), seule forme qu'admet le profil prod.
#
# Aucune donnée de santé ne transite : seulement des données OpenStreetMap publiques (ODbL).
# TELESOIN_CARTOGRAPHIE_SOURCE : dossier des données préparées (défaut : bac-a-sable/donnees).
# TELESOIN_SSH : commande de connexion (défaut : ssh -o BatchMode=yes); les essais la remplacent.
# ---------------------------------------------------------------------------
set -euo pipefail

ICI=$(cd "$(dirname "$0")" && pwd)
SOURCE=${TELESOIN_CARTOGRAPHIE_SOURCE:-"$ICI/../../bac-a-sable/donnees"}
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

# Ce que lisent les services : le graphe OSRM (itineraires), l'extrait des adresses (geocodeur), le fond de carte et
# ses glyphes (tuiles). L'extrait brut des voies n'est pas nécessaire sur l'hôte.
attendus=(rimouski.osrm.properties rimouski.osrm.mldgr rimouski.osrm.partition rimouski.osrm.cells
          rimouski-adresses.osm.bz2 tuiles/rimouski.pmtiles tuiles/glyphes)
manquants=()
for f in "${attendus[@]}"; do [ -e "$SOURCE/$f" ] || manquants+=("$f"); done
if [ "${#manquants[@]}" -gt 0 ]; then
    echo "Données absentes de $SOURCE : ${manquants[*]}" >&2
    echo "Préparer d'abord : bac-a-sable/preparer-la-cartographie.sh puis bac-a-sable/tuiles/generer-les-tuiles.sh bac-a-sable/donnees/tuiles" >&2
    exit 66
fi

fichiers=()
while IFS= read -r f; do fichiers+=("$f"); done < <(cd "$SOURCE" && ls rimouski.osrm.*)
fichiers+=(rimouski-adresses.osm.bz2 tuiles)

echo "Dépôt de la cartographie dans ~/$racine/cartographie sur ${hote}…"
tar --no-xattrs -C "$SOURCE" -czf - "${fichiers[@]}" \
    | "${SSH[@]}" "$hote" "test -f ~/$racine/.env || { echo 'palier non préparé : ~/$racine/.env absent' >&2; exit 3; }; mkdir -p ~/$racine/cartographie && tar -xzf - -C ~/$racine/cartographie && chmod -R a+rX ~/$racine/cartographie"

# Réglages du palier. Chaque clé n'est ajoutée que si elle est absente : une valeur posée à la main l'emporte.
"${SSH[@]}" "$hote" "bash -s -- $racine" <<'DISTANT'
set -eu
racine="$1"
env="$HOME/$racine/.env"
ajouter() { grep -q "^$1=" "$env" || printf '%s=%s\n' "$1" "$2" >> "$env"; }
grep -q '^# Cartographie de démonstration' "$env" || printf '\n# Cartographie de démonstration OpenStreetMap (US-612, ADR-0212)\n' >> "$env"
ajouter TELESOIN_PROFIL_CARTOGRAPHIE auto-heberge
ajouter TELESOIN_CARTOGRAPHIE_DONNEES "$HOME/$racine/cartographie"
ajouter TELESOIN_FOND_DE_CARTE /tuiles/rimouski.pmtiles
DISTANT

if [ "$demarrer" = non ]; then
    echo "Cartographie déposée; elle s'allumera à la prochaine livraison du palier."
    exit 0
fi

# La même composition que la livraison (deploiement/pipeline/ovh.mjs, compose()).
"${SSH[@]}" "$hote" "r=\$HOME/$racine; docker compose -p $racine --project-directory \$r/courante --env-file \$r/.env --env-file \$r/.env.livraison -f \$r/courante/docker-compose.yml -f \$r/courante/deploiement/ovh/docker-compose.production.yml -f \$r/courante/deploiement/ovh/docker-compose.livraison.yml \$(test -f \$r/surcharge.yml && echo -f \$r/surcharge.yml) --profile auto-heberge up -d --no-build certificats-cartographie itineraires itineraires-tls optimiseur optimiseur-tls geocodeur geocodeur-tls tuiles api ui"
echo "Cartographie démarrée. Le géocodeur importe l'extrait au premier démarrage (quelques minutes)."
