#!/usr/bin/env bash
# Porte de sécurité de la chaîne de livraison (Devis 13.11, 16.3, 16.4; PT-F01, PT-F02; ADR-0106).
#
# Enchaîne, sur le poste comme en CI, les analyses que la politique de gestion des vulnérabilités
# exige, puis confronte leurs résultats au registre des exceptions versionné :
#   trivy             Trivy, dépendances déclarées du dépôt (Maven, npm interface, npm mobile)
#   npm               npm audit des dépendances livrées (interface, mobile)
#   dependency-check  OWASP Dependency-Check des dépendances Maven livrées (profil « vulnerabilites »)
#   images            construction des images API et interface, Trivy + nomenclature CycloneDX de chacune
#   zap               OWASP ZAP : balayage de base de l'interface servie par nginx, puis balayage de l'API
#                     décrite par son OpenAPI, contre la pile démarrée en conteneurs (profil « dev », base H2,
#                     en-têtes d'identité de développement ÉTEINTS comme en production)
#
#   outils/securite/analyser.sh [--etapes trivy,npm,dependency-check,images,zap] [--nvd-hors-ligne]
#                               [--sortie <dossier>] [--resume <fichier.md>|--sans-resume] [--reprendre]
#
#   --reprendre : rejoue seulement les étapes demandées dans un dossier de sortie existant (par exemple
#                 « --etapes zap --sortie <dossier> --reprendre » après un ZAP interrompu); les autres
#                 rapports et leur état sont gardés, la décision porte sur l'ensemble.
#
# Sortie : rapport daté (rapport.md, rapport.sarif, decision.json et rapports bruts des outils) dans
# livrables/securite/<horodatage>/ (ignoré par git); résumé versionné dans le dossier d'architecture.
# Code de retour : 0 réussite, 1 vulnérabilité bloquante non acceptée ou analyse en échec, 2 erreur d'usage.
#
# Seuls Docker, Node, npm et Maven sont requis : Trivy et ZAP tournent dans leurs images, à version fixée.
set -euo pipefail

ICI="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RACINE="$(cd "$ICI/../.." && pwd)"
DEPOT="$(cd "$RACINE/.." && pwd)"
HORODATAGE="$(date +%Y%m%d-%H%M%S)"
AUJOURDHUI="$(date +%F)"
SORTIE="$RACINE/livrables/securite/$HORODATAGE"
RESUME="$DEPOT/docs/XX977349-261102/analyse/02_architecture/14_resultats_de_l_analyse_de_securite.md"
ETAPES="trivy,npm,dependency-check,images,zap"
NVD_HORS_LIGNE=0
REPRENDRE=0

TRIVY_IMAGE="${TRIVY_IMAGE:-aquasec/trivy:0.58.1}"
TRIVY_CACHE="${TRIVY_CACHE:-trivy-cache}"
ZAP_IMAGE="${ZAP_IMAGE:-zaproxy/zap-stable:2.16.1}"
PORT_API="${PORT_API:-8391}"
PORT_UI="${PORT_UI:-4342}"
# Bornes du balayage actif de l'API : la porte doit tenir dans le budget d'une chaîne de PR.
ZAP_DUREE_MAX_MIN="${ZAP_DUREE_MAX_MIN:-20}"
# 1 : balayage actif de l'API (charges d'attaque). 0 : mode sûr de zap-api-scan.py (-S) — chaque requête de
# l'OpenAPI est envoyée et ses réponses analysées passivement, sans charge d'attaque. Le mode sûr existe pour
# un hôte trop chargé : sur le poste partagé, le démon ZAP est mort deux fois en balayage actif (2026-11-24).
ZAP_API_ACTIF="${ZAP_API_ACTIF:-1}"
# Démarrage de l'API (migrations Liquibase comprises) : plus de 10 minutes observées sur l'hôte partagé.
API_DELAI_S="${API_DELAI_S:-1200}"
# Dépôt Maven local lu, sans écriture, par la construction de l'image de l'API (contexte nommé
# depot-maven-du-poste du Dockerfile, ADR-0257). Vide par défaut : sur le poste, ~/.m2 pèse plusieurs Go à
# transférer au démon Docker. La CI le renseigne : Maven Central y répond 429 aux exécuteurs partagés.
DEPOT_MAVEN_IMAGES="${DEPOT_MAVEN_IMAGES:-}"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --etapes) ETAPES="$2"; shift 2 ;;
    --nvd-hors-ligne) NVD_HORS_LIGNE=1; shift ;;
    --sortie) SORTIE="$2"; shift 2 ;;
    --resume) RESUME="$2"; shift 2 ;;
    --sans-resume) RESUME=""; shift ;;
    --reprendre) REPRENDRE=1; shift ;;
    *) echo "Option inconnue : $1" >&2; exit 2 ;;
  esac
