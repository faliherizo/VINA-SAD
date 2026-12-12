#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# VHP sur OVH — royaume « vhp » dans le Keycloak de VinaSign (vague 1 ; US-639, ADR-0241 ; même mécanisme que
# l'ADR-0235 et ../../keycloak/importer-sur-l-hote.sh).
#
#   bash configurer-royaume-vhp.sh <dossier déposé>       # idempotent
#
# 1. sauvegarde TOUS les royaumes (pg_dump de « keycloak » dans vinasign-db), dans ~/sauvegardes/keycloak-vinasign/ ;
# 2. crée le royaume vhp depuis vhp-realm-ovh.json (sans secret, sans mot de passe), ou met à jour ses clients ;
# 3. pose les secrets des comptes de service (tirés par preparer-le-palier-vhp.sh, ~/vhp/secrets) et la clé publique
#    private_key_jwt de chaque BFF ; tire le secret du client vhp-sad-web dans ~/telesoin/.env (TELESOIN_OIDC_DEMO_VHP)
#    et celui de vhp-sad-api (TELESOIN_VHP_CLIENT_SECRET) ;
# 4. donne aux trois comptes de démonstration un mot de passe tiré ici (~/vhp/keycloak/comptes-de-demonstration.env).
#
# Toute écriture vise le royaume « vhp » : le script refuse master, vinasign et telesoin-*. Aucun secret n'est affiché
# ni passé en argument : ils entrent dans le conteneur par son environnement (docker exec -e).
# ---------------------------------------------------------------------------
set -euo pipefail

DEPOT="${1:?dossier déposé (contient keycloak/vhp-realm-ovh.json)}"
ROYAUME=vhp
FICHIER="$DEPOT/keycloak/vhp-realm-ovh.json"
VINASIGN="${VINASIGN_DEPLOIEMENT:-$HOME/projets/VinaSign/deploy/ovh}"
SECRETS="${VHP_SECRETS:-$HOME/vhp/secrets}"
COMPTES="$HOME/vhp/keycloak/comptes-de-demonstration.env"
CONTENEUR=vinasign-keycloak
BASE=vinasign-db
CONFIG=/tmp/kcadm-vhp.config

umask 077
mkdir -p "$(dirname "$COMPTES")"

valeur_vinasign() { grep -E "^$1=" "$VINASIGN/.env.vinasign" | head -1 | cut -d= -f2-; }
kc() { docker exec -i "$CONTENEUR" /opt/keycloak/bin/kcadm.sh "$@" --config "$CONFIG"; }
aleatoire() { openssl rand -base64 64 | tr -dc 'A-Za-z0-9' | head -c "$1"; }
secret_dans() { touch "$1"; chmod 600 "$1"; grep -qE "^$2=" "$1" || printf '%s=%s\n' "$2" "$(aleatoire 48)" >> "$1"; }
valeur_dans() { grep -E "^$2=" "$1" | head -1 | cut -d= -f2-; }

[ "$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["realm"])' "$FICHIER")" = "$ROYAUME" ] \
  || { echo "Refus : $FICHIER ne décrit pas le royaume $ROYAUME." >&2; exit 65; }

se_connecter() {
  KC_UTIL="$(valeur_vinasign KEYCLOAK_ADMIN)"; KC_MDP="$(valeur_vinasign KEYCLOAK_ADMIN_MDP)"; export KC_UTIL KC_MDP
  docker exec -e KC_UTIL -e KC_MDP "$CONTENEUR" sh -c '/opt/keycloak/bin/kcadm.sh config credentials \
    --config '"$CONFIG"' --server http://localhost:8080 --realm master --user "$KC_UTIL" --password "$KC_MDP"' >/dev/null
  unset KC_MDP
}

sauvegarder() {
  local dossier; dossier="$HOME/sauvegardes/keycloak-vinasign/$(date -u +%Y%m%dT%H%M%SZ)-avant-vhp"
  mkdir -p "$dossier"; chmod 700 "$HOME/sauvegardes/keycloak-vinasign" "$dossier"
  docker exec "$BASE" sh -c 'pg_dump -U "$POSTGRES_USER" -d keycloak -Fc' > "$dossier/keycloak.dump"
  [ -s "$dossier/keycloak.dump" ] || { echo "Sauvegarde vide : rien n'est importé." >&2; exit 74; }
  echo "Sauvegarde : $dossier"
}

