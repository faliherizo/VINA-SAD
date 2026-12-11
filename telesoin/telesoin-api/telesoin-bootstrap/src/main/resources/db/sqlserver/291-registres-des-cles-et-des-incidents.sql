--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 291 — Registre des clés et registre des incidents, en ajout seul, sur SQL Server (ADR-0060, ADR-0100, ADR-0227;
--       US-609-f)
--
-- Équivalent SQL Server des tables de la 104 (et de la contrainte reprise par la 142) et de la 140, avec leurs gardes
-- « en ajout seul » sans exception : elles survivent à la destruction de fin de contrat, dont le registre des clés est
-- la preuve. Ce sont les deux premières tables en ajout seul portées : aucune clé étrangère vers une table métier, et
-- leurs adaptateurs (RegistreDesClesJdbc, RegistreDesIncidentsJdbc) n'ont pas d'autre SQL propre. Instants en
-- datetime2(6), comme le timestamp sans fuseau de PostgreSQL : l'application y range l'UTC (InstantsEnBase).
-- registre_des_cles porte une colonne etablissement : la 270-cloisonner-toute-table la cloisonne, comme la 130 sur
-- PostgreSQL. signal_d_alerte, table de la plateforme, n'en porte pas.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:291-registre-des-cles dbms:mssql
--comment Devis 16.10 et 22.4 (ADR-0060) : cycle de vie de la clé maîtresse de chaque établissement, sans aucune clé.
create table registre_des_cles (
    identifiant    uniqueidentifier  not null,
    etablissement  varchar(32)       not null,
    nature         varchar(16)       not null,
    version_de_cle varchar(500)      null,
    par            nvarchar(128)     not null,
    le             datetime2(6)      not null,
    motif          nvarchar(500)     not null,
    constraint pk_registre_des_cles primary key (identifiant),
    constraint ck_registre_des_cles_nature check (nature in ('GENEREE', 'PIVOTEE', 'DETRUITE', 'SEL_GENERE',
                                                             'SEL_RENOUVELE')),
    constraint ck_registre_des_cles_version check (nature = 'DETRUITE' or version_de_cle is not null)
);
create index ix_registre_des_cles_etablissement on registre_des_cles (etablissement, le);
exec sys.sp_addextendedproperty N'MS_Description', N'Cycle de vie de la clé maîtresse de chaque établissement au service de clés (Devis 16.10, 22.4; ADR-0060) : jamais de clé, seulement l''identifiant de version, qui, quand et pourquoi. Conservé à la fin du contrat, comme le journal d''effacement.', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement dont la clé est concernée (sans clé étrangère : l''événement de destruction survit à l''établissement).', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'GENEREE (premier chiffrement), PIVOTEE (rotation), DETRUITE (effacement cryptographique de fin de contrat), SEL_GENERE ou SEL_RENOUVELE (versions du sel de pseudonymisation, ADR-0101).', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version de la clé au coffre; absent pour une destruction, qui vise toutes les versions.', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'version_de_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a provoqué l''événement, ou « systeme ».', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''événement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'le';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'registre_des_cles', N'COLUMN', N'motif';
--rollback drop table registre_des_cles;

--changeset telesoin:291-registre-des-cles-en-ajout-seul dbms:mssql splitStatements:false
--comment Devis 16.10 : le registre des clés est en ajout seul, sans exception — il survit à la destruction de fin de contrat, dont il est la preuve.
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo', N'registre_des_cles', N'Le registre des clés';

--changeset telesoin:291-registre-des-incidents dbms:mssql
--comment Devis 13.8, 14.4 (ADR-0100) : registre des incidents d'exploitation, alimenté par Alertmanager; table de la plateforme, sans établissement.
create table signal_d_alerte (
    id         uniqueidentifier  not null,
    empreinte  varchar(64)       not null,
    alerte     nvarchar(128)     not null,
    gravite    varchar(16)       not null,
    etat       varchar(16)       not null,
    resume     nvarchar(1000)    not null,
    debut_a    datetime2(6)      not null,
    retabli_a  datetime2(6)      null,
    recu_a     datetime2(6)      not null,
    constraint pk_signal_d_alerte primary key (id),
    constraint uk_signal_d_alerte unique (empreinte, debut_a, etat),
    constraint ck_signal_d_alerte_gravite check (gravite in ('P1', 'P2', 'P3', 'P4', 'NON_QUALIFIEE')),
    constraint ck_signal_d_alerte_etat check (etat in ('DECLENCHE', 'RESOLU')),
    constraint ck_signal_d_alerte_retabli check ((etat = 'RESOLU' and retabli_a is not null and retabli_a >= debut_a)
                                                 or (etat = 'DECLENCHE' and retabli_a is null))
);
create index ix_signal_d_alerte_debut on signal_d_alerte (debut_a);
exec sys.sp_addextendedproperty N'MS_Description', N'Registre des incidents d''exploitation (ADR-0100) : chaque changement d''état d''une alerte reçue d''Alertmanager, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du signal.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de l''alerte calculée par Alertmanager sur ses étiquettes (fingerprint).', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de la règle d''alerte (alertname).', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité déclarée par l''étiquette gravite de la règle : P1 à P4, ou NON_QUALIFIEE.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'gravite';
exec sys.sp_addextendedproperty N'MS_Description', N'DECLENCHE ou RESOLU.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé de la règle (annotation resume), sans renseignement de personne.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'resume';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''alerte selon Alertmanager (startsAt), UTC.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'debut_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''alerte selon Alertmanager (endsAt) pour un signal RESOLU, UTC.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'retabli_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Réception par Télésoin, de son horloge, UTC.', N'SCHEMA', N'dbo', N'TABLE', N'signal_d_alerte', N'COLUMN', N'recu_a';
--rollback drop table signal_d_alerte;

--changeset telesoin:291-registre-des-incidents-en-ajout-seul dbms:mssql splitStatements:false
--comment ADR-0100 : le registre des incidents est en ajout seul.
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo', N'signal_d_alerte', N'Le registre des incidents';
