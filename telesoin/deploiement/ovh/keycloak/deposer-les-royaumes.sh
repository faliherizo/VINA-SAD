#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Fournisseur d'identités de DÉMONSTRATION du serveur OVH : les royaumes Télésoin du Keycloak de VinaSign
# (US-631, ADR-0235; docs/deploiement/01-ovh-vps.md § 12). Depuis un poste, dans telesoin/ :
#
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> importer
#       sauvegarde de tous les royaumes, puis royaumes « telesoin-* », comptes de démonstration, secrets des clients
#       et thème; idempotent, rejouable : un royaume présent est mis à jour, ses comptes et leurs facteurs restent.
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> reinitialiser <royaume> <identifiant>...
#       remet des comptes de démonstration à leur état initial (e2e : réinscription du code TOTP de inf.cote).
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> monter-le-theme
#       UNE FOIS : recrée vinasign-keycloak avec le thème monté (seul redémarrage permis, ADR-0235).
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> declarer-les-fournisseurs
#       déclare, dans Télésoin, le fournisseur de SQ-CN et de SQ-AT (émetteur, client, « env:TELESOIN_OIDC_DEMO_* »,
#       MFA exigée du fournisseur). Compte d'exploitation de la démonstration : TELESOIN_EXPLOITATION_IDENTIFIANT
#       (défaut « exploitation ») et TELESOIN_EXPLOITATION_MOT_DE_PASSE, lu de l'environnement, jamais affiché.
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> declarer-l-identite-numerique
#       US-649 (ADR-0264) : déclare et active, pour SQ-CN et SQ-AT, l'identité numérique citoyenne SIMULÉE (royaume
#       « telesoin-citoyen », « env:TELESOIN_OIDC_DEMO_CITOYEN », échelle urn:vina:sqin-simule:garantie:1 à 3,
#       minimum 2). Même compte d'exploitation que ci-dessus. Ce n'est pas le service gouvernemental.
#   deploiement/ovh/keycloak/deposer-les-royaumes.sh deploy@<hôte> declarer-le-cisss-de-demonstration
#       US-639 (ADR-0271) : inscrit l'établissement CISSS-DEMO, que VHP contrôle (TELESOIN_VHP_RATTACHEMENTS), ouvre son
#       administrateur « admin-tenant » (compte du royaume « vhp ») et déclare ce royaume pour fournisseur. Un
#       établissement à part : une panne de VHP ne ferme pas la démonstration principale. Rejouable.
#
# Rien n'est construit ni versionné sur l'hôte : le dossier deploiement/ovh/keycloak y est recopié dans
# ~/telesoin/keycloak/depot, puis importer-sur-l-hote.sh y est exécuté. Les secrets (mot de passe et graine TOTP des
# comptes, secrets des clients) sont tirés sur l'hôte et n'en sortent pas.
# ---------------------------------------------------------------------------
set -euo pipefail

if [ "$#" -lt 2 ]; then
    sed -n '2,29p' "$0" >&2
    exit 64
fi
HOTE="$1"
ORDRE="$2"
shift 2

ICI="$(cd "$(dirname "$0")" && pwd)"
SSH=(ssh -o BatchMode=yes -o ConnectTimeout=20 "$HOTE")
# Le tilde est voulu littéral : c'est le shell de l'hôte distant qui le développe, dans son propre répertoire personnel.
# shellcheck disable=SC2088
DEPOT_DISTANT='~/telesoin/keycloak/depot'
TELESOIN="${TELESOIN_ADRESSE:-https://telesoin.vinaitsolution.com}"
EMETTEUR="${TELESOIN_EMETTEUR_DEMO:-https://id.vinasign.vinaitsolution.com}"

deposer() {
    "${SSH[@]}" "umask 077; mkdir -p $DEPOT_DISTANT && rm -rf $DEPOT_DISTANT/* && chmod 700 ~/telesoin/keycloak"
    tar -C "$ICI" -cf - royaumes theme utilisateurs-de-demonstration.json importer-sur-l-hote.sh \
        docker-compose.theme-telesoin.yml | "${SSH[@]}" "tar -C $DEPOT_DISTANT -xf -"
}

