#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Côté HÔTE OVH — appelé par deposer-les-royaumes.sh (US-631, ADR-0235), jamais à la main sans raison.
#
#   importer-sur-l-hote.sh <dossier du dépôt> importer
#   importer-sur-l-hote.sh <dossier du dépôt> reinitialiser <royaume> <identifiant>...
#   importer-sur-l-hote.sh <dossier du dépôt> monter-le-theme
#
# Ce que fait « importer », dans cet ordre, et rien d'autre :
#   1. sauvegarde TOUS les royaumes du Keycloak de VinaSign avant d'y toucher : copie complète de sa base
#      (pg_dump de « keycloak » dans vinasign-db) et export partiel lisible de chaque royaume, dans
#      ~/sauvegardes/keycloak-vinasign/<horodatage>/ (0700, jamais dans git);
#   2. tire au hasard, à la première fois seulement, les secrets de la démonstration :
#        ~/telesoin/keycloak/secrets-de-demonstration.env (0600) : mot de passe et graine TOTP des comptes;
#        ~/telesoin/.env : TELESOIN_OIDC_DEMO_SQ_CN, _SQ_AT et _CITOYEN, secrets des clients « telesoin » que l'API lit
#        par « env:NOM » (CoffreParVariablesDEnvironnement, docker-compose.production.yml);
#   3. crée chaque royaume « telesoin-* » absent depuis son JSON versionné; s'il existe, en met à jour les réglages et
#      le client, sans toucher aux comptes (leurs facteurs inscrits restent);
#   4. crée les comptes de démonstration absents (identifiant fixe), avec mot de passe et, selon le compte, graine TOTP
#      ou, pour l'identité citoyenne simulée (US-649), l'attribut « niveau_de_garantie » émis dans « acr »;
#   5. pose le secret du client « telesoin » de chaque royaume.
# Les royaumes « master » et « vinasign » ne sont jamais lus en écriture : tout ordre d'écriture vise un royaume dont
# le nom commence par « telesoin- » (garde « royaume_telesoin »).
#
# Aucun secret n'est affiché ni passé en argument d'une commande : les valeurs passent par l'environnement
# (« docker exec -e NOM ») ou par l'entrée standard.
# ---------------------------------------------------------------------------
set -euo pipefail

DEPOT="${1:?dossier du dépôt déposé}"
ORDRE="${2:?ordre : importer, reinitialiser ou monter-le-theme}"
shift 2

VINASIGN="${VINASIGN_DEPLOIEMENT:-$HOME/projets/VinaSign/deploy/ovh}"
TELESOIN="${TELESOIN_RACINE:-$HOME/telesoin}"
KEYCLOAK_HOTE="$TELESOIN/keycloak"
SECRETS="$KEYCLOAK_HOTE/secrets-de-demonstration.env"
THEMES="$KEYCLOAK_HOTE/themes"
CONTENEUR="${KEYCLOAK_CONTENEUR:-vinasign-keycloak}"
BASE="${KEYCLOAK_BASE_CONTENEUR:-vinasign-db}"
CONFIG=/tmp/kcadm-telesoin.config

umask 077
mkdir -p "$KEYCLOAK_HOTE"
chmod 700 "$KEYCLOAK_HOTE"

valeur_vinasign() { grep -E "^$1=" "$VINASIGN/.env.vinasign" | head -1 | cut -d= -f2-; }
kc() { docker exec -i "$CONTENEUR" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }

royaume_telesoin() {
    case "$1" in
        telesoin-*) ;;
        *) echo "Refus : « $1 » n'est pas un royaume Télésoin; les royaumes de VinaSign ne sont jamais modifiés." >&2; exit 65 ;;
    esac
}

se_connecter() {
    # Le mot de passe de l'administrateur vient du .env de VinaSign et n'entre dans le conteneur que par son
    # environnement : jamais à l'écran, jamais dans la liste des processus.
    KC_UTIL="$(valeur_vinasign KEYCLOAK_ADMIN)"
    KC_MDP="$(valeur_vinasign KEYCLOAK_ADMIN_MDP)"
    export KC_UTIL KC_MDP
    for _ in $(seq 1 60); do
        if docker exec -e KC_UTIL -e KC_MDP "$CONTENEUR" sh -c '/opt/keycloak/bin/kcadm.sh config credentials \
            --config '"$CONFIG"' --server http://localhost:8080 --realm master --user "$KC_UTIL" --password "$KC_MDP"' \
            >/dev/null 2>&1; then
            unset KC_MDP
            return 0
        fi
        sleep 5
    done
    echo "Keycloak injoignable, ou administrateur refusé." >&2
    exit 69
}

