#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Vérifie le chart Helm de Télésoin (ADR-0136) sans abonnement Azure.
#
#   outils/kubernetes/verifier-le-chart.sh               rendu, schémas, puis déploiement réel sur une grappe k3d
#   outils/kubernetes/verifier-le-chart.sh --sans-grappe rendu et schémas seulement (rapide, sans Docker)
#
#   TELESOIN_GARDER_LA_GRAPPE=1   laisse la grappe en place à la fin (sinon détruite, même en cas d'échec)
#
# Étapes :
#   1. fichiers partagés avec docker-compose identiques (relais TLS, livekit.yaml);
#   2. helm lint des jeux de valeurs (production, paliers preprod et dev — ADR-0162 —, démonstration, local);
#   3. helm template + kubeconform strict (Kubernetes 1.31), SecretProviderClass validée par le schéma de sa CRD
#      (catalogue datreeio), à défaut ignorée en le disant; refus du rendu de production sans les valeurs ⛔;
#   4. grappe k3d (k3s : son contrôleur de politiques réseau applique les NetworkPolicy, sans Calico ni Cilium),
#      espace de noms en Pod Security « restricted », PostgreSQL en pod (TLS), secrets Kubernetes à la place du CSI;
#      rendu de production soumis à l'admission du serveur (dry-run) : aucune violation « restricted »;
#   5. installation : migrations jouées par le travail, API prête, interface servie en TLS vérifié et relayant l'API
#      par son relais TLS (ADR-0277),
#      configuration de l'interface identique à celle du point d'entrée de l'image, paire de courtiers reliée,
#      deux serveurs média inscrits au même Redis (ADR-0210);
#   6. politiques réseau : un pod quelconque ne joint ni la base ni l'API; le même pod, aux étiquettes de l'API, joint
#      la base (témoin positif); un pod privilégié est refusé.
# ---------------------------------------------------------------------------
set -euo pipefail

RACINE="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CHART="$RACINE/deploiement/kubernetes/telesoin"
GRAPPE=telesoin-verification
ESPACE=telesoin
K8S_VERSION=1.31.0
SANS_GRAPPE=0
[ "${1:-}" = "--sans-grappe" ] && SANS_GRAPPE=1

TRAVAIL="$(mktemp -d)"
echecs=0
etape() { printf '\n== %s\n' "$*"; }
ok() { printf '  ok : %s\n' "$*"; }
echec() { printf '  ÉCHEC : %s\n' "$*" >&2; echecs=$((echecs + 1)); }

nettoyer() {
    rm -rf "$TRAVAIL"
    if [ "$SANS_GRAPPE" = 0 ] && [ "${TELESOIN_GARDER_LA_GRAPPE:-0}" != 1 ] && command -v k3d >/dev/null \
        && k3d cluster list -o json 2>/dev/null | grep -q "\"name\":\"$GRAPPE\""; then
        k3d cluster delete "$GRAPPE" >/dev/null 2>&1 && echo "Grappe $GRAPPE détruite."
    fi
}
trap nettoyer EXIT

outil() {
    command -v "$1" >/dev/null && return 0
    if command -v brew >/dev/null; then
        echo "Installation de $1 (brew)…"
        brew install "$1" >/dev/null
    else
        echo "Outil absent : $1 (https://github.com/$2)" >&2
        exit 69
    fi
}
outil helm helm/helm
outil kubeconform yannh/kubeconform

# Valeurs de VALIDATION des identifiants de l'abonnement (⛔) : elles ne servent qu'au rendu, jamais à un déploiement.
Z=00000000-0000-0000-0000-000000000000
openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 1 -subj "/CN=Autorite de validation" \
    -keyout "$TRAVAIL/validation.key" -out "$TRAVAIL/validation.crt" 2>/dev/null
VALIDATION=(--set images.registre=registre.invalid --set secrets.keyVault.nom=kv-validation
    --set "secrets.keyVault.locataire=$Z" --set "identites.api.clientId=$Z" --set "identites.migration.clientId=$Z"
    --set "identites.services.clientId=$Z" --set base.hote=base.invalid --set-file "base.autoritePem=$TRAVAIL/validation.crt"
    --set entree.hote=telesoin.invalid --set media.ipPublique=192.0.2.10
    --set 'base.reseau[0].ipBlock.cidr=192.0.2.0/28' --set 'entree.reseau[0].ipBlock.cidr=192.0.2.16/28')