done

mkdir -p "$SORTIE"
SORTIE="$(cd "$SORTIE" && pwd)"
# ZAP écrit sous un compte non privilégié (uid 1000) dans le dossier monté.
chmod 0777 "$SORTIE"
JOURNAL="$SORTIE/journal.txt"
if [[ "$REPRENDRE" == 1 && -f "$SORTIE/etapes.tsv" ]]; then
  # Les états des étapes rejouées sont effacés; ceux des autres restent.
  motif="^($(echo "$ETAPES" | sed -e 's/,/|/g' -e 's/npm/npm-/' -e 's/images/image-/'))"
  { grep -vE "$motif" "$SORTIE/etapes.tsv" || true; } > "$SORTIE/etapes.tsv.tmp"
  mv "$SORTIE/etapes.tsv.tmp" "$SORTIE/etapes.tsv"
else
  : > "$SORTIE/etapes.tsv"
fi
: > "$SORTIE/outils.tsv"

etape_demandee() { [[ ",$ETAPES," == *",$1,"* ]]; }
noter_etape() { printf '%s\t%s\t%s\n' "$1" "$2" "${3:-}" >> "$SORTIE/etapes.tsv"; echo "[$1] $2 ${3:-}"; }
noter_outil() { printf '%s\t%s\n' "$1" "$2" >> "$SORTIE/outils.tsv"; }

trivy() {
  docker run --rm -v "$TRIVY_CACHE:/root/.cache/trivy" -v /var/run/docker.sock:/var/run/docker.sock \
    -v "$RACINE:/depot:ro" "$TRIVY_IMAGE" "$@"
}

analyser_depot() {
  # Les dossiers produits (node_modules, target) ne sont pas des déclarations : les verrous et les POM font foi.
  if trivy fs --quiet --scanners vuln --format json \
       --skip-dirs '**/node_modules' --skip-dirs '**/target' --skip-dirs '**/.angular' --skip-dirs '**/livrables' \
       /depot > "$SORTIE/trivy-depot.json" 2>>"$JOURNAL"; then
    noter_etape trivy ok "POM Maven, verrous npm (interface, mobile, outils)"
  else
    noter_etape trivy echec "voir journal.txt"
  fi
  trivy --version --format json > "$SORTIE/trivy-version.json" 2>>"$JOURNAL" || true
}

auditer_npm() {
  local application
  for application in telesoin-ui telesoin-mobile; do
    # --package-lock-only : le verrou fait foi, sans installation; le code de retour non nul signale des
    # vulnérabilités, la décision appartient à evaluer.mjs.
    (cd "$RACINE/$application" && npm audit --package-lock-only --omit=dev --json) > "$SORTIE/npm-audit-$application.json" 2>>"$JOURNAL" || true
    if node -e 'const r=JSON.parse(require("fs").readFileSync(process.argv[1],"utf8")); process.exit(r.error ? 1 : 0)' "$SORTIE/npm-audit-$application.json" 2>>"$JOURNAL"; then
      noter_etape "npm-$application" ok "npm $(npm --version), dépendances livrées (--omit=dev)"
    else
      noter_etape "npm-$application" echec "registre npm injoignable ou verrou illisible"
    fi
  done
}

