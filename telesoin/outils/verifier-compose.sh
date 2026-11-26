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

echecs=0
while IFS= read -r fichier; do
  dossier="$(dirname "$fichier")"
  if docker compose --env-file "$RACINE/.env.exemple" --project-directory "$dossier" -f "$fichier" \
      --profile '*' config -q; then
    echo "compose valide : ${fichier#"$RACINE"/}"
  else
    echo "compose INVALIDE : ${fichier#"$RACINE"/}" >&2
    echecs=$((echecs + 1))
  fi
done < <(find "$RACINE" -name 'docker-compose*.yml' -not -path '*/node_modules/*' | sort)

exit "$echecs"