ESPACE_GEOCODEUR=telesoin-geocodeur

# ---------------------------------------------------------------------------------------------------------------- 1
etape "1. Fichiers partagés avec docker-compose"
for paire in "outils/tls/relais-tls-de-service.nginx.conf:relais-tls-de-service.nginx.conf" \
             "outils/tls/relais-tls-de-service.conf.stream-template:relais-tls-de-service.conf.stream-template" \
             "media/livekit.yaml:livekit.yaml"; do
    source_compose="${paire%%:*}"
    if cmp -s "$RACINE/$source_compose" "$CHART/files/${paire##*:}"; then
        ok "$source_compose identique"
    else
        echec "$source_compose diffère de deploiement/kubernetes/telesoin/files/${paire##*:} : recopier"
    fi
done

# ---------------------------------------------------------------------------------------------------------------- 2
etape "2. helm lint"
for jeu in production preprod dev demonstration local; do
    supplement=()
    [ "$jeu" = local ] || supplement=("${VALIDATION[@]}")
    if helm lint "$CHART" --strict -f "$CHART/values-$jeu.yaml" ${supplement[@]+"${supplement[@]}"} >"$TRAVAIL/lint-$jeu.txt" 2>&1; then
        ok "values-$jeu.yaml : $(tail -1 "$TRAVAIL/lint-$jeu.txt")"
    else
        cat "$TRAVAIL/lint-$jeu.txt" >&2
        echec "helm lint values-$jeu.yaml"
    fi
done

# ---------------------------------------------------------------------------------------------------------------- 3
etape "3. helm template + kubeconform (Kubernetes $K8S_VERSION, strict)"
if helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" >/dev/null 2>"$TRAVAIL/refus.txt"; then
    echec "le rendu de production passe sans les identifiants de l'abonnement"
else
    ok "rendu de production refusé sans les valeurs ⛔ : $(grep -o 'error.*' "$TRAVAIL/refus.txt" | head -1)"
fi
# Images promues par empreinte (ADR-0162) : « dépôt@sha256:… », et une empreinte mal formée refusée au rendu.
EMPREINTE="sha256:$(printf 'a%.0s' {1..64})"
# Rendu écrit d'abord : sous « pipefail », « helm … | grep -q » échoue au hasard quand grep, sorti à la première
# ligne trouvée, coupe le tube pendant que helm écrit encore (SIGPIPE).
helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" "${VALIDATION[@]}" \
    --set-string "images.api.empreinte=$EMPREINTE" > "$TRAVAIL/empreinte.yaml"
if grep -q "image: registre.invalid/telesoin-api@$EMPREINTE" "$TRAVAIL/empreinte.yaml"; then
    ok "image de l'API désignée par son empreinte"
else
    echec "l'empreinte de l'image de l'API n'est pas rendue"
fi
if helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" "${VALIDATION[@]}" \
    --set-string images.api.empreinte=sha256:courte >/dev/null 2>&1; then
    echec "une empreinte mal formée passe le rendu"
else
    ok "empreinte mal formée refusée au rendu"
fi
# Serveur média en grappe (ADR-0210) : deux instances au moins, chacune son adresse; Redis désigné, et celui du chart
# refusé en production.
GRAPPE_MEDIA=(--set 'media.grappe.instances[0].ipPublique=192.0.2.10' --set 'media.grappe.instances[1].ipPublique=192.0.2.11')
refus_grappe() {
    local motif="$1"; shift
    if helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" "${VALIDATION[@]}" "$@" \
        >/dev/null 2>"$TRAVAIL/refus-grappe.txt"; then
        echec "grappe média : rendu accepté — $motif"
    else
        ok "grappe média refusée — $motif"
    fi
}
refus_grappe "une seule instance" --set 'media.grappe.instances[0].ipPublique=192.0.2.10'
refus_grappe "sans Redis désigné" "${GRAPPE_MEDIA[@]}"
refus_grappe "Redis du chart en production" "${GRAPPE_MEDIA[@]}" --set media.grappe.redis.interne=true
if helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" "${VALIDATION[@]}" "${GRAPPE_MEDIA[@]}" \
    --set media.grappe.redis.adresse=cache.invalid:6380 --set 'media.grappe.redis.reseau[0].ipBlock.cidr=192.0.2.32/28' \
    >"$TRAVAIL/rendu-grappe-media.yaml" && [ "$(grep -c 'name: LIVEKIT_REDIS_ADDRESS' "$TRAVAIL/rendu-grappe-media.yaml")" = 2 ] \
    && kubeconform -strict -summary -kubernetes-version "$K8S_VERSION" -skip SecretProviderClass \
        "$TRAVAIL/rendu-grappe-media.yaml" >"$TRAVAIL/kubeconform-grappe.txt" 2>&1; then
    ok "grappe média de production (Azure Cache for Redis) : 2 instances reliées — $(tail -1 "$TRAVAIL/kubeconform-grappe.txt")"
