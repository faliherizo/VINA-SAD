#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Répétition du déploiement du serveur OVH (ADR-0161) — la vérification qui a manqué le 2026-11-27.
#
#   telesoin/deploiement/repeter-ovh.sh
#
# Démarre, sur ce poste, la composition EXACTE du serveur — docker-compose.yml + deploiement/ovh/
# docker-compose.production.yml, profil « auto-heberge », SPRING_PROFILES_ACTIVE=prod, TELESOIN_CONTEXTES_BD=
# production,demo — sous un nom de projet à part et avec un .env d'essai généré (secrets tirés au hasard, jamais
# écrits dans le dépôt), puis vérifie, dans l'ordre :
#
#   1. l'initialisation unique du coffre de clés (deploiement/ovh/initialiser-le-coffre-de-cles.sh), fichier hors dépôt;
#   2. l'API « healthy » sous le profil prod, coffre descellé au démarrage par la part fournie en variable;
#   3. /connexion servie par l'interface;
#   4. une session, puis le dépôt d'une pièce jointe au dossier — ce qui crée la clé de l'établissement au coffre — et
#      sa relecture à l'identique; au repos, l'entrepôt ne garde que du chiffré;
#   5. l'arrêt complet de la pile, son redémarrage, puis la relecture de la même pièce : la persistance des clés
#      (volume « donnees-cles ») et des contenus (volume « donnees-documents ») est prouvée.
#
# Variables : TELESOIN_REPETITION_PROJET (défaut telesoin-repetition-ovh), TELESOIN_REPETITION_PORT_UI (14300),
# TELESOIN_REPETITION_SANS_CONSTRUCTION=1 (images déjà construites), TELESOIN_REPETITION_GARDER=1 (laisse la pile et
# ses volumes pour examen; sinon tout est retiré à la fin — les volumes de CE projet seulement).
# Prérequis : docker (Compose v2), curl, openssl, python3. Durée : 10 à 25 minutes, construction comprise.
# ---------------------------------------------------------------------------
set -euo pipefail

TELESOIN="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PROJET="${TELESOIN_REPETITION_PROJET:-telesoin-repetition-ovh}"
PORT_UI="${TELESOIN_REPETITION_PORT_UI:-14300}"
BASE="http://localhost:$PORT_UI"
USAGERE="11111111-1111-4111-8111-111111111111"   # usagère du jeu de démonstration (e2e/pile-reelle)
COMPTE="inf.tremblay"
MOT_DE_PASSE="Telesoin2026!"                       # publié : comptes du seul jeu de démonstration
TRAVAIL="$(mktemp -d "${TMPDIR:-/tmp}/repetition-ovh.XXXXXX")"
compose=(docker compose -p "$PROJET" --project-directory "$TELESOIN" --env-file "$TRAVAIL/.env"
         -f "$TELESOIN/docker-compose.yml" -f "$TELESOIN/deploiement/ovh/docker-compose.production.yml"
         --profile auto-heberge)

etape() { printf '\n== %s\n' "$*"; }
reussi() { printf '   OK  %s\n' "$*"; }
echec() {
    printf '   ÉCHEC  %s\n' "$*" >&2
    "${compose[@]}" ps -a >&2 || true
    "${compose[@]}" logs --no-color --tail 60 api cles documents documents-preparation >&2 || true
    exit 1
}
nettoyer() {
    if [ "${TELESOIN_REPETITION_GARDER:-0}" = 1 ]; then
        echo "Pile gardée (projet $PROJET). Retrait : docker compose -p $PROJET down -v" >&2
    else
        "${compose[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
    fi
    rm -rf "$TRAVAIL"
}
trap nettoyer EXIT

hex() { openssl rand -hex "$1"; }

# Attend que le conteneur du service soit « healthy »; échoue au-delà du délai (secondes).
attendre_sain() {
    local service="$1" delai="$2" fin=$((SECONDS + $2)) conteneur etat
    while [ "$SECONDS" -lt "$fin" ]; do
        conteneur="$("${compose[@]}" ps -q "$service" 2>/dev/null || true)"
        etat="$( [ -n "$conteneur" ] && docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$conteneur" 2>/dev/null || echo absent)"
        [ "$etat" = healthy ] && return 0
        sleep 5
    done
    echec "$service n'est pas « healthy » après ${delai} s (dernier état : ${etat:-inconnu})"
}

