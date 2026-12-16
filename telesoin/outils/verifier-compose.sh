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
# Banc SFTP I-CLSC de la démonstration OVH (US-651, L2).
export TELESOIN_DEPOT_ICLSC_MOT_DE_PASSE="${TELESOIN_DEPOT_ICLSC_MOT_DE_PASSE:-secret-de-validation}"
export TELESOIN_DEPOT_ICLSC_JETON="${TELESOIN_DEPOT_ICLSC_JETON:-jeton-de-validation}"
# Base de l'index patient de démonstration (docker-compose.index-patient.yml).
export TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE="${TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE:-secret-de-validation}"
# Jeton de contrôle du banc de notifications de démonstration (docker-compose.poussee.yml).
export TELESOIN_POUSSEE_BANC_JETON="${TELESOIN_POUSSEE_BANC_JETON:-jeton-de-validation}"
# Compte du banc d'objets connectés de démonstration (docker-compose.banc-objets.yml).
export TELESOIN_BANC_OBJETS_IDENTIFIANT="${TELESOIN_BANC_OBJETS_IDENTIFIANT:-compte-de-validation}"
export TELESOIN_BANC_OBJETS_MOT_DE_PASSE="${TELESOIN_BANC_OBJETS_MOT_DE_PASSE:-secret-de-validation}"
# Systèmes simulés et VinaSign de la pile de tournage (deploiement/tournage/, US-628).
export TELESOIN_INDEX_PATIENT_JETON="${TELESOIN_INDEX_PATIENT_JETON:-jeton-de-validation}"
export TELESOIN_TOURNAGE_VINASIGN_BD="${TELESOIN_TOURNAGE_VINASIGN_BD:-secret-de-validation}"
export TELESOIN_TOURNAGE_VINASIGN_BD_APPLICATIVE="${TELESOIN_TOURNAGE_VINASIGN_BD_APPLICATIVE:-secret-de-validation}"
export TELESOIN_TOURNAGE_VINASIGN_CLE_CHIFFREMENT="${TELESOIN_TOURNAGE_VINASIGN_CLE_CHIFFREMENT:-cle-de-validation}"
export TELESOIN_TOURNAGE_VINASIGN_CLE_CODES="${TELESOIN_TOURNAGE_VINASIGN_CLE_CODES:-cle-de-validation}"
# Images promues que la surcharge de livraison exige (.env.livraison, ADR-0162) : empreinte de validation.
EMPREINTE_DE_VALIDATION="sha256:$(printf '0%.0s' {1..64})"
for image in API UI BASE OUTILLAGE; do
  nom="TELESOIN_IMAGE_${image}"
  export "$nom=${!nom:-registre.invalid/telesoin-validation@$EMPREINTE_DE_VALIDATION}"
done

# Les secrets d'un projet à part sont des fichiers (env_file) sous une racine ${X_SECRETS} : Compose exige qu'ils
# existent. Chaque racine pointe ici vers un dossier temporaire garni de fichiers vides aux noms attendus.
SECRETS_D_ESSAI="$(mktemp -d)"
trap 'rm -rf "$SECRETS_D_ESSAI" "${base:-}"' EXIT
preparer_les_secrets_d_essai() {
  local variable nom
  while read -r variable nom; do
    mkdir -p "$SECRETS_D_ESSAI/$variable"
    : > "$SECRETS_D_ESSAI/$variable/$nom"
    export "$variable=$SECRETS_D_ESSAI/$variable"
  done < <(cat "$1"/docker-compose*.yml \
      | sed -nE 's#.*\$\{([A-Z0-9_]+_SECRETS)[^}]*\}/([A-Za-z0-9._-]+).*#\1 \2#p' | sort -u)
}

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
  # Un projet compose à part (VHP sur OVH) range ses propres valeurs d'essai dans un .env.exemple voisin; ses
  # fichiers qui s'ajoutent à d'autres par -f le déclarent (« # empilée sur : a.yml b.yml », chemins relatifs au
  # fichier) et se valident avec eux, dans le dossier du premier, comme sur l'hôte.
  environnements=(--env-file "$RACINE/.env.exemple")
  propre="$dossier/.env.exemple"
  if [[ "$dossier" != "$RACINE" && -f "$propre" ]]; then
    environnements+=(--env-file "$propre")
    preparer_les_secrets_d_essai "$dossier"
  fi
  empilement="$(sed -n 's/^# empilée sur : //p' "$fichier" | head -1)"
  if [[ -n "$empilement" ]]; then
    fichiers=()
    for base in $empilement; do
      fichiers+=(-f "$dossier/$base")
    done
    fichiers+=(-f "$fichier")
    dossier="$(cd "$(dirname "$dossier/${empilement%% *}")" && pwd)"
  elif [[ -f "$propre" && "$dossier" != "$RACINE" ]]; then
    :
  elif grep -q '^# surcharge externe de : ' "$fichier"; then
    base="$(mktemp)"
    awk '/^services:/ { dans = 1; print "services:"; next } /^[^ #]/ { dans = 0 }
         dans && /^  [A-Za-z0-9_.-]+:[[:space:]]*$/ { print $0; print "    image: registre.invalid/base-externe@'"$EMPREINTE_DE_VALIDATION"'" }' \
        "$fichier" > "$base"
    fichiers=(-f "$base" -f "$fichier")
  elif [[ "$fichier" == "$RACINE"/deploiement/*/docker-compose.*.yml ]] \
      || grep -qx '# surcharge de : docker-compose.yml' "$fichier"; then
    dossier="$RACINE"
    fichiers=(-f "$RACINE/docker-compose.yml" -f "$fichier")
  fi
  if docker compose "${environnements[@]}" --project-directory "$dossier" "${fichiers[@]}" \
      --profile '*' config -q; then
    echo "compose valide : ${fichier#"$RACINE"/}"
  else
    echo "compose INVALIDE : ${fichier#"$RACINE"/}" >&2
    echecs=$((echecs + 1))
  fi
done < <(find "$RACINE" -name 'docker-compose*.yml' -not -path '*/node_modules/*' | sort)

exit "$echecs"
