--liquibase formatted sql

--changeset vina:012-appels
--comment: Sessions d'appel audio et vidéo — section 10.6 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — appels
--
-- Aucune colonne d'enregistrement, et c'est délibéré : il n'y a rien à
-- enregistrer, et l'absence de colonne rend la garantie visible dans le schéma.
-- Un champ « enregistrement » à faux serait un champ qu'on peut mettre à vrai.
--
-- `demarre_a` est distinct de `ouvert_a` : le premier marque l'instant où deux
-- personnes ont pu se parler, le second celui où l'appel a commencé à sonner.
-- Les confondre gonflerait chaque durée du temps d'attente, et la charge
-- d'intervention mesurée serait fausse dans le sens qui arrange.
-- ---------------------------------------------------------------------------

create table session_appel (
    identifiant   uuid         primary key,
    usager_id     uuid         not null,
    etablissement varchar(32)  not null,
    nature        varchar(32)  not null,
    avec_video    boolean      not null,
    ouvert_par    varchar(128) not null,
    ouvert_a      timestamp    not null,
    alerte_liee   uuid,
    etat          varchar(16)  not null,
    demarre_a     timestamp,
    termine_a     timestamp
);

create index idx_appel_usager on session_appel (etablissement, usager_id, ouvert_a desc);
create index idx_appel_etat on session_appel (etablissement, etat, ouvert_a desc);

create table session_appel_participant (
    appel_id    uuid         not null references session_appel (identifiant),
    participant varchar(128) not null,
    primary key (appel_id, participant)
);