# Session de l'intervenante de démonstration : témoins de session et d'anti-rejeu, comme le navigateur.
ouvrir_une_session() {
    local entetes="$TRAVAIL/entetes" statut
    statut="$(curl -s -o "$TRAVAIL/session.json" -D "$entetes" -w '%{http_code}' -H 'Content-Type: application/json' \
        -d "{\"identifiant\":\"$COMPTE\",\"motDePasse\":\"$MOT_DE_PASSE\"}" "$BASE/api/session")"
    [ "$statut" = 200 ] || echec "ouverture de session de $COMPTE : statut $statut ($(head -c 300 "$TRAVAIL/session.json"))"
    curl -s -o /dev/null -D "$TRAVAIL/entetes-sonde" -H "Cookie: $(temoins "$entetes")" "$BASE/api/session"
    TEMOINS="$(temoins "$entetes" "$TRAVAIL/entetes-sonde")"
    JETON="$(printf '%s' "$TEMOINS" | tr ';' '\n' | sed -n 's/^ *XSRF-TOKEN=//p' | head -1)"
    [ -n "$JETON" ] || echec "aucun jeton d'anti-rejeu déposé par le serveur"
}

temoins() {
    cat "$@" | tr -d '\r' | sed -n 's/^[Ss]et-[Cc]ookie: \([^;]*\).*/\1/p' | awk -F= '!vu[$1]++' | paste -sd ';' - \
        | sed 's/;/; /g'
}

json() { python3 -c "import json,sys; d=json.load(sys.stdin); $1"; }

relire_la_piece() {
    local statut
    statut="$(curl -s -o "$TRAVAIL/relue.pdf" -w '%{http_code}' -H "Cookie: $TEMOINS" \
        "$BASE/api/dossier-sante/usagers/$USAGERE/pieces-jointes/$PIECE/contenu")"
    [ "$statut" = 200 ] || echec "relecture de la pièce $PIECE : statut $statut"
    cmp -s "$TRAVAIL/piece.pdf" "$TRAVAIL/relue.pdf" || echec "la pièce relue diffère de la pièce déposée"
}

etape "Préparation : .env d'essai (secrets tirés au hasard) dans $TRAVAIL"
umask 077
cat > "$TRAVAIL/.env" <<EOF
TELESOIN_BD_NOM=telesoin
TELESOIN_BD_UTILISATEUR=telesoin
TELESOIN_BD_MOTDEPASSE=$(hex 32)
TELESOIN_BD_EXECUTION_UTILISATEUR=telesoin_execution
TELESOIN_BD_EXECUTION_MOTDEPASSE=$(hex 32)
TELESOIN_ENVIRONNEMENT=production
TELESOIN_VERSION=repetition-ovh
TELESOIN_PORT_UI=$PORT_UI
TELESOIN_ORIGINES_APPLICATION=$BASE
TELESOIN_MEDIA_IP=127.0.0.1
TELESOIN_MEDIA_ADRESSE=ws://localhost:17982
TELESOIN_MEDIA_ORIGINE=ws://localhost:17982
TELESOIN_MEDIA_CLE=telesoin
TELESOIN_MEDIA_SECRET=$(hex 48)
TELESOIN_PORT_MEDIA=17982
TELESOIN_PORT_MEDIA_TCP=17981
TELESOIN_PORT_MEDIA_UDP=30399
TELESOIN_PORT_MEDIA_TLS=17443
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
EOF
"${compose[@]}" config -q || echec "composition invalide"
reussi "composition du serveur OVH lisible avec ce .env"

if [ "${TELESOIN_REPETITION_SANS_CONSTRUCTION:-0}" != 1 ]; then
    etape "Construction des images (api, ui, outillage, base)"
    "${compose[@]}" build >"$TRAVAIL/construction.log" 2>&1 || { tail -40 "$TRAVAIL/construction.log" >&2; echec "construction"; }
    reussi "images construites"
fi

etape "1. Initialisation unique du coffre de clés"
"${compose[@]}" up -d cles >/dev/null
fin=$((SECONDS + 300))
until etat=0 && { "${compose[@]}" exec -T cles bao status >/dev/null 2>&1 || etat=$?; } && [ "$etat" = 2 ]; do
    [ "$SECONDS" -lt "$fin" ] || echec "le coffre de clés ne répond pas, scellé, après 300 s"
    sleep 3
done
reussi "coffre démarré, scellé et vierge"
TELESOIN_COMPOSE="${compose[*]}" "$TELESOIN/deploiement/ovh/initialiser-le-coffre-de-cles.sh" \
    "$TRAVAIL/initialisation-cles.json" >/dev/null || echec "initialisation du coffre de clés"
