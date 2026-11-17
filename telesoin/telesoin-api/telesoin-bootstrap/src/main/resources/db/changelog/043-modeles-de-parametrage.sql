--liquibase formatted sql

--changeset telesoin:043-modeles-de-parametrage
--comment DYN-06 / ADR-0009 : modèles de paramétrage et rapports de leurs applications.
--
-- Un modèle est un document — valeurs, rôles, paramètres — qu'on applique d'un bloc : il se garde
-- en JSON, sérialisé depuis des types du domaine, non saisi à la main. Chaque application laisse un
-- rapport, élément par élément, que rien ne réécrit.

create table modele_parametrage (
    code        varchar(60)  primary key,
    libelle     varchar(120) not null,
    contenu     text         not null,
    capture_par varchar(128) not null,
    capture_a   timestamp    not null
);

create table rapport_application_modele (
    id            uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    modele        varchar(60)  not null references modele_parametrage (code),
    applique_a    timestamp    not null,
    contenu       text         not null
);

create index idx_rapport_application_etablissement on rapport_application_modele (etablissement, applique_a);
