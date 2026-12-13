--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 391 — Pendant SQL Server de la 390 (PostgreSQL) : appareils inscrits à la sonnerie des appels (US-634, ADR-0251). La
-- Security Policy la cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elle a une colonne etablissement.
-- La clé porte l'empreinte du jeton, non le jeton : une clé d'index SQL Server ne dépasse pas 900 octets.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:391-appareil-de-sonnerie dbms:mssql splitStatements:false
create table appareil_de_sonnerie (
    etablissement varchar(32) not null,
    empreinte_du_jeton varchar(64) not null,
    jeton varchar(4096) not null,
    voie nvarchar(16) not null,
    utilisateur nvarchar(128) not null,
    usager_id uniqueidentifier not null,
    enregistre_le datetime2(6) not null,
    constraint appareil_de_sonnerie_pkey primary key (etablissement, empreinte_du_jeton),
    constraint ck_appareil_de_sonnerie_voie check (voie in ('APNS_VOIP', 'FCM')),
    constraint appareil_de_sonnerie_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_appareil_de_sonnerie_dossier on appareil_de_sonnerie (etablissement, usager_id);
exec sys.sp_addextendedproperty N'MS_Description', N'Appareil inscrit à la sonnerie des appels d''un dossier par notification poussée (US-634, ADR-0251) : celui de l''usager ou d''un proche; un jeton périmé ou retiré à la déconnexion disparaît.', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 hexadécimale du jeton : la clé, de longueur fixe quel que soit le jeton.', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'empreinte_du_jeton';
exec sys.sp_addextendedproperty N'MS_Description', N'Jeton de la voie de sonnerie (PushKit ou FCM); désigne l''appareil, jamais la personne.', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'jeton';
exec sys.sp_addextendedproperty N'MS_Description', N'Voie de sonnerie : APNS_VOIP (iOS) ou FCM (Android).', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'voie';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit l''appareil : l''usager lui-même ou un proche.', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'utilisateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier dont les appels font sonner l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'appareil_de_sonnerie', N'COLUMN', N'enregistre_le';
--rollback drop table appareil_de_sonnerie;
