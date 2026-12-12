#!/bin/sh
# Essais du client de relevé des horaires, avec leur porte de couverture (ADR-0230).
# Deux portes cumulées : l'agrégé (96 % lignes, 92 % branches, 96 % fonctions, contrôlé par Node), puis chaque
# fichier pris isolément (96 % lignes), lu au rapport lcov — l'agrégé seul cacherait un fichier faible.
# Usage, depuis n'importe où : outils/releve-des-horaires/essayer.sh
set -eu
ici=$(cd "$(dirname "$0")" && pwd)
cd "$ici"
rapport=$(mktemp)
trap 'rm -f "$rapport"' EXIT
node --test --experimental-test-coverage \
  --test-coverage-include='*.mjs' --test-coverage-exclude='*.test.mjs' \
  --test-coverage-lines=96 --test-coverage-branches=92 --test-coverage-functions=96 \
  --test-reporter=spec --test-reporter-destination=stdout \
  --test-reporter=lcov --test-reporter-destination="$rapport" \
  ./*.test.mjs
awk -F'[:,]' '
  /^SF:/ { fichier = $2 }
  /^DA:/ { cle = fichier SUBSEP $2; if (!(cle in vu)) { vu[cle] = 1; lignes[fichier]++ }
           if ($3 > 0 && !(cle in touche)) { touche[cle] = 1; couvertes[fichier]++ } }
  END    { for (f in lignes) {
             taux = 100 * couvertes[f] / lignes[f]
             printf "%-20s %6.2f %% de lignes\n", f, taux
             if (taux < 96) faibles = faibles " " f }
           if (faibles) { print "Sous 96 % de lignes :" faibles; exit 1 } }
' "$rapport"
