#!/bin/sh
# ---------------------------------------------------------------------------
# Prépare le coffre des témoins du journal (Devis 16.14, ADR-0115), sur le même stockage objet que les sauvegardes
# (ADR-0107) mais dans un seau et sous un compte distincts :
#
#  1. seau créé AVEC verrou d'objet, rétention par défaut en mode CONFORMITÉ de TELESOIN_ANCRAGE_VERROU_JOURS jours
#     (400 par défaut : au moins les douze mois de conservation du journal, Devis 16.14);
#  2. compte des témoins, celui que l'API connaît : déposer, relire, lister les versions, lire le verrou — rien
#     d'autre. Ni suppression (pas même un marqueur), ni changement de rétention, de verrou ou de politique.
#
# Idempotent. Variables : TELESOIN_COFFRE_ADRESSE, TELESOIN_COFFRE_RACINE_CLE/SECRET, TELESOIN_ANCRAGE_SEAU,
# TELESOIN_ANCRAGE_VERROU_JOURS, TELESOIN_ANCRAGE_CLE/SECRET. SSL_CERT_FILE : l'autorité du certificat du coffre.
# ---------------------------------------------------------------------------
set -eu

: "${TELESOIN_COFFRE_ADRESSE:?adresse du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_CLE:?clé du compte racine du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_SECRET:?secret du compte racine du coffre requis}"
: "${TELESOIN_ANCRAGE_SEAU:?nom du seau des témoins requis}"
: "${TELESOIN_ANCRAGE_CLE:?clé du compte des témoins requise}"
: "${TELESOIN_ANCRAGE_SECRET:?secret du compte des témoins requis}"
jours="${TELESOIN_ANCRAGE_VERROU_JOURS:-400}"
if [ "$jours" -lt 366 ]; then
    echo "Verrou de $jours jours refusé : le journal se conserve au moins douze mois (Devis 16.14)." >&2
    exit 64
fi

hote="${TELESOIN_COFFRE_ADRESSE#*://}"
schema="${TELESOIN_COFFRE_ADRESSE%%://*}"
export MC_HOST_coffre="$schema://$TELESOIN_COFFRE_RACINE_CLE:$TELESOIN_COFFRE_RACINE_SECRET@$hote"
seau="coffre/$TELESOIN_ANCRAGE_SEAU"

timeout "${TELESOIN_COFFRE_ATTENTE_SECONDES:-180}" mc ready coffre >/dev/null

mc mb --with-lock --ignore-existing "$seau"
if ! mc retention info --default --json "$seau" | jq -e '.enabled == "Enabled"' >/dev/null; then
    echo "Le seau $TELESOIN_ANCRAGE_SEAU existe sans verrou d'objet : il ne peut pas tenir les témoins." >&2
    exit 65
fi
mc retention set --default COMPLIANCE "${jours}d" "$seau"

politique="$(mktemp)"
trap 'rm -f "$politique"' EXIT
cat > "$politique" <<JSON
{
  "Version": "2012-10-17",
  "Statement": [
    {"Effect": "Allow",
     "Action": ["s3:GetBucketLocation", "s3:ListBucket", "s3:ListBucketVersions", "s3:GetBucketObjectLockConfiguration"],
     "Resource": ["arn:aws:s3:::$TELESOIN_ANCRAGE_SEAU"]},
    {"Effect": "Allow", "Action": ["s3:GetObject", "s3:GetObjectVersion", "s3:PutObject"],
     "Resource": ["arn:aws:s3:::$TELESOIN_ANCRAGE_SEAU/*"]},
    {"Effect": "Deny",
     "Action": ["s3:DeleteObject", "s3:DeleteObjectVersion", "s3:BypassGovernanceRetention", "s3:PutObjectRetention",
                "s3:PutObjectLegalHold", "s3:PutBucketObjectLockConfiguration", "s3:PutBucketVersioning",
                "s3:DeleteBucket", "s3:PutLifecycleConfiguration", "s3:PutBucketPolicy"],
     "Resource": ["arn:aws:s3:::$TELESOIN_ANCRAGE_SEAU", "arn:aws:s3:::$TELESOIN_ANCRAGE_SEAU/*"]}
  ]
}
JSON
mc admin user add coffre "$TELESOIN_ANCRAGE_CLE" "$TELESOIN_ANCRAGE_SECRET" >/dev/null
mc admin policy create coffre telesoin-temoins "$politique" >/dev/null
mc admin policy attach coffre telesoin-temoins --user "$TELESOIN_ANCRAGE_CLE" >/dev/null

mc retention info --default "$seau"
echo "Coffre des témoins prêt : $TELESOIN_ANCRAGE_SEAU, verrou COMPLIANCE $jours j, compte des témoins distinct."
