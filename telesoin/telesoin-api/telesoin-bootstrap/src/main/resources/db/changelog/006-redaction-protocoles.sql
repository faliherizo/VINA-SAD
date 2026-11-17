--liquibase formatted sql

--changeset vina:006-redaction-protocoles
--comment: Éditeur de protocoles — brouillons modifiables et versions publiées immuables.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — rédaction des protocoles (section 10.3 de l'avis)
--
-- Deux familles de tables, et c'est tout l'objet de la décision AD-15 :
--
--   * les BROUILLONS, librement modifiables, jamais référencés par un suivi.
--     Un pilote construit un protocole par essais successifs ; lui imposer une
--     version par frappe de clavier produirait des centaines de versions
--     illisibles ;
--   * les VERSIONS PUBLIÉES, immuables et seules utilisables par un épisode.
--     Publier n'a jamais d'effet rétroactif : les usagers déjà inscrits restent
--     rattachés à leur version, sans quoi l'historique des alertes cesserait
--     d'être interprétable (question 15 de l'avis).
--
-- Les règles d'une version publiée alimentent la table `regle_alerte` déjà
-- utilisée par le moteur : la publication est donc ce qui rend une règle active.
-- ---------------------------------------------------------------------------

create table protocole_brouillon (
    code           varchar(64)  primary key,
    etablissement  varchar(32)  not null,
    libelle        varchar(256) not null,
    modifie_par    varchar(128) not null,
    modifie_a      timestamp    not null
);

create index idx_brouillon_etablissement on protocole_brouillon (etablissement, modifie_a desc);

create table protocole_brouillon_parametre (
    id                  uuid           primary key,
    code_protocole      varchar(64)    not null references protocole_brouillon (code),
    parametre           varchar(48)    not null,
    frequence_secondes  bigint         not null,
    tolerance_secondes  bigint         not null,
    seuil_inferieur     numeric(12, 3),
    seuil_superieur     numeric(12, 3)
);

create index idx_brouillon_parametre on protocole_brouillon_parametre (code_protocole);

create table protocole_brouillon_regle (
    id                        uuid           primary key,
    code_protocole            varchar(64)    not null references protocole_brouillon (code),
    code                      varchar(64)    not null,
    type_regle                varchar(32)    not null,
    parametre                 varchar(48)    not null,
    niveau                    varchar(24)    not null,
    delta_declencheur         numeric(12, 3),
    fenetre_secondes          bigint,
    occurrences_consecutives  integer
);

create index idx_brouillon_regle on protocole_brouillon_regle (code_protocole);

create table protocole_brouillon_questionnaire (
    code_protocole      varchar(64) not null references protocole_brouillon (code),
    code_questionnaire  varchar(64) not null,
    primary key (code_protocole, code_questionnaire)
);

create table protocole_version (
    id             uuid         primary key,
    code           varchar(64)  not null,
    numero_version integer      not null,
    etablissement  varchar(32)  not null,
    libelle        varchar(256) not null,
    publiee_a      timestamp    not null,
    publiee_par    varchar(128) not null
);

create unique index idx_version_unique on protocole_version (code, numero_version);
create index idx_version_etablissement on protocole_version (etablissement, code, numero_version desc);

create table protocole_version_parametre (
    id                  uuid           primary key,
    version_id          uuid           not null references protocole_version (id),
    parametre           varchar(48)    not null,
    frequence_secondes  bigint         not null,
    tolerance_secondes  bigint         not null,
    seuil_inferieur     numeric(12, 3),
    seuil_superieur     numeric(12, 3)
);

create index idx_version_parametre on protocole_version_parametre (version_id);

create table protocole_version_questionnaire (
    version_id          uuid        not null references protocole_version (id),
    code_questionnaire  varchar(64) not null,
    primary key (version_id, code_questionnaire)
);
