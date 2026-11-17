--liquibase formatted sql

--changeset telesoin:034-catalogue-des-modules
--comment US-103 / ADR-0005 : catalogue des modules déclaré par le code.
--
-- Schéma seulement : AUCUNE ligne n'est insérée ici. Le catalogue est écrit au démarrage par
-- l'application, à partir des modules que le code déclare (RG-103-1). Une ligne n'est jamais
-- supprimée : un module retiré du code est daté par « retire_a » (RG-103-4).

create table module_catalogue (
    cle          varchar(41)  not null primary key,
    version      varchar(32)  not null,
    cle_libelle  varchar(120) not null,
    socle        boolean      not null,
    declare_a    timestamp    not null,
    retire_a     timestamp
);

create table module_dependance (
    module_cle   varchar(41) not null references module_catalogue (cle),
    requiert_cle varchar(41) not null references module_catalogue (cle),
    primary key (module_cle, requiert_cle)
);

--rollback drop table module_dependance;
--rollback drop table module_catalogue;
