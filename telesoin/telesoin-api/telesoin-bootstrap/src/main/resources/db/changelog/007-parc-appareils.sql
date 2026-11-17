--liquibase formatted sql

--changeset vina:007-parc-appareils
--comment: Parc d'appareils — sections 9, 11 et 12 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — parc d'appareils
--
-- Contexte séparé du clinique (décision AD-19) : aucune clé étrangère vers les
-- mesures ou les alertes. Le seul lien est l'usager courant, qui matérialise
-- l'appariement. Logistique et clinique sont opérées par des personnes
-- différentes — possiblement un partenaire ; les coupler rendrait le
-- partenariat ingérable.
--
-- `reattributions` compte les cycles attribution → récupération → désinfection
-- → réattribution, exigés au titre de la volumétrie (section 12).
-- ---------------------------------------------------------------------------

create table appareil (
    numero_de_serie   varchar(64)  primary key,
    etablissement     varchar(32)  not null,
    famille           varchar(32)  not null,
    modele            varchar(128),
    entre_en_parc_a   timestamp    not null,
    etat              varchar(32)  not null,
    usager_courant    uuid,
    attribue_a        timestamp,
    motif             varchar(512),
    reattributions    integer      not null default 0
);

create index idx_appareil_etablissement on appareil (etablissement, etat);
create index idx_appareil_usager on appareil (usager_courant);
create index idx_appareil_famille on appareil (etablissement, famille, etat);
