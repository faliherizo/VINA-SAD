#!/usr/bin/env bash
# Inscrit Télésoin comme application cliente de VinaSign, sur l'hôte OVH (US-653, ADR-0273). Idempotent.
#
#   ./inscrire-telesoin.sh            inscrit et complète ~/telesoin/.env; rien d'autre ne change
#   puis : recréer l'API (déploiement habituel) pour qu'elle lise les nouvelles valeurs
#
# Même geste que l'exploitation de VinaSign pour une autre application (deploy/ovh/application-clm-iq.sh) : organisation,
# application aux portées « empreintes-signer » et « horodatage », empreinte de la clé, événement au journal d'audit.
# La clé privée naît ici et ne quitte pas ~/telesoin/.env (droits 600); VinaSign ne reçoit que la clé publique.
# Aucune valeur secrète n'est affichée. Nom d'organisation neutre : aucune donnée d'un établissement.
set -euo pipefail
umask 077

ENV_TELESOIN="${ENV_TELESOIN:-$HOME/telesoin/.env}"
SERVEUR="${VINASIGN_SERVEUR:-https://vinasign.vinaitsolution.com}"
ORG_NOM="Télésoin — démonstration SAD"
APP_NOM="Télésoin — soins à domicile"
ACTEUR="exploitation:inscrire-telesoin.sh"

sql() { docker exec -i vinasign-db sh -c 'psql -qtA -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d vinasign'; }
base64url() { base64 | tr '+/' '-_' | tr -d '=\n'; }
lire() { grep -E "^$1=" "$ENV_TELESOIN" | tail -1 | cut -d= -f2- || true; }

[ -w "$ENV_TELESOIN" ] || { echo "❌ $ENV_TELESOIN introuvable ou non modifiable" >&2; exit 1; }
TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL"' EXIT

ORG="$(echo "SELECT id FROM organisation WHERE nom = '$ORG_NOM';" | sql)"
CLIENT="$(echo "SELECT a.client_id FROM application_cliente a JOIN organisation o ON o.id = a.tenant_id
  WHERE o.nom = '$ORG_NOM' AND a.nom = '$APP_NOM' AND a.statut = 'active';" | sql)"

if [ -n "$CLIENT" ]; then
  [ "$(lire TELESOIN_VINASIGN_CLIENT_ID)" = "$CLIENT" ] && [ -n "$(lire TELESOIN_VINASIGN_CLE_PRIVEE)" ] \
    || { echo "❌ application déjà inscrite ($CLIENT), mais sa clé n'est pas dans $ENV_TELESOIN : la révoquer d'abord" >&2; exit 1; }
  echo "✓ application déjà inscrite : $CLIENT"
else
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$TRAVAIL/cle.pem" 2>/dev/null
  N="$(openssl rsa -in "$TRAVAIL/cle.pem" -noout -modulus | cut -d= -f2 | xxd -r -p | base64url)"
  # RFC 7638 : membres requis, par ordre alphabétique, sans espace. C'est aussi le « kid ».
  EMPREINTE="$(printf '{"e":"AQAB","kty":"RSA","n":"%s"}' "$N" | openssl dgst -sha256 -binary | base64url)"
  JWKS="{\"keys\":[{\"kty\":\"RSA\",\"e\":\"AQAB\",\"n\":\"$N\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"$EMPREINTE\"}]}"
  CLIENT="vs-$(openssl rand 16 | base64url)"
  {
    echo "BEGIN;"
    if [ -z "$ORG" ]; then
      ORG="$(cat /proc/sys/kernel/random/uuid)"
      echo "INSERT INTO organisation (id, nom, statut, plan, cree_le, modifie_le)
        SELECT '$ORG', '$ORG_NOM', 'active', v.code, now(), now() FROM referentiel_valeur v
        JOIN referentiel_type t ON t.id = v.type_id WHERE t.code = 'plan' AND v.tenant_id IS NULL
        ORDER BY v.ordre LIMIT 1;"
    fi
    echo "INSERT INTO application_cliente (id, tenant_id, client_id, nom, environnement, jwks, portees, origines_integration)
      VALUES (gen_random_uuid(), '$ORG', '$CLIENT', '$APP_NOM', 'production', '$JWKS'::jsonb,
      ARRAY['empreintes-signer','horodatage'], '{}');"
    echo "INSERT INTO empreinte_cle_application (empreinte, client_id) VALUES ('$EMPREINTE', '$CLIENT');"
    echo "INSERT INTO journal_audit (id, tenant_id, acteur, action, cible, survenu_le)
      VALUES (gen_random_uuid(), '$ORG', '$ACTEUR', 'application-enregistree', '$CLIENT', now());"
    echo "COMMIT;"
  } > "$TRAVAIL/inscription.sql"
  # La clé est gardée avant l'inscription : une inscription dont la clé serait perdue ne servirait à personne.
  cp -p "$ENV_TELESOIN" "$ENV_TELESOIN.avant-vinasign-$(date -u +%Y%m%dT%H%M%SZ)"
  sed -i '/^TELESOIN_VINASIGN_\(SERVEUR\|EMETTEUR\|CLIENT_ID\|CLE_PRIVEE\|KID\)=/d' "$ENV_TELESOIN"
  {
    echo "TELESOIN_VINASIGN_SERVEUR=$SERVEUR"
    echo "TELESOIN_VINASIGN_EMETTEUR=$SERVEUR"
    echo "TELESOIN_VINASIGN_CLIENT_ID=$CLIENT"
    echo "TELESOIN_VINASIGN_KID=$EMPREINTE"
    echo "TELESOIN_VINASIGN_CLE_PRIVEE=$(tr -d '\n' < "$TRAVAIL/cle.pem")"
  } >> "$ENV_TELESOIN"
  sql < "$TRAVAIL/inscription.sql"
  echo "✓ application inscrite : $CLIENT"
fi

# Autorités d'horodatage acceptées, certificats publics : VinaSign Time, puis le relais de la démonstration (VS-ADR-018).
ANCRES="$( { docker exec vinasign-confiance cat /etat/ac.pem; docker exec vinasign-icp cat /etat/ac/ac.pem; } \
  | sed -n '/-----BEGIN CERTIFICATE-----/,/-----END CERTIFICATE-----/p' | tr -d '\n')"
[ "$(grep -o 'BEGIN CERTIFICATE' <<< "$ANCRES" | wc -l)" -ge 2 ] || { echo "❌ certificats d'autorité illisibles" >&2; exit 1; }
sed -i '/^TELESOIN_VINASIGN_ANCRES_HORODATAGE=/d' "$ENV_TELESOIN"
echo "TELESOIN_VINASIGN_ANCRES_HORODATAGE=$ANCRES" >> "$ENV_TELESOIN"
echo "✓ autorités d'horodatage inscrites dans $ENV_TELESOIN. Recréer l'API pour les activer."
