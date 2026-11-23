--liquibase formatted sql

--changeset telesoin:106-routes
--comment Lot H, critères 6.1, 6.2, 6.6 et 6.7 du Devis (ADR-0062) : lieux localisés, plans de routes versionnés en ajout seul (étapes et interventions non affectées avec leur raison), verrous du répartiteur.

create table lieu_localise (
    etablissement  varchar(32)   not null references etablissement (code),
    adresse        varchar(300)  not null,
    latitude       double precision not null,
    longitude      double precision not null,
    localise_le    timestamp     not null,
    primary key (etablissement, adresse)
);

create table version_de_plan_de_routes (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    equipe_id      uuid          not null,
    jour           date          not null,
    numero         integer       not null,
    origine        varchar(16)   not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    motif          varchar(500),
    constraint uq_version_de_plan_de_routes unique (etablissement, equipe_id, jour, numero),
    constraint ck_version_de_plan_de_routes_origine check (origine in ('OPTIMISATION', 'RELANCE', 'REAFFECTATION'))
);

create table etape_de_route (
    version_id     uuid          not null references version_de_plan_de_routes (identifiant),
    etablissement  varchar(32)   not null,
    intervenant    varchar(128)  not null,
    rang           integer       not null,
    occurrence_id  uuid          not null,
    arrivee        timestamp     not null,
    depart         timestamp     not null,
    trajet_secondes bigint       not null,
    distance_metres bigint       not null,
    primary key (version_id, intervenant, rang)
);

create table retour_de_route (
    version_id     uuid          not null references version_de_plan_de_routes (identifiant),
    etablissement  varchar(32)   not null,
    intervenant    varchar(128)  not null,
    retour_secondes bigint       not null,
    retour_metres  bigint        not null,
    primary key (version_id, intervenant)
);

create table intervention_non_affectee (
    version_id     uuid          not null references version_de_plan_de_routes (identifiant),
    etablissement  varchar(32)   not null,
    occurrence_id  uuid          not null,
    raison         varchar(32)   not null,
    primary key (version_id, occurrence_id)
);

create table verrou_de_route (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    occurrence_id  uuid          not null,
    intervenant    varchar(128),
    par            varchar(128)  not null,
    le             timestamp     not null
);
create index ix_verrou_de_route_occurrence on verrou_de_route (etablissement, occurrence_id, le);

comment on table lieu_localise is 'Adresses déjà localisées par le géocodeur (ADR-0062) : une adresse ne se géocode qu''une fois. Adresse normalisée (casse et espaces), coordonnées WGS 84.';
comment on column lieu_localise.etablissement is 'Établissement propriétaire de la donnée.';
comment on column lieu_localise.adresse is 'Adresse normalisée, clé du cache.';
comment on column lieu_localise.latitude is 'Latitude (degrés décimaux, WGS 84).';
comment on column lieu_localise.longitude is 'Longitude (degrés décimaux, WGS 84).';
comment on column lieu_localise.localise_le is 'Instant de la localisation (UTC).';
comment on table version_de_plan_de_routes is 'Version du plan de routes d''une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : la route planifiée ne se réécrit pas.';
comment on column version_de_plan_de_routes.identifiant is 'Identifiant de la version.';
comment on column version_de_plan_de_routes.etablissement is 'Établissement propriétaire de la donnée.';
comment on column version_de_plan_de_routes.equipe_id is 'Équipe routée (equipe.identifiant).';
comment on column version_de_plan_de_routes.jour is 'Jour routé, au calendrier de l''établissement.';
comment on column version_de_plan_de_routes.numero is 'Numéro de la version, à partir de 1.';
comment on column version_de_plan_de_routes.origine is 'OPTIMISATION, RELANCE (après verrouillage) ou REAFFECTATION (motivée).';
comment on column version_de_plan_de_routes.par is 'Compte qui a produit la version.';
comment on column version_de_plan_de_routes.le is 'Instant de la version (UTC).';
comment on column version_de_plan_de_routes.motif is 'Motif d''une réaffectation, en clair; NULL sinon.';
comment on table etape_de_route is 'Étape planifiée d''une route : l''intervention, l''arrivée et le départ prévus, le trajet qui y mène (critère 6.3).';
comment on column etape_de_route.version_id is 'Version du plan.';
comment on column etape_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column etape_de_route.intervenant is 'Intervenant de la route.';
comment on column etape_de_route.rang is 'Rang de l''étape dans la route, à partir de 1.';
comment on column etape_de_route.occurrence_id is 'Intervention planifiée (occurrence_intervention.identifiant).';
comment on column etape_de_route.arrivee is 'Début prévu de l''intervention (UTC).';
comment on column etape_de_route.depart is 'Fin prévue de l''intervention (UTC).';
comment on column etape_de_route.trajet_secondes is 'Durée du trajet depuis l''étape précédente, en secondes.';
comment on column etape_de_route.distance_metres is 'Distance du trajet depuis l''étape précédente, en mètres.';
comment on table retour_de_route is 'Retour d''une route au point d''arrivée de l''intervenant.';
comment on column retour_de_route.version_id is 'Version du plan.';
comment on column retour_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column retour_de_route.intervenant is 'Intervenant de la route.';
comment on column retour_de_route.retour_secondes is 'Durée du retour, en secondes.';
comment on column retour_de_route.retour_metres is 'Distance du retour, en mètres.';
comment on table intervention_non_affectee is 'Intervention qu''aucune route n''a pu accueillir, et pourquoi (critère 6.7).';
comment on column intervention_non_affectee.version_id is 'Version du plan.';
comment on column intervention_non_affectee.etablissement is 'Établissement propriétaire de la donnée.';
comment on column intervention_non_affectee.occurrence_id is 'Intervention planifiée laissée hors des routes.';
comment on column intervention_non_affectee.raison is 'AUCUN_INTERVENANT_COMPETENT, HORS_DES_QUARTS, PLUS_DE_PLACE ou LIEU_INTROUVABLE.';
comment on table verrou_de_route is 'Verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2); le plus récent fait foi, intervenant NULL : libérée. En ajout seul.';
comment on column verrou_de_route.identifiant is 'Identifiant du verrouillage.';
comment on column verrou_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column verrou_de_route.occurrence_id is 'Intervention verrouillée.';
comment on column verrou_de_route.intervenant is 'Intervenant chez qui elle est verrouillée; NULL : libérée.';
comment on column verrou_de_route.par is 'Compte qui a verrouillé ou libéré.';
comment on column verrou_de_route.le is 'Instant du verrouillage (UTC).';

--changeset telesoin:106-routes-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 6.6 : plans de routes et verrous en ajout seul; seule la destruction de fin de contrat les efface.
create function routes_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les plans de routes sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger version_de_plan_de_routes_ajout_seul before update or delete on version_de_plan_de_routes
    for each row execute function routes_en_ajout_seul();
create trigger etape_de_route_ajout_seul before update or delete on etape_de_route
    for each row execute function routes_en_ajout_seul();
create trigger retour_de_route_ajout_seul before update or delete on retour_de_route
    for each row execute function routes_en_ajout_seul();
create trigger intervention_non_affectee_ajout_seul before update or delete on intervention_non_affectee
    for each row execute function routes_en_ajout_seul();
create trigger verrou_de_route_ajout_seul before update or delete on verrou_de_route
    for each row execute function routes_en_ajout_seul();