sauvegarder() {
    local dossier
    dossier="$HOME/sauvegardes/keycloak-vinasign/$(date -u +%Y%m%dT%H%M%SZ)"
    mkdir -p "$dossier"
    chmod 700 "$HOME/sauvegardes/keycloak-vinasign" "$dossier"
    # Copie complète, comptes et facteurs compris : c'est elle qui permet de revenir en arrière.
    docker exec "$BASE" sh -c 'pg_dump -U "$POSTGRES_USER" -d keycloak -Fc' > "$dossier/keycloak.dump"
    [ -s "$dossier/keycloak.dump" ] || { echo "Sauvegarde vide : rien n'est importé." >&2; exit 74; }
    # Export partiel, lisible (sans comptes, secrets masqués par Keycloak), un fichier par royaume.
    local royaumes
    royaumes="$(kc get realms --fields realm | python3 -c 'import json,sys; print(" ".join(r["realm"] for r in json.load(sys.stdin)))')"
    for royaume in $royaumes; do
        kc create "realms/$royaume/partial-export" -s exportClients=true -s exportGroupsAndRoles=true -o \
            > "$dossier/$royaume.json" 2>/dev/null || true
    done
    echo "Sauvegarde : $dossier ($(du -sh "$dossier" | cut -f1); royaumes : $royaumes)"
}

aleatoire() { openssl rand -base64 64 | tr -dc 'A-Za-z0-9' | head -c "$1"; }

secret_dans() { # $1 fichier, $2 nom : ajoute « NOM=valeur » s'il manque, sans jamais l'afficher
    touch "$1"
    chmod 600 "$1"
    grep -qE "^$2=" "$1" || printf '%s=%s\n' "$2" "$(aleatoire 48)" >> "$1"
}

preparer_les_secrets() {
    touch "$SECRETS"
    chmod 600 "$SECRETS"
    if ! grep -qE '^KEYCLOAK_DEMO_MOT_DE_PASSE=' "$SECRETS"; then
        # 20 caractères, avec les quatre classes : la politique du royaume (12 au moins) est tenue.
        printf 'KEYCLOAK_DEMO_MOT_DE_PASSE=Vt-%s-2026\n' "$(aleatoire 16)" >> "$SECRETS"
    fi
    if ! grep -qE '^KEYCLOAK_DEMO_GRAINE_BRUTE=' "$SECRETS"; then
        # Keycloak garde la graine brute; l'application d'authentification en reçoit l'encodage base32.
        brute="$(aleatoire 20)"
        printf 'KEYCLOAK_DEMO_GRAINE_BRUTE=%s\n' "$brute" >> "$SECRETS"
        printf 'KEYCLOAK_DEMO_GRAINE_TOTP=%s\n' "$(printf '%s' "$brute" | python3 -c 'import base64,sys; print(base64.b32encode(sys.stdin.read().encode()).decode().rstrip("="))')" >> "$SECRETS"
        unset brute
    fi
    secret_dans "$TELESOIN/.env" TELESOIN_OIDC_DEMO_SQ_CN
    secret_dans "$TELESOIN/.env" TELESOIN_OIDC_DEMO_SQ_AT
    secret_dans "$TELESOIN/.env" TELESOIN_OIDC_DEMO_CITOYEN
}

variable_du_client() { # telesoin-sq-cn -> TELESOIN_OIDC_DEMO_SQ_CN
    printf 'TELESOIN_OIDC_DEMO_%s' "$(printf '%s' "${1#telesoin-}" | tr 'a-z-' 'A-Z_')"
}

id_du_client() {
    kc get clients -r "$1" -q clientId=telesoin --fields id | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["id"])'
}

