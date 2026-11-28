#!/bin/sh
# ---------------------------------------------------------------------------
# Prépare l'entrepôt des documents (ADR-0061, ADR-0161) sur un stockage objet S3 compatible (MinIO, service
# « documents » du profil « auto-heberge ») — à ne pas confondre avec le « coffre » des sauvegardes (ADR-0107) :
#
#  1. seau dédié créé SANS versions ni verrou d'objet : un effacement y est définitif. C'est ce qu'exige la
#     destruction de fin de contrat (Devis 22.4) — un seau versionné garderait les versions antérieures; l'API
#     refuse d'ailleurs de démarrer sur un seau versionné;
#  2. compte d'accès de l'API distinct du compte racine, limité à ce seau : lire, déposer, effacer, lister, lire
#     l'état des versions. Il ne peut ni versionner le seau, ni le supprimer, ni en changer la politique.
#
# Idempotent : relancé, il ne recrée rien et réapplique la politique.
# Variables : TELESOIN_DOCUMENTS_ADRESSE (https://hote:port), TELESOIN_DOCUMENTS_RACINE_CLE/SECRET,
# TELESOIN_DOCUMENTS_S3_SEAU, TELESOIN_DOCUMENTS_S3_CLE/SECRET. SSL_CERT_FILE désigne l'autorité qui a signé le
# certificat du stockage.
# ---------------------------------------------------------------------------
set -eu

: "${TELESOIN_DOCUMENTS_ADRESSE:?adresse du stockage des documents requise}"
: "${TELESOIN_DOCUMENTS_RACINE_CLE:?cle du compte racine du stockage des documents requise}"
: "${TELESOIN_DOCUMENTS_RACINE_SECRET:?secret du compte racine du stockage des documents requis}"
: "${TELESOIN_DOCUMENTS_S3_SEAU:?nom du seau des documents requis}"
: "${TELESOIN_DOCUMENTS_S3_CLE:?cle du compte d acces de l API requise}"
: "${TELESOIN_DOCUMENTS_S3_SECRET:?secret du compte d acces de l API requis}"

hote="${TELESOIN_DOCUMENTS_ADRESSE#*://}"
schema="${TELESOIN_DOCUMENTS_ADRESSE%%://*}"
export MC_HOST_documents="$schema://$TELESOIN_DOCUMENTS_RACINE_CLE:$TELESOIN_DOCUMENTS_RACINE_SECRET@$hote"
seau="documents/$TELESOIN_DOCUMENTS_S3_SEAU"

# Le stockage démarre en même temps que ce script : on l'attend, sans attendre indéfiniment.
timeout "${TELESOIN_DOCUMENTS_ATTENTE_SECONDES:-180}" mc ready documents >/dev/null

mc mb --ignore-existing "$seau"
etat="$(mc version info --json "$seau" | jq -r '.versioning.status // ""')"
case "$etat" in
    Enabled|Suspended|enabled|suspended)
        echo "Le seau $TELESOIN_DOCUMENTS_S3_SEAU est versionné ($etat) : un effacement n'y serait pas définitif." >&2
        exit 65
        ;;
esac

politique="$(mktemp)"
trap 'rm -f "$politique"' EXIT
cat > "$politique" <<JSON
{
  "Version": "2012-10-17",
  "Statement": [
    {"Effect": "Allow", "Action": ["s3:GetBucketLocation", "s3:ListBucket", "s3:GetBucketVersioning"],
     "Resource": ["arn:aws:s3:::$TELESOIN_DOCUMENTS_S3_SEAU"]},
    {"Effect": "Allow", "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
     "Resource": ["arn:aws:s3:::$TELESOIN_DOCUMENTS_S3_SEAU/*"]},
    {"Effect": "Deny",
     "Action": ["s3:PutBucketVersioning", "s3:PutBucketObjectLockConfiguration", "s3:DeleteBucket",
                "s3:PutBucketPolicy", "s3:PutLifecycleConfiguration", "s3:PutReplicationConfiguration"],
     "Resource": ["arn:aws:s3:::$TELESOIN_DOCUMENTS_S3_SEAU", "arn:aws:s3:::$TELESOIN_DOCUMENTS_S3_SEAU/*"]}
  ]
}
JSON
mc admin user add documents "$TELESOIN_DOCUMENTS_S3_CLE" "$TELESOIN_DOCUMENTS_S3_SECRET" >/dev/null
mc admin policy create documents telesoin-documents "$politique" >/dev/null
# Relancé, l'attachement déjà en place est refusé comme « déjà en vigueur » : on constate l'état plutôt que le code.
mc admin policy attach documents telesoin-documents --user "$TELESOIN_DOCUMENTS_S3_CLE" >/dev/null 2>&1 || true
if ! mc admin user info documents "$TELESOIN_DOCUMENTS_S3_CLE" --json | jq -e '.policyName | contains("telesoin-documents")' >/dev/null; then
    echo "La politique telesoin-documents n'est pas attachée au compte d'accès de l'API." >&2
    exit 65
fi

echo "Entrepôt des documents prêt : seau $TELESOIN_DOCUMENTS_S3_SEAU sans versions, compte d'accès de l'API distinct."
