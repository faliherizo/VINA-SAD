--liquibase formatted sql

--changeset vina:001-schema-initial
--comment: Schéma initial — faits cliniques en écriture seule et paramétrage versionné (AD-03).
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — schéma initial
--
-- Deux régimes de persistance cohabitent (décision d'architecture AD-03) :
--   * les FAITS cliniques, en écriture seule : mesures, alertes, transitions,
--     occurrences attendues. Aucune mise à jour destructive, aucune suppression ;
--   * le PARAMÉTRAGE, versionné : chaque ajustement insère une nouvelle version
--     datée, les versions antérieures demeurent lisibles.
--
-- Toute table porte la colonne `etablissement` : c'est le discriminant de
-- cloisonnement (AD-05), assorti d'un index sur chaque accès de lecture.
-- ---------------------------------------------------------------------------

create table episode_suivi (
    id                  uuid         primary key,
    usager_id           uuid         not null,
    etablissement       varchar(32)  not null,
    code_protocole      varchar(64)  not null,
    version_protocole   integer      not null,
    equipe_id           uuid,
    etat                varchar(32)  not null,
    active_a            timestamp    not null,
    cloture_a           timestamp
);

create index idx_episode_etablissement on episode_suivi (etablissement, etat);
create index idx_episode_usager on episode_suivi (usager_id, etat);

create table episode_suivi_transition (
    id           uuid         primary key,
    episode_id   uuid         not null references episode_suivi (id),
    etat         varchar(32)  not null,
    survenue_a   timestamp    not null,
    auteur       varchar(128) not null,
    note         varchar(1024)
);

create index idx_episode_transition on episode_suivi_transition (episode_id, survenue_a);

create table mesure (
    id                     uuid           primary key,
    usager_id              uuid           not null,
    etablissement          varchar(32)    not null,
    parametre              varchar(48)    not null,
    valeur                 numeric(12, 3) not null,
    unite                  varchar(32)    not null,
    -- Deux horodatages distincts : leur écart mesure la connectivité du domicile.
    prise_a                timestamp      not null,
    recue_a                timestamp      not null,
    numero_serie_appareil  varchar(64),
    mode_collecte          varchar(32)    not null,
    mesure_corrigee        uuid
);

create index idx_mesure_usager_parametre on mesure (usager_id, parametre, prise_a);
create index idx_mesure_etablissement on mesure (etablissement, prise_a);

create table mesure_attendue (
    id                     uuid        primary key,
    usager_id              uuid        not null,
    etablissement          varchar(32) not null,
    parametre              varchar(48) not null,
    echeance               timestamp   not null,
    tolerance_secondes     bigint      not null,
    version_protocole      integer     not null,
    statut                 varchar(32) not null,
    resolue_a              timestamp,
    mesure_rattachee       uuid,
    bascule_retroactive_a  timestamp
);

create index idx_attendue_rapprochement on mesure_attendue (usager_id, parametre, statut, echeance);
create index idx_attendue_echeance on mesure_attendue (statut, echeance);

create table alerte (
    id                       uuid           primary key,
    usager_id                uuid           not null,
    etablissement            varchar(32)    not null,
    code_regle               varchar(64)    not null,
    motif                    varchar(512),
    niveau                   varchar(24)    not null,
    parametre                varchar(48)    not null,
    valeur_declenchante      numeric(12, 3),
    -- COPIE du seuil en vigueur à la génération, jamais une clé étrangère :
    -- ajuster les seuils d'un usager ne réécrit aucune alerte passée.
    seuil_borne_inferieure   numeric(12, 3),
    seuil_borne_superieure   numeric(12, 3),
    version_seuils           integer        not null,
    mesure_declenchante      uuid,
    generee_a                timestamp      not null,
    etat                     varchar(24)    not null,
    equipe_id                uuid,
    intervenant_responsable  varchar(128),
    disposition              varchar(48),
    consultee_a              timestamp,
    prise_en_charge_a        timestamp,
    fermee_a                 timestamp
);

create index idx_alerte_file on alerte (etablissement, etat, niveau, generee_a);
create index idx_alerte_usager on alerte (usager_id, generee_a);

create table alerte_transition (
    id          uuid         primary key,
    alerte_id   uuid         not null references alerte (id),
    etat        varchar(24)  not null,
    survenue_a  timestamp    not null,
    auteur      varchar(128) not null,
    note        varchar(1024)
);

create index idx_alerte_transition on alerte_transition (alerte_id, survenue_a);

create table jeu_seuils (
    id                 uuid         primary key,
    usager_id          uuid         not null,
    numero_version     integer      not null,
    entree_en_vigueur  timestamp    not null,
    auteur             varchar(128) not null,
    motif              varchar(512)
);

-- Lecture datée : « les seuils en vigueur à telle date », jamais « les plus récents ».
create index idx_seuils_datation on jeu_seuils (usager_id, entree_en_vigueur desc);

create table jeu_seuils_ligne (
    jeu_seuils_id     uuid           not null references jeu_seuils (id),
    parametre         varchar(48)    not null,
    borne_inferieure  numeric(12, 3),
    borne_superieure  numeric(12, 3)
);

create index idx_seuils_ligne on jeu_seuils_ligne (jeu_seuils_id);

create table regle_alerte (
    id                        uuid           primary key,
    code_protocole            varchar(64)    not null,
    version_protocole         integer        not null,
    code                      varchar(64)    not null,
    type_regle                varchar(32)    not null,
    parametre                 varchar(48)    not null,
    niveau                    varchar(24)    not null,
    delta_declencheur         numeric(12, 3),
    fenetre_secondes          bigint,
    occurrences_consecutives  integer
);

create index idx_regle_protocole on regle_alerte (code_protocole, version_protocole);
