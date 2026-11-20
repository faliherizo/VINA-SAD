#!/usr/bin/env bash
# Produit la nomenclature logicielle CycloneDX (SBOM) de l'API, de l'interface et du mobile
# dans un seul dossier de livrables (Devis 13.11, 16.3 — ADR-0046).
#
#   outils/produire-sbom.sh             hors ligne : générateur de repli, depuis les verrous
#   outils/produire-sbom.sh --reseau    outils de référence CycloneDX (+ images si Trivy est là)
#   outils/produire-sbom.sh --sortie <dossier>
#
# La nomenclature jointe à une version livrée est celle du mode --reseau, produite par la CI
# (.github/workflows/securite-chaine-de-livraison.yml). Le mode hors ligne sert au poste de
# l'équipe et à vérifier l'inventaire sans réseau; il ne porte ni graphe ni licences Maven.
set -euo pipefail

RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="hors-ligne"
SORTIE="$RACINE/livrables/sbom"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --reseau) MODE="reseau"; shift ;;
    --sortie) SORTIE="$2"; shift 2 ;;
    *) echo "Option inconnue : $1" >&2; exit 2 ;;
  esac
done

VERSION="$(git -C "$RACINE" describe --tags --always --dirty 2>/dev/null || echo local)"
GENERATEUR="$RACINE/outils/sbom/nomenclature-hors-ligne.mjs"
TEMPORAIRE="$(mktemp -d)"
trap 'rm -rf "$TEMPORAIRE"' EXIT
mkdir -p "$SORTIE"

api_hors_ligne() {
  # Liste des dépendances résolues, sans réseau ni construction; les essais sont exclus par
  # le générateur (portées compile et runtime seulement).
  mvn -o -q -B -f "$RACINE/telesoin-api/pom.xml" dependency:list \
      -DoutputFile="$TEMPORAIRE/maven.txt" -DappendOutput=true -DincludeScope=runtime
  node "$GENERATEUR" maven "$TEMPORAIRE/maven.txt" telesoin-api "$VERSION" "$SORTIE/telesoin-api.cdx.json"
}

api_reseau() {
  mvn -B -q -f "$RACINE/telesoin-api/pom.xml" -P sbom -DskipTests package
  cp "$RACINE/telesoin-api/target/telesoin-api.cdx.json" "$RACINE/telesoin-api/target/telesoin-api.cdx.xml" "$SORTIE/"
}

npm_hors_ligne() {
  local application="$1"
  node "$GENERATEUR" npm "$RACINE/$application/package-lock.json" "$application" "$VERSION" "$SORTIE/$application.cdx.json"
}

npm_reseau() {
  # Le script « sbom » de chaque package.json fixe la version de @cyclonedx/cyclonedx-npm; il lit
  # node_modules, d'où l'installation exacte du verrou au préalable.
  local application="$1"
  (cd "$RACINE/$application" && npm ci --no-audit --no-fund --ignore-scripts && npm run -s sbom)
  cp "$RACINE/$application/$application.cdx.json" "$SORTIE/"
}

images_reseau() {
  if ! command -v trivy >/dev/null; then
    echo "Trivy absent : nomenclature des images non produite." >&2
    return 0
  fi
  local image
  for image in ${TELESOIN_IMAGES:-telesoin-api:local telesoin-ui:local}; do
    trivy image --quiet --format cyclonedx --output "$SORTIE/image-${image//[:\/]/_}.cdx.json" "$image"
  done
}

if [[ "$MODE" == "reseau" ]]; then
  api_reseau
  npm_reseau telesoin-ui
  npm_reseau telesoin-mobile
  images_reseau
else
  api_hors_ligne
  npm_hors_ligne telesoin-ui
  npm_hors_ligne telesoin-mobile
fi

# Les empreintes accompagnent la livraison : le destinataire vérifie que la nomenclature reçue est
# celle qui a été produite.
(cd "$SORTIE" && shasum -a 256 ./*.cdx.* > SHA256SUMS)
echo "Nomenclatures ($MODE, version $VERSION) : $SORTIE"
