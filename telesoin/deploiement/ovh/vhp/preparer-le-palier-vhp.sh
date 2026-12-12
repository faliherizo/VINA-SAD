#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# VHP sur OVH — tirage des secrets du palier (US-639, ADR-0241).
#
# Exécuté SUR l'hôte, par la personne qui l'exploite, une seule fois avant la vague 1 : rien n'est affiché, rien ne
# sort de l'hôte, rien n'entre dans git. Calqué sur ../preparer-le-palier.sh (Télésoin).
#
#   bash preparer-le-palier-vhp.sh            # crée ~/vhp/secrets s'il n'existe pas ; refuse sinon
#
# Les conteneurs VHP tournent sous l'UID de deploy (user: VHP_UID:VHP_GID) : les fichiers restent en 0600, lisibles par
# eux seuls, sans sudo. ~ est en 0750 : aucun autre compte de l'hôte ne traverse ~/vhp.
# Les secrets des clients Keycloak (vhp.plateforme.client.jeton.secret) sont tirés ici, puis posés dans le royaume par
# keycloak/configurer-royaume-vhp.sh (vague 1) : Keycloak ne les génère pas.
# ---------------------------------------------------------------------------
set -euo pipefail
umask 077

racine="${HOME}/vhp"
secrets="${racine}/secrets"
if [[ -e "$secrets" ]]; then
  echo "$secrets existe déjà : palier déjà préparé, rien n'est fait (ses secrets protègent une base)." >&2
  exit 1
fi
mkdir -p "$secrets"

hex() { openssl rand -hex "$1"; }
# SQL Server exige majuscule, minuscule, chiffre et symbole (CHECK_POLICY) : préfixe fixe, corps aléatoire.
mdp_sql() { printf 'Vh1-%s' "$(hex 18)"; }
fichier() { printf '%s' "$2" > "$1"; chmod 0600 "$1"; }

# Services déployés : schéma SQL ↔ dossier configtree.
services="plateforme:VHP absences:ABSENCES audit:AUDIT document:DOCUMENT notification:NOTIFICATION
          integration:INTEGRATION patient:PATIENT"

# --- SQL Server -------------------------------------------------------------------------------------------------
fichier "$secrets/sql.env" "MSSQL_SA_PASSWORD=$(mdp_sql)"$'\n'
comptes="MOT_DE_PASSE_MODULES_DEV=$(mdp_sql)"$'\n'
for paire in $services; do
  nom="${paire%%:*}"; schema="${paire##*:}"
  app="$(mdp_sql)"; migr="$(mdp_sql)"
  comptes+="MDP_VHP_APP_${schema}=${app}"$'\n'"MDP_VHP_MIGR_${schema}=${migr}"$'\n'
  if [[ "$nom" == plateforme ]]; then cible="vhp"; else cible="$nom"; fi
  fichier "$secrets/migration-${cible}.env" "LIQUIBASE_COMMAND_PASSWORD=${migr}"$'\n'
  rep="$secrets/${nom}-api"; mkdir -p "$rep"
  fichier "$rep/spring.datasource.password" "$app"
done
fichier "$secrets/comptes-sql.env" "$comptes"

# --- Clients Keycloak du royaume vhp (client credentials vers plateforme-api) -------------------------------------
for nom in absences audit document notification integration patient; do
  fichier "$secrets/${nom}-api/vhp.plateforme.client.jeton.secret" "$(hex 32)"
done

# --- Clés de chiffrement applicatif (vhp-chiffrement : cle-v<N> = 32 octets en Base64, version-courante) ----------
for nom in notification integration patient; do
  fichier "$secrets/${nom}-api/cle-v1" "$(openssl rand -base64 32)"
  fichier "$secrets/${nom}-api/version-courante" "1"
done

