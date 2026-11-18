--liquibase formatted sql

--changeset telesoin:053-portee-des-roles
--comment FONC-T01 / ADR-0007 : portée d'un rôle d'établissement (établissement entier ou équipe).
--
-- Les rôles existants gardent l'établissement entier : c'est la portée qu'ils avaient sans le dire,
-- et celle des rôles de départ, qui ne change jamais.

alter table role_etablissement
    add column portee varchar(20) not null default 'ETABLISSEMENT';

alter table role_etablissement
    add constraint ck_role_etablissement_portee check (portee in ('ETABLISSEMENT', 'EQUIPE'));

comment on column role_etablissement.portee is
    'Portée des permissions du rôle : ETABLISSEMENT (tout l''établissement) ou EQUIPE (les seules données des équipes dont la personne est membre). Les rôles de départ restent à ETABLISSEMENT.';

--rollback alter table role_etablissement drop constraint ck_role_etablissement_portee;
--rollback alter table role_etablissement drop column portee;