verifier_dependances_maven() {
  local options=(-B -q -f "$RACINE/telesoin-api/pom.xml" -P vulnerabilites -DskipTests -Djacoco.skip=true -Ddependency-check.failBuildOnCVSS=11)
  # -Djacoco.skip : sans essais, la porte de couverture lirait des mesures absentes ou périmées.
  # Le greffon refuse « mvn -o » (ADR-0046) : sans mise à jour, il lit la base NVD locale telle quelle.
  if [[ "$NVD_HORS_LIGNE" == 1 ]]; then
    options+=(-Ddependency-check.autoUpdate=false)
  fi
  # L'API NVD tombe par moments (réponse vide, 503) : une seconde tentative, une minute plus tard, reprend la mise à
  # jour là où elle s'est arrêtée. Une panne de NVD ne doit pas passer pour une vulnérabilité, ni l'inverse.
  # Une clé refusée par NVD (jamais activée, révoquée) bloquerait toute mise à jour : la seconde tentative se fait
  # alors sans clé — plus lente, mais la base se met à jour, et le cache de la CI la garde pour la suite.
  local tentative debut cle_refusee=0
  for tentative in 1 2; do
    debut=0
    [[ -f "$JOURNAL" ]] && debut=$(wc -l <"$JOURNAL")
    if mvn "${options[@]}" verify >>"$JOURNAL" 2>&1; then
      cp "$RACINE/telesoin-api/target/dependency-check-report.json" "$RACINE/telesoin-api/target/dependency-check-report.html" "$SORTIE/"
      noter_etape dependency-check ok "$(etat_de_la_base_nvd "$tentative" "$cle_refusee")"
      return
    fi
    [[ "$tentative" == 2 ]] && break
    if tail -n +"$((debut + 1))" "$JOURNAL" | grep -q "Invalid API Key"; then
      cle_refusee=1
      echo "[dependency-check] clé NVD refusée : nouvel essai sans clé" >>"$JOURNAL"
      unset NVD_API_KEY
    else
      echo "[dependency-check] échec de la tentative 1, nouvel essai dans 60 s" >>"$JOURNAL"
      sleep 60
    fi
  done
  if [[ "$cle_refusee" == 1 ]]; then
    noter_etape dependency-check echec "voir journal.txt (clé NVD_API_KEY refusée par NVD, puis échec sans clé)"
  elif [[ -z "${NVD_API_KEY:-}" && "$NVD_HORS_LIGNE" != 1 ]]; then
    noter_etape dependency-check echec "voir journal.txt (mise à jour NVD sans clé : NVD_API_KEY recommandée)"
  else
    noter_etape dependency-check echec "voir journal.txt (deux tentatives : base NVD injoignable ou analyse en échec)"
  fi
}

etat_de_la_base_nvd() {
  local tentative=$1 cle_refusee=$2
  if [[ "$NVD_HORS_LIGNE" == 1 ]]; then
    echo 'base NVD locale, sans mise à jour'
  elif [[ "$cle_refusee" == 1 ]]; then
    echo 'base NVD mise à jour sans clé : NVD_API_KEY refusée par NVD, à renouveler'
  else
    echo "base NVD mise à jour (tentative $tentative)"
  fi
}

analyser_images() {
  local application contexte_maven=()
  if [[ -n "$DEPOT_MAVEN_IMAGES" && -d "$DEPOT_MAVEN_IMAGES" ]]; then
    contexte_maven=(--build-context "depot-maven-du-poste=$DEPOT_MAVEN_IMAGES")
  fi
  for application in api ui; do
    local options=()
    [[ "$application" == api ]] && options=(${contexte_maven[@]+"${contexte_maven[@]}"})
    if docker build -q ${options[@]+"${options[@]}"} -t "telesoin-$application:analyse" "$RACINE/telesoin-$application" >>"$JOURNAL" 2>&1 \
       && trivy image --quiet --scanners vuln --format json "telesoin-$application:analyse" > "$SORTIE/trivy-image-$application.json" 2>>"$JOURNAL" \
       && trivy image --quiet --format cyclonedx "telesoin-$application:analyse" > "$SORTIE/image-$application.cdx.json" 2>>"$JOURNAL"; then
      noter_etape "image-$application" ok "image construite, analysée et inventoriée (CycloneDX)"
    else
      noter_etape "image-$application" echec "construction ou analyse impossible, voir journal.txt"
    fi
  done
}

