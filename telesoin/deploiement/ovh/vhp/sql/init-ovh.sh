#!/bin/bash
# ---------------------------------------------------------------------------
# VHP sur OVH — préparation de la base VHP (service sql-init, vague 1 ; US-639, ADR-0241).
#
# 1. Applique les scripts générés par vhp-deploiement (sql/genere/local : base, schémas, comptes, politique de
#    locataire, droits), copiés à côté de ce fichier dans genere/ au dépôt de la version. Ils sont idempotents.
#    Ils créent chaque connexion avec un mot de passe unique de premier passage, MOT_DE_PASSE_MODULES_DEV.
# 2. Donne ensuite à chaque connexion déployée SON mot de passe (MDP_<CONNEXION>, comptes-sql.env, tiré sur l'hôte),
#    et désactive toutes les autres : le mot de passe commun du générateur ne sert jamais à se connecter.
#
# Aucun secret en argument : sqlcmd lit SQLCMDPASSWORD et les variables de script dans l'environnement.
# ---------------------------------------------------------------------------
set -euo pipefail

sqlcmd=/opt/mssql-tools18/bin/sqlcmd
export SQLCMDPASSWORD="${MSSQL_SA_PASSWORD:?}"
: "${MOT_DE_PASSE_MODULES_DEV:?premier mot de passe absent de comptes-sql.env}"
connexion=(-S vhp-sql -U sa -C -b -I)

for tentative in $(seq 1 60); do
  "$sqlcmd" "${connexion[@]}" -Q "SELECT 1" >/dev/null 2>&1 && break
  echo "SQL Server pas encore prêt (${tentative}/60)…"
  sleep 2
done

"$sqlcmd" "${connexion[@]}" -d master -i /scripts/genere/00-base.sql
for script in /scripts/genere/10-*.sql /scripts/genere/20-*.sql /scripts/genere/30-*.sql /scripts/genere/40-*.sql; do
  echo ">> ${script##*/}"
  "$sqlcmd" "${connexion[@]}" -d VHP -i "$script"
done

# Connexions déployées : celles dont comptes-sql.env donne un mot de passe (MDP_VHP_APP_VHP, MDP_VHP_MIGR_VHP…).
deployees=$(env | sed -n 's/^MDP_\(VHP_[A-Z_]*\)=.*/\1/p' | sort)
toutes=$("$sqlcmd" "${connexion[@]}" -d master -h -1 -W -Q \
  "SET NOCOUNT ON; SELECT name FROM sys.sql_logins WHERE name LIKE 'VHP[_]APP[_]%' OR name LIKE 'VHP[_]MIGR[_]%'")

for login in $toutes; do
  if grep -qx "$login" <<<"$deployees"; then
    "$sqlcmd" "${connexion[@]}" -d master -Q "ALTER LOGIN [$login] WITH PASSWORD = N'\$(MDP_$login)'; ALTER LOGIN [$login] ENABLE;"
    echo "connexion $login : mot de passe propre, active"
  else
    "$sqlcmd" "${connexion[@]}" -d master -Q "ALTER LOGIN [$login] DISABLE;"
    echo "connexion $login : désactivée (module non déployé sur OVH)"
  fi
done