else
    echec "grappe média de production : rendu ou schéma invalide"
fi
# Cartographie (ADR-0277) : refusée sans extrait du géocodeur, ou avec le géocodeur dans l'espace de Télésoin; rendue,
# chaque flux de l'API vers les moteurs passe par un relais TLS (https://…:8443) et l'interface joint l'API en TLS vérifié.
refus_cartographie() {
    local motif="$1"; shift
    if helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-dev.yaml" "${VALIDATION[@]}" \
        --set cartographie.actif=true "$@" >/dev/null 2>&1; then
        echec "cartographie : rendu accepté — $motif"
    else
        ok "cartographie refusée — $motif"
    fi
}
refus_cartographie "sans extrait du géocodeur"
refus_cartographie "extrait téléchargé en clair" --set cartographie.geocodeur.extrait.adresse=http://extrait.invalid/q.pbf
refus_cartographie "géocodeur dans l'espace « restricted »" --set cartographie.geocodeur.extrait.revendication=x \
    --set "cartographie.geocodeur.espaceDeNoms=$ESPACE"
helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-production.yaml" "${VALIDATION[@]}" >"$TRAVAIL/carto.yaml"
if python3 - "$TRAVAIL/carto.yaml" "$ESPACE_GEOCODEUR" <<'PY'
import sys, yaml
docs = [d for d in yaml.safe_load_all(open(sys.argv[1])) if d]
config = next(d["data"] for d in docs if d["kind"] == "ConfigMap" and d["metadata"]["name"] == "api-configuration")
attendu = {"TELESOIN_ROUTES_GEOCODEUR": f"https://geocodeur.{sys.argv[2]}.svc.cluster.local:8443",
           "TELESOIN_ROUTES_ITINERAIRES": "https://itineraires:8443", "TELESOIN_ROUTES_OPTIMISEUR": "https://optimiseur:8443",
           "TELESOIN_ROUTES_AUTORITE": "/certificats/ca.crt"}
fautes = [f"{k} = {config.get(k)!r}" for k, v in attendu.items() if config.get(k) != v]
amont = next(d["data"]["amont-api.conf"] for d in docs if d["kind"] == "ConfigMap" and d["metadata"]["name"] == "ui-configuration")
if "proxy_pass https://api:8443;" not in amont or "proxy_ssl_verify on;" not in amont: fautes.append("interface → API sans TLS vérifié")
services = {(d["metadata"]["name"], d["metadata"].get("namespace")): [p["port"] for p in d["spec"]["ports"]] for d in docs if d["kind"] == "Service"}
for nom in (("api", None), ("itineraires", None), ("optimiseur", None), ("geocodeur", sys.argv[2])):
    if services.get(nom) != [8443]: fautes.append(f"service {nom[0]} : ports {services.get(nom)} (8443 seul attendu)")
