--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 373 — Pendant SQL Server de la 372 (PostgreSQL) : invitation à usage unique au portail (US-642, ADR-0244). La
-- Security Policy la cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elle a une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:373-invitation-au-portail-de-l-usager dbms:mssql splitStatements:false
create table invitation_au_portail_usager (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    nature nvarchar(16) not null,
    nom_du_proche nvarchar(128) null,
    consultation bit null,
    saisie bit null,
    notifications bit null,
    type_beneficiaire_id uniqueidentifier null,
    empreinte_du_jeton varchar(64) not null,
    empreinte_du_code varchar(64) not null,
    emise_a datetime2(6) not null,
    echeance datetime2(6) not null,
    emise_par nvarchar(128) not null,
    revoquee_a datetime2(6) null,
    revoquee_par nvarchar(128) null,
    consommee_a datetime2(6) null,
    constraint invitation_au_portail_usager_pkey primary key (identifiant),
    constraint uq_invitation_au_portail_usager_jeton unique (empreinte_du_jeton),
    constraint ck_invitation_au_portail_usager_nature check (nature in ('USAGER', 'PROCHE')),
    constraint ck_invitation_au_portail_usager_proche check (nature = 'USAGER' or (nom_du_proche is not null
        and consultation is not null and saisie is not null and notifications is not null
        and type_beneficiaire_id is not null)),
    constraint ck_invitation_au_portail_usager_echeance check (echeance > emise_a),
    constraint invitation_au_portail_usager_etablissement_fkey foreign key (etablissement) references etablissement (code),
    constraint invitation_au_portail_usager_type_beneficiaire_id_fkey foreign key (type_beneficiaire_id)
        references valeur_referentiel (id)
);
create index ix_invitation_au_portail_usager on invitation_au_portail_usager (etablissement, usager_id);
exec sys.sp_addextendedproperty N'MS_Description', N'Invitation à usage unique au portail (US-642, ADR-0244), pour l''usager ou un proche aidant; seules les empreintes de ses secrets sont conservées.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''invitation, tiré d''un générateur cryptographique.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de l''invitation et du compte qu''elle ouvrira (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche de l''usager (usager.identifiant) à laquelle le compte se rattachera.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'USAGER (compte de l''usager) ou PROCHE (compte d''un proche aidant lié par consentement).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du proche aidant invité; nul pour l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'nom_du_proche';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée du consentement promis au proche : consultation des mesures.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'consultation';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée du consentement promis au proche : saisie des mesures.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'saisie';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée du consentement promis au proche : réception des notifications.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'notifications';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de bénéficiaire du consentement promis au proche (valeur_referentiel.id, type type-de-beneficiaire).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'type_beneficiaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 (hexadécimal) du jeton de 128 bits du lien; jamais le jeton.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'empreinte_du_jeton';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 (hexadécimal), salée de l''identifiant, du code de remise; jamais le code.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'empreinte_du_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''émission (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'emise_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''échéance (UTC), selon la durée retenue par l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a émis l''invitation.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'emise_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la révocation (UTC); nul si elle n''a pas été révoquée.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'revoquee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui l''a révoquée.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'revoquee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''activation qui l''a consommée (US-643); nul tant qu''elle ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'consommee_a';
--rollback drop table invitation_au_portail_usager;
