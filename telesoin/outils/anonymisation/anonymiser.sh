#!/bin/sh
# ---------------------------------------------------------------------------
# Anonymise une COPIE de la base pour un environnement de test ou de formation (Devis 16.12, ADR-0086, US-474).
#
#   TELESOIN_ANONYMISATION_BASE=<nom de la base> anonymiser.sh [champs-identifiants.conf]
#
# À lancer sur la copie, dans la zone de production, sous le compte propriétaire du schéma, avant tout transfert
# (procédure : 05_gouvernance/19_environnements_de_test_et_de_formation.md). Le nom de la base doit être répété dans
# TELESOIN_ANONYMISATION_BASE : un appel par erreur sur la base de production n'anonymise rien. Les variables PG*
# (PGHOST, PGUSER, PGPASSWORD…) désignent la connexion.
#
# En une transaction : chaque colonne de la liste est remplacée selon son traitement — une même valeur d'origine
# reçoit partout la même valeur anonyme (sel aléatoire propre à l'exécution, jamais conservé) —; les déclencheurs
# d'ajout seul sont levés pour la seule durée de la transaction : par session_replication_role sous un
# super-utilisateur, sinon table par table par le propriétaire du schéma (Azure Flexible Server, ADR-0134), et
# rétablis avant la validation. Une colonne absente de la base fait tout échouer. Rien n'est écrit si une étape échoue.
# ---------------------------------------------------------------------------
set -eu

champs="${1:-$(dirname "$0")/champs-identifiants.conf}"
: "${TELESOIN_ANONYMISATION_BASE:?nom de la base à anonymiser requis (TELESOIN_ANONYMISATION_BASE)}"
[ -r "$champs" ] || { echo "Liste des champs illisible : $champs" >&2; exit 64; }

instructions="$(mktemp)"
lignes="$(mktemp)"
trap 'rm -f "$instructions" "$lignes"' EXIT
grep -v '^[[:space:]]*\(#\|$\)' "$champs" > "$lignes" || true
cat "$(dirname "$0")/fonctions.sql" > "$instructions"
while read -r table colonne traitement; do
    case "$traitement" in
        nam|nom|prenom|date|courriel|telephone|texte|vide) ;;
        *) echo "Traitement inconnu « $traitement » pour $table.$colonne." >&2; exit 65 ;;
    esac
    case "$table$colonne" in
        *[!a-z0-9_]*|"") echo "Nom de table ou de colonne refusé : $table.$colonne" >&2; exit 65 ;;
    esac
    echo "select pg_temp.anonymiser('$table', '$colonne', '$traitement');" >> "$instructions"
done < "$lignes"
printf 'select pg_temp.retablir_les_declencheurs();\nselect pg_temp.verifier_l_anonymisation();\ncommit;\n' >> "$instructions"

psql -X -q -v ON_ERROR_STOP=1 -v base="$TELESOIN_ANONYMISATION_BASE" -f "$instructions"
echo "Base « $TELESOIN_ANONYMISATION_BASE » anonymisée selon $champs. Ré-estampiller son environnement avant usage."