if fautes: print("\n".join(fautes))
sys.exit(1 if fautes else 0)
PY
then ok "cartographie de production : moteurs, API et interface joints en TLS seulement (8443)"
else echec "cartographie de production : flux interne en clair"
fi
CATALOGUE='https://raw.githubusercontent.com/datreeio/CRDs-catalog/main/{{.Group}}/{{.ResourceKind}}_{{.ResourceAPIVersion}}.json'
for jeu in production preprod dev demonstration local; do
    supplement=()
    [ "$jeu" = local ] || supplement=("${VALIDATION[@]}")
    helm template telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-$jeu.yaml" ${supplement[@]+"${supplement[@]}"} >"$TRAVAIL/rendu-$jeu.yaml"
    if kubeconform -strict -summary -kubernetes-version "$K8S_VERSION" -schema-location default \
        -schema-location "$CATALOGUE" "$TRAVAIL/rendu-$jeu.yaml" >"$TRAVAIL/kubeconform-$jeu.txt" 2>&1; then
        ok "values-$jeu.yaml : $(tail -1 "$TRAVAIL/kubeconform-$jeu.txt")"
    elif kubeconform -strict -summary -kubernetes-version "$K8S_VERSION" -skip SecretProviderClass \
        "$TRAVAIL/rendu-$jeu.yaml" >"$TRAVAIL/kubeconform-$jeu.txt" 2>&1; then
        ok "values-$jeu.yaml : $(tail -1 "$TRAVAIL/kubeconform-$jeu.txt") — SecretProviderClass IGNORÉE (schéma de la CRD injoignable)"
    else
        cat "$TRAVAIL/kubeconform-$jeu.txt" >&2
        echec "kubeconform values-$jeu.yaml"
    fi
done
# Chaque conteneur rendu, de chaque jeu, porte le profil « restricted » : contrôle statique, doublé à l'étape 4 par
# l'admission du serveur. Seule exception, le géocodeur, dans son propre espace « baseline » (ADR-0277) : jamais
# privilégié, sans élévation ni capacité hors du changement de compte, mémoire bornée.
for jeu in production preprod dev demonstration local; do
    if python3 - "$TRAVAIL/rendu-$jeu.yaml" "$ESPACE_GEOCODEUR" <<'PY'
import sys, yaml
fautes = []
ADMISES = {"CHOWN", "DAC_OVERRIDE", "FOWNER", "SETUID", "SETGID", "KILL"}
for doc in yaml.safe_load_all(open(sys.argv[1])):
    if not doc or doc.get("kind") not in ("Deployment", "StatefulSet", "Job"):
        continue
    pod = doc["spec"]["template"]["spec"]
    if doc["metadata"].get("namespace") == sys.argv[2]:
        for c in pod["containers"]:
            s = c.get("securityContext", {})
            nom = f'{doc["metadata"]["name"]}/{c["name"]}'
            if s.get("privileged") or s.get("allowPrivilegeEscalation") is not False: fautes.append(f"{nom} : privilège (baseline)")
            if not set(s.get("capabilities", {}).get("add", [])) <= ADMISES: fautes.append(f"{nom} : capacité hors baseline")
            if "memory" not in c.get("resources", {}).get("limits", {}): fautes.append(f"{nom} : sans limite mémoire")
        continue
    if pod.get("automountServiceAccountToken") is not False:
        fautes.append(f'{doc["metadata"]["name"]} : jeton de compte de service monté')
    for c in pod.get("initContainers", []) + pod["containers"]:
        s = c.get("securityContext", {})
        nom = f'{doc["metadata"]["name"]}/{c["name"]}'
        if s.get("readOnlyRootFilesystem") is not True: fautes.append(f"{nom} : système de fichiers inscriptible")
        if s.get("allowPrivilegeEscalation") is not False: fautes.append(f"{nom} : élévation de privilèges")
        if s.get("capabilities", {}).get("drop") != ["ALL"]: fautes.append(f"{nom} : capacités non retirées")
        if s.get("runAsNonRoot") is not True: fautes.append(f"{nom} : root admis")
        if "resources" not in c or "memory" not in c["resources"].get("limits", {}): fautes.append(f"{nom} : sans limite mémoire")
if fautes: print("\n".join(fautes))
sys.exit(1 if fautes else 0)
PY
    then ok "values-$jeu.yaml : chaque conteneur en lecture seule, sans capacité, non root, mémoire bornée"
    else echec "profil restricted incomplet (values-$jeu.yaml)"
    fi
done

if [ "$SANS_GRAPPE" = 1 ]; then
    etape "Grappe locale non demandée (--sans-grappe)"
    [ "$echecs" = 0 ] && echo "Vérification du chart réussie (sans grappe)." || echo "$echecs échec(s)." >&2
    exit "$echecs"
fi

