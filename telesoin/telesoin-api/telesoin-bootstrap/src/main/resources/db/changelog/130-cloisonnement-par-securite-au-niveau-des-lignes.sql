--liquibase formatted sql

--changeset telesoin:130-cloisonnement-rls dbms:postgresql splitStatements:false
--comment Critère 13.9 du Devis (ADR-0090, qui réalise ADR-0003) : sécurité au niveau des lignes sur chaque table qui porte une colonne etablissement; rôle applicatif non propriétaire, sans BYPASSRLS.
--
-- Les politiques lisent deux variables de session, posées par l'application à chaque emprunt de connexion :
--   telesoin.etablissement   code de l'établissement courant, ou vide;
--   telesoin.contournement   motif nommé d'un traitement hors cloisonnement (migration, amorcage, authentification,
--                            fin-de-contrat, exploitation, ordonnanceur, appareil-inconnu), ou vide.
-- Sans l'une ni l'autre, une table cloisonnée ne rend rien et refuse toute écriture. Les lignes sans établissement
-- (valeurs communes à la plateforme) restent lisibles par tous; seul un contournement les écrit.
--
-- La sécurité au niveau des lignes ne vise pas le propriétaire des tables (sans FORCE) : les migrations, et les vues
-- analytiques de la 120 qu'il définit et qui filtrent elles-mêmes sur le compte de connexion, gardent leur effet.
-- L'application, elle, endosse le rôle telesoin_application à chaque emprunt (set role), qui n'est propriétaire de rien.
create or replace function telesoin_contournement_admis() returns boolean language sql stable parallel safe as $$
    select coalesce(current_setting('telesoin.contournement', true), '')
           in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
               'appareil-inconnu')
$$;

create or replace function telesoin_etablissement_lisible(etablissement text) returns boolean
    language sql stable parallel safe as $$
    select etablissement is null
        or etablissement = current_setting('telesoin.etablissement', true)
        or telesoin_contournement_admis()
$$;

create or replace function telesoin_etablissement_inscriptible(etablissement text) returns boolean
    language sql stable parallel safe as $$
    select etablissement = current_setting('telesoin.etablissement', true)
        or telesoin_contournement_admis()
$$;

-- À appeler par toute migration qui crée une table portant une colonne etablissement :
--     select telesoin_cloisonner('nouvelle_table');
-- CloisonnementEnProfondeurSurPostgresTest échoue sur toute table qui l'aurait oublié.
create or replace function telesoin_cloisonner(nom regclass) returns void language plpgsql as $$
begin
    execute format('alter table %s enable row level security', nom);
    execute format('drop policy if exists cloisonnement_par_etablissement on %s', nom);
    execute format('create policy cloisonnement_par_etablissement on %s '
                   'using (telesoin_etablissement_lisible(etablissement::text)) '
                   'with check (telesoin_etablissement_inscriptible(etablissement::text))', nom);
end
$$;

comment on function telesoin_contournement_admis() is 'Vrai si la session déclare un contournement de l''inventaire (ADR-0090).';
comment on function telesoin_etablissement_lisible(text) is 'Politique de lecture : ligne de l''établissement courant, ligne commune, ou contournement admis (ADR-0090).';
comment on function telesoin_etablissement_inscriptible(text) is 'Politique d''écriture : ligne de l''établissement courant, ou contournement admis (ADR-0090).';
comment on function telesoin_cloisonner(regclass) is 'Active la sécurité au niveau des lignes et la politique cloisonnement_par_etablissement sur une table (ADR-0090).';

do $$
declare
    table_cloisonnee regclass;
begin
    for table_cloisonnee in
        select classe.oid::regclass
        from pg_class classe
        join pg_namespace espace on espace.oid = classe.relnamespace
        join pg_attribute colonne on colonne.attrelid = classe.oid
        where espace.nspname = current_schema() and classe.relkind in ('r', 'p')
          and colonne.attname = 'etablissement' and not colonne.attisdropped
        order by classe.relname
    loop
        perform telesoin_cloisonner(table_cloisonnee);
    end loop;
end
$$;

do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'telesoin_application') then
        create role telesoin_application nologin nosuperuser nobypassrls;
    end if;
    -- Un propriétaire qui n'est pas super-utilisateur doit être membre du rôle pour l'endosser.
    execute format('grant telesoin_application to %I', current_user);
exception when insufficient_privilege then
    raise notice 'Rôle telesoin_application non créé : droits insuffisants; l''exploitation le crée (ADR-0090).';
end
$$;

do $$
begin
    execute format('grant usage on schema %I to telesoin_application', current_schema());
    execute format('grant select, insert, update, delete on all tables in schema %I to telesoin_application',
                   current_schema());
    execute format('grant usage, select, update on all sequences in schema %I to telesoin_application', current_schema());
    execute format('alter default privileges in schema %I grant select, insert, update, delete on tables '
                   'to telesoin_application', current_schema());
    execute format('alter default privileges in schema %I grant usage, select, update on sequences '
                   'to telesoin_application', current_schema());
    revoke insert, update, delete on databasechangelog, databasechangeloglock from telesoin_application;
exception when undefined_object then
    raise notice 'Rôle telesoin_application absent : droits non accordés; l''application refusera de démarrer (ADR-0090).';
end
$$;
