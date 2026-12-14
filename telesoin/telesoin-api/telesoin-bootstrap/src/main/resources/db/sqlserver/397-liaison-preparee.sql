--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 397 — Pendant SQL Server de la 392 (PostgreSQL) : liaison institutionnelle préparée par l'administration (US-629,
-- suite; ADR-0261). La table est cloisonnée par la Security Policy (270-cloisonnement-en-dernier, runAlways) : elle a
-- une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:397-liaison-preparee dbms:mssql splitStatements:false
create table liaison_preparee (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    emetteur nvarchar(512) not null,
    locataire varchar(36) null,
    objet varchar(36) null,
    sujet nvarchar(255) null,
    preparee_par nvarchar(128) not null,
    preparee_le datetime2(6) not null,
    expire_le datetime2(6) not null,
    issue varchar(16) null,
    close_par nvarchar(128) null,
    close_le datetime2(6) null,
    constraint liaison_preparee_pkey primary key (identifiant),
    constraint ck_liaison_preparee_identite check (objet is not null or sujet is not null),
    constraint ck_liaison_preparee_echeance check (expire_le > preparee_le),
    constraint ck_liaison_preparee_issue check (issue in ('CONSOMMEE', 'REVOQUEE', 'ECHUE')),
    constraint ck_liaison_preparee_close check (((issue is null) and (close_par is null) and (close_le is null))
        or ((issue is not null) and (close_par is not null) and (close_le is not null))),
    constraint liaison_preparee_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
-- Une seule liaison ouverte par compte (index filtré, pendant de l'index partiel de PostgreSQL).
create unique index uq_liaison_preparee_ouverte on liaison_preparee (etablissement, compte) where issue is null;
create index ix_liaison_preparee_objet on liaison_preparee (etablissement, objet);
exec sys.sp_addextendedproperty N'MS_Description', N'Liaison institutionnelle préparée par l''administration pour un compte existant : l''identité fédérée qui l''ouvrira à la première connexion (ADR-0261). Une personne de deux établissements du même locataire garde un seul sujet.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la liaison préparée.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte que la liaison ouvrira (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Émetteur (iss) du fournisseur déclaré par l''établissement à la préparation, sans barre finale.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'emetteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Locataire Entra ID (tid) déclaré à la préparation, attendu dans le jeton; NULL hors Entra ID.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'locataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant d''objet Entra ID (oid) attendu, en minuscules; NULL si seul le sujet est attendu.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet (sub) attendu, tel quel; NULL si seul l''identifiant d''objet est attendu.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a préparé la liaison.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'preparee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la préparation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'preparee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) au-delà duquel la liaison n''ouvre plus rien (paramètre liaisonPrepareeJours du module identite).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'expire_le';
exec sys.sp_addextendedproperty N'MS_Description', N'CONSOMMEE (première connexion), REVOQUEE (administration) ou ECHUE (remplacée après échéance); NULL tant qu''elle est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui l''a close : la personne à sa connexion, ou l''administration; NULL tant qu''elle est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'close_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la clôture (UTC); NULL tant qu''elle est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_preparee', N'COLUMN', N'close_le';
