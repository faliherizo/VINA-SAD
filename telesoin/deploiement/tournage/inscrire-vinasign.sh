#!/usr/bin/env bash
# Inscrit Télésoin comme application cliente du VinaSign de la pile de tournage (US-628), par le même geste que sur le
# serveur OVH (deploiement/ovh/vinasign/inscrire-telesoin.sh). Idempotent. Appelé par pile-de-tournage.sh.
#
#   inscrire-vinasign.sh <fichier .env de la pile> <projet Compose>
#
# La clé privée naît ici et ne quitte pas le .env hors dépôt; aucune valeur secrète n'est affichée.
set -euo pipefail
umask 077
ENV_PILE="$1"; PROJET="$2"
BASE="$PROJET-vinasign-base-1"; ICP="$PROJET-vinasign-icp-1"

sql() { docker exec -i "$BASE" psql -qtA -v ON_ERROR_STOP=1 -U vinasign -d vinasign; }
base64url() { base64 | tr '+/' '-_' | tr -d '=\n'; }
inscrite() { echo "SELECT count(*) FROM application_cliente WHERE client_id = '$1';" | sql; }

CLIENT="$(sed -n 's/^TELESOIN_VINASIGN_CLIENT_ID=//p' "$ENV_PILE")"
[ -n "$CLIENT" ] && [ "$(inscrite "$CLIENT")" = 1 ] && { echo "VinaSign : Télésoin déjà inscrit"; exit 0; }

TRAVAIL="$(mktemp -d)"; trap 'rm -rf "$TRAVAIL"' EXIT
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$TRAVAIL/cle.pem" 2>/dev/null
N="$(openssl rsa -in "$TRAVAIL/cle.pem" -noout -modulus | cut -d= -f2 | xxd -r -p | base64url)"
KID="$(printf '{"e":"AQAB","kty":"RSA","n":"%s"}' "$N" | openssl dgst -sha256 -binary | base64url)"
CLIENT="vs-$(openssl rand 16 | base64url)"
ORG="$(uuidgen | tr 'A-Z' 'a-z')"
JWKS="{\"keys\":[{\"kty\":\"RSA\",\"e\":\"AQAB\",\"n\":\"$N\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"$KID\"}]}"
ANCRE="$(docker exec "$ICP" cat /etat/ac/ac.pem | sed -n '/-----BEGIN CERTIFICATE-----/,/-----END CERTIFICATE-----/p' | tr -d '\n')"
[ -n "$ANCRE" ] || { echo "ÉCHEC : certificat de l'autorité d'horodatage illisible" >&2; exit 1; }

sql <<SQL
BEGIN;
INSERT INTO organisation (id, nom, statut, plan, cree_le, modifie_le)
  SELECT '$ORG', 'Télésoin — tournage $(date +%s)', 'active', v.code, now(), now() FROM referentiel_valeur v
  JOIN referentiel_type t ON t.id = v.type_id WHERE t.code = 'plan' AND v.tenant_id IS NULL ORDER BY v.ordre LIMIT 1;
INSERT INTO application_cliente (id, tenant_id, client_id, nom, environnement, jwks, portees, origines_integration)
  SELECT gen_random_uuid(), '$ORG', '$CLIENT', 'Télésoin — soins à domicile', v.code, '$JWKS'::jsonb,
  ARRAY['empreintes-signer','horodatage'], '{}' FROM referentiel_valeur v JOIN referentiel_type t ON t.id = v.type_id
  WHERE t.code = 'environnement-application' AND v.tenant_id IS NULL AND v.actif ORDER BY v.ordre LIMIT 1;
COMMIT;
SQL
sed -i.avant '/^TELESOIN_VINASIGN_/d' "$ENV_PILE" && rm -f "$ENV_PILE.avant"
{
  echo "TELESOIN_VINASIGN_CLIENT_ID=$CLIENT"
  echo "TELESOIN_VINASIGN_KID=$KID"
  echo "TELESOIN_VINASIGN_CLE_PRIVEE=$(tr -d '\n' < "$TRAVAIL/cle.pem")"
  echo "TELESOIN_VINASIGN_ANCRES_HORODATAGE=$ANCRE"
} >> "$ENV_PILE"
echo "VinaSign : Télésoin inscrit"