sur_l_hote() {
    deposer
    "${SSH[@]}" "bash $DEPOT_DISTANT/importer-sur-l-hote.sh $DEPOT_DISTANT $*"
}

ouvrir_la_session_d_exploitation() { # $1 dossier des témoins
    local temoins="$1"
    curl -sS -o /dev/null -c "$temoins/jar" -b "$temoins/jar" "$TELESOIN/api/session" || true
    # Le mot de passe passe par l'entrée standard de curl, jamais par sa ligne de commande.
    python3 -c 'import json,os; print(json.dumps({"identifiant": os.environ.get("TELESOIN_EXPLOITATION_IDENTIFIANT", "exploitation"), "motDePasse": os.environ["TELESOIN_EXPLOITATION_MOT_DE_PASSE"]}))' \
        | curl -sS -f -o /dev/null -c "$temoins/jar" -b "$temoins/jar" -H 'Content-Type: application/json' \
            -H "X-XSRF-TOKEN: $(jeton)" --data @- "$TELESOIN/api/session"
    curl -sS -o /dev/null -c "$temoins/jar" -b "$temoins/jar" "$TELESOIN/api/session"
}

jeton() { awk '$6 == "XSRF-TOKEN" { print $7 }' "$temoins/jar" | tail -1; }

declarer() {
    : "${TELESOIN_EXPLOITATION_MOT_DE_PASSE:?mot de passe du compte d’exploitation de la démonstration, par l’environnement}"
    local entree
    temoins="$(mktemp -d)"
    trap 'rm -rf "$temoins"' RETURN
    ouvrir_la_session_d_exploitation "$temoins"
    for entree in "SQ-CN|telesoin-sq-cn|Santé Québec — Capitale-Nationale (démonstration)" \
                  "SQ-AT|telesoin-sq-at|Santé Québec — Abitibi-Témiscamingue (démonstration)"; do
        IFS='|' read -r code royaume libelle <<< "$entree"
        local variable="TELESOIN_OIDC_DEMO_${code//-/_}"
        statut="$(python3 -c 'import json,sys; print(json.dumps({"libelle": sys.argv[1], "emetteur": sys.argv[2], "identifiantClient": "telesoin", "referenceDuSecret": "env:" + sys.argv[3], "revendicationDIdentifiant": "preferred_username", "portees": [], "mfaExigeeDuFournisseur": True, "active": True}))' \
            "$libelle" "$EMETTEUR/realms/$royaume" "$variable" \
            | curl -sS -o /dev/null -w '%{http_code}' -c "$temoins/jar" -b "$temoins/jar" -X PUT \
                -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $(jeton)" --data @- \
                "$TELESOIN/api/exploitation/etablissements/$code/federation")"
        echo "Fournisseur de $code ($EMETTEUR/realms/$royaume, env:$variable, MFA exigée) : HTTP $statut"
        [ "$statut" = 200 ] || exit 1
    done
}

declarer_l_identite_numerique() {
    : "${TELESOIN_EXPLOITATION_MOT_DE_PASSE:?mot de passe du compte d’exploitation de la démonstration, par l’environnement}"
    local code statut
    temoins="$(mktemp -d)"
    trap 'rm -rf "$temoins"' RETURN
    ouvrir_la_session_d_exploitation "$temoins"
    for code in SQ-CN SQ-AT; do
        statut="$(python3 -c 'import json,sys; print(json.dumps({"libelle": "VINA Identité citoyenne (simulation)", "emetteur": sys.argv[1], "identifiantClient": "telesoin", "referenceDuSecret": "env:TELESOIN_OIDC_DEMO_CITOYEN", "portees": [], "niveauxDeGarantie": ["urn:vina:sqin-simule:garantie:1", "urn:vina:sqin-simule:garantie:2", "urn:vina:sqin-simule:garantie:3"], "garantieMinimale": "urn:vina:sqin-simule:garantie:2", "active": True}))' \
            "$EMETTEUR/realms/telesoin-citoyen" \
            | curl -sS -o /dev/null -w '%{http_code}' -c "$temoins/jar" -b "$temoins/jar" -X PUT \
                -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $(jeton)" --data @- \
                "$TELESOIN/api/exploitation/etablissements/$code/federation-citoyenne")"
        echo "Identité numérique simulée de $code ($EMETTEUR/realms/telesoin-citoyen, minimum garantie:2) : HTTP $statut"
        [ "$statut" = 200 ] || exit 1
    done
}

