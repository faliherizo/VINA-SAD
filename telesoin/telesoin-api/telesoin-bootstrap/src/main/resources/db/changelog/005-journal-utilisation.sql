--liquibase formatted sql

--changeset vina:005-journal-utilisation
--comment: Journal d'utilisation de la plateforme — section 17.3 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — journal d'utilisation
--
-- Fait en écriture seule : une ligne par acte métier, jamais modifiée ni
-- supprimée. Aucun compteur n'est pré-agrégé (décision AD-12) — l'agrégation a
-- lieu à la lecture, ce qui permet de RECALCULER les indicateurs si l'équipe
-- d'évaluation retient une autre définition de l'« intervenant actif ». Un
-- compteur incrémenté ne saurait pas revenir en arrière.
--
-- Volumétrie attendue : 80 intervenants x 50 actes/jour x 420 jours ≈ 1,7 M de
-- lignes. Les deux index couvrent les deux seules lectures : par période, et
-- par auteur sur une période.
-- ---------------------------------------------------------------------------

create table journal_utilisation (
    id             uuid         primary key,
    etablissement  varchar(32)  not null,
    auteur         varchar(128) not null,
    roles_auteur   varchar(512),
    acte           varchar(48)  not null,
    usager_id      uuid,
    survenu_a      timestamp    not null,
    duree_ms       bigint       not null,
    reussi         boolean      not null
);

create index idx_journal_periode on journal_utilisation (etablissement, survenu_a);
create index idx_journal_auteur on journal_utilisation (etablissement, auteur, survenu_a);
