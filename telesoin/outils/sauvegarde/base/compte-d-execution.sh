#!/bin/sh
# ---------------------------------------------------------------------------
# Compte d'EXÉCUTION de l'API, distinct du compte propriétaire du schéma (Devis 18.11, ADR-0114).
#
#   compte-d-execution.sh
#
# Se connecte en propriétaire (TELESOIN_BD_UTILISATEUR, qui exécute les migrations) et crée ou remet en
# conformité TELESOIN_BD_EXECUTION_UTILISATEUR : connexion seule, aucun attribut d'administration, aucune
# appartenance autre que telesoin_application (droits de lecture et d'écriture des lignes, ADR-0090), ni
# création d'objets, ni tables temporaires.
#
# Rejouable : sur une base neuve (avant les migrations) comme sur une base existante (après elles); rejoué
# avec un autre mot de passe, il le change. Le mot de passe est lu de l'environnement, jamais d'un argument.
# ---------------------------------------------------------------------------
set -eu

proprietaire="${TELESOIN_BD_UTILISATEUR:-telesoin}"
base="${TELESOIN_BD_NOM:-telesoin}"
export TELESOIN_BD_EXECUTION_UTILISATEUR="${TELESOIN_BD_EXECUTION_UTILISATEUR:-telesoin_execution}"

if [ -z "${TELESOIN_BD_EXECUTION_MOTDEPASSE:-}" ]; then
    echo "Compte d'exécution refusé : TELESOIN_BD_EXECUTION_MOTDEPASSE n'est pas renseigné." >&2
    exit 64
fi
if [ "$TELESOIN_BD_EXECUTION_UTILISATEUR" = "$proprietaire" ]; then
    echo "Compte d'exécution refusé : il doit être distinct du propriétaire « $proprietaire »." >&2
    exit 64
fi
if [ "$TELESOIN_BD_EXECUTION_MOTDEPASSE" = "${TELESOIN_BD_MOTDEPASSE:-}" ]; then
    echo "Compte d'exécution refusé : son mot de passe doit être distinct de celui du propriétaire." >&2
    exit 64
fi

psql -X -q -v ON_ERROR_STOP=1 -U "$proprietaire" -d "$base" <<'SQL'
\getenv compte TELESOIN_BD_EXECUTION_UTILISATEUR
\getenv motdepasse TELESOIN_BD_EXECUTION_MOTDEPASSE
\set ON_ERROR_STOP off
-- Le mot de passe ne doit paraître dans aucun journal du serveur (réglage réservé au super-utilisateur). Sans ce
-- droit (Azure Flexible Server, ADR-0134), les deux réglages sont refusés et le script poursuit : le paramètre de
-- serveur log_statement doit alors rester à « none », sa valeur par défaut sur Azure.
set log_statement = 'none';
set log_min_error_statement = 'panic';
\set ON_ERROR_STOP on
begin;
select 'create role telesoin_application nologin nosuperuser nobypassrls'
 where not exists (select from pg_roles where rolname = 'telesoin_application') \gexec
select format('create role %I login', :'compte')
 where not exists (select from pg_roles where rolname = :'compte') \gexec
alter role :"compte" login nocreatedb nocreaterole inherit password :'motdepasse';
-- SUPERUSER, REPLICATION et BYPASSRLS ne se nomment, même pour les retirer, que sous un super-utilisateur
-- (PostgreSQL 16). Sur Azure Flexible Server, le propriétaire ne l'est pas (ADR-0134) : on ne retire un de ces
-- attributs que s'il est porté — ce qu'alors seul un super-utilisateur a pu faire, et seul lui peut défaire.
select format('alter role %I nosuperuser', rolname) from pg_roles where rolname = :'compte' and rolsuper \gexec
select format('alter role %I noreplication', rolname) from pg_roles where rolname = :'compte' and rolreplication \gexec
select format('alter role %I nobypassrls', rolname) from pg_roles where rolname = :'compte' and rolbypassrls \gexec

-- Aucune autre appartenance : une seule suffirait à rendre le compte propriétaire, ou lecteur d'autre chose.
select format('revoke %I from %I', porte.rolname, membre.rolname)
  from pg_auth_members lien
  join pg_roles porte on porte.oid = lien.roleid
  join pg_roles membre on membre.oid = lien.member
 where membre.rolname = :'compte' and porte.rolname <> 'telesoin_application' \gexec
grant telesoin_application to :"compte";

-- Ni objets durables ni tables temporaires : une table temporaire masquerait une table de l'application.
select format('revoke create, temporary on database %I from public, %I', current_database(), :'compte') \gexec
select format('grant connect on database %I to %I', current_database(), :'compte') \gexec
revoke create on schema public from public, :"compte", telesoin_application;

-- Un compte qui posséderait déjà un objet en resterait maître : refus, plutôt qu'une séparation apparente.
select set_config('telesoin.compte', :'compte', true) \g /dev/null
do $$
begin
    if exists (select from pg_class objet join pg_roles role on role.oid = objet.relowner
                where role.rolname in (current_setting('telesoin.compte'), 'telesoin_application')) then
        raise exception 'Le compte % possède déjà des objets : « reassign owned » vers le propriétaire d''abord (ADR-0114).',
            current_setting('telesoin.compte');
    end if;
end
$$;
commit;
SQL
echo "Compte d'exécution « $TELESOIN_BD_EXECUTION_UTILISATEUR » prêt (propriétaire du schéma : « $proprietaire »)."
