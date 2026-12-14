--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 395 — Pendant SQL Server de la 394 (PostgreSQL) : représentation de l'usager inapte ou mineur et inaptitude
-- consignée à la fiche (US-646, ADR-0263). Les deux tables sont cloisonnées par la Security Policy
-- (270-cloisonnement-en-dernier, runAlways) : elles ont une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:395-representation-de-l-usager dbms:mssql splitStatements:false
create table representation_de_l_usager (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    nom nvarchar(128) not null,
    qualite_id uniqueidentifier not null,
    nature_de_la_piece nvarchar(200) null,
    reference_de_la_piece nvarchar(200) null,
    echeance_de_revue date not null,
    compte nvarchar(128) null,
    consentement_id uniqueidentifier null,
    invitation_id uniqueidentifier null,
    designee_par nvarchar(128) not null,
    designee_le datetime2(6) not null,
    designee_jour date not null,
    revue_par nvarchar(128) null,
    revue_le datetime2(6) null,
    revue_jour date null,
    avis_de_revue_le datetime2(6) null,
    avis_de_seuil_le datetime2(6) null,
    motif_de_fin varchar(32) null,
    fin_par nvarchar(128) null,
    fin_le datetime2(6) null,
    fin_jour date null,
    constraint representation_de_l_usager_pkey primary key (identifiant),
    constraint ck_representation_de_l_usager_piece check ((nature_de_la_piece is null and reference_de_la_piece is null)
        or (nature_de_la_piece is not null and reference_de_la_piece is not null)),
    constraint ck_representation_de_l_usager_lien check (invitation_id is not null
        or (compte is not null and consentement_id is not null)),
    constraint ck_representation_de_l_usager_echeance check (echeance_de_revue > designee_jour),
    constraint ck_representation_de_l_usager_revue check ((revue_par is null and revue_le is null and revue_jour is null)
        or (revue_par is not null and revue_le is not null and revue_jour is not null)),
    constraint ck_representation_de_l_usager_motif check (motif_de_fin in ('RETRAIT_PAR_L_EQUIPE',
        'ECHEANCE_DE_REVUE_DEPASSEE', 'SEUIL_D_AGE_ATTEINT')),
    constraint ck_representation_de_l_usager_fin check ((motif_de_fin is null and fin_par is null and fin_le is null
        and fin_jour is null) or (motif_de_fin is not null and fin_par is not null and fin_le is not null
        and fin_jour is not null)),
    constraint representation_de_l_usager_etablissement_fkey foreign key (etablissement) references etablissement (code),
    constraint representation_de_l_usager_qualite_id_fkey foreign key (qualite_id) references valeur_referentiel (id)
);
create index ix_representation_de_l_usager_fiche on representation_de_l_usager (etablissement, usager_id);
create index ix_representation_de_l_usager_invitation on representation_de_l_usager (etablissement, invitation_id);

