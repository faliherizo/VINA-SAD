--liquibase formatted sql

--changeset telesoin:038-roles-d-etablissement
--comment DYN-04 / ADR-0007 : rôles d'établissement composés de permissions, et leurs attributions.
--
-- Les rôles de départ sont semés par l'application à la première lecture, depuis les modèles que
-- déclare le code : aucune donnée ici. Un rôle ne se supprime pas (il a pu être attribué, le
-- journal y renvoie) : il se désactive.

create table role_etablissement (
    id               uuid         primary key,
    etablissement    varchar(32)  not null references etablissement (code),
    code             varchar(40)  not null,
    libelle          varchar(120) not null,
    actif            boolean      not null,
    role_de_depart   varchar(40),
    consomme_licence boolean      not null,
    constraint uq_role_etablissement_code unique (etablissement, code)
);

create table role_permission (
    role_id    uuid        not null references role_etablissement (id),
    permission varchar(80) not null,
    primary key (role_id, permission)
);

create table attribution_role (
    etablissement varchar(32)  not null references etablissement (code),
    compte        varchar(128) not null,
    role_id       uuid         not null references role_etablissement (id),
    primary key (etablissement, compte, role_id)
);