# ---------------------------------------------------------------------------------------------------------------- 4
etape "4. Grappe k3d, images, espace de noms restricted, base locale"
outil k3d k3d-io/k3d
outil kubectl kubernetes/kubectl
construire() {
    local image="$1"; shift
    docker image inspect "$image" >/dev/null 2>&1 || { echo "Construction de $image…"; docker build -q -t "$image" "$@" >/dev/null; }
}
construire telesoin-api:k8s-essai "$RACINE/telesoin-api"
construire telesoin-ui:k8s-essai "$RACINE/telesoin-ui"
construire telesoin-base:k8s-essai --target base -f "$RACINE/outils/sauvegarde/Dockerfile" "$RACINE/outils"
construire telesoin-outillage:k8s-essai --target outillage -f "$RACINE/outils/sauvegarde/Dockerfile" "$RACINE/outils"
for image in nginxinc/nginx-unprivileged:1.29-alpine clamav/clamav:1.4 livekit/livekit-server:v1.9 apache/activemq-artemis:2.40.0 \
    redis:7.4-alpine; do
    docker image inspect "$image" >/dev/null 2>&1 || docker pull -q "$image" >/dev/null
done

k3d cluster delete "$GRAPPE" >/dev/null 2>&1 || true
k3d cluster create "$GRAPPE" --no-lb --wait --timeout 300s \
    --k3s-arg "--disable=traefik@server:0" --k3s-arg "--disable=servicelb@server:0" >/dev/null
export KUBECONFIG="$TRAVAIL/kubeconfig"
k3d kubeconfig get "$GRAPPE" >"$KUBECONFIG"
# Une image à la fois, trois essais chacune : sur un hôte chargé, le démon Docker répond parfois 500 à l'import.
for image in telesoin-api:k8s-essai telesoin-ui:k8s-essai telesoin-base:k8s-essai nginxinc/nginx-unprivileged:1.29-alpine \
    clamav/clamav:1.4 livekit/livekit-server:v1.9 apache/activemq-artemis:2.40.0 redis:7.4-alpine; do
    for essai in 1 2 3; do
        k3d image import -c "$GRAPPE" "$image" >/dev/null 2>&1 && break
        [ "$essai" = 3 ] && { echo "Import impossible : $image" >&2; exit 70; }
        sleep 5
    done
done
ok "grappe $GRAPPE ($(kubectl version -o json | python3 -c 'import json,sys; print(json.load(sys.stdin)["serverVersion"]["gitVersion"])')), images importées"

kubectl create namespace "$ESPACE" >/dev/null
kubectl label namespace "$ESPACE" pod-security.kubernetes.io/enforce=restricted \
    pod-security.kubernetes.io/enforce-version=latest pod-security.kubernetes.io/warn=restricted >/dev/null

# Le rendu de PRODUCTION soumis à l'admission du serveur : toute violation « restricted » paraîtrait en avertissement.
grep -v '^#' "$TRAVAIL/rendu-production.yaml" | python3 -c '
import sys, yaml
docs = [d for d in yaml.safe_load_all(sys.stdin) if d and d["kind"] in ("Deployment", "StatefulSet", "Job")
        and d["metadata"].get("namespace") in (None, "telesoin")]
print(yaml.safe_dump_all(docs))' >"$TRAVAIL/charges-production.yaml"
if kubectl apply -n "$ESPACE" --dry-run=server -f "$TRAVAIL/charges-production.yaml" >"$TRAVAIL/admission.txt" 2>&1 \
    && ! grep -qi "violate\|forbidden" "$TRAVAIL/admission.txt"; then
    ok "rendu de production admis en « restricted » par le serveur ($(grep -c 'created (server dry run)' "$TRAVAIL/admission.txt") charges de travail)"
else
    cat "$TRAVAIL/admission.txt" >&2
    echec "rendu de production refusé par l'admission « restricted »"
fi

# Certificats d'ESSAI (même outil que docker-compose) : une autorité éphémère, un certificat aux noms des services.
# Produits dans l'image d'outillage (OpenSSL 3) : LibreSSL de macOS écrit des clés EC à paramètres explicites, que
# OpenSSL 3 (libpq, nginx) refuse à la vérification.
mkdir -p "$TRAVAIL/certificats" && chmod 0777 "$TRAVAIL/certificats"
docker run --rm -e TELESOIN_CERTIFICATS_JOURS=2 -v "$TRAVAIL/certificats:/certificats" telesoin-outillage:k8s-essai \
    generer-certificats-d-essai.sh /certificats \
    postgresql clamav media ui api courtier-temps-reel "*.courtier-paire.$ESPACE.svc.cluster.local" >/dev/null
