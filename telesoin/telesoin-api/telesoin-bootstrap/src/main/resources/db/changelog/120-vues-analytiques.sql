--liquibase formatted sql

--changeset telesoin:120-acces-analytique
--comment Critère 11.3 du Devis (ADR-0079) : comptes de lecture analytique, chacun rattaché à un seul établissement.
create table acces_analytique (
    role_bd        varchar(63)   primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    accorde_par    varchar(128)  not null,
    accorde_le     timestamp     not null
);
comment on table acces_analytique is 'Compte de base de données de lecture analytique (outil de BI) et l''établissement dont il lit les vues (critère 11.3, ADR-0079).';
comment on column acces_analytique.role_bd is 'Nom du rôle PostgreSQL de connexion (session_user), créé par l''exploitation.';
comment on column acces_analytique.etablissement is 'Seul établissement dont ce compte lit les vues (etablissement.code).';
comment on column acces_analytique.accorde_par is 'Compte d''exploitation qui a accordé l''accès.';
comment on column acces_analytique.accorde_le is 'Instant de l''accord (UTC).';

--changeset telesoin:120-vues-analytiques-postgres dbms:postgresql splitStatements:false
--comment Critère 11.3 : vues de lecture pseudonymisées, filtrées sur l'établissement du compte de connexion; rôle de groupe sans accès aux tables.
create schema if not exists analytique;

create function analytique.etablissement_du_compte() returns varchar language sql stable
    security definer set search_path = public, pg_temp as $$
    select etablissement from public.acces_analytique where role_bd = session_user
$$;

create function analytique.libelle(valeur uuid) returns varchar language sql stable
    security definer set search_path = public, pg_temp as $$
    select libelle from public.libelle_referentiel where valeur_id = valeur and langue = 'fr'
$$;

create function analytique.pseudonyme(usager uuid, etablissement varchar) returns varchar language sql immutable as $$
    select case when usager is null then null
                else encode(sha256(convert_to(usager::text || '|' || etablissement, 'UTF8')), 'hex') end
$$;

create view analytique.demandes as
select d.etablissement, analytique.pseudonyme(d.usager_id, d.etablissement) as usager,
       analytique.libelle(d.service_valeur_id) as service, analytique.libelle(d.programme_valeur_id) as programme,
       d.code_territoire as territoire, analytique.libelle(d.provenance_valeur_id) as provenance,
       analytique.libelle(d.priorite_valeur_id) as priorite, d.etat, d.nature, d.recue_a, d.echeance,
       d.premiere_intervention_a,
       round(extract(epoch from (d.premiere_intervention_a - d.recue_a)) / 3600.0, 1) as heures_avant_premiere_intervention
from public.demande_service d
where d.etablissement = analytique.etablissement_du_compte();

create view analytique.occurrences as
select o.etablissement, o.equipe_id as equipe, analytique.pseudonyme(o.usager_id, o.etablissement) as usager, o.jour,
       o.debut, o.fin, analytique.libelle(i.service_valeur_id) as service, analytique.libelle(i.mode_valeur_id) as mode,
       o.annulee_a is not null as annulee, o.deplacee, o.suspension_id is not null as suspendue
from public.occurrence_intervention o
join public.intervention_planifiee i on i.identifiant = o.intervention_id
where o.etablissement = analytique.etablissement_du_compte();

create view analytique.services_rendus as
select distinct on (v.service_rendu_id) v.etablissement, s.equipe_id as equipe,
       analytique.pseudonyme(v.usager_id, v.etablissement) as usager, s.occurrence_id as occurrence,
       analytique.libelle(v.statut_valeur_id) as statut, v.nature, analytique.libelle(v.service_valeur_id) as service,
       v.debut, v.fin, v.duree_minutes, v.mecanisme
from public.service_rendu_version v
join public.service_rendu s on s.identifiant = v.service_rendu_id
left join public.decision_correction_service d on d.version_id = v.identifiant
where v.etablissement = analytique.etablissement_du_compte() and (v.numero = 1 or d.approuvee)
order by v.service_rendu_id, v.numero desc;

comment on schema analytique is 'Vues de lecture pour l''exploitation autonome des données (critère 11.3, ADR-0079) : pseudonymisées, filtrées sur l''établissement du compte de connexion.';
comment on view analytique.demandes is 'Demandes de services de l''établissement du compte; usager pseudonymisé; délai avant la première intervention, en heures.';
comment on view analytique.occurrences is 'Occurrences planifiées de l''établissement du compte : service, mode, état; usager pseudonymisé.';
comment on view analytique.services_rendus is 'Version en vigueur de chaque service rendu de l''établissement du compte; usager pseudonymisé.';

do $$
begin
    if not exists (select 1 from pg_roles where rolname = 'telesoin_analytique') then
        create role telesoin_analytique nologin;
    end if;
    grant usage on schema analytique to telesoin_analytique;
    grant select on all tables in schema analytique to telesoin_analytique;
    grant execute on all functions in schema analytique to telesoin_analytique;
exception when insufficient_privilege then
    raise notice 'Rôle telesoin_analytique non créé : droits insuffisants; l''exploitation le crée (ADR-0079).';
end
$$;