id_du_client() {
  kc get clients -r "$ROYAUME" -q "clientId=$1" --fields id | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["id"])'
}

poser_secret() { # $1 clientId, $2 valeur (lue d'un fichier, jamais affichée)
  local id; id="$(id_du_client "$1")"; SECRET_CLIENT="$2"; export SECRET_CLIENT
  docker exec -e SECRET_CLIENT "$CONTENEUR" sh -c '/opt/keycloak/bin/kcadm.sh update "clients/'"$id"'" -r '"$ROYAUME"' \
    --config '"$CONFIG"' -s "secret=$SECRET_CLIENT"' >/dev/null
  unset SECRET_CLIENT
}

poser_cle_publique() { # $1 clientId (BFF), $2 fichier PEM de la clé publique : authentification « JWT signé »
  local id; id="$(id_du_client "$1")"
  docker cp "$2" "$CONTENEUR:/tmp/$1.pem"
  kc create "clients/$id/certificates/jwt.credential/upload-certificate" -r "$ROYAUME" \
    -s keystoreFormat="Public Key PEM" -f "/tmp/$1.pem" >/dev/null 2>&1 \
    || { echo "Clé publique de $1 refusée : la poser à la console d'administration (Credentials → Signed JWT)." >&2; }
  docker exec "$CONTENEUR" rm -f "/tmp/$1.pem"
}

se_connecter
sauvegarder

if kc get "realms/$ROYAUME" --fields realm >/dev/null 2>&1; then
  python3 -c 'import json,sys; r=json.load(open(sys.argv[1])); print(json.dumps({"ifResourceExists":"OVERWRITE","clients":r["clients"],"clientScopes":r["clientScopes"]}))' \
    "$FICHIER" | kc create partialImport -r "$ROYAUME" -f - >/dev/null
  echo "Royaume $ROYAUME : clients et portées mis à jour (comptes et facteurs conservés)"
else
  kc create realms -f - < "$FICHIER" >/dev/null
  echo "Royaume $ROYAUME : créé"
fi

for svc in absences audit document notification integration patient; do
  poser_secret "vhp-${svc}-api" "$(cat "$SECRETS/${svc}-api/vhp.plateforme.client.jeton.secret")"
done
poser_secret vhp-portail-bff "$(cat "$SECRETS/portail-bff/vhp.plateforme.client.jeton.secret")"
poser_cle_publique portail-bff "$HOME/vhp/portail-bff-cle-publique.pem"
poser_cle_publique console-bff "$HOME/vhp/console-bff-cle-publique.pem"

secret_dans "$HOME/telesoin/.env" TELESOIN_OIDC_DEMO_VHP
secret_dans "$HOME/telesoin/.env" TELESOIN_VHP_CLIENT_SECRET
poser_secret vhp-sad-web "$(valeur_dans "$HOME/telesoin/.env" TELESOIN_OIDC_DEMO_VHP)"
poser_secret vhp-sad-api "$(valeur_dans "$HOME/telesoin/.env" TELESOIN_VHP_CLIENT_SECRET)"

touch "$COMPTES"; chmod 600 "$COMPTES"
grep -qE '^VHP_DEMO_MOT_DE_PASSE=' "$COMPTES" || printf 'VHP_DEMO_MOT_DE_PASSE=Vh-%s-2026\n' "$(aleatoire 16)" >> "$COMPTES"
MDP="$(valeur_dans "$COMPTES" VHP_DEMO_MOT_DE_PASSE)"; export MDP
for compte in superadmin admin-tenant utilisateur; do
  docker exec -e MDP "$CONTENEUR" sh -c '/opt/keycloak/bin/kcadm.sh set-password -r '"$ROYAUME"' --config '"$CONFIG"' \
    --username '"$compte"' --new-password "$MDP"' >/dev/null
done
unset MDP
echo "Royaume $ROYAUME prêt : secrets posés, comptes de démonstration dans $COMPTES (0600)."