importer_le_royaume() {
    local fichier="$1" royaume
    royaume="$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["realm"])' "$fichier")"
    royaume_telesoin "$royaume"
    if kc get "realms/$royaume" --fields realm >/dev/null 2>&1; then
        # Réglages du royaume (politiques, sessions, événements, thème) : les parcours, clients et comptes du
        # fichier sont ignorés par cette mise à jour. Le client est réimporté tel que versionné.
        kc update "realms/$royaume" -f - < "$fichier" >/dev/null
        python3 -c 'import json,sys; r=json.load(open(sys.argv[1])); print(json.dumps({"ifResourceExists":"OVERWRITE","clients":r["clients"]}))' \
            "$fichier" | kc create partialImport -r "$royaume" -f - >/dev/null
        echo "Royaume $royaume : mis à jour (comptes et facteurs inscrits conservés)"
    else
        kc create realms -f - < "$fichier" >/dev/null
        echo "Royaume $royaume : créé"
    fi
}

poser_le_secret_du_client() {
    local royaume="$1" variable client
    royaume_telesoin "$royaume"
    variable="$(variable_du_client "$royaume")"
    client="$(id_du_client "$royaume")"
    SECRET_CLIENT="$(grep -E "^$variable=" "$TELESOIN/.env" | head -1 | cut -d= -f2-)"
    export SECRET_CLIENT
    docker exec -e SECRET_CLIENT "$CONTENEUR" sh -c '/opt/keycloak/bin/kcadm.sh update "clients/'"$client"'" -r '"$royaume"' \
        --config '"$CONFIG"' -s "secret=$SECRET_CLIENT"' >/dev/null
    unset SECRET_CLIENT
}

comptes() { # $1 royaume, $2 OVERWRITE ou SKIP, $3… identifiants (aucun : tous)
    local royaume="$1" politique="$2"
    shift 2
    royaume_telesoin "$royaume"
    set -a
    # shellcheck disable=SC1090
    . "$SECRETS"
    set +a
    python3 - "$DEPOT/utilisateurs-de-demonstration.json" "$royaume" "$politique" "$@" <<'PY' | kc create partialImport -r "$royaume" -f - >/dev/null
import json, os, sys
fichier, royaume, politique, *choisis = sys.argv[1:]
definitions = json.load(open(fichier, encoding="utf-8"))["royaumes"][royaume]
utilisateurs = []
for compte in definitions:
    if choisis and compte["username"] not in choisis:
        continue
    lettres = [{"type": "password", "value": os.environ["KEYCLOAK_DEMO_MOT_DE_PASSE"], "temporary": False}]
    actions = list(compte.get("actions", []))
    if compte["facteur"] == "aucun":
        # Identité citoyenne simulée (US-649) : aucun second facteur chez le fournisseur, le niveau de garantie
        # attesté (acr) en tient lieu côté Télésoin.
        pass
    elif compte["facteur"] == "totp-preinscrit":
        lettres.append({"type": "otp", "userLabel": "Application d'authentification (démonstration)",
                        "secretData": json.dumps({"value": os.environ["KEYCLOAK_DEMO_GRAINE_BRUTE"]}),
                        "credentialData": json.dumps({"subType": "totp", "digits": 6, "counter": 0, "period": 30,
                                                      "algorithm": "HmacSHA1"})})
    else:
        actions.append("CONFIGURE_TOTP")
    utilisateurs.append({"id": compte["id"], "username": compte["username"], "firstName": compte["firstName"],
                         "lastName": compte["lastName"], "enabled": True, "emailVerified": False,
                         "credentials": lettres, "requiredActions": actions,
                         "attributes": compte.get("attributes", {})})
if choisis and len(utilisateurs) != len(choisis):
    sys.exit("compte inconnu dans " + royaume + " : " + ", ".join(choisis))
print(json.dumps({"ifResourceExists": politique, "users": utilisateurs}))
PY
    unset KEYCLOAK_DEMO_MOT_DE_PASSE KEYCLOAK_DEMO_GRAINE_BRUTE KEYCLOAK_DEMO_GRAINE_TOTP
}

