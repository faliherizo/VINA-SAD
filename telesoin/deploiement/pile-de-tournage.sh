#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Pile locale de tournage du film des exigences (US-628) : la composition du serveur OVH, cartographie comprise, sur
# ce poste et avec les images mêmes que le serveur exécute. Contrairement à repeter-ovh.sh, elle reste en place.
#
#   deploiement/pile-de-tournage.sh monter <fichier .env.livraison>   images par empreinte, comme sur le serveur
#   deploiement/pile-de-tournage.sh arreter                           arrête les conteneurs, garde les données
#   deploiement/pile-de-tournage.sh compose <arguments…>              toute commande Compose sur cette pile
#
# Les secrets, tirés au hasard, vivent hors du dépôt (TELESOIN_TOURNAGE_DOSSIER, défaut ~/.telesoin-tournage, 0700).
# TELESOIN_TOURNAGE_PORT_UI (14400), TELESOIN_CARTOGRAPHIE_DONNEES (défaut : bac-a-sable/donnees).
# TELESOIN_TOURNAGE_SYSTEMES=oui ajoute les systèmes externes simulés et VinaSign (tournage/docker-compose.*.yml).
# TELESOIN_TOURNAGE_ASSISTANT=oui ajoute un vrai modèle de langage hébergé ici (tournage/docker-compose.assistant.yml);
# à préparer une fois (le volume modeles-ia les garde) : compose exec modele-ia ollama pull qwen2.5:1.5b, puis
# compose exec modele-ia ollama create aide-telesoin -f /reglages/aide-telesoin.Modelfile
# ---------------------------------------------------------------------------
set -euo pipefail

TELESOIN="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROJET="telesoin-tournage"
PORT_UI="${TELESOIN_TOURNAGE_PORT_UI:-14400}"
BASE="http://localhost:$PORT_UI"
DOSSIER="${TELESOIN_TOURNAGE_DOSSIER:-$HOME/.telesoin-tournage}"
CARTOGRAPHIE="${TELESOIN_CARTOGRAPHIE_DONNEES:-$TELESOIN/bac-a-sable/donnees}"
compose=(docker compose -p "$PROJET" --project-directory "$TELESOIN"
         --env-file "$DOSSIER/.env" --env-file "$DOSSIER/.env.livraison"
         -f "$TELESOIN/docker-compose.yml" -f "$TELESOIN/deploiement/ovh/docker-compose.production.yml"
         -f "$TELESOIN/deploiement/ovh/docker-compose.livraison.yml" --profile auto-heberge)
SYSTEMES="${TELESOIN_TOURNAGE_SYSTEMES:-non}"
[ "$SYSTEMES" = oui ] && compose+=(-f "$TELESOIN/deploiement/tournage/docker-compose.systemes-simules.yml"
                                   -f "$TELESOIN/deploiement/tournage/docker-compose.vinasign.yml")
[ "${TELESOIN_TOURNAGE_ASSISTANT:-non}" = oui ] && compose+=(-f "$TELESOIN/deploiement/tournage/docker-compose.assistant.yml")

hex() { openssl rand -hex "$1"; }
echec() { echo "ÉCHEC : $*" >&2; exit 1; }

# La suspension du second facteur est bornée à 14 jours par l'API : sept jours suffisent à un tournage.
dans_sept_jours() { python3 -c 'import datetime; print(datetime.date.today() + datetime.timedelta(days=7))'; }