part="$(tr -d ' \n' < "$TRAVAIL/initialisation-cles.json" | sed -n 's/.*"unseal_keys_b64":\["\([^"]*\)".*/\1/p')"
[ -n "$part" ] || echec "aucune part de descellement dans le résultat d'initialisation"
echo "TELESOIN_CLES_PART_DE_DESCELLEMENT=$part" >> "$TRAVAIL/.env"
reussi "initialisé; part rangée hors du dépôt et ajoutée au .env d'essai"
"${compose[@]}" exec -T cles sh /outils-cles/initialiser-le-coffre-de-cles.sh >/dev/null 2>&1 && \
    echec "une seconde initialisation a été acceptée"
reussi "une seconde initialisation est refusée"

etape "2. Démarrage de la pile complète sous le profil prod"
"${compose[@]}" up -d >"$TRAVAIL/demarrage.log" 2>&1 || { cat "$TRAVAIL/demarrage.log" >&2; echec "démarrage"; }
attendre_sain cles 300
reussi "coffre descellé au démarrage par la part fournie en variable"
attendre_sain api 900
reussi "api « healthy » (profil prod, contextes production,demo)"
attendre_sain ui 120

etape "3. Écran de connexion"
statut="$(curl -s -o "$TRAVAIL/connexion.html" -w '%{http_code}' "$BASE/connexion")"
[ "$statut" = 200 ] && grep -q '<ts-racine' "$TRAVAIL/connexion.html" || echec "/connexion : statut $statut"
reussi "/connexion servie par l'interface"

etape "4. Clé d'établissement et pièce jointe"
ouvrir_une_session
categorie="$(curl -s -H "Cookie: $TEMOINS" "$BASE/api/referentiels/categorie-de-piece-jointe" | json \
    "c=[v for v in d if v.get('code')=='DOCUMENT_CLINIQUE'] or [v for v in d if v.get('active')]; print(c[0]['id'])")" \
    || echec "aucune catégorie de pièce jointe lisible"
marque="repetition-ovh-$(hex 8)"
printf '%%PDF-1.4\n%% %s\n1 0 obj << /Type /Catalog >> endobj\ntrailer << /Root 1 0 R >>\n%%%%EOF\n' "$marque" \
    > "$TRAVAIL/piece.pdf"
statut="$(curl -s -o "$TRAVAIL/depot.json" -w '%{http_code}' -H "Cookie: $TEMOINS" -H "X-XSRF-TOKEN: $JETON" \
    -F "categorie=$categorie" -F "titre=Répétition du déploiement OVH" \
    -F "fichier=@$TRAVAIL/piece.pdf;type=application/pdf;filename=repetition.pdf" \
    "$BASE/api/dossier-sante/usagers/$USAGERE/pieces-jointes")"
[ "$statut" = 201 ] || echec "dépôt de la pièce jointe : statut $statut ($(head -c 400 "$TRAVAIL/depot.json"))"
PIECE="$(json "print(d['identifiant'])" < "$TRAVAIL/depot.json")"
reussi "pièce $PIECE déposée : clé de l'établissement créée au coffre, contenu chiffré à l'entrepôt"
relire_la_piece
reussi "pièce relue à l'identique"
# Sous le compte racine du stockage, dans le conteneur d'outillage : 0 chiffré, 2 absent, 3 en clair.
etat=0
"${compose[@]}" run --rm --no-deps -T -e "PIECE=$PIECE" -e "MARQUE=$marque" --entrypoint sh documents-preparation -c \
    'export MC_HOST_d="https://$TELESOIN_DOCUMENTS_RACINE_CLE:$TELESOIN_DOCUMENTS_RACINE_SECRET@documents:9000"
     chemin="$(mc find "d/$TELESOIN_DOCUMENTS_S3_SEAU" --name "$PIECE" | head -1)"
     [ -n "$chemin" ] && mc cat "$chemin" > /tmp/au-repos && [ -s /tmp/au-repos ] || exit 2
     ! grep -aq "$MARQUE" /tmp/au-repos || exit 3' >/dev/null 2>&1 || etat=$?
case "$etat" in
    0) reussi "au repos, l'entrepôt ne garde que du chiffré" ;;
    3) echec "le contenu au repos est en clair" ;;
    *) echec "contenu de la pièce introuvable à l'entrepôt des documents (code $etat)" ;;
esac

etape "5. Arrêt complet, redémarrage, relecture"
"${compose[@]}" down >/dev/null 2>&1 || echec "arrêt de la pile"
"${compose[@]}" up -d >"$TRAVAIL/redemarrage.log" 2>&1 || { cat "$TRAVAIL/redemarrage.log" >&2; echec "redémarrage"; }
attendre_sain cles 300
reussi "coffre redescellé après l'arrêt complet"
attendre_sain api 900
attendre_sain ui 120
ouvrir_une_session
relire_la_piece
reussi "même pièce relue après redémarrage : clés et contenus persistent"

printf '\nRÉPÉTITION DU DÉPLOIEMENT OVH RÉUSSIE (projet %s).\n' "$PROJET"
