--liquibase formatted sql

--changeset telesoin:115-modification-de-route
--comment Critère 6.2 du Devis (ADR-0073) : une version du plan de routes peut naître d'une modification à la main du répartiteur.
alter table version_de_plan_de_routes drop constraint ck_version_de_plan_de_routes_origine;
alter table version_de_plan_de_routes add constraint ck_version_de_plan_de_routes_origine
    check (origine in ('OPTIMISATION', 'RELANCE', 'REAFFECTATION', 'MODIFICATION'));
comment on column version_de_plan_de_routes.origine is 'OPTIMISATION, RELANCE (après verrouillage), REAFFECTATION (motivée) ou MODIFICATION (à la main, ADR-0073).';
