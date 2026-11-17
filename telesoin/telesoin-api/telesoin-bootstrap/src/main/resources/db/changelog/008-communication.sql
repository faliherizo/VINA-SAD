--liquibase formatted sql

--changeset vina:008-communication
--comment: Messagerie interne et journal des notifications — section 10.6 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — communication
--
-- Deux tables, et une absence remarquable : il n'y a PAS de table de rappels.
-- Les rappels sont calculés depuis les occurrences attendues (décision AD-17) ;
-- un second calendrier finirait par diverger du protocole et réclamerait des
-- mesures qui ne sont plus attendues.
--
-- `envoi_notification` conserve la trace des envois, avec le drapeau
-- `contient_du_clinique` : un envoi par un canal externe porteur de contenu
-- clinique est refusé par le domaine (AD-18), et la colonne rend la règle
-- vérifiable a posteriori.
-- ---------------------------------------------------------------------------

create table message (
    id             uuid          primary key,
    usager_id      uuid          not null,
    etablissement  varchar(32)   not null,
    auteur         varchar(128)  not null,
    role_auteur    varchar(32)   not null,
    contenu        varchar(4000) not null,
    envoye_a       timestamp     not null,
    lu_a           timestamp
);

create index idx_message_fil on message (usager_id, etablissement, envoye_a desc);

create table envoi_notification (
    id                    uuid         primary key,
    usager_id             uuid         not null,
    etablissement         varchar(32)  not null,
    canal                 varchar(24)  not null,
    destinataire          varchar(256),
    message               varchar(1024),
    contient_du_clinique  boolean      not null,
    occurrence_id         uuid,
    emis_a                timestamp    not null,
    remis                 boolean      not null
);

create index idx_envoi_usager on envoi_notification (usager_id, emis_a desc);
create index idx_envoi_occurrence on envoi_notification (occurrence_id);