kubectl -n "$ESPACE" create secret generic telesoin-certificats-internes \
    --from-file="$TRAVAIL/certificats/ca.crt" --from-file="$TRAVAIL/certificats/public.crt" \
    --from-file="$TRAVAIL/certificats/private.key" >/dev/null
alea() { openssl rand -hex 24; }
MDP_PROPRIETAIRE="$(alea)"; MDP_EXECUTION="$(alea)"; MDP_COURTIER="$(alea)"; CLE_MEDIA="cle$(openssl rand -hex 4)"; SECRET_MEDIA="$(alea)"
kubectl -n "$ESPACE" create secret generic telesoin-migration \
    --from-literal=TELESOIN_BD_MOTDEPASSE="$MDP_PROPRIETAIRE" --from-literal=TELESOIN_BD_EXECUTION_MOTDEPASSE="$MDP_EXECUTION" >/dev/null
kubectl -n "$ESPACE" create secret generic telesoin-api \
    --from-literal=TELESOIN_BD_MOTDEPASSE="$MDP_EXECUTION" --from-literal=TELESOIN_MEDIA_CLE="$CLE_MEDIA" \
    --from-literal=TELESOIN_MEDIA_SECRET="$SECRET_MEDIA" --from-literal=TELESOIN_TEMPSREEL_COURTIER_MOT_DE_PASSE="$MDP_COURTIER" \
    --from-file="$TRAVAIL/certificats/ca.crt" >/dev/null
kubectl -n "$ESPACE" create secret generic telesoin-media \
    --from-literal=TELESOIN_MEDIA_CLE="$CLE_MEDIA" --from-literal=TELESOIN_MEDIA_SECRET="$SECRET_MEDIA" >/dev/null
kubectl -n "$ESPACE" create secret generic telesoin-media-redis \
    --from-literal=TELESOIN_MEDIA_REDIS_MOTDEPASSE="$(alea)" >/dev/null
kubectl -n "$ESPACE" create secret generic telesoin-courtier \
    --from-literal=ARTEMIS_PASSWORD="$MDP_COURTIER" --from-literal=TELESOIN_COURTIER_GRAPPE_MOTDEPASSE="$(alea)" >/dev/null

kubectl -n "$ESPACE" apply -f "$RACINE/outils/kubernetes/postgresql-local.yaml" >/dev/null
kubectl -n "$ESPACE" rollout status deployment/postgresql --timeout=180s >/dev/null && ok "PostgreSQL local prêt (TLS exigé)"

# ---------------------------------------------------------------------------------------------------------------- 5
etape "5. Installation du chart (values-local.yaml)"
debut=$(date +%s)
if helm upgrade --install telesoin "$CHART" -n "$ESPACE" -f "$CHART/values-local.yaml" \
    --set-file "base.autoritePem=$TRAVAIL/certificats/ca.crt" --wait --timeout 20m >"$TRAVAIL/helm.txt" 2>&1; then
    ok "helm install --wait réussi en $(( $(date +%s) - debut )) s"
else
    cat "$TRAVAIL/helm.txt" >&2
    kubectl -n "$ESPACE" get pods -o wide >&2 || true
    kubectl -n "$ESPACE" logs job/migration --all-containers >&2 || true
    echec "installation du chart"
fi
kubectl -n "$ESPACE" get pods -o wide

migration="$(kubectl -n "$ESPACE" logs job/migration -c migrations 2>/dev/null | grep -E 'Liquibase command .update. was executed successfully|UPDATE SUMMARY|Run: ' | tr '\n' ' ')"
compte="$(kubectl -n "$ESPACE" logs job/migration -c compte-d-execution 2>/dev/null | tail -1)"
[ -n "$migration" ] && ok "migrations : $migration" || echec "aucune trace de migration réussie"
[ -n "$compte" ] && ok "compte d'exécution : $compte" || echec "compte d'exécution non préparé"

