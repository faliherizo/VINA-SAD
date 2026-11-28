#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Préparation UNIQUE d'un palier de livraison sur l'hôte OVH (ADR-0162; docs/deploiement/05-pipeline-par-paliers.md § 6).
#
#   deploiement/ovh/preparer-le-palier.sh <dev|preprod|prod> <nom public> <IP publique de l'hôte>
#
# Exécuté SUR l'hôte, par la personne qui l'exploite — jamais par la chaîne de livraison : les secrets du palier sont
# tirés ici (openssl rand -hex), écrits en 0600 dans ~/<racine>/.env, et n'en sortent pas. Rien n'est affiché.
#
#   palier    racine (~/…)        projet Compose      ports UI / média / TCP / UDP / TLS    environnement
#   dev       telesoin-dev        telesoin-dev        4320 / 8002 / 8001 / 30320 / 7463     developpement
#   preprod   telesoin-preprod    telesoin-preprod    4310 / 7992 / 7991 / 30310 / 7453     recette
#   prod      telesoin            telesoin            4300 / 7982 / 7981 / 30300 / 7443     production (démonstration)
#
# Refuse d'écraser un .env existant : il porte les mots de passe d'une base et d'un coffre déjà initialisés.
# Ensuite, une fois : initialiser le coffre de clés du palier (deploiement/ovh/initialiser-le-coffre-de-cles.sh, avec
# TELESOIN_COMPOSE pointant le projet du palier) et joindre le relais central au réseau du palier (doc 01, § 10.1).
# TELESOIN_RACINE_DES_PALIERS : dossier qui contient les racines (défaut : $HOME).
# ---------------------------------------------------------------------------
set -euo pipefail

usage() {
    echo "Usage : $0 <dev|preprod|prod> <nom public> <IP publique de l'hôte>" >&2
    exit 64
}
[ "$#" -eq 3 ] || usage
palier="$1" nom_public="$2" ip_publique="$3"

case "$palier" in
    dev)     racine=telesoin-dev     environnement=developpement ports=(4320 8002 8001 30320 7463) ;;
    preprod) racine=telesoin-preprod environnement=recette       ports=(4310 7992 7991 30310 7453) ;;
    prod)    racine=telesoin         environnement=production    ports=(4300 7982 7981 30300 7443) ;;
    *) echo "palier inconnu « $palier » : dev, preprod ou prod" >&2; exit 64 ;;
esac
[[ "$nom_public" =~ ^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$ ]] \
    || { echo "nom public invalide « $nom_public »" >&2; exit 64; }
[[ "$ip_publique" =~ ^([0-9]{1,3}\.){3}[0-9]{1,3}$ ]] || { echo "IP publique invalide « $ip_publique »" >&2; exit 64; }

dossier="${TELESOIN_RACINE_DES_PALIERS:-$HOME}/$racine"
fichier="$dossier/.env"
if [ -e "$fichier" ]; then
    echo "$fichier existe déjà : palier déjà préparé, rien n'est fait (ses secrets protègent une base et un coffre)." >&2
    exit 73
fi

hex() { openssl rand -hex "$1"; }
origine="https://$nom_public"

umask 077
mkdir -p "$dossier/versions" "$dossier/sauvegardes"
temporaire="$(mktemp "$dossier/.env.XXXXXX")"
trap 'rm -f "$temporaire"' EXIT
cat > "$temporaire" <<EOF
# Palier $palier — produit sur l'hôte par deploiement/ovh/preparer-le-palier.sh (ADR-0162). Ne jamais copier ailleurs.
TELESOIN_BD_NOM=telesoin
TELESOIN_BD_UTILISATEUR=telesoin
TELESOIN_BD_MOTDEPASSE=$(hex 32)
TELESOIN_BD_EXECUTION_UTILISATEUR=telesoin_execution
TELESOIN_BD_EXECUTION_MOTDEPASSE=$(hex 32)
TELESOIN_ENVIRONNEMENT=$environnement
TELESOIN_PORT_UI=${ports[0]}
TELESOIN_ORIGINES_APPLICATION=$origine
TELESOIN_MEDIA_IP=$ip_publique
TELESOIN_MEDIA_ADRESSE=wss://$nom_public/media
TELESOIN_MEDIA_ORIGINE=wss://$nom_public
TELESOIN_MEDIA_CLE=telesoin-$(hex 4)
TELESOIN_MEDIA_SECRET=$(hex 48)
TELESOIN_PORT_MEDIA=${ports[1]}
TELESOIN_PORT_MEDIA_TCP=${ports[2]}
TELESOIN_PORT_MEDIA_UDP=${ports[3]}
TELESOIN_PORT_MEDIA_TLS=${ports[4]}
TELESOIN_FEDERATION_RETOUR=$origine/api/session/federation/retour
TELESOIN_RESEAU_PARTAGE=${racine}_partage
TELESOIN_CLE_SAUVEGARDE=$(hex 32)
TELESOIN_CLES_OPENBAO_ROLE_ID=$(hex 16)
TELESOIN_CLES_OPENBAO_SECRET_ID=$(hex 32)
TELESOIN_DOCUMENTS_RACINE_CLE=racine-$(hex 8)
TELESOIN_DOCUMENTS_RACINE_SECRET=$(hex 32)
TELESOIN_DOCUMENTS_S3_CLE=telesoin-api-$(hex 8)
TELESOIN_DOCUMENTS_S3_SECRET=$(hex 32)
# Produite par l'initialisation unique du coffre (doc 01, § 7.2) : à ajouter APRÈS elle, jamais inventée.
# TELESOIN_CLES_PART_DE_DESCELLEMENT=
EOF
mv "$temporaire" "$fichier"
trap - EXIT

echo "Palier $palier préparé : $fichier (0600). Aucun secret n'a été affiché."
echo "Suite, une fois : initialiser le coffre de clés du palier, puis joindre « vina_nginx » au réseau ${racine}_partage."
