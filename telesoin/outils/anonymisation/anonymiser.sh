#!/bin/sh
# ---------------------------------------------------------------------------
# Anonymise une COPIE de la base pour un environnement de test ou de formation (Devis 16.12, ADR-0086, US-474,
# ADR-0135).
#
#   TELESOIN_ANONYMISATION_BASE=<nom de la base> anonymiser.sh [liste.conf ...]
#
# Sans argument, deux listes : champs-identifiants.conf (renseignements identifiants et identifiants de connexion)
# et textes-libres.conf (textes libres réels, liste à arrêter avec l'organisme). Avec des arguments, ces listes-là,
# dans l'ordre.
#
# À lancer sur la copie, dans la zone de production, sous le compte propriétaire du schéma, avant tout transfert
# (procédure : 05_gouvernance/19_environnements_de_test_et_de_formation.md). Le nom de la base doit être répété dans
# TELESOIN_ANONYMISATION_BASE : un appel par erreur sur la base de production n'anonymise rien. Les variables PG*
# (PGHOST, PGUSER, PGPASSWORD…) désignent la connexion.
#
# En une transaction : chaque colonne des listes est remplacée selon son traitement — une même valeur d'origine
# reçoit partout la même valeur anonyme (sel aléatoire propre à l'exécution, jamais conservé) —; les déclencheurs
# d'ajout seul sont levés pour la seule durée de la transaction : par session_replication_role sous un
# super-utilisateur, sinon table par table par le propriétaire du schéma (Azure Flexible Server, ADR-0134), et
# rétablis avant la validation. Les identifiants de connexion (traitement « identifiant ») changent aussi dans les
# colonnes qui les référencent par clé étrangère; ces clés sont reposées, donc revérifiées, avant la validation.
# Une colonne absente de la base fait tout échouer. Rien n'est écrit si une étape échoue.
# ---------------------------------------------------------------------------
set -eu

ici="$(dirname "$0")"
if [ "$#" -eq 0 ]; then
    set -- "$ici/champs-identifiants.conf" "$ici/textes-libres.conf"
fi
: "${TELESOIN_ANONYMISATION_BASE:?nom de la base à anonymiser requis (TELESOIN_ANONYMISATION_BASE)}"
for champs in "$@"; do
    [ -r "$champs" ] || { echo "Liste des champs illisible : $champs" >&2; exit 64; }
done

instructions="$(mktemp)"
lignes="$(mktemp)"
trap 'rm -f "$instructions" "$lignes"' EXIT
cat "$@" | grep -v '^[[:space:]]*\(#\|$\)' > "$lignes" || true
cat "$ici/fonctions.sql" > "$instructions"
while read -r table colonne traitement; do
    case "$traitement" in
        nam|nom|prenom|date|courriel|telephone|texte|vide|identifiant|initiales) ;;
        *) echo "Traitement inconnu « $traitement » pour $table.$colonne." >&2; exit 65 ;;
    esac
    case "$table$colonne" in
        *[!a-z0-9_*]*|"") echo "Nom de table ou de colonne refusé : $table.$colonne" >&2; exit 65 ;;
    esac
    case "$table$colonne" in
        *\**) echo "select pg_temp.anonymiser_selon('$table', '$colonne', '$traitement');" >> "$instructions" ;;
        *) echo "select pg_temp.anonymiser('$table', '$colonne', '$traitement');" >> "$instructions" ;;
    esac
done < "$lignes"
printf 'select pg_temp.reposer_les_cles_etrangeres();\nselect pg_temp.retablir_les_declencheurs();\n' >> "$instructions"
printf 'select pg_temp.verifier_l_anonymisation();\ncommit;\n' >> "$instructions"

psql -X -q -v ON_ERROR_STOP=1 -v base="$TELESOIN_ANONYMISATION_BASE" -f "$instructions"
echo "Base « $TELESOIN_ANONYMISATION_BASE » anonymisée selon : $*. Ré-estampiller son environnement avant usage."
