#!/usr/bin/env bash
# Valide chaque fichier docker-compose*.yml du dépôt par « docker compose config », tous profils compris.
#
#   outils/verifier-compose.sh
#
# Pourquoi : une clé de premier niveau mal placée (des services rangés sous « secrets: ») ne se voit ni en
# relecture ni au démarrage d'un seul profil; Compose refuse alors le fichier entier, pour tout le monde.
#
# Les variables viennent de .env.exemple, comme sur un poste neuf. Celles que le relais exige sans valeur par
# défaut (« :? ») reçoivent une valeur d'essai : on valide la forme du fichier, pas un secret réel.
set -euo pipefail

RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export TELESOIN_RELAIS_SECRET="${TELESOIN_RELAIS_SECRET:-secret-de-validation}"
export TELESOIN_RELAIS_DOMAINE="${TELESOIN_RELAIS_DOMAINE:-relais.exemple.invalid}"
export TELESOIN_MEDIA_IP="${TELESOIN_MEDIA_IP:-192.0.2.1}"
# Secrets que la surcharge du serveur OVH exige (ADR-0161).
export TELESOIN_CLES_OPENBAO_ROLE_ID="${TELESOIN_CLES_OPENBAO_ROLE_ID:-role-de-validation}"
export TELESOIN_CLES_OPENBAO_SECRET_ID="${TELESOIN_CLES_OPENBAO_SECRET_ID:-secret-de-validation}"
export TELESOIN_DOCUMENTS_S3_CLE="${TELESOIN_DOCUMENTS_S3_CLE:-cle-de-validation}"
export TELESOIN_DOCUMENTS_S3_SECRET="${TELESOIN_DOCUMENTS_S3_SECRET:-secret-de-validation}"
export TELESOIN_DOCUMENTS_RACINE_CLE="${TELESOIN_DOCUMENTS_RACINE_CLE:-racine-de-validation}"
export TELESOIN_DOCUMENTS_RACINE_SECRET="${TELESOIN_DOCUMENTS_RACINE_SECRET:-secret-de-validation}"
# Base de l'index patient de démonstration (docker-compose.index-patient.yml).
export TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE="${TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE:-secret-de-validation}"
# Jeton de contrôle du banc de notifications de démonstration (docker-compose.poussee.yml).
export TELESOIN_POUSSEE_BANC_JETON="${TELESOIN_POUSSEE_BANC_JETON:-jeton-de-validation}"
# Compte du banc d'objets connectés de démonstration (docker-compose.banc-objets.yml).
export TELESOIN_BANC_OBJETS_IDENTIFIANT="${TELESOIN_BANC_OBJETS_IDENTIFIANT:-compte-de-validation}"
export TELESOIN_BANC_OBJETS_MOT_DE_PASSE="${TELESOIN_BANC_OBJETS_MOT_DE_PASSE:-secret-de-validation}"
# Images promues que la surcharge de livraison exige (.env.livraison, ADR-0162) : empreinte de validation.
EMPREINTE_DE_VALIDATION="sha256:$(printf '0%.0s' {1..64})"
for image in API UI BASE OUTILLAGE; do
  nom="TELESOIN_IMAGE_${image}"
  export "$nom=${!nom:-registre.invalid/telesoin-validation@$EMPREINTE_DE_VALIDATION}"
done

echecs=0
while IFS= read -r fichier; do
  dossier="$(dirname "$fichier")"
  fichiers=(-f "$fichier")
  # Une surcharge de déploiement (deploiement/<hôte>/docker-compose.*.yml) ne vaut qu'avec le fichier du dépôt,
  # dont le dossier reste celui du projet : elle se valide ainsi, telle que le serveur l'emploie.
  # Une surcharge à la racine se déclare par la ligne « # surcharge de : docker-compose.yml » (banc HL7, par exemple) :
  # le nom seul ne la distingue pas d'une composition autonome comme docker-compose.relais.yml.
  # Une surcharge d'une composition d'un autre projet (« # surcharge externe de : … », le Keycloak de VinaSign par
  # exemple) se valide sur une base minimale : chacun de ses services y reçoit une image d'essai. On en vérifie la
  # forme; la composition de l'autre projet se valide dans son propre dépôt.
  if grep -q '^# surcharge externe de : ' "$fichier"; then
    base="$(mktemp)"
    trap 'rm -f "$base"' EXIT
    awk '/^services:/ { dans = 1; print "services:"; next } /^[^ #]/ { dans = 0 }
         dans && /^  [A-Za-z0-9_.-]+:[[:space:]]*$/ { print $0; print "    image: registre.invalid/base-externe@'"$EMPREINTE_DE_VALIDATION"'" }' \
        "$fichier" > "$base"
    fichiers=(-f "$base" -f "$fichier")
  elif [[ "$fichier" == "$RACINE"/deploiement/*/docker-compose.*.yml ]] \
      || grep -qx '# surcharge de : docker-compose.yml' "$fichier"; then
    dossier="$RACINE"
    fichiers=(-f "$RACINE/docker-compose.yml" -f "$fichier")
  fi
  if docker compose --env-file "$RACINE/.env.exemple" --project-directory "$dossier" "${fichiers[@]}" \
      --profile '*' config -q; then
    echo "compose valide : ${fichier#"$RACINE"/}"
  else
    echo "compose INVALIDE : ${fichier#"$RACINE"/}" >&2
    echecs=$((echecs + 1))
  fi
done < <(find "$RACINE" -name 'docker-compose*.yml' -not -path '*/node_modules/*' | sort)

exit "$echecs"
