--liquibase formatted sql

--changeset vina:009-organisation-et-suivi-clinique
--comment: Lot G — organisation, questionnaires éditables, contenu éducatif, interventions, tâches.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — structures manquantes de la section 8 de l'avis
--
-- Six manques y étaient relevés : territoires et points de service, édition des
-- questionnaires, contenu éducatif, documentation des interventions, gestion
-- des tâches, production de rapports. Les rapports n'ajoutent aucune table :
-- ils relisent les faits existants (décision AD-26), ce qui garantit qu'aucun
-- chiffre affiché ne peut diverger de l'extraction d'évaluation.
--
-- L'établissement demeure la seule barrière de cloisonnement (AD-05). Le
-- territoire, le point de service et l'équipe sont des axes de filtrage et
-- d'agrégation : ils figurent donc dans les index, jamais dans une règle de
-- refus.
-- ---------------------------------------------------------------------------

-- --------------------------------------------------------------- Organisation

create table territoire (
    code          varchar(64)  not null,
    etablissement varchar(32)  not null,
    libelle       varchar(256) not null,
    primary key (code, etablissement)
);

create table point_de_service (
    code            varchar(64)  not null,
    etablissement   varchar(32)  not null,
    code_territoire varchar(64)  not null,
    libelle         varchar(256) not null,
    adresse         varchar(512),
    primary key (code, etablissement)
);

create index idx_point_de_service_territoire
    on point_de_service (etablissement, code_territoire);

create table equipe (
    identifiant           uuid         primary key,
    etablissement         varchar(32)  not null,
    code_point_de_service varchar(64)  not null,
    libelle               varchar(256) not null,
    active                boolean      not null default true
);

create index idx_equipe_point_de_service on equipe (etablissement, code_point_de_service);

create table equipe_membre (
    equipe_id               uuid         not null,
    identifiant_utilisateur varchar(128) not null,
    constraint fk_equipe_membre_equipe foreign key (equipe_id) references equipe (identifiant)
);

-- Un même intervenant appartient à plusieurs équipes ; il ne peut pas figurer
-- deux fois dans la même, ce qui le ferait compter double dans les rapports.
create unique index idx_equipe_membre_unique on equipe_membre (equipe_id, identifiant_utilisateur);
create index idx_equipe_membre_utilisateur on equipe_membre (identifiant_utilisateur);

-- ------------------------------------------------ Questionnaires éditables

create table questionnaire_brouillon (
    code          varchar(64)  not null,
    etablissement varchar(32)  not null,
    titre         varchar(256) not null,
    modifie_par   varchar(128),
    modifie_a     timestamp,
    primary key (code, etablissement)
);

create table questionnaire_brouillon_question (
    identifiant            uuid          primary key,
    brouillon_code         varchar(64),
    brouillon_etablissement varchar(32),
    -- Renseignée par Hibernate après l'insertion de la ligne : elle ne peut donc
    -- pas être « not null », contrainte qui avait déjà fait échouer l'insertion
    -- des questions de questionnaire publiées.
    rang                   integer,
    code                   varchar(64)   not null,
    libelle                varchar(1024) not null,
    type                   varchar(32)   not null,
    choix                  varchar(2048),
    obligatoire            boolean       not null default false
);

create index idx_questionnaire_brouillon_question
    on questionnaire_brouillon_question (brouillon_code, brouillon_etablissement);

-- --------------------------------------------------------- Contenu éducatif

create table fiche_educative (
    code           varchar(64)  not null,
    numero_version integer      not null,
    etablissement  varchar(32)  not null,
    titre          varchar(256) not null,
    resume         varchar(1024),
    contenu        varchar(20000) not null,
    langue         varchar(16)  not null default 'fr-CA',
    publiee_a      timestamp    not null,
    publiee_par    varchar(128) not null,
    primary key (code, numero_version, etablissement)
);

create table remise_fiche (
    identifiant    uuid         primary key,
    usager_id      uuid         not null,
    etablissement  varchar(32)  not null,
    code_fiche     varchar(64)  not null,
    numero_version integer      not null,
    remise_par     varchar(128) not null,
    remise_a       timestamp    not null,
    lue_a          timestamp
);

create index idx_remise_fiche_usager on remise_fiche (etablissement, usager_id, remise_a desc);

-- --------------------------------------------------- Notes d'intervention

-- Table en ajout seul (AD-24) : une note ne se modifie ni ne s'efface. Une
-- correction est une nouvelle ligne qui désigne la précédente par
-- `note_rectifiee`. Effacer une note clinique détruirait la trace de ce qui
-- était su au moment de la décision — précisément ce qu'une revue d'incident
-- cherche à reconstituer.
create table note_intervention (
    identifiant    uuid          primary key,
    usager_id      uuid          not null,
    etablissement  varchar(32)   not null,
    type           varchar(40)   not null,
    resume         varchar(4000) not null,
    duree_minutes  integer       not null,
    alerte_liee    uuid,
    note_rectifiee uuid,
    auteur         varchar(128)  not null,
    realisee_a     timestamp     not null,
    consignee_a    timestamp     not null
);

create index idx_note_intervention_usager
    on note_intervention (etablissement, usager_id, realisee_a desc);
create index idx_note_intervention_periode on note_intervention (etablissement, realisee_a);

-- ------------------------------------------------------------------ Tâches

create table tache (
    identifiant      uuid         primary key,
    usager_id        uuid         not null,
    etablissement    varchar(32)  not null,
    libelle          varchar(500) not null,
    echeance         timestamp    not null,
    assigne_a        varchar(128),
    equipe_assignee  uuid,
    etat             varchar(16)  not null,
    origine          varchar(16)  not null,
    fait_declencheur uuid,
    motif_de_cloture varchar(512),
    cloture_par      varchar(128),
    cloturee_a       timestamp,
    cree_par         varchar(128) not null,
    creee_a          timestamp    not null
);

-- L'index porte l'échéance parce que la file est toujours triée par elle : trier
-- en mémoire donnerait une liste juste page par page et fausse dans l'ensemble.
create index idx_tache_file on tache (etablissement, etat, echeance);
create index idx_tache_usager on tache (etablissement, usager_id, echeance);
create index idx_tache_assigne on tache (etablissement, assigne_a, echeance);
create index idx_tache_fait on tache (etablissement, fait_declencheur);