RESEAU="telesoin-analyse-$$"
arreter_pile() {
  docker rm -f "$RESEAU-api" "$RESEAU-ui" >/dev/null 2>&1 || true
  docker network rm "$RESEAU" >/dev/null 2>&1 || true
}

demarrer_api() {
  # $1 : true pour lire la description OpenAPI (réservée à un rôle d'intégration), false pour le balayage.
  # Frein des tentatives relevé, comme au profil d'essai : les règles actives de ZAP comparent des réponses entre
  # elles, et un frein qui bascule de 403 à 429 au fil du balayage fausse la comparaison. Le frein reste éprouvé par
  # ReglesDAuthentificationSurPostgresTest et telesoin-pentest (US-640, US-648). (L'alerte 40018 du 2026-12-12 sur
  # POST /api/activation venait d'ailleurs : la description lui prêtait le corps d'un homonyme — NomsDeSchemasQualifies.)
  docker rm -f "$RESEAU-api" >/dev/null 2>&1 || true
  docker run -d --name "$RESEAU-api" --network "$RESEAU" --network-alias api -p "127.0.0.1:$PORT_API:8080" \
    -e SPRING_PROFILES_ACTIVE=dev telesoin-api:analyse --telesoin.securite.entetes-de-developpement="$1" \
    --server.servlet.session.cookie.http-only=true --server.servlet.session.cookie.same-site=lax \
    --telesoin.analytique.odata.tls-exige=true \
    --telesoin.securite.debit.adresse-tentatives=100000 --telesoin.securite.debit.identifiant-tentatives=100000 \
    >>"$JOURNAL"
  local attente=0
  until curl -fsS "http://127.0.0.1:$PORT_API/actuator/health/readiness" >/dev/null 2>&1; do
    sleep 5; attente=$((attente + 5))
    if [[ $attente -ge $API_DELAI_S ]]; then docker logs "$RESEAU-api" >>"$JOURNAL" 2>&1; return 1; fi
  done
}

zap() {
  # Tas borné : sur un hôte chargé, le démon ZAP mourait en plein balayage actif (2026-11-24).
  docker run --rm --network "$RESEAU" -v "$SORTIE:/zap/wrk:rw" -e "_JAVA_OPTIONS=-Xmx${ZAP_TAS:-1536m}" "$ZAP_IMAGE" "$@"
}

# Codes de retour des scripts ZAP : 0 rien, 1 au moins une règle FAIL, 2 au moins un avertissement — le balayage
# a abouti, evaluer.mjs décide; 3 et au-delà : le balayage lui-même a échoué.
zap_termine() {
  if [[ "$1" -le 2 ]]; then noter_etape "$2" ok "$3"; else noter_etape "$2" echec "code $1, voir journal.txt"; fi
}