# --- BFF : clé private_key_jwt (la publique va au client Keycloak), Redis, client plateforme du portail -----------
redis="$(hex 24)"
fichier "$secrets/redis.env" "REDIS_MOT_DE_PASSE=${redis}"$'\n'
for bff in portail-bff console-bff; do
  rep="$secrets/$bff"; mkdir -p "$rep"
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$rep/cle-privee-jwt" 2>/dev/null
  chmod 0600 "$rep/cle-privee-jwt"
  openssl pkey -in "$rep/cle-privee-jwt" -pubout -out "$racine/${bff}-cle-publique.pem"
  fichier "$rep/spring.data.redis.password" "$redis"
done
fichier "$secrets/portail-bff/vhp.plateforme.client.jeton.secret" "$(hex 32)"

# --- Stockage Blob émulé (Azurite) : compte propre, jamais la clé publique documentée de l'émulateur ----------------
cle_blob="$(openssl rand -base64 64 | tr -d '\n')"
fichier "$secrets/stockage.env" "AZURITE_ACCOUNTS=vhpdocuments:${cle_blob}"$'\n'
fichier "$secrets/document-api/vhp.document.stockage.nom-compte" "vhpdocuments"
fichier "$secrets/document-api/vhp.document.stockage.cle-compte" "$cle_blob"

# --- MLLP d'integration-api : autorité de démonstration propre au palier ---------------------------------------
rep="$secrets/integration-api"; tmp="$(mktemp -d)"
openssl req -x509 -newkey rsa:2048 -nodes -days 825 -subj "/CN=VHP OVH demo MLLP CA" \
  -keyout "$tmp/ca.key" -out "$rep/mllp-autorites-clientes.pem" 2>/dev/null
openssl req -newkey rsa:2048 -nodes -subj "/CN=vhp-integration-api" \
  -keyout "$rep/mllp-cle-privee.pem" -out "$tmp/srv.csr" 2>/dev/null
openssl x509 -req -in "$tmp/srv.csr" -CA "$rep/mllp-autorites-clientes.pem" -CAkey "$tmp/ca.key" \
  -CAcreateserial -CAserial "$tmp/ca.srl" -days 825 -out "$rep/mllp-certificat.pem" 2>/dev/null
mv "$tmp/ca.key" "$racine/mllp-autorite-demo.key"
: > "$tmp/index.txt"
printf '[ca]\ndefault_ca=d\n[d]\ndatabase=%s/index.txt\ndefault_md=sha256\ndefault_crl_days=825\n' "$tmp" > "$tmp/ca.cnf"
openssl ca -gencrl -config "$tmp/ca.cnf" -keyfile "$racine/mllp-autorite-demo.key" \
  -cert "$rep/mllp-autorites-clientes.pem" -out "$rep/mllp-revocations.crl" 2>/dev/null \
  || echo "CRL non générée : à produire avant la sous-vague 3c (integration-api)." >&2
chmod 0600 "$rep"/* "$racine/mllp-autorite-demo.key"; rm -rf "$tmp"

# --- Bancs (vague 6) --------------------------------------------------------------------------------------------
vip="$(hex 24)"; vpo="$(hex 24)"
fichier "$secrets/bancs-base.env" "POSTGRES_PASSWORD=$(hex 24)"$'\n'"MDP_VINA_INDEX_PATIENT=${vip}"$'\n'"MDP_VINA_POUSSEE=${vpo}"$'\n'
fichier "$secrets/index-patient.env" "VIP_BD_MOT_DE_PASSE=${vip}"$'\n'"VIP_JETON_ADMINISTRATION=$(hex 32)"$'\n'
fichier "$secrets/poussee.env" "VINA_POUSSEE_BD_MOT_DE_PASSE=${vpo}"$'\n'"VINA_POUSSEE_BANC_JETON=$(hex 32)"$'\n'
fichier "$secrets/banc-hl7.env" "VBH_JETON_API=$(hex 32)"$'\n'

echo "Secrets du palier VHP tirés dans $secrets (0600). Rien n'a été affiché."
