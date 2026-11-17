--liquibase formatted sql

--changeset vina:002-espace-usager
--comment: Espace de l'usager — consentements, questionnaires versionnés et réponses.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — espace de l'usager
--
-- Trois ajouts, tous exigés par l'avis :
--   * le CONSENTEMENT (§10.5), objet daté et révocable, jamais une case à cocher.
--     Fait en écriture seule : une révocation horodate, elle n'efface pas, de sorte
--     qu'on puisse établir a posteriori qui avait accès à quoi, et quand ;
--   * les QUESTIONNAIRES (§10.3), versionnés comme les protocoles : une réponse
--     reste liée à la formulation effectivement présentée à l'usager ;
--   * les RÉPONSES (§17.3), faits cliniques portant leur mode de collecte, afin de
--     distinguer une réponse de l'usager d'une réponse saisie par un proche.
-- ---------------------------------------------------------------------------

create table consentement (
    id                       uuid         primary key,
    usager_id                uuid         not null,
    etablissement            varchar(32)  not null,
    beneficiaire             varchar(128) not null,
    type_beneficiaire        varchar(32)  not null,
    consultation_mesures     boolean      not null,
    saisie_mesures           boolean      not null,
    reception_notifications  boolean      not null,
    accorde_a                timestamp    not null,
    recueilli_par            varchar(128) not null,
    revoque_a                timestamp,
    motif_revocation         varchar(512)
);

create index idx_consentement_usager on consentement (usager_id, etablissement);
-- Lecture faite à chaque requête d'un tiers : c'est elle qui rend une révocation immédiate.
create index idx_consentement_beneficiaire on consentement (beneficiaire);

create table questionnaire_version (
    id                 uuid         primary key,
    code               varchar(64)  not null,
    numero_version     integer      not null,
    titre              varchar(256) not null,
    entree_en_vigueur  timestamp    not null
);

create index idx_questionnaire_datation on questionnaire_version (code, entree_en_vigueur desc);

create table questionnaire_question (
    id                        uuid         primary key,
    questionnaire_version_id  uuid         not null references questionnaire_version (id),
    -- Colonne d'ordre gérée par l'ORM : il insère la ligne puis fixe le rang, elle doit
    -- donc accepter un NULL transitoire.
    rang                      integer,
    code                      varchar(64)  not null,
    libelle                   varchar(512) not null,
    type_question             varchar(32)  not null,
    obligatoire               boolean      not null
);

create index idx_question_questionnaire on questionnaire_question (questionnaire_version_id, rang);

create table questionnaire_question_choix (
    question_id  uuid         not null references questionnaire_question (id),
    rang         integer      not null,
    libelle      varchar(256),
    primary key (question_id, rang)
);

create table questionnaire_protocole (
    id                  uuid        primary key,
    code_questionnaire  varchar(64) not null,
    code_protocole      varchar(64) not null,
    version_protocole   integer     not null
);

create index idx_questionnaire_protocole
    on questionnaire_protocole (code_protocole, version_protocole);

create table reponse_questionnaire (
    id                  uuid         primary key,
    usager_id           uuid         not null,
    etablissement       varchar(32)  not null,
    code_questionnaire  varchar(64)  not null,
    numero_version      integer      not null,
    repondue_a          timestamp    not null,
    auteur              varchar(128) not null,
    mode_collecte       varchar(32)  not null
);

create index idx_reponse_usager on reponse_questionnaire (usager_id, etablissement, repondue_a desc);

create table reponse_questionnaire_ligne (
    reponse_id     uuid          not null references reponse_questionnaire (id),
    code_question  varchar(64)   not null,
    valeur         varchar(1024),
    primary key (reponse_id, code_question)
);