balayer_avec_zap() {
  docker image inspect telesoin-api:analyse telesoin-ui:analyse >/dev/null 2>&1 \
    || { noter_etape zap echec "images telesoin-*:analyse absentes : l'étape « images » doit précéder"; return; }
  trap arreter_pile EXIT
  docker network create "$RESEAU" >/dev/null
  cp "$ICI/zap-regles.tsv" "$SORTIE/zap-regles.tsv"

  # 1. Description OpenAPI, lue avec une identité d'intégration de développement, puis l'API redémarre
  #    en-têtes éteints : le balayage voit exactement la surface qu'un attaquant anonyme voit en production.
  if ! demarrer_api true; then noter_etape zap echec "API non disponible en $API_DELAI_S s"; return; fi
  curl -fsS -H 'X-Telesoin-Utilisateur: analyse-securite' -H 'X-Telesoin-Etablissement: SQ-CN' \
       -H 'X-Telesoin-Roles: ROLE_TS_PILOTAGE' "http://127.0.0.1:$PORT_API/api/openapi" > "$SORTIE/openapi.json"
  if ! demarrer_api false; then noter_etape zap echec "API non disponible en $API_DELAI_S s (en-têtes éteints)"; return; fi
  docker run -d --name "$RESEAU-ui" --network "$RESEAU" --network-alias ui -p "127.0.0.1:$PORT_UI:8080" \
    -e TELESOIN_ENVIRONNEMENT=analyse telesoin-ui:analyse >>"$JOURNAL"
  local attente=0
  until curl -fsS "http://127.0.0.1:$PORT_UI/" >/dev/null 2>&1; do
    sleep 2; attente=$((attente + 2))
    if [[ $attente -ge 120 ]]; then noter_etape zap echec "interface non disponible en 120 s"; return; fi
  done

  # 2. Balayage de base (passif) de l'interface servie par nginx, relais /api compris.
  #    -I : la décision appartient à evaluer.mjs, qui lit les mêmes règles.
  zap zap-baseline.py -t http://ui:8080/ -c zap-regles.tsv -J zap-base.json -r zap-base.html -m 2 -I >>"$JOURNAL" 2>&1 \
    && code=0 || code=$?
  zap_termine "$code" zap-base "zap-baseline.py, interface et relais nginx"

  # 3. Balayage actif de l'API d'après sa description, à travers le relais nginx (point d'entrée public).
  local mode=actif options_mode=()
  if [[ "$ZAP_API_ACTIF" != 1 ]]; then mode="sûr (passif, ZAP_API_ACTIF=0)"; options_mode=(-S); fi
  zap zap-api-scan.py -t /zap/wrk/openapi.json -f openapi -O http://ui:8080 -c zap-regles.tsv \
      -J zap-api.json -r zap-api.html -I ${options_mode[@]+"${options_mode[@]}"} \
      -z "-config scanner.maxScanDurationInMins=$ZAP_DUREE_MAX_MIN -config scanner.maxRuleDurationInMins=3 -config scanner.threadPerHost=2" >>"$JOURNAL" 2>&1 \
    && code=0 || code=$?
  zap_termine "$code" zap-api "zap-api-scan.py, $(node -e 'const d=require(process.argv[1]); console.log(Object.keys(d.paths).length)' "$SORTIE/openapi.json") chemins OpenAPI, anonyme, mode $mode"
  docker run --rm --entrypoint sh "$ZAP_IMAGE" -c 'ls /zap | sed -n "s/^zap-\([0-9.]*\)\.jar$/\1/p"' > "$SORTIE/zap-version.txt" 2>/dev/null || true
  arreter_pile
  trap - EXIT
}

ecrire_contexte() {
  # Versions des outils et dates des bases : sans elles, un « 0 vulnérabilité » ne prouve rien.
  noter_outil "Trivy (image)" "$TRIVY_IMAGE"
  noter_outil "OWASP ZAP (image)" "$ZAP_IMAGE"
  noter_outil "npm" "$(npm --version)"
  noter_outil "OWASP Dependency-Check" "$(sed -n 's:.*<dependency-check.version>\(.*\)</dependency-check.version>.*:\1:p' "$RACINE/telesoin-api/pom.xml")"
  noter_outil "Révision analysée" "$(git -C "$RACINE" describe --tags --always --dirty 2>/dev/null || echo inconnue)"
  noter_outil "Horodatage" "$HORODATAGE"
  if [[ "$NVD_HORS_LIGNE" == 1 ]]; then
    noter_outil "Base NVD (Dependency-Check)" "locale, NON mise à jour par cette exécution (--nvd-hors-ligne)"
  fi
}

for etape in ${ETAPES//,/ }; do
  case "$etape" in
    trivy|npm|dependency-check|images|zap) ;;
    *) echo "Étape inconnue : $etape" >&2; exit 2 ;;
  esac
done
if [[ "$REPRENDRE" != 1 ]]; then
  for etape in trivy npm dependency-check images zap; do etape_demandee "$etape" || noter_etape "$etape" omise "non demandée (--etapes)"; done
fi
etape_demandee trivy && analyser_depot
etape_demandee npm && auditer_npm
etape_demandee dependency-check && verifier_dependances_maven
etape_demandee images && analyser_images
etape_demandee zap && balayer_avec_zap
ecrire_contexte

set +e
node "$ICI/evaluer.mjs" "$SORTIE" "$ICI/exceptions.tsv" "$ICI/zap-regles.tsv" "$AUJOURDHUI" ${RESUME:+"$RESUME"}
CODE=$?
set -e
echo "Rapport : $SORTIE/rapport.md"
exit "$CODE"
