#!/bin/sh
# ---------------------------------------------------------------------------
# Certificats d'ESSAI, produits à l'exécution et jamais versionnés (ADR-0107).
#
#   generer-certificats-d-essai.sh <dossier> <nom DNS> [<nom DNS>…]
#
# Produit dans <dossier> une autorité d'essai (ca.crt) et un certificat de serveur ECDSA P-256 valable
# TELESOIN_CERTIFICATS_JOURS jours, 30 par défaut (public.crt, private.key — les noms qu'attendent MinIO et
# le relais TLS), couvrant les noms donnés, « localhost » et 127.0.0.1 — les noms donnés seuls si
# TELESOIN_CERTIFICATS_NOMS_EXACTS=1, pour éprouver la vérification du nom (ADR-0131). La clé de l'autorité est détruite
# aussitôt : elle ne signera rien d'autre. En production, le certificat vient de l'hébergeur ou d'une
# autorité publique (E-13).
# ---------------------------------------------------------------------------
set -eu

if [ "$#" -lt 2 ]; then
    echo "Usage : $0 <dossier> <nom DNS> [<nom DNS>…]" >&2
    exit 64
fi
dossier="$1"
shift
jours="${TELESOIN_CERTIFICATS_JOURS:-30}"

noms="DNS:localhost,IP:127.0.0.1"
if [ "${TELESOIN_CERTIFICATS_NOMS_EXACTS:-0}" = "1" ]; then
    noms=""
fi
for nom in "$@"; do
    noms="${noms:+$noms,}DNS:$nom"
done

mkdir -p "$dossier"
travail="$(mktemp -d)"
trap 'rm -rf "$travail"' EXIT

openssl req -x509 -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days "$jours" \
    -subj "/CN=Autorite d'essai Telesoin" \
    -addext "basicConstraints=critical,CA:TRUE" -addext "keyUsage=critical,keyCertSign,cRLSign" \
    -keyout "$travail/ca.key" -out "$dossier/ca.crt" 2>/dev/null

openssl req -new -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes \
    -subj "/CN=$1" -keyout "$dossier/private.key" -out "$travail/serveur.csr" 2>/dev/null

printf 'basicConstraints=critical,CA:FALSE\nkeyUsage=critical,digitalSignature\nextendedKeyUsage=serverAuth\nsubjectAltName=%s\n' \
    "$noms" > "$travail/extensions.cnf"
openssl x509 -req -in "$travail/serveur.csr" -CA "$dossier/ca.crt" -CAkey "$travail/ca.key" -CAserial "$travail/ca.srl" -CAcreateserial \
    -days "$jours" -sha256 -extfile "$travail/extensions.cnf" -out "$dossier/public.crt" 2>/dev/null

# Lisibles par les comptes non privilégiés des conteneurs qui les montent (MinIO 65532, nginx 101,
# PostgreSQL 70) : clé d'essai éphémère, dans un volume du bac à sable seulement.
chmod 0644 "$dossier/ca.crt" "$dossier/public.crt" "$dossier/private.key"
echo "Certificats d'essai produits dans $dossier pour : $noms"
