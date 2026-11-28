#!/bin/sh
# Porte des outils de performance (ADR-0163) : essais unitaires, couverture de chaque fichier ≥ 96 % des lignes,
# et plan d'inventaire identique à ce qu'engendre l'instantané OpenAPI versionné.
#   PYTHON_COUVERTURE : interpréteur où « coverage » est installé (défaut : python3).
set -eu
cd "$(dirname "$0")/.."
PY=${PYTHON_COUVERTURE:-python3}
SEUIL=96
if ! "$PY" -c "import coverage" 2>/dev/null; then
  echo "PERF: « coverage » absent de $PY — pip install coverage, ou PYTHON_COUVERTURE=<python>" >&2
  exit 2
fi
DONNEES=$(mktemp -d)
trap 'rm -rf "$DONNEES"' EXIT
"$PY" -m coverage run --branch --data-file="$DONNEES/c" -m unittest discover -s outils/essais -q
"$PY" -m coverage json --data-file="$DONNEES/c" -o "$DONNEES/c.json" --include='outils/*' --omit='outils/essais/*' -q
# Un seuil par fichier, pas seulement l'agrégé : une moyenne cache le fichier qu'on n'a pas éprouvé.
"$PY" -I - "$DONNEES/c.json" "$SEUIL" <<'PYTHON'
import json, sys
fichiers = json.load(open(sys.argv[1]))["files"]
seuil = float(sys.argv[2])
fautifs = [(f, d["summary"]["percent_covered"]) for f, d in sorted(fichiers.items())
           if d["summary"]["num_statements"] and d["summary"]["percent_covered"] < seuil]
for fichier, taux in fautifs:
    print(f"PERF: {fichier} est à {taux:.1f} % (seuil {seuil:.0f} %)")
total = sum(d["summary"]["covered_lines"] for d in fichiers.values())
lignes = sum(d["summary"]["num_statements"] for d in fichiers.values())
print(f"PERF: couverture {100 * total / lignes:.1f} % sur {len(fichiers)} fichiers")
sys.exit(1 if fautifs else 0)
PYTHON
python3 -I outils/generer-plan-inventaire.py --verifier
echo "PERF: plan d'inventaire à jour"
