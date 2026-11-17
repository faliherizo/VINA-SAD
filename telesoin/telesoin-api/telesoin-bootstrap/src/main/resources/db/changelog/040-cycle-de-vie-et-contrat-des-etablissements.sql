--liquibase formatted sql

--changeset telesoin:040-cycle-de-vie-et-contrat-des-etablissements
--comment DYN-SA-01, DYN-SA-02, DYN-SA-08 : état du cycle de vie et contrat de chaque établissement.
--
-- L'état remplace le booléen « actif » : actif → ACTIF, inactif → SUSPENDU (le seul sens qu'il
-- avait). Le contrat est facultatif : un établissement inscrit avant cette version n'en a pas tant
-- que l'exploitation ne l'a pas saisi, et il n'a alors aucun plafond de licences.

alter table etablissement add column etat varchar(20);

update etablissement set etat = case when actif then 'ACTIF' else 'SUSPENDU' end;

alter table etablissement alter column etat set not null;

alter table etablissement drop column actif;

create table contrat_etablissement (
    etablissement        varchar(32)  primary key references etablissement (code),
    lot                  varchar(40)  not null,
    debut                date         not null,
    fin                  date         not null,
    options_prevues      integer      not null,
    options_exercees     integer      not null,
    plafond_de_licences  integer,
    seuil_d_alerte       integer      not null,
    region_d_hebergement varchar(120) not null
);