psql_local() { kubectl -n "$ESPACE" exec deploy/postgresql -- psql -X -A -t -U telesoin -d telesoin -c "$1"; }
ok "changements appliqués : $(psql_local 'select count(*) from databasechangelog') ; propriétaire des tables : $(psql_local "select string_agg(distinct tableowner, ',') from pg_tables where schemaname = 'public'")"
demo="$(psql_local "select count(*) from databasechangelog where contexts like '%demo%'")"
[ "$demo" = 0 ] && ok "contexte « production » : aucun changement de démonstration appliqué" \
    || echec "$demo changements de démonstration appliqués sous le contexte « production »"
connecte="$(psql_local "select string_agg(distinct usename, ',') from pg_stat_activity where datname = 'telesoin' and backend_type = 'client backend' and usename <> 'telesoin'")"
[ "$connecte" = "telesoin_execution" ] && ok "l'API est connectée sous le seul compte d'exécution ($connecte)" \
    || echec "comptes connectés inattendus : « $connecte »"

pret="$(kubectl -n "$ESPACE" exec deploy/api -c api -- wget -q -O - http://127.0.0.1:8080/actuator/health/readiness 2>/dev/null || true)"
[ "$pret" = '{"status":"UP"}' ] && ok "API prête : $pret" || echec "API non prête : $pret"

kubectl -n "$ESPACE" port-forward service/ui 18443:8443 >/dev/null 2>&1 &
relais=$!
sleep 3
page="$(curl -s --cacert "$TRAVAIL/certificats/ca.crt" --resolve ui:18443:127.0.0.1 https://ui:18443/ | grep -o '<title>[^<]*</title>' || true)"
[ -n "$page" ] && ok "interface servie en TLS vérifié (nom « ui ») : $page" || echec "interface non servie"
statut_api="$(curl -s -o /dev/null -w '%{http_code}' --cacert "$TRAVAIL/certificats/ca.crt" --resolve ui:18443:127.0.0.1 https://ui:18443/api/openapi || true)"
case "$statut_api" in
    401|403) ok "relais /api de l'interface vers l'API : $statut_api (refus de l'API sans session, attendu)" ;;
    *) echec "relais /api : statut $statut_api" ;;
esac
csp_pod="$(curl -s -D - -o /dev/null --cacert "$TRAVAIL/certificats/ca.crt" --resolve ui:18443:127.0.0.1 https://ui:18443/ | grep -i '^content-security-policy' | tr -d '\r' || true)"
kill "$relais" 2>/dev/null || true

# La configuration montée doit être celle qu'écrirait le point d'entrée de l'image, aux mêmes variables.
attendu="$(docker run --rm --entrypoint sh -e TELESOIN_ENVIRONNEMENT=recette -e TELESOIN_VERSION=0.1.0 \
    -e TELESOIN_MEDIA_ORIGINE=wss://telesoin.local telesoin-ui:k8s-essai -c \
    '/docker-entrypoint.d/40-configuration-telesoin.sh >/dev/null && cat /etc/nginx/politique-contenu.conf /usr/share/nginx/html/assets/configuration.json')"
servi="$(kubectl -n "$ESPACE" exec deploy/ui -c ui -- cat /etc/nginx/politique-contenu.conf /usr/share/nginx/html/assets/configuration.json)"
[ "$attendu" = "$servi" ] && ok "configuration de l'interface identique à celle du point d'entrée de l'image" \
    || { diff <(echo "$attendu") <(echo "$servi") >&2 || true; echec "configuration de l'interface divergente"; }
[ -n "$csp_pod" ] && ok "politique de contenu servie : ${csp_pod:0:90}…" || echec "politique de contenu absente"

grappe_courtier="$(kubectl -n "$ESPACE" logs courtier-0 -c artemis 2>/dev/null | grep -c 'AMQ221027' || true)"
[ "${grappe_courtier:-0}" -ge 1 ] && ok "paire de courtiers reliée en TLS (AMQ221027 : pont de grappe connecté, courtier-0)" \
    || echec "pont de grappe des courtiers non connecté"
# Serveur média en grappe (ADR-0210) : les deux instances inscrites au registre de nœuds du même Redis.
noeuds="$(kubectl -n "$ESPACE" exec deploy/redis-media -c redis -- sh -c \
    'redis-cli -a "$REDIS_MOTDEPASSE" --no-auth-warning hlen nodes' 2>/dev/null | tr -d '[:space:]' || true)"
[ "${noeuds:-0}" = 2 ] && ok "serveur média en grappe : 2 instances inscrites au même Redis" \
    || echec "serveur média en grappe : ${noeuds:-0} instance(s) inscrite(s) au Redis, 2 attendues"
