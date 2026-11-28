#!/bin/sh
# ---------------------------------------------------------------------------
# Démarrage du coffre de clés auto-hébergé (ADR-0161) : le serveur OpenBao, puis son descellement.
#
# Un coffre OpenBao démarre SCELLÉ : il ne sait rien déchiffrer tant qu'on ne lui a pas remis sa part de descellement.
# Si TELESOIN_CLES_PART_DE_DESCELLEMENT est fournie, ce script la remet dès que le serveur répond, à chaque
# démarrage — redémarrage du conteneur ou du serveur compris. Sans elle (premier démarrage, avant l'initialisation),
# le coffre reste scellé et la sonde de santé le dit.
#
# LIMITE, assumée pour la démonstration et seulement pour elle : la part vit dans le .env du serveur et dans
# l'environnement du conteneur. Quiconque lit le .env ET le volume « donnees-cles » peut desceller le coffre. Une
# production auto-hébergée descelle par un service de clés matériel ou en nuage (seal « pkcs11 », « transit »), ou à
# la main par plusieurs détenteurs de parts — jamais par une variable.
# ---------------------------------------------------------------------------
set -eu

export BAO_ADDR="${BAO_ADDR:-https://127.0.0.1:8200}"
export BAO_CACERT="${BAO_CACERT:-/certificats/ca.crt}"
attente="${TELESOIN_CLES_ATTENTE_SECONDES:-120}"

mkdir -p /openbao/file/raft

bao server -config=/outils-cles/cles.hcl &
serveur=$!
trap 'kill -TERM "$serveur" 2>/dev/null; wait "$serveur"; exit 0' TERM INT

desceller() {
    essais=0
    while [ "$essais" -lt "$attente" ]; do
        etat=0
        bao status >/dev/null 2>&1 || etat=$?
        case "$etat" in
            0)
                echo "Coffre de clés descellé."
                return 0
                ;;
            2)
                if ! bao status -format=json 2>/dev/null | tr -d ' \n' | grep -q '"initialized":true'; then
                    echo "Coffre de clés non initialisé : lancer l'initialisation unique (deploiement/ovh/initialiser-le-coffre-de-cles.sh)."
                    return 0
                fi
                if [ -z "${TELESOIN_CLES_PART_DE_DESCELLEMENT:-}" ]; then
                    echo "Coffre de clés scellé et aucune part fournie (TELESOIN_CLES_PART_DE_DESCELLEMENT) : il le reste."
                    return 0
                fi
                # En argument : « bao operator unseal » ne lit l'entrée standard que depuis un terminal. La part est
                # déjà dans l'environnement de ce conteneur; l'argument ne l'expose pas au-delà.
                bao operator unseal "$TELESOIN_CLES_PART_DE_DESCELLEMENT" >/dev/null \
                    || echo "Part de descellement refusée par le coffre." >&2
                ;;
        esac
        essais=$((essais + 1))
        sleep 1
    done
    echo "Coffre de clés toujours scellé après ${attente} s." >&2
    return 0
}

desceller &
wait "$serveur"
