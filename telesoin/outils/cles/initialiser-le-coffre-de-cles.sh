#!/bin/sh
# ---------------------------------------------------------------------------
# Initialisation UNIQUE du coffre de clés auto-hébergé (ADR-0161), exécutée DANS le conteneur « cles » :
#
#   1. initialise OpenBao : une part de descellement (seuil 1 — limite de démonstration) et un jeton racine;
#   2. écrit sur la SORTIE STANDARD le résultat de l'initialisation (JSON : part et jeton racine) — et rien d'autre,
#      pour que l'appelant le range dans un fichier HORS DU DÉPÔT (deploiement/ovh/initialiser-le-coffre-de-cles.sh);
#   3. descelle, active le moteur « transit » et la méthode AppRole, écrit la politique de l'API et inscrit son
#      identité (TELESOIN_CLES_OPENBAO_ROLE_ID et TELESOIN_CLES_OPENBAO_SECRET_ID, tirés au hasard dans le .env);
#   4. révoque le jeton racine : plus personne n'administre le coffre sans régénérer un jeton racine avec la part
#      (« bao operator generate-root »), ce qui se voit.
#
# Refuse de s'exécuter sur un coffre déjà initialisé (code 3) : une seconde initialisation n'existe pas, elle
# exigerait d'effacer le volume, donc toutes les clés.
# Les messages de suivi vont sur la sortie d'erreur.
# ---------------------------------------------------------------------------
set -eu

: "${TELESOIN_CLES_OPENBAO_ROLE_ID:?identifiant de role AppRole requis}"
: "${TELESOIN_CLES_OPENBAO_SECRET_ID:?secret AppRole requis}"
export BAO_ADDR="${BAO_ADDR:-https://127.0.0.1:8200}"
export BAO_CACERT="${BAO_CACERT:-/certificats/ca.crt}"
transit="${TELESOIN_CLES_OPENBAO_TRANSIT:-transit}"
approle="${TELESOIN_CLES_OPENBAO_APPROLE:-approle}"

# Le serveur répond (scellé ou non) : code 0 ou 2. Code 1 : pas encore joignable.
essais=0
while :; do
    etat=0
    bao status >/dev/null 2>&1 || etat=$?
    [ "$etat" -ne 1 ] && break
    essais=$((essais + 1))
    if [ "$essais" -ge "${TELESOIN_CLES_ATTENTE_SECONDES:-120}" ]; then
        echo "Le coffre de clés ne répond pas." >&2
        exit 1
    fi
    sleep 1
done

if bao status -format=json 2>/dev/null | tr -d ' \n' | grep -q '"initialized":true'; then
    echo "Coffre de clés déjà initialisé : rien n'est refait (une réinitialisation effacerait toutes les clés)." >&2
    exit 3
fi

resultat="$(bao operator init -key-shares=1 -key-threshold=1 -format=json)"
printf '%s\n' "$resultat"

compact="$(printf '%s' "$resultat" | tr -d ' \n')"
part="$(printf '%s' "$compact" | sed -n 's/.*"unseal_keys_b64":\["\([^"]*\)".*/\1/p')"
racine="$(printf '%s' "$compact" | sed -n 's/.*"root_token":"\([^"]*\)".*/\1/p')"
if [ -z "$part" ] || [ -z "$racine" ]; then
    echo "Résultat d'initialisation illisible : conservez la sortie, rien d'autre n'a été fait." >&2
    exit 65
fi

# En argument : « bao operator unseal » ne lit l'entrée standard que depuis un terminal.
bao operator unseal "$part" >/dev/null
export BAO_TOKEN="$racine"

# Descellé n'est pas encore actif : le stockage intégré élit son nœud actif juste après. Une écriture avant cette
# élection est refusée (« local node not active but active cluster node not found »). On attend donc que le nœud se
# dise actif (sys/leader, sans jeton), ou que le serveur soit sans haute disponibilité.
essais=0
until bao read -format=json sys/leader 2>/dev/null | tr -d ' \n' | grep -qE '"ha_enabled":false|"is_self":true'; do
    essais=$((essais + 1))
    if [ "$essais" -ge "${TELESOIN_CLES_ATTENTE_SECONDES:-120}" ]; then
        echo "Le coffre de clés descellé ne devient pas actif." >&2
        exit 1
    fi
    sleep 1
done

bao secrets enable -path="$transit" transit >/dev/null
bao auth enable -path="$approle" approle >/dev/null
bao policy write telesoin-api /outils-cles/politique-telesoin-api.hcl >/dev/null
# Jeton d'une heure, renouvelé par l'API à son échéance; le secret AppRole n'expire pas (démonstration) et se
# remplace par la procédure de rotation (docs/deploiement/01-ovh-vps.md).
bao write "auth/$approle/role/telesoin-api" token_policies=telesoin-api token_ttl=1h token_max_ttl=4h \
    secret_id_ttl=0 secret_id_num_uses=0 >/dev/null
bao write "auth/$approle/role/telesoin-api/role-id" role_id="$TELESOIN_CLES_OPENBAO_ROLE_ID" >/dev/null
bao write "auth/$approle/role/telesoin-api/custom-secret-id" secret_id="$TELESOIN_CLES_OPENBAO_SECRET_ID" >/dev/null

bao token revoke -self >/dev/null
echo "Coffre de clés initialisé : moteur $transit, AppRole telesoin-api, jeton racine révoqué." >&2