importer() {
    se_connecter
    sauvegarder
    preparer_les_secrets
    for fichier in "$DEPOT"/royaumes/telesoin-*.json; do
        importer_le_royaume "$fichier"
    done
    for fichier in "$DEPOT"/royaumes/telesoin-*.json; do
        royaume="$(basename "$fichier" .json)"
        comptes "$royaume" SKIP
        poser_le_secret_du_client "$royaume"
        echo "Royaume $royaume : comptes de démonstration présents, secret du client posé ($(variable_du_client "$royaume"))"
    done
    # Le thème suit le dépôt : les feuilles et les messages se relisent sans redémarrage, sauf les gabarits et les
    # messages déjà en cache (thèmes mis en cache en production) — voir monter-le-theme.
    mkdir -p "$THEMES"
    rm -rf "$THEMES/vina-telesoin.nouveau"
    cp -R "$DEPOT/theme/vina-telesoin" "$THEMES/vina-telesoin.nouveau"
    # Lisible par l'utilisateur du conteneur (uid 1000); le dossier parent, qui garde les secrets, reste en 0700 :
    # le montage désigne le dossier du thème lui-même, que le conteneur voit sans traverser ses parents.
    chmod -R a+rX "$THEMES/vina-telesoin.nouveau"
    if [ -d "$THEMES/vina-telesoin" ]; then
        # Même dossier, contenu remplacé : le montage du conteneur (un dossier) voit les nouveaux fichiers.
        rm -rf "${THEMES:?}/vina-telesoin/"*
        cp -R "$THEMES/vina-telesoin.nouveau/." "$THEMES/vina-telesoin/"
        rm -rf "$THEMES/vina-telesoin.nouveau"
    else
        mv "$THEMES/vina-telesoin.nouveau" "$THEMES/vina-telesoin"
    fi
    echo "Thème : $THEMES/vina-telesoin"
}

reinitialiser() {
    local royaume="${1:?royaume}"
    shift
    [ "$#" -gt 0 ] || { echo "Au moins un identifiant à réinitialiser." >&2; exit 64; }
    se_connecter
    comptes "$royaume" OVERWRITE "$@"
    echo "Royaume $royaume : $* remis à l'état initial (facteurs inscrits retirés, graine de démonstration reposée)"
}

monter_le_theme() {
    # Seul redémarrage permis : celui de vinasign-keycloak, avec la surcharge qui monte le thème. Rien d'autre n'est
    # recréé (--no-deps); les variables de VinaSign sont celles que son deployer.sh fournit.
    [ -f "$THEMES/vina-telesoin/login/theme.properties" ] || { echo "Thème absent : lancer « importer » d'abord." >&2; exit 66; }
    cp "$DEPOT/docker-compose.theme-telesoin.yml" "$VINASIGN/docker-compose.theme-telesoin.yml"
    cd "$VINASIGN"
    VINASIGN_VERSION="$(cat .version-courante)"
    VINASIGN_AZURITE_CLE="$(valeur_vinasign VINASIGN_AZURITE_CLE)"
    TELESOIN_THEME_KEYCLOAK="$THEMES/vina-telesoin"
    export VINASIGN_VERSION VINASIGN_AZURITE_CLE TELESOIN_THEME_KEYCLOAK
    VINASIGN_CACHET_MOT_DE_PASSE=attente VINASIGN_JETONS_CLE_PRIVEE=attente docker compose -p vinasign \
        --env-file .env.vinasign -f docker-compose.yml -f docker-compose.theme-telesoin.yml \
        up -d --no-deps --no-build keycloak
    for _ in $(seq 1 60); do
        if docker exec "$CONTENEUR" bash -c 'exec 3<>/dev/tcp/127.0.0.1/9000 && printf "GET /health/ready HTTP/1.0\r\n\r\n" >&3 && grep -q UP <&3' 2>/dev/null; then
            echo "vinasign-keycloak : prêt, thème monté"
            return 0
        fi
        sleep 5
    done
    echo "vinasign-keycloak ne répond pas prêt après 5 minutes." >&2
    exit 69
}

case "$ORDRE" in
    importer) importer ;;
    reinitialiser) reinitialiser "$@" ;;
    monter-le-theme) monter_le_theme ;;
    *) echo "Ordre inconnu : $ORDRE" >&2; exit 64 ;;
esac
