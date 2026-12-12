--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 375 — Pendant SQL Server de la 374 (PostgreSQL) : activation de l'invitation au portail (US-643, ADR-0244) — origine,
-- essais faux, compte ouvert, second facteur imposé.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:375-activation-du-compte-de-l-usager dbms:mssql splitStatements:false
alter table invitation_au_portail_usager add
    origine varchar(24) not null constraint df_invitation_au_portail_usager_origine default 'PERSONNEL',
    echecs_d_activation int not null constraint df_invitation_au_portail_usager_echecs default 0,
    compte_ouvert nvarchar(128) null,
    second_facteur_impose bit not null constraint df_invitation_au_portail_usager_second_facteur default 0;
--rollback alter table invitation_au_portail_usager drop constraint df_invitation_au_portail_usager_origine, df_invitation_au_portail_usager_echecs, df_invitation_au_portail_usager_second_facteur; alter table invitation_au_portail_usager drop column origine, echecs_d_activation, compte_ouvert, second_facteur_impose;

-- Lot distinct : SQL Server compile un lot entier avant de l'exécuter, et les colonnes ajoutées ci-dessus n'y existent
-- pas encore pour les contraintes et l'index qui les nomment.
--changeset telesoin:375-activation-du-compte-de-l-usager-contraintes dbms:mssql splitStatements:false
alter table invitation_au_portail_usager add
    constraint ck_invitation_au_portail_usager_origine check (origine in ('PERSONNEL', 'DEMANDE_DE_L_USAGER')),
    constraint ck_invitation_au_portail_usager_echecs check (echecs_d_activation between 0 and 5),
    constraint ck_invitation_au_portail_usager_compte_ouvert check ((consommee_a is null and compte_ouvert is null)
        or (consommee_a is not null and compte_ouvert is not null));
create index ix_invitation_au_portail_usager_compte on invitation_au_portail_usager (compte_ouvert);
exec sys.sp_addextendedproperty N'MS_Description', N'PERSONNEL (geste du personnel, code remis en personne) ou DEMANDE_DE_L_USAGER (US-650 : second facteur imposé à l''activation).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'origine';
exec sys.sp_addextendedproperty N'MS_Description', N'Essais d''activation faux sur l''invitation active; le cinquième la révoque (US-643).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'echecs_d_activation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion attribué au compte ouvert par l''activation (compte_utilisateur.identifiant); nul tant qu''elle n''est pas consommée.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'compte_ouvert';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''activation a imposé le second facteur au compte ouvert (paramètre secondFacteurDeLUsager ou demande de l''usager); relu à la connexion.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'second_facteur_impose';
--rollback drop index ix_invitation_au_portail_usager_compte on invitation_au_portail_usager; alter table invitation_au_portail_usager drop constraint ck_invitation_au_portail_usager_compte_ouvert, ck_invitation_au_portail_usager_echecs, ck_invitation_au_portail_usager_origine;
