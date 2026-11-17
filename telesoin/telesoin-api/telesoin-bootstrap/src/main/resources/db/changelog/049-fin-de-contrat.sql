--liquibase formatted sql

--changeset telesoin:049-fin-de-contrat
--comment FONC-S05 (Contrat 10.05, 10.06) : échéance de l'extraction de fin de contrat, remise du paquet, accusé de réception.
--
-- Trois tables et non trois groupes de colonnes facultatives : chaque fait s'inscrit une fois, par
-- ajout, et n'est jamais réécrit. L'engagement fixe l'échéance (30 jours suivant l'expiration du
-- contrat, Contrat 10.06); la remise désigne un paquet effectivement produit (paquet_de_donnees) et
-- en reprend l'empreinte; l'accusé suit la remise. La clé de chacune est l'établissement : une
-- clôture n'est engagée qu'une fois, un établissement clôturé ne revient pas.
create table fin_de_contrat (
    etablissement  varchar(32)  primary key references etablissement (code),
    engagee_a      timestamp    not null,
    engagee_par    varchar(128) not null,
    expiration     date         not null,
    echeance       date         not null,
    constraint ck_fin_de_contrat_echeance check (echeance >= expiration)
);

create table remise_de_fin_de_contrat (
    etablissement  varchar(32)  primary key references fin_de_contrat (etablissement),
    paquet         uuid         not null references paquet_de_donnees (id),
    empreinte      varchar(64)  not null,
    remise_a       timestamp    not null,
    remise_par     varchar(128) not null,
    moyen          varchar(200) not null
);

create table accuse_de_fin_de_contrat (
    etablissement  varchar(32)  primary key references remise_de_fin_de_contrat (etablissement),
    accuse_a       timestamp    not null,
    signataire     varchar(128) not null,
    fonction       varchar(128) not null
);

comment on table fin_de_contrat is 'Engagement de la fin de contrat de l''établissement et échéance de l''extraction de ses données (FONC-S05, Contrat 10.06).';
comment on column fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_de_contrat.engagee_a is 'Engagement de la clôture (UTC).';
comment on column fin_de_contrat.engagee_par is 'Compte d''exploitation qui a engagé la clôture.';
comment on column fin_de_contrat.expiration is 'Date d''expiration du contrat retenue comme point de départ du délai d''extraction.';
comment on column fin_de_contrat.echeance is 'Dernier jour pour remettre les données à l''organisme : 30 jours suivant l''expiration (Contrat 10.06).';
comment on table remise_de_fin_de_contrat is 'Remise du paquet de fin de contrat à l''organisme, consignée par l''exploitation (FONC-S05).';
comment on column remise_de_fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column remise_de_fin_de_contrat.paquet is 'Paquet remis (paquet_de_donnees.id).';
comment on column remise_de_fin_de_contrat.empreinte is 'Empreinte SHA-256 de l''archive remise, reprise du paquet.';
comment on column remise_de_fin_de_contrat.remise_a is 'Consignation de la remise (UTC).';
comment on column remise_de_fin_de_contrat.remise_par is 'Compte d''exploitation qui a consigné la remise.';
comment on column remise_de_fin_de_contrat.moyen is 'Moyen de remise déclaré (dépôt sécurisé, support chiffré).';
comment on table accuse_de_fin_de_contrat is 'Accusé de réception du paquet de fin de contrat donné par l''organisme (FONC-S05).';
comment on column accuse_de_fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column accuse_de_fin_de_contrat.accuse_a is 'Accusé de réception (UTC).';
comment on column accuse_de_fin_de_contrat.signataire is 'Personne de l''organisme qui accuse réception.';
comment on column accuse_de_fin_de_contrat.fonction is 'Fonction de la personne qui accuse réception.';
