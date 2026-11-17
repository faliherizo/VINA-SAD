--liquibase formatted sql

--changeset telesoin:042-autorisations-ia
--comment FONC-S13 / Contrat 10.26 / ADR-0016 : registre des autorisations d'utiliser l'IA, en ajout seul.
--
-- Une ligne par autorisation écrite de l'organisme, avec les rubriques a) à e) de 10.26.02; une
-- ligne par restriction ou retrait (10.26.03). Rien n'est modifié ni retiré : l'état d'un jour donné
-- se recalcule de l'historique, et l'on sait toujours qui a inscrit quoi, sur quel écrit.
--
-- Aucune donnée ici, à dessein : les établissements qui avaient le module d'IA actif (migration 035)
-- n'ont aucune autorisation connue, et en inventer une serait un faux. L'application les signale
-- « actif sans autorisation enregistrée » tant que leur registre est vide.

create table autorisation_ia (
    identifiant         uuid         primary key,
    etablissement       varchar(32)  not null references etablissement (code),
    reference           varchar(200) not null,
    date_ecrit          date         not null,
    valide_du           date         not null,
    valide_au           date,
    nature_et_finalites varchar(4000) not null,
    types_de_donnees    varchar(4000) not null,
    categories          varchar(100) not null,
    mesures             varchar(4000) not null,
    tiers               varchar(4000) not null,
    lieu_de_traitement  varchar(4000) not null,
    conditions          varchar(4000),
    inscrite_par        varchar(128) not null,
    inscrite_a          timestamp    not null,
    constraint ck_autorisation_ia_periode check (valide_au is null or valide_au >= valide_du)
);

create index ix_autorisation_ia_etablissement on autorisation_ia (etablissement);

create table decision_autorisation_ia (
    autorisation uuid         not null references autorisation_ia (identifiant),
    saisie_a     timestamp    not null,
    nature       varchar(16)  not null,
    reference    varchar(200) not null,
    date_ecrit   date         not null,
    effectif_du  date         not null,
    texte        varchar(4000) not null,
    saisie_par   varchar(128) not null,
    primary key (autorisation, saisie_a),
    constraint ck_decision_autorisation_ia_nature check (nature in ('RESTRICTION', 'RETRAIT'))
);
