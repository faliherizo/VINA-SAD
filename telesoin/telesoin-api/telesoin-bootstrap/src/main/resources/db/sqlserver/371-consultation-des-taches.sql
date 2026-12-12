--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 371 — Pendant SQL Server de la 370 (PostgreSQL) : première ouverture d'une tâche par une personne (US-632). La
-- Security Policy la cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elle a une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:371-consultation-des-taches dbms:mssql splitStatements:false
create table consultation_de_tache (
    tache uniqueidentifier not null,
    personne nvarchar(128) not null,
    etablissement varchar(32) not null,
    consultee_a datetime2(6) not null,
    constraint pk_consultation_de_tache primary key (tache, personne),
    constraint consultation_de_tache_tache_fkey foreign key (tache) references tache (identifiant) on delete cascade,
    constraint consultation_de_tache_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_consultation_de_tache_personne on consultation_de_tache (etablissement, personne);
exec sys.sp_addextendedproperty N'MS_Description', N'Première ouverture d''une tâche par une personne (US-632) : la pastille « Tâches » compte les tâches ouvertes sans ligne à son nom.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_de_tache';
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche ouverte (tache.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_de_tache', N'COLUMN', N'tache';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a ouvert la tâche (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_de_tache', N'COLUMN', N'personne';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_de_tache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la première ouverture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_de_tache', N'COLUMN', N'consultee_a';
--rollback drop table consultation_de_tache;
