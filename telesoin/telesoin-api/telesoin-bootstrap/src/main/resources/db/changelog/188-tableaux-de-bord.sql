--liquibase formatted sql

--changeset telesoin:188-tableaux-de-bord
--comment Critère 11.3 du Devis (ADR-0139) : tableaux de bord composés par l'établissement sur les vues analytiques; définitions seulement, jamais un résultat.
create table tableau_de_bord (
    identifiant     uuid           primary key,
    etablissement   varchar(32)    not null references etablissement (code),
    proprietaire    varchar(128)   not null,
    nom             varchar(120)   not null,
    tuiles          varchar(60000) not null,
    partage         varchar(16)    not null,
    cree_a          timestamp      not null,
    modifie_a       timestamp      not null,
    constraint uq_tableau_de_bord_nom unique (etablissement, proprietaire, nom),
    constraint ck_tableau_de_bord_partage check (partage in ('PERSONNELLE', 'ETABLISSEMENT'))
);
create index ix_tableau_de_bord_partage on tableau_de_bord (etablissement, partage);
comment on table tableau_de_bord is 'Tableau de bord composé par l''établissement (critère 11.3, ADR-0139) : tuiles graphiques sur les vues analytiques pseudonymisées; rafraîchi sous les droits de qui l''ouvre.';
comment on column tableau_de_bord.identifiant is 'Identifiant du tableau de bord.';
comment on column tableau_de_bord.etablissement is 'Établissement du tableau (etablissement.code).';
comment on column tableau_de_bord.proprietaire is 'Identifiant de connexion de son auteur, seul à le modifier ou à le supprimer.';
comment on column tableau_de_bord.nom is 'Nom donné par l''auteur, unique pour lui dans l''établissement.';
comment on column tableau_de_bord.tuiles is 'Tuiles, dans l''ordre : tableau JSON d''objets {titre, vue, type, mesure {agregat, colonne}, regroupement {colonne, granularite}, filtres}.';
comment on column tableau_de_bord.partage is 'PERSONNELLE (son auteur seul) ou ETABLISSEMENT (toute personne qui construit des rapports).';
comment on column tableau_de_bord.cree_a is 'Instant de l''enregistrement (UTC).';
comment on column tableau_de_bord.modifie_a is 'Instant de la dernière modification (UTC).';

--changeset telesoin:188-cloisonnement-des-tableaux-de-bord dbms:postgresql
--comment Critère 13.9 (ADR-0090) : la nouvelle table portant un établissement est cloisonnée.
select telesoin_cloisonner('tableau_de_bord');
