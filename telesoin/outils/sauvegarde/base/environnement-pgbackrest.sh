#!/bin/sh
# ---------------------------------------------------------------------------
# Inclus par les scripts de la base (ADR-0107). Deux garanties avant tout appel à pgBackRest :
#
#  - une variable PGBACKREST_* vide est retirée : compose les déclare toutes, vides quand le .env ne les
#    renseigne pas, et pgBackRest refuserait une option sans valeur au lieu de l'ignorer;
#  - une sauvegarde n'est jamais écrite en clair : sans chiffrement aes-256-cbc et sa phrase secrète,
#    le script s'arrête plutôt que de déposer au coffre des données de santé lisibles (Devis 17.4).
# ---------------------------------------------------------------------------

for variable in $(env | sed -n 's/^\(PGBACKREST_[A-Z0-9_]*\)=$/\1/p'); do
    unset "$variable"
done

exiger_le_chiffrement() {
    if [ "${PGBACKREST_REPO1_CIPHER_TYPE:-none}" != "aes-256-cbc" ] || [ -z "${PGBACKREST_REPO1_CIPHER_PASS:-}" ]; then
        echo "Sauvegarde refusée : le dépôt doit être chiffré (PGBACKREST_REPO1_CIPHER_TYPE=aes-256-cbc et" \
             "PGBACKREST_REPO1_CIPHER_PASS renseignés)." >&2
        exit 64
    fi
    if [ -z "${PGBACKREST_STANZA:-}" ] || [ -z "${PGBACKREST_REPO1_S3_BUCKET:-}" ]; then
        echo "Sauvegarde refusée : PGBACKREST_STANZA et PGBACKREST_REPO1_S3_BUCKET doivent être renseignés." >&2
        exit 64
    fi
}