ecrire_a_l_exploitation() { # $1 méthode, $2 chemin, corps JSON sur l'entrée standard; rend le code HTTP
    curl -sS -o /dev/null -w '%{http_code}' -c "$temoins/jar" -b "$temoins/jar" -X "$1" \
        -H 'Content-Type: application/json' -H "X-XSRF-TOKEN: $(jeton)" --data @- \
        "$TELESOIN/api/exploitation/etablissements$2"
}

declarer_le_cisss_de_demonstration() {
    : "${TELESOIN_EXPLOITATION_MOT_DE_PASSE:?mot de passe du compte d’exploitation de la démonstration, par l’environnement}"
    local existant comptes statut
    temoins="$(mktemp -d)"
    trap 'rm -rf "$temoins"' RETURN
    ouvrir_la_session_d_exploitation "$temoins"
    existant="$(curl -sS -f -b "$temoins/jar" "$TELESOIN/api/exploitation/etablissements")"
    if [[ "$existant" != *'"CISSS-DEMO"'* ]]; then
        statut="$(printf '{"code":"CISSS-DEMO","nom":"CISSS de démonstration","enPreparation":false}' \
            | ecrire_a_l_exploitation POST '')"
        echo "Établissement CISSS-DEMO : HTTP $statut"
        [ "$statut" = 201 ] || exit 1
    fi
    comptes="$(curl -sS -f -b "$temoins/jar" "$TELESOIN/api/exploitation/etablissements/CISSS-DEMO/administrateurs")"
    if [[ "$comptes" != *'"admin-tenant"'* ]]; then
        # Le mot de passe provisoire ne sert jamais : la connexion passe par VHP. Tiré au sort, jamais affiché.
        statut="$(python3 -c 'import json,secrets; print(json.dumps({"identifiant": "admin-tenant", "nomAffichage": "Administration du CISSS de démonstration", "motDePasseProvisoire": "Pv-9" + secrets.token_urlsafe(24)}))' \
            | ecrire_a_l_exploitation POST /CISSS-DEMO/administrateurs)"
        echo "Administrateur admin-tenant : HTTP $statut"
        [ "$statut" = 201 ] || exit 1
    fi
    statut="$(python3 -c 'import json,sys; print(json.dumps({"libelle": "VHP — CISSS de démonstration", "emetteur": sys.argv[1], "identifiantClient": "vhp-sad-web", "referenceDuSecret": "env:TELESOIN_OIDC_DEMO_VHP", "revendicationDIdentifiant": "preferred_username", "portees": [], "mfaExigeeDuFournisseur": True, "active": True}))' \
        "$EMETTEUR/realms/vhp" | ecrire_a_l_exploitation PUT /CISSS-DEMO/federation)"
    echo "Fournisseur de CISSS-DEMO ($EMETTEUR/realms/vhp, MFA exigée) : HTTP $statut"
    [ "$statut" = 200 ] || exit 1
}

case "$ORDRE" in
    importer|monter-le-theme) sur_l_hote "$ORDRE" ;;
    reinitialiser) sur_l_hote reinitialiser "$@" ;;
    declarer-les-fournisseurs) declarer ;;
    declarer-l-identite-numerique) declarer_l_identite_numerique ;;
    declarer-le-cisss-de-demonstration) declarer_le_cisss_de_demonstration ;;
    *) echo "Ordre inconnu : $ORDRE (importer, reinitialiser, monter-le-theme, declarer-les-fournisseurs, declarer-l-identite-numerique, declarer-le-cisss-de-demonstration)" >&2; exit 64 ;;
esac
