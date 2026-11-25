#!/bin/sh
# ---------------------------------------------------------------------------
# Prépare le coffre des sauvegardes (ADR-0107) sur un stockage objet S3 qui offre le verrou d'objet :
#
#  1. seau créé AVEC verrou d'objet (donc versionné) — le verrou ne s'ajoute pas après coup;
#  2. rétention par défaut en mode CONFORMITÉ (COMPLIANCE) de TELESOIN_COFFRE_VERROU_JOURS jours : chaque
#     version déposée est indestructible et inaltérable jusqu'à son échéance, y compris par le compte racine
#     du coffre — c'est ce qui distingue ce mode du mode « gouvernance », qu'un administrateur peut lever;
#  3. compte de sauvegarde distinct, limité à lire, déposer et lister : celui que la base connaît. Le
#     compte racine ne quitte pas l'outillage (Devis 17.4 « isolées »; 08 §8.3 « comptes séparés »).
#
# Idempotent : relancé, il ne recrée rien et réapplique la rétention et la politique.
# Variables : TELESOIN_COFFRE_ADRESSE (https://hote:port), TELESOIN_COFFRE_RACINE_CLE/SECRET,
# TELESOIN_COFFRE_SEAU, TELESOIN_COFFRE_VERROU_JOURS, TELESOIN_COFFRE_SAUVEGARDE_CLE/SECRET.
# SSL_CERT_FILE désigne l'autorité qui a signé le certificat du coffre.
# ---------------------------------------------------------------------------
set -eu

: "${TELESOIN_COFFRE_ADRESSE:?adresse du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_CLE:?clé du compte racine du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_SECRET:?secret du compte racine du coffre requis}"
: "${TELESOIN_COFFRE_SEAU:?nom du seau requis}"
: "${TELESOIN_COFFRE_VERROU_JOURS:?durée du verrou (jours) requise}"
: "${TELESOIN_COFFRE_SAUVEGARDE_CLE:?clé du compte de sauvegarde requise}"
: "${TELESOIN_COFFRE_SAUVEGARDE_SECRET:?secret du compte de sauvegarde requis}"

hote="${TELESOIN_COFFRE_ADRESSE#*://}"
schema="${TELESOIN_COFFRE_ADRESSE%%://*}"
export MC_HOST_coffre="$schema://$TELESOIN_COFFRE_RACINE_CLE:$TELESOIN_COFFRE_RACINE_SECRET@$hote"
seau="coffre/$TELESOIN_COFFRE_SEAU"

# Le coffre démarre en même temps que ce script : on l'attend, sans attendre indéfiniment.
timeout "${TELESOIN_COFFRE_ATTENTE_SECONDES:-180}" mc ready coffre >/dev/null

mc mb --with-lock --ignore-existing "$seau"
if ! mc retention info --default --json "$seau" | jq -e '.enabled == "Enabled"' >/dev/null; then
    echo "Le seau $TELESOIN_COFFRE_SEAU existe sans verrou d'objet : il ne peut pas servir de coffre." >&2
    exit 65
fi
mc retention set --default COMPLIANCE "${TELESOIN_COFFRE_VERROU_JOURS}d" "$seau"

politique="$(mktemp)"
trap 'rm -f "$politique"' EXIT
cat > "$politique" <<JSON
{
  "Version": "2012-10-17",
  "Statement": [
    {"Effect": "Allow", "Action": ["s3:GetBucketLocation", "s3:ListBucket"],
     "Resource": ["arn:aws:s3:::$TELESOIN_COFFRE_SEAU"]},
    {"Effect": "Allow", "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
     "Resource": ["arn:aws:s3:::$TELESOIN_COFFRE_SEAU/*"]},
    {"Effect": "Deny",
     "Action": ["s3:DeleteObjectVersion", "s3:BypassGovernanceRetention", "s3:PutObjectRetention",
                "s3:PutBucketObjectLockConfiguration", "s3:PutBucketVersioning", "s3:DeleteBucket",
                "s3:PutLifecycleConfiguration", "s3:PutBucketPolicy"],
     "Resource": ["arn:aws:s3:::$TELESOIN_COFFRE_SEAU", "arn:aws:s3:::$TELESOIN_COFFRE_SEAU/*"]}
  ]
}
JSON
mc admin user add coffre "$TELESOIN_COFFRE_SAUVEGARDE_CLE" "$TELESOIN_COFFRE_SAUVEGARDE_SECRET" >/dev/null
mc admin policy create coffre telesoin-sauvegarde "$politique" >/dev/null
mc admin policy attach coffre telesoin-sauvegarde --user "$TELESOIN_COFFRE_SAUVEGARDE_CLE" >/dev/null

mc retention info --default "$seau"
echo "Coffre prêt : $TELESOIN_COFFRE_SEAU, verrou COMPLIANCE ${TELESOIN_COFFRE_VERROU_JOURS} j, compte de sauvegarde distinct."