ecrire_les_reglages() {
    [ -e "$DOSSIER/.env" ] && return 0
    cat > "$DOSSIER/.env" <<ENV
TELESOIN_BD_NOM=telesoin
TELESOIN_BD_UTILISATEUR=telesoin
TELESOIN_BD_MOTDEPASSE=$(hex 32)
TELESOIN_BD_EXECUTION_UTILISATEUR=telesoin_execution
TELESOIN_BD_EXECUTION_MOTDEPASSE=$(hex 32)
TELESOIN_ENVIRONNEMENT=production
TELESOIN_PORT_UI=$PORT_UI
TELESOIN_ORIGINES_APPLICATION=$BASE
TELESOIN_MEDIA_IP=127.0.0.1
TELESOIN_MEDIA_ADRESSE=ws://localhost:17984
TELESOIN_MEDIA_ORIGINE=ws://localhost:17984
TELESOIN_MEDIA_CLE=telesoin
TELESOIN_MEDIA_SECRET=$(hex 48)
TELESOIN_PORT_MEDIA=17984
TELESOIN_PORT_MEDIA_TCP=17985
TELESOIN_PORT_MEDIA_UDP=30398
TELESOIN_PORT_MEDIA_TLS=17444
TELESOIN_PORT_BOITE_DE_DEMONSTRATION=18026
TELESOIN_FEDERATION_RETOUR=$BASE/api/session/federation/retour
TELESOIN_RESEAU_PARTAGE=${PROJET}_partage
TELESOIN_CLES_OPENBAO_ROLE_ID=$(hex 16)
TELESOIN_CLES_OPENBAO_SECRET_ID=$(hex 32)
TELESOIN_DOCUMENTS_RACINE_CLE=racine-$(hex 8)
TELESOIN_DOCUMENTS_RACINE_SECRET=$(hex 32)
TELESOIN_DOCUMENTS_S3_CLE=telesoin-api-$(hex 8)
TELESOIN_DOCUMENTS_S3_SECRET=$(hex 32)
TELESOIN_DEPOT_ICLSC_MOT_DE_PASSE=$(hex 24)
TELESOIN_DEPOT_ICLSC_JETON=$(hex 32)
TELESOIN_SECOND_FACTEUR_SUSPENDU_JUSQUA=$(dans_sept_jours)
TELESOIN_PROFIL_CARTOGRAPHIE=auto-heberge
TELESOIN_CARTOGRAPHIE_DONNEES=$CARTOGRAPHIE
TELESOIN_ROUTES_GEOCODEUR=http://geocodeur:8080
TELESOIN_ROUTES_ITINERAIRES=http://itineraires:5000
TELESOIN_ROUTES_OPTIMISEUR=http://optimiseur:3000
TELESOIN_FOND_DE_CARTE=/tuiles/rimouski.pmtiles
ENV
}

# Secrets des systèmes simulés, ajoutés une fois aux réglages hors dépôt.
completer_les_reglages() {
    local cle
    for cle in TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE TELESOIN_INDEX_PATIENT_JETON TELESOIN_POUSSEE_BANC_JETON \
               TELESOIN_TOURNAGE_VINASIGN_BD TELESOIN_TOURNAGE_VINASIGN_BD_APPLICATIVE; do
        grep -q "^$cle=" "$DOSSIER/.env" || echo "$cle=$(hex 24)" >> "$DOSSIER/.env"
    done
    for cle in TELESOIN_TOURNAGE_VINASIGN_CLE_CODES TELESOIN_TOURNAGE_VINASIGN_CLE_CHIFFREMENT; do
        grep -q "^$cle=" "$DOSSIER/.env" || echo "$cle=$(openssl rand -base64 32)" >> "$DOSSIER/.env"
    done
}

# L'API n'envoie rien à un serveur SFTP dont la clé d'hôte n'est pas celle qu'on lui a donnée : on la lit au banc.
epingler_le_depot_iclsc() {
    "${compose[@]}" up -d --no-build depot-iclsc
    attendre_sain depot-iclsc 180
    local empreinte
    empreinte="$("${compose[@]}" logs --no-color depot-iclsc | grep -oE 'SHA256:[A-Za-z0-9+/=]+' | tail -1)"
    [ -n "$empreinte" ] || echec "le banc SFTP n'annonce pas l'empreinte de sa clé d'hôte"
    sed -i.avant '/^TELESOIN_ICLSC_EMPREINTE_HOTE=/d' "$DOSSIER/.env" && rm -f "$DOSSIER/.env.avant"
    echo "TELESOIN_ICLSC_EMPREINTE_HOTE=$empreinte" >> "$DOSSIER/.env"
}

