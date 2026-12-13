--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 381 — Pendant SQL Server de la 380 (PostgreSQL) : comptes d'usager et consentements à la fusion de dossiers (US-647,
-- ADR-0244). La Security Policy les cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elles ont une
-- colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:381-compte-et-fusion-de-dossiers dbms:mssql splitStatements:false
create table suspension_de_compte (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    motif varchar(32) not null,
    cause uniqueidentifier not null,
    suspendue_le datetime2(6) not null,
    levee_le datetime2(6) null,
    constraint suspension_de_compte_pkey primary key (identifiant),
    constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS')),
    constraint ck_suspension_de_compte_levee check (levee_le is null or levee_le >= suspendue_le),
    constraint suspension_de_compte_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_suspension_de_compte_cause on suspension_de_compte (etablissement, cause);

create table avis_au_compte (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    nature varchar(32) not null,
    cause uniqueidentifier not null,
    emis_le datetime2(6) not null,
    lu_le datetime2(6) null,
    constraint avis_au_compte_pkey primary key (identifiant),
    constraint ck_avis_au_compte_nature check (nature in ('DOSSIER_REGROUPE', 'AUTRE_COMPTE_SUSPENDU', 'FUSION_ANNULEE')),
    constraint ck_avis_au_compte_lu check (lu_le is null or lu_le >= emis_le),
    constraint avis_au_compte_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_avis_au_compte_compte on avis_au_compte (etablissement, compte);
create index ix_avis_au_compte_cause on avis_au_compte (etablissement, cause);

create table report_de_consentement (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    cause uniqueidentifier not null,
    conserve_id uniqueidentifier not null,
    origine uniqueidentifier not null,
    reporte uniqueidentifier null,
    reporte_le datetime2(6) not null,
    retabli_le datetime2(6) null,
    retabli uniqueidentifier null,
    constraint report_de_consentement_pkey primary key (identifiant),
    constraint ck_report_de_consentement_retabli check (retabli is null or retabli_le is not null),
    constraint report_de_consentement_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_report_de_consentement_cause on report_de_consentement (etablissement, cause);
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension d''un compte pour un motif typé, et sa levée (US-647, ADR-0244).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la suspension.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du compte (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte suspendu (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Décision qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'cause';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la suspension (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'suspendue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la levée (UTC), à l''annulation de la fusion; nul tant qu''elle dure.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'levee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Avis montré au titulaire d''un compte à sa connexion, jusqu''à ce qu''il en prenne connaissance (US-647).', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''avis.', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du compte (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte avisé (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'DOSSIER_REGROUPE, AUTRE_COMPTE_SUSPENDU ou FUSION_ANNULEE; aucun renseignement clinique.', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Décision qui a fait naître l''avis : le doublon (doublon_d_usagers.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'cause';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''émission (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'emis_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où le titulaire en a pris connaissance (UTC); nul tant qu''il ne l''a pas fait.', N'SCHEMA', N'dbo', N'TABLE', N'avis_au_compte', N'COLUMN', N'lu_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Report d''un consentement à un tiers du dossier versé au dossier conservé, à la fusion, et son rétablissement à l''annulation (US-647, ADR-0028).', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du report.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement des dossiers (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Doublon fusionné (doublon_d_usagers.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'cause';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier conservé (usager.identifiant) où le consentement est reporté.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'conserve_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement du dossier versé (consentement.identifiant), révoqué au report.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'origine';
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement accordé au dossier conservé; nul si le conservé en portait déjà un actif pour ce bénéficiaire.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'reporte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du report (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'reporte_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du rétablissement à l''annulation de la fusion (UTC); nul tant qu''elle n''est pas annulée.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'retabli_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement accordé de nouveau au dossier versé à l''annulation; nul si l''usager avait révoqué ce bénéficiaire entre-temps.', N'SCHEMA', N'dbo', N'TABLE', N'report_de_consentement', N'COLUMN', N'retabli';
--rollback drop table report_de_consentement; drop table avis_au_compte; drop table suspension_de_compte;
