--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 383 — Pendant SQL Server de la 382 (PostgreSQL) : suspension du compte de l'usager à la fin du suivi et au décès
-- (US-645, ADR-0244). Deux motifs typés de plus, et l'index des suspensions par compte.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:383-cycle-de-vie-du-compte dbms:mssql splitStatements:false
alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
alter table suspension_de_compte add constraint ck_suspension_de_compte_motif
    check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES'));
create index ix_suspension_de_compte_compte on suspension_de_compte (etablissement, compte);

exec sys.sp_updateextendedproperty N'MS_Description', N'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager), FIN_DU_SUIVI (dernier épisode clos depuis le délai de l''établissement, US-645) ou DECES (décès signalé par le système source, US-645).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'motif';
exec sys.sp_updateextendedproperty N'MS_Description', N'Ce qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant), l''épisode clos (episode_suivi.id) ou le changement de situation (changement_de_situation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'cause';
--rollback drop index ix_suspension_de_compte_compte on suspension_de_compte;
--rollback alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
--rollback alter table suspension_de_compte add constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS'));