# L'application cliente s'inscrit dans la base de VinaSign, que son serveur doit d'abord avoir créée.
brancher_vinasign() {
    "${compose[@]}" up -d --no-build vinasign
    local fin=$((SECONDS + 600)) base="$PROJET-vinasign-base-1"
    until docker exec "$base" psql -qtA -U vinasign -d vinasign -c \
        "select 1 from referentiel_type where code = 'environnement-application'" 2>/dev/null | grep -q 1; do
        [ "$SECONDS" -lt "$fin" ] || { "${compose[@]}" logs --tail 40 vinasign >&2; echec "VinaSign ne démarre pas"; }
        sleep 5
    done
    "$TELESOIN/deploiement/tournage/inscrire-vinasign.sh" "$DOSSIER/.env" "$PROJET"
}

attendre_sain() {
    local service="$1" fin=$((SECONDS + $2)) conteneur etat=absent
    while [ "$SECONDS" -lt "$fin" ]; do
        conteneur="$("${compose[@]}" ps -q "$service" 2>/dev/null || true)"
        [ -n "$conteneur" ] && etat="$(docker inspect -f '{{.State.Health.Status}}' "$conteneur")"
        [ "$etat" = healthy ] && { echo "$service : prêt"; return 0; }
        sleep 5
    done
    "${compose[@]}" logs --no-color --tail 60 "$service" >&2 || true
    echec "$service n'est pas prêt après $2 s ($etat)"
}

# Une seule fois : le coffre neuf est initialisé, et sa part de descellement rejoint les réglages hors dépôt.
initialiser_le_coffre() {
    grep -q '^TELESOIN_CLES_PART_DE_DESCELLEMENT=' "$DOSSIER/.env" && return 0
    "${compose[@]}" up -d --no-build cles
    local fin=$((SECONDS + 300)) etat
    until etat=0 && { "${compose[@]}" exec -T cles bao status >/dev/null 2>&1 || etat=$?; } && [ "$etat" = 2 ]; do
        [ "$SECONDS" -lt "$fin" ] || echec "le coffre de clés ne répond pas, scellé"
        sleep 3
    done
    TELESOIN_COMPOSE="${compose[*]}" "$TELESOIN/deploiement/ovh/initialiser-le-coffre-de-cles.sh" \
        "$DOSSIER/initialisation-cles.json" >/dev/null
    local part
    part="$(tr -d ' \n' < "$DOSSIER/initialisation-cles.json" | sed -n 's/.*"unseal_keys_b64":\["\([^"]*\)".*/\1/p')"
    [ -n "$part" ] || echec "aucune part de descellement"
    echo "TELESOIN_CLES_PART_DE_DESCELLEMENT=$part" >> "$DOSSIER/.env"
}

monter() {
    [ "$#" -eq 1 ] && [ -r "$1" ] || { echo "Usage : $0 monter <fichier .env.livraison>" >&2; exit 64; }
    [ -e "$CARTOGRAPHIE/rimouski.osrm.properties" ] || echec "cartographie absente de $CARTOGRAPHIE"
    umask 077
    mkdir -p "$DOSSIER"
    grep -E '^TELESOIN_(IMAGE_[A-Z]+|VERSION)=' "$1" > "$DOSSIER/.env.livraison"
    ecrire_les_reglages
    completer_les_reglages
    sed -n 's/^TELESOIN_IMAGE_[A-Z]*=//p' "$DOSSIER/.env.livraison" | while read -r image; do
        docker image inspect "$image" >/dev/null 2>&1 || docker pull -q "$image"
    done
    initialiser_le_coffre
    [ "$SYSTEMES" = oui ] && { epingler_le_depot_iclsc; brancher_vinasign; }
    "${compose[@]}" up -d --no-build
    attendre_sain cles 300
    attendre_sain api 900
    attendre_sain ui 120
    attendre_sain geocodeur 900
    echo "Pile de tournage prête : $BASE"
}

commande="${1:-}"
[ "$#" -gt 0 ] && shift
# Compose refuse toute commande, même un arrêt, tant qu'un secret exigé par les systèmes simulés manque.
[ "$SYSTEMES" = oui ] && [ -e "$DOSSIER/.env" ] && (umask 077; completer_les_reglages)
case "$commande" in
    monter) monter "$@" ;;
    arreter) "${compose[@]}" stop ;;
    compose) "${compose[@]}" "$@" ;;
    *) echo "Usage : $0 monter <fichier .env.livraison> | arreter | compose <arguments…>" >&2; exit 64 ;;
esac