create table inaptitude_de_l_usager (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    constatee_le date not null,
    precision_du_constat nvarchar(500) not null,
    consignee_par nvarchar(128) not null,
    consignee_le datetime2(6) not null,
    consignee_jour date not null,
    levee_par nvarchar(128) null,
    levee_le datetime2(6) null,
    levee_jour date null,
    constraint inaptitude_de_l_usager_pkey primary key (identifiant),
    constraint ck_inaptitude_de_l_usager_constat check (constatee_le <= consignee_jour),
    constraint ck_inaptitude_de_l_usager_levee check ((levee_par is null and levee_le is null and levee_jour is null)
        or (levee_par is not null and levee_le is not null and levee_jour is not null)),
    constraint inaptitude_de_l_usager_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_inaptitude_de_l_usager_fiche on inaptitude_de_l_usager (etablissement, usager_id);

alter table consentement add representation bit not null constraint df_consentement_representation default 0;
alter table invitation_au_portail_usager add representation bit null;
alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
alter table suspension_de_compte add constraint ck_suspension_de_compte_motif
    check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES', 'INAPTITUDE'));

exec sys.sp_addextendedproperty N'MS_Description', N'Représentation d''un usager inapte ou mineur par un proche (US-646, ADR-0263) : la qualité, la pièce qui la fonde, l''échéance de revue et le consentement de représentation qui ouvre le dossier au représentant. Rien ne s''efface : la fin garde son motif.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la représentation.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche de l''usager représenté (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du représentant, tel que l''équipe le connaît.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Qualité du représentant (valeur_referentiel.id, type qualite-du-representant) : tuteur, mandataire, autorité parentale, proche aidant.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'qualite_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de la pièce justificative (jugement, mandat homologué, acte de naissance…); nulle si la qualité n''en exige pas.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'nature_de_la_piece';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de la pièce justificative (numéro de dossier, de jugement…); nulle avec la nature.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'reference_de_la_piece';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement où la représentation doit être revue; au-delà, elle prend fin si l''établissement l''a décidé (paramètre retraitDeLaRepresentationALEcheance).', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'echeance_de_revue';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du représentant (compte_utilisateur.identifiant); nul tant que l''invitation n''est pas activée.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement de représentation du représentant (consentement.id); nul tant que l''invitation n''est pas activée.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'consentement_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Invitation au portail qui ouvrira le compte du représentant (invitation_au_portail_usager.identifiant); nulle s''il avait déjà un compte.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'invitation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a désigné le représentant.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'designee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la désignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'designee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement de la désignation.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'designee_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a fait la dernière revue; nul avant la première revue.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'revue_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière revue (UTC); nul avant la première revue.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'revue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement de la dernière revue; nul avant la première revue.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'revue_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) où l''équipe a été avisée que la revue approche ou est échue; nul depuis la dernière revue.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'avis_de_revue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) où l''équipe a été avisée que l''usager a atteint le seuil d''âge (CCQ, art. 14); nul sinon.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'avis_de_seuil_le';
exec sys.sp_addextendedproperty N'MS_Description', N'RETRAIT_PAR_L_EQUIPE, ECHEANCE_DE_REVUE_DEPASSEE ou SEUIL_D_AGE_ATTEINT; nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'motif_de_fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a mis fin à la représentation (le personnel, ou le traitement quotidien); nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'fin_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la fin (UTC); nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'fin_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement de la fin; nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'representation_de_l_usager', N'COLUMN', N'fin_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Inaptitude consignée à la fiche d''un usager (US-646, ADR-0263) : tant qu''elle est en vigueur, l''usager ne peut être invité au portail et son compte est suspendu. Rien ne s''efface : levée, la ligne garde qui l''a levée.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''inaptitude consignée.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche de l''usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour où l''inaptitude a été constatée (évaluation, jugement, homologation).', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'constatee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du constat : qui l''a établi, sur quel fondement.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'precision_du_constat';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a consigné l''inaptitude.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'consignee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement de la consignation.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'consignee_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du personnel qui a levé l''inaptitude; nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'levee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la levée (UTC); nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'levee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''établissement de la levée; nul tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'inaptitude_de_l_usager', N'COLUMN', N'levee_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le consentement est de représentation (US-646) : le bénéficiaire agit pour l''usager inapte ou mineur; il exige les trois autres portées.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'representation';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée du consentement promis au proche : représentation de l''usager (US-646); nulle pour l''usager, faux pour un proche aidant ordinaire.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_usager', N'COLUMN', N'representation';
exec sys.sp_updateextendedproperty N'MS_Description', N'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager), FIN_DU_SUIVI (dernier épisode clos depuis le délai de l''établissement, US-645), DECES (décès signalé par le système source, US-645) ou INAPTITUDE (inaptitude consignée à la fiche, US-646).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'motif';
exec sys.sp_updateextendedproperty N'MS_Description', N'Ce qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant), l''épisode clos (episode_suivi.id), le changement de situation (changement_de_situation.identifiant) ou l''inaptitude consignée (inaptitude_de_l_usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_compte', N'COLUMN', N'cause';
--rollback alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
--rollback alter table suspension_de_compte add constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES'));
--rollback alter table invitation_au_portail_usager drop column representation;
--rollback alter table consentement drop constraint df_consentement_representation;
--rollback alter table consentement drop column representation;
--rollback drop table inaptitude_de_l_usager;
--rollback drop table representation_de_l_usager;
