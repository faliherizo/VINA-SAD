--liquibase formatted sql

--changeset telesoin:039-parametres-d-etablissement
--comment DYN-05 : paramètres fixés par l'établissement, datés, en ajout seul.
--
-- Une ligne par valeur fixée; aucune n'est modifiée ni retirée. La valeur en vigueur un jour donné
-- est la dernière dont la date d'effet le précède : l'historique répond donc à « quelle valeur
-- valait ce jour-là, et qui l'avait fixée ? ».

create table parametre_etablissement (
    etablissement varchar(32)  not null references etablissement (code),
    module_cle    varchar(41)  not null,
    cle           varchar(63)  not null,
    saisie_a      timestamp    not null,
    valeur        varchar(500) not null,
    effectif_du   date         not null,
    auteur        varchar(128) not null,
    primary key (etablissement, module_cle, cle, saisie_a)
);
