--liquibase formatted sql

--changeset telesoin:382-cycle-de-vie-du-compte
--comment US-645 (ADR-0244) : cycle de vie du compte de l'usager — suspension à la fin du suivi et au décès.
--
-- Deux motifs s'ajoutent à la suspension typée de US-647 : FIN_DU_SUIVI (le dernier épisode clos depuis le délai
-- DYN-05; cause : l'épisode) et DECES (signalé par l'interface ADT; cause : le changement de situation). La lecture des
-- suspensions en vigueur d'un compte, à chaque passage de l'ordonnanceur et au dossier, prend l'index ci-dessous.
alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
alter table suspension_de_compte add constraint ck_suspension_de_compte_motif
    check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES'));
create index ix_suspension_de_compte_compte on suspension_de_compte (etablissement, compte);

comment on column suspension_de_compte.motif is 'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager), FIN_DU_SUIVI (dernier épisode clos depuis le délai de l''établissement, US-645) ou DECES (décès signalé par le système source, US-645).';
comment on column suspension_de_compte.cause is 'Ce qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant), l''épisode clos (episode_suivi.id) ou le changement de situation (changement_de_situation.identifiant).';
--rollback drop index ix_suspension_de_compte_compte;
--rollback alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
--rollback alter table suspension_de_compte add constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS'));
