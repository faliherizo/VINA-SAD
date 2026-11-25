#!/bin/sh
# ---------------------------------------------------------------------------
# Preuve d'immuabilité du coffre (ADR-0107, Devis 13.7 « démontrer périodiquement », 17.4), à rejouer à
# chaque exercice de restauration. Sur un fichier de sauvegarde RÉEL — le premier fichier de données de la
# dernière sauvegarde complète —, et avec le compte RACINE du coffre, le plus puissant qui soit :
#
#   1. la version est sous verrou COMPLIANCE, d'échéance future;
#   2. son contenu est chiffré (en-tête « Salted__ » d'aes-256-cbc) : aucune donnée en clair au coffre;
#   3. la supprimer (même en demandant le contournement du verrou) est refusé;
#   4. lever son verrou, ou le faire passer en mode « gouvernance » (levable), est refusé;
#   5. l'écraser ne fait qu'ajouter une version : l'originale reste intacte, octet pour octet (SHA-256),
#      puis elle est remise en version courante — la reprise après une altération par rançongiciel;
#   6. supprimer le seau est refusé.
#
# Chaque étape écrit « PREUVE <n> réussie » ou « PREUVE <n> ÉCHEC »; le code de sortie est non nul au
# premier échec. Mêmes variables que preparer-le-coffre.sh, plus PGBACKREST_REPO1_PATH (/telesoin).
# ---------------------------------------------------------------------------
set -eu

: "${TELESOIN_COFFRE_ADRESSE:?adresse du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_CLE:?clé du compte racine du coffre requise}"
: "${TELESOIN_COFFRE_RACINE_SECRET:?secret du compte racine du coffre requis}"
: "${TELESOIN_COFFRE_SEAU:?nom du seau requis}"
depot="${PGBACKREST_REPO1_PATH:-/telesoin}"

hote="${TELESOIN_COFFRE_ADRESSE#*://}"
schema="${TELESOIN_COFFRE_ADRESSE%%://*}"
export MC_HOST_coffre="$schema://$TELESOIN_COFFRE_RACINE_CLE:$TELESOIN_COFFRE_RACINE_SECRET@$hote"
seau="coffre/$TELESOIN_COFFRE_SEAU"

reussie() { echo "PREUVE $1 réussie : $2"; }
echec() { echo "PREUVE $1 ÉCHEC : $2" >&2; exit 1; }
# Le refus doit venir du verrou (« WORM protected ») : une commande mal formée échoue aussi, sans rien prouver.
doit_echouer() {
    etape="$1"; libelle="$2"; shift 2
    if sortie="$("$@" 2>&1)"; then
        echec "$etape" "$libelle a été ACCEPTÉ"
    fi
    case "$sortie" in
        *"WORM protected"*) reussie "$etape" "refus par le verrou — $libelle" ;;
        *) echec "$etape" "$libelle a échoué pour une autre raison que le verrou : $sortie" ;;
    esac
}
empreinte() { mc cat --version-id "$1" "$2" | sha256sum | cut -d' ' -f1; }

objet="$(mc find "$seau${depot}/backup" --name 'PG_VERSION*' | sort | tail -n 1)"
[ -n "$objet" ] || echec 0 "aucune sauvegarde complète trouvée sous $seau${depot}/backup"
# La version la plus ancienne : celle que pgBackRest a déposée, non une copie laissée par une preuve précédente.
version="$(mc ls --versions --json "$objet" | jq -rs 'sort_by(.lastModified) | .[0].versionId')"
echo "Objet éprouvé : $objet (version $version)"

retention="$(mc retention info --json --version-id "$version" "$objet")"
mode="$(echo "$retention" | jq -r '.mode')"
echeance="$(echo "$retention" | jq -r '.until')"
[ "$mode" = "COMPLIANCE" ] || echec 1 "mode de verrou « $mode », COMPLIANCE attendu"
[ "$(date -u -d "$(echo "$echeance" | sed 's/T/ /; s/\..*//; s/Z$//')" +%s)" -gt "$(date -u +%s)" ] \
    || echec 1 "échéance $echeance déjà passée"
reussie 1 "verrou COMPLIANCE jusqu'au $echeance"

entete="$(mc cat --version-id "$version" "$objet" | head -c 8)"
[ "$entete" = "Salted__" ] || echec 2 "contenu non chiffré (en-tête « $entete »)"
reussie 2 "contenu chiffré aes-256-cbc (en-tête Salted__)"

doit_echouer 3 "la suppression de la version" mc rm --version-id "$version" "$objet"
doit_echouer 3 "la suppression avec contournement du verrou" mc rm --bypass --version-id "$version" "$objet"

doit_echouer 4 "la levée du verrou" mc retention clear --version-id "$version" "$objet"
doit_echouer 4 "le passage en mode gouvernance" mc retention set --version-id "$version" GOVERNANCE 1d "$objet"

avant="$(empreinte "$version" "$objet")"
echo "contenu altéré par un tiers malveillant" | mc pipe "$objet" >/dev/null
courante="$(mc stat --json "$objet" | jq -r '.versionID')"
[ "$courante" != "$version" ] || echec 5 "l'écrasement a remplacé la version au lieu d'en ajouter une"
[ "$(empreinte "$version" "$objet")" = "$avant" ] || echec 5 "la version originale a changé après écrasement"
mc cat --version-id "$version" "$objet" | mc pipe "$objet" >/dev/null
[ "$(mc cat "$objet" | sha256sum | cut -d' ' -f1)" = "$avant" ] || echec 5 "l'originale n'a pas pu être remise"
reussie 5 "l'écrasement ajoute la version $courante; l'originale reste intacte (SHA-256 $avant) et redevient courante"

doit_echouer 6 "la suppression du seau" mc rb --force --dangerous "$seau"

echo "Immuabilité éprouvée sur $TELESOIN_COFFRE_SEAU."