liens="$(kubectl -n "$ESPACE" logs deploy/api -c api 2>/dev/null | grep -i -E 'courtier|clamav|antivirus' | grep -i -E 'tls|connect|relais' | head -2 | cut -c1-160 || true)"
[ -n "$liens" ] && echo "  (journal de l'API) $liens"

# ---------------------------------------------------------------------------------------------------------------- 6
etape "6. Politiques réseau et Pod Security"
# Un pod neuf n'est soumis à ses politiques qu'une fois son adresse propagée au moteur : la sonde attend d'abord que
# le DNS (seule sortie admise à tous) réponde, puis essaie sa cible dix fois sur 30 s. Une seule réussite vaut « JOINT » :
# un refus n'est jamais un simple retard de propagation.
sonde() { # nom, étiquettes, hôte, port
    local commande="for i in \$(seq 30); do nc -z -w 2 kube-dns.kube-system.svc.cluster.local 53 && break; sleep 2; done; r=REFUSE; for i in \$(seq 10); do nc -z -w 3 $3 $4 && { r=JOINT; break; }; sleep 3; done; echo \$r"
    kubectl -n "$ESPACE" run "$1" --restart=Never --image=nginxinc/nginx-unprivileged:1.29-alpine --image-pull-policy=Never \
        --labels="$2" --overrides='{"spec":{"automountServiceAccountToken":false,"securityContext":{"runAsNonRoot":true,"runAsUser":101,"seccompProfile":{"type":"RuntimeDefault"}},"containers":[{"name":"sonde","image":"nginxinc/nginx-unprivileged:1.29-alpine","imagePullPolicy":"Never","command":["sh","-c","'"$commande"'"],"securityContext":{"allowPrivilegeEscalation":false,"readOnlyRootFilesystem":true,"capabilities":{"drop":["ALL"]}}}]}}' >/dev/null
    kubectl -n "$ESPACE" wait --for=jsonpath='{.status.phase}'=Succeeded "pod/$1" --timeout=180s >/dev/null 2>&1 || true
    kubectl -n "$ESPACE" logs "$1" 2>/dev/null | tail -1
    kubectl -n "$ESPACE" delete pod "$1" --wait=false >/dev/null 2>&1 || true
}
r="$(sonde intrus-base app=intrus postgresql 5432)"
[ "$r" = REFUSE ] && ok "pod non autorisé → postgresql:5432 : bloqué" || echec "pod non autorisé → postgresql:5432 : $r"
r="$(sonde intrus-api app=intrus api 8443)"
[ "$r" = REFUSE ] && ok "pod non autorisé → api:8443 : bloqué" || echec "pod non autorisé → api:8443 : $r"
r="$(sonde intrus-clamav app=intrus clamav 3311)"
[ "$r" = REFUSE ] && ok "pod non autorisé → clamav:3311 : bloqué" || echec "pod non autorisé → clamav:3311 : $r"
r="$(sonde temoin-api "app.kubernetes.io/name=telesoin,app.kubernetes.io/instance=telesoin,app.kubernetes.io/component=api" postgresql 5432)"
[ "$r" = JOINT ] && ok "témoin aux étiquettes de l'API → postgresql:5432 : joint (la politique distingue, elle n'isole pas tout)" \
    || echec "témoin aux étiquettes de l'API → postgresql:5432 : $r"
if kubectl -n "$ESPACE" run privilegie --restart=Never --image=nginxinc/nginx-unprivileged:1.29-alpine \
    --image-pull-policy=Never --privileged >"$TRAVAIL/privilegie.txt" 2>&1; then
    kubectl -n "$ESPACE" delete pod privilegie --wait=false >/dev/null 2>&1 || true
    echec "pod privilégié admis dans l'espace de noms"
else
    ok "pod privilégié refusé : $(grep -o 'violates PodSecurity "restricted:[^"]*"' "$TRAVAIL/privilegie.txt" | head -1)"
fi

etape "Bilan"
kubectl -n "$ESPACE" get deploy,statefulset,job,hpa,pdb,networkpolicy
if [ "$echecs" = 0 ]; then echo "Vérification du chart réussie."; else echo "$echecs échec(s)." >&2; fi
exit "$echecs"
