#!/usr/bin/env bash
# Génère les versions .docx et .pdf de chaque document Markdown du dossier de réponse.
#
#   pandoc    : Markdown -> DOCX et Markdown -> HTML autonome (CSS intégré)
#   Chrome    : HTML -> PDF (aucun moteur LaTeX requis sur le poste)
#
# Usage : docs/reponse-avis/build.sh [fichier.md ...]

set -euo pipefail

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CSS="$DIR/style.css"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
[ -x "$CHROME" ] || { echo "Google Chrome introuvable : $CHROME" >&2; exit 1; }
command -v pandoc >/dev/null || { echo "pandoc introuvable" >&2; exit 1; }

if [ "$#" -gt 0 ]; then
  FILES=("$@")
else
  FILES=("$DIR"/[0-9]*.md)
fi

for md in "${FILES[@]}"; do
  base="$(basename "$md" .md)"
  echo "→ $base"

  pandoc "$md" \
    --from=markdown+pipe_tables+yaml_metadata_block \
    --to=docx \
    --output="$DIR/$base.docx"

  pandoc "$md" \
    --from=markdown+pipe_tables \
    --to=html5 \
    --standalone \
    --metadata title="$base" \
    --css="$CSS" \
    --embed-resources \
    --output="$TMP/$base.html"

  "$CHROME" \
    --headless \
    --disable-gpu \
    --no-sandbox \
    --no-pdf-header-footer \
    --print-to-pdf="$DIR/$base.pdf" \
    "file://$TMP/$base.html" >/dev/null 2>&1

  [ -s "$DIR/$base.pdf" ] || { echo "  échec de la génération du PDF" >&2; exit 1; }
done

echo "Terminé. Documents générés dans $DIR"
