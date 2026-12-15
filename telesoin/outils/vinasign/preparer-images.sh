#!/bin/sh
# Images du vrai serveur VinaSign et de son autorité de certification d'essai, pour les essais de contrat de
# l'adaptateur VinaSign de Télésoin (ADR-0093, SignatureVinaSignContratTest).
#
# Construites depuis les sources de VinaSign, sans rien y écrire : les sources sont copiées dans un répertoire
# temporaire, le jar y est produit hors ligne (JDK 21, dépôt Maven local), puis l'image est faite par le Dockerfile de
# VinaSign. L'ICP d'essai (autorité racine, cachet PKCS#12, horodatage RFC 3161) est l'image des bacs à sable de
# VinaSign, ses scripts copiés dedans.
#
#   VINASIGN_RACINE   sources de VinaSign (défaut : ~/project/VinaSign)
#   VINASIGN_ETIQUETTE  étiquette de l'image du serveur (défaut : telesoin). « telesoin-horodatage » sert le contrat de
#                     VinaSign Time (US-653) : à construire depuis la branche « develop » de VinaSign, la première depuis
#                     « correctifs-telesoin », tant que les deux ne sont pas fusionnées.
#   JAVA21_HOME       JDK 21 (défaut : /usr/libexec/java_home -v 21)
set -eu
RACINE="${VINASIGN_RACINE:-$HOME/project/VinaSign}"
JDK="${JAVA21_HOME:-$(/usr/libexec/java_home -v 21 2>/dev/null || true)}"
[ -d "$RACINE/serveur" ] || { echo "Sources de VinaSign introuvables : $RACINE (VINASIGN_RACINE)"; exit 1; }
[ -n "$JDK" ] || { echo "JDK 21 introuvable (JAVA21_HOME)"; exit 1; }
TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL"' EXIT

rsync -a --exclude target "$RACINE/serveur" "$TRAVAIL/"
(cd "$TRAVAIL/serveur" && JAVA_HOME="$JDK" mvn -o -q -DskipTests package)
docker build -q -t "vinasign-serveur:${VINASIGN_ETIQUETTE:-telesoin}" "$TRAVAIL/serveur"

docker image inspect vinasign-bac-a-sable:1 > /dev/null 2>&1 \
  || docker build -q -t vinasign-bac-a-sable:1 "$RACINE/infra/bacs-a-sable/outils"
mkdir -p "$TRAVAIL/icp"
rsync -a --exclude etat --exclude __pycache__ "$RACINE/infra/bacs-a-sable/icp/" "$TRAVAIL/icp/icp/"
printf 'FROM vinasign-bac-a-sable:1\nCOPY icp /icp\n' > "$TRAVAIL/icp/Dockerfile"
docker build -q -t vinasign-icp:telesoin "$TRAVAIL/icp"
echo "Images prêtes : vinasign-serveur:${VINASIGN_ETIQUETTE:-telesoin}, vinasign-icp:telesoin"
