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
# 4. donne aux trois comptes de démonstration un mot de passe tiré ici (~/vhp/keycloak/comptes-de-demonstration.env) ;
# 5. (vague 2) réaligne ce que partialImport ignore, par administrer-royaume-vhp.py : portées de service vhp.plateforme.*
#    réservées par rôle aux comptes de service (B-14), parcours navigateur à second facteur (B-06), attribut
#    vhp_locataire du profil, et rattachement des comptes du tenant de démonstration (~/vhp/keycloak/locataire-demo.env,
#    VHP_LOCATAIRE_DEMO=<identifiant>, écrit après la création du tenant par la console).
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
LOCATAIRE_DEMO="$HOME/vhp/keycloak/locataire-demo.env"
ADMINISTRER="$DEPOT/keycloak/administrer-royaume-vhp.py"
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

adresse_keycloak() { # adresse du conteneur sur son réseau Docker : l'API d'administration n'est jamais jointe par nginx
  docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' "$CONTENEUR" | awk '{print $1}'
}

administrer() { # $1 commande de administrer-royaume-vhp.py (portees, parcours, profil, rattacher)
  local locataire=""
  [ -f "$LOCATAIRE_DEMO" ] && locataire="$(valeur_dans "$LOCATAIRE_DEMO" VHP_LOCATAIRE_DEMO)"
  KC_UTIL="$(valeur_vinasign KEYCLOAK_ADMIN)" KC_MDP="$(valeur_vinasign KEYCLOAK_ADMIN_MDP)" VHP_LOCATAIRE_DEMO="$locataire" \
    python3 "$ADMINISTRER" "http://$(adresse_keycloak):8080" "$FICHIER" "$1"
}

poser_cle_publique() { # $1 clientId (BFF), $2 fichier PEM de la clé publique : authentification « JWT signé »
  # kcadm n'envoie que du JSON, alors que upload-certificate attend un formulaire multipart (V-05) : l'appel part de
  # l'hôte vers l'adresse du conteneur sur son réseau Docker, sans passer par nginx (qui ferme /admin). Keycloak calcule
  # lui-même l'attribut jwt.credential.public.key et son identifiant de clé (kid).
  local id ip; id="$(id_du_client "$1")"; ip="$(adresse_keycloak)"
  KC_UTIL="$(valeur_vinasign KEYCLOAK_ADMIN)" KC_MDP="$(valeur_vinasign KEYCLOAK_ADMIN_MDP)" \
  python3 - "http://$ip:8080" "$ROYAUME" "$id" "$2" <<'PY_CLE' || { echo "Clé publique de $1 refusée." >&2; exit 70; }
import json, os, sys, urllib.parse, urllib.request, uuid
base, royaume, ident, pem = sys.argv[1:]
corps = urllib.parse.urlencode({"grant_type": "password", "client_id": "admin-cli",
                                "username": os.environ["KC_UTIL"], "password": os.environ["KC_MDP"]}).encode()
jeton = json.load(urllib.request.urlopen(f"{base}/realms/master/protocol/openid-connect/token", corps))["access_token"]
limite = uuid.uuid4().hex
contenu = open(pem, "rb").read()
donnees = (f"--{limite}\r\nContent-Disposition: form-data; name=\"keystoreFormat\"\r\n\r\nPublic Key PEM\r\n"
           f"--{limite}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"cle.pem\"\r\n"
           f"Content-Type: application/octet-stream\r\n\r\n").encode() + contenu + f"\r\n--{limite}--\r\n".encode()
requete = urllib.request.Request(
    f"{base}/admin/realms/{royaume}/clients/{ident}/certificates/jwt.credential/upload-certificate", donnees,
    {"Authorization": f"Bearer {jeton}", "Content-Type": f"multipart/form-data; boundary={limite}"})
urllib.request.urlopen(requete).read()
PY_CLE
  echo "Clé publique de $1 posée (JWT signé)"
}

# partialImport ne connaît pas les portées de client : leurs mappeurs se réalignent un par un sur le JSON (même nom,
# configuration remplacée). Une portée absente du royaume est créée telle quelle.
aligner_les_mappeurs_des_portees() {
  local portees; portees="$(kc get client-scopes -r "$ROYAUME")"
  python3 - "$FICHIER" "$portees" <<'PY_PORTEES' | while IFS=$'\t' read -r verbe chemin corps; do
import json, sys
attendu = {s["name"]: s for s in json.load(open(sys.argv[1]))["clientScopes"]}
present = {s["name"]: s for s in json.loads(sys.argv[2])}
for nom, portee in attendu.items():
    if nom not in present:
        print("create", "client-scopes", json.dumps(portee), sep="\t"); continue
    mappeurs = {m["name"]: m for m in present[nom].get("protocolMappers", [])}
    for m in portee.get("protocolMappers", []):
        if m["name"] in mappeurs and mappeurs[m["name"]].get("config") != m["config"]:
            corps = dict(mappeurs[m["name"]], config=m["config"])
            print("update", f"client-scopes/{present[nom]['id']}/protocol-mappers/models/{corps['id']}", json.dumps(corps), sep="\t")
PY_PORTEES
    printf '%s' "$corps" | kc "$verbe" "$chemin" -r "$ROYAUME" -f - >/dev/null
    echo "Portée réalignée : $chemin"
  done
}

se_connecter
sauvegarder

if kc get "realms/$ROYAUME" --fields realm >/dev/null 2>&1; then
  # Portées d'abord : un client importé ne reçoit que les portées qui existent déjà dans le royaume.
  aligner_les_mappeurs_des_portees
  python3 -c 'import json,sys; r=json.load(open(sys.argv[1])); print(json.dumps({"ifResourceExists":"OVERWRITE","clients":r["clients"],"clientScopes":r["clientScopes"]}))' \
    "$FICHIER" | kc create partialImport -r "$ROYAUME" -f - >/dev/null
  echo "Royaume $ROYAUME : clients mis à jour (comptes et facteurs conservés)"
else
  kc create realms -f - < "$FICHIER" >/dev/null
  echo "Royaume $ROYAUME : créé"
fi

# partialImport recrée les clients, et leurs comptes de service avec eux : les rôles de portée se reposent à chaque passage.
administrer portees
administrer parcours
administrer profil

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
administrer rattacher
echo "Royaume $ROYAUME prêt : secrets posés, comptes de démonstration dans $COMPTES (0600)."
