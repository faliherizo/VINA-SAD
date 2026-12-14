--liquibase formatted sql

--changeset telesoin:405-representation-de-l-usager dbms:oracle
--comment US-646 (ADR-0263) : pendant Oracle des 394 (PostgreSQL) et 395 (SQL Server) — représentation, inaptitude, portée « représentation »
-- Les fichiers 400 à 403, déjà appliqués, ne se réécrivent plus (ADR-0260) : ce pendant s'ajoute à la suite.
create table representation_de_l_usager (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    nom varchar2(128 char) not null,
    qualite_id raw(16) not null,
    nature_de_la_piece varchar2(200 char) null,
    reference_de_la_piece varchar2(200 char) null,
    echeance_de_revue date not null,
    compte varchar2(128 char) null,
    consentement_id raw(16) null,
    invitation_id raw(16) null,
    designee_par varchar2(128 char) not null,
    designee_le timestamp(6) not null,
    designee_jour date not null,
    revue_par varchar2(128 char) null,
    revue_le timestamp(6) null,
    revue_jour date null,
    avis_de_revue_le timestamp(6) null,
    avis_de_seuil_le timestamp(6) null,
    motif_de_fin varchar2(32 char) null,
    fin_par varchar2(128 char) null,
    fin_le timestamp(6) null,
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
        and fin_jour is not null))
);
alter table representation_de_l_usager add constraint representation_de_l_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table representation_de_l_usager add constraint representation_de_l_usager_qualite_id_fkey foreign key (qualite_id) references valeur_referentiel (id);
create index ix_representation_de_l_usager_fiche on representation_de_l_usager (etablissement, usager_id);
create index ix_representation_de_l_usager_invitation on representation_de_l_usager (etablissement, invitation_id);
create table inaptitude_de_l_usager (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    constatee_le date not null,
    precision_du_constat varchar2(500 char) not null,
    consignee_par varchar2(128 char) not null,
    consignee_le timestamp(6) not null,
    consignee_jour date not null,
    levee_par varchar2(128 char) null,
    levee_le timestamp(6) null,
    levee_jour date null,
    constraint inaptitude_de_l_usager_pkey primary key (identifiant),
    constraint ck_inaptitude_de_l_usager_constat check (constatee_le <= consignee_jour),
    constraint ck_inaptitude_de_l_usager_levee check ((levee_par is null and levee_le is null and levee_jour is null)
        or (levee_par is not null and levee_le is not null and levee_jour is not null))
);
alter table inaptitude_de_l_usager add constraint inaptitude_de_l_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_inaptitude_de_l_usager_fiche on inaptitude_de_l_usager (etablissement, usager_id);
alter table consentement add representation boolean default false not null;
alter table invitation_au_portail_usager add representation boolean null;
alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
alter table suspension_de_compte add constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES', 'INAPTITUDE'));
comment on table representation_de_l_usager is 'Représentation d''un usager inapte ou mineur par un proche (US-646, ADR-0263) : la qualité, la pièce qui la fonde, l''échéance de revue et le consentement de représentation qui ouvre le dossier au représentant. Rien ne s''efface : la fin garde son motif.';
comment on column representation_de_l_usager.identifiant is 'Identifiant de la représentation.';
comment on column representation_de_l_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column representation_de_l_usager.usager_id is 'Fiche de l''usager représenté (usager.identifiant).';
comment on column representation_de_l_usager.nom is 'Nom du représentant, tel que l''équipe le connaît.';
comment on column representation_de_l_usager.qualite_id is 'Qualité du représentant (valeur_referentiel.id, type qualite-du-representant) : tuteur, mandataire, autorité parentale, proche aidant.';
comment on column representation_de_l_usager.nature_de_la_piece is 'Nature de la pièce justificative (jugement, mandat homologué, acte de naissance…); nulle si la qualité n''en exige pas.';
comment on column representation_de_l_usager.reference_de_la_piece is 'Référence de la pièce justificative (numéro de dossier, de jugement…); nulle avec la nature.';
comment on column representation_de_l_usager.echeance_de_revue is 'Jour de l''établissement où la représentation doit être revue; au-delà, elle prend fin si l''établissement l''a décidé (paramètre retraitDeLaRepresentationALEcheance).';
comment on column representation_de_l_usager.compte is 'Compte du représentant (compte_utilisateur.identifiant); nul tant que l''invitation n''est pas activée.';
comment on column representation_de_l_usager.consentement_id is 'Consentement de représentation du représentant (consentement.id); nul tant que l''invitation n''est pas activée.';
comment on column representation_de_l_usager.invitation_id is 'Invitation au portail qui ouvrira le compte du représentant (invitation_au_portail_usager.identifiant); nulle s''il avait déjà un compte.';
comment on column representation_de_l_usager.designee_par is 'Compte du personnel qui a désigné le représentant.';
comment on column representation_de_l_usager.designee_le is 'Instant de la désignation (UTC).';
comment on column representation_de_l_usager.designee_jour is 'Jour de l''établissement de la désignation.';
comment on column representation_de_l_usager.revue_par is 'Compte du personnel qui a fait la dernière revue; nul avant la première revue.';
comment on column representation_de_l_usager.revue_le is 'Instant de la dernière revue (UTC); nul avant la première revue.';
comment on column representation_de_l_usager.revue_jour is 'Jour de l''établissement de la dernière revue; nul avant la première revue.';
comment on column representation_de_l_usager.avis_de_revue_le is 'Instant (UTC) où l''équipe a été avisée que la revue approche ou est échue; nul depuis la dernière revue.';
comment on column representation_de_l_usager.avis_de_seuil_le is 'Instant (UTC) où l''équipe a été avisée que l''usager a atteint le seuil d''âge (CCQ, art. 14); nul sinon.';
comment on column representation_de_l_usager.motif_de_fin is 'RETRAIT_PAR_L_EQUIPE, ECHEANCE_DE_REVUE_DEPASSEE ou SEUIL_D_AGE_ATTEINT; nul tant qu''elle est en vigueur.';
comment on column representation_de_l_usager.fin_par is 'Compte qui a mis fin à la représentation (le personnel, ou le traitement quotidien); nul tant qu''elle est en vigueur.';
comment on column representation_de_l_usager.fin_le is 'Instant de la fin (UTC); nul tant qu''elle est en vigueur.';
comment on column representation_de_l_usager.fin_jour is 'Jour de l''établissement de la fin; nul tant qu''elle est en vigueur.';
comment on table inaptitude_de_l_usager is 'Inaptitude consignée à la fiche d''un usager (US-646, ADR-0263) : tant qu''elle est en vigueur, l''usager ne peut être invité au portail et son compte est suspendu. Rien ne s''efface : levée, la ligne garde qui l''a levée.';
comment on column inaptitude_de_l_usager.identifiant is 'Identifiant de l''inaptitude consignée.';
comment on column inaptitude_de_l_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column inaptitude_de_l_usager.usager_id is 'Fiche de l''usager (usager.identifiant).';
comment on column inaptitude_de_l_usager.constatee_le is 'Jour où l''inaptitude a été constatée (évaluation, jugement, homologation).';
comment on column inaptitude_de_l_usager.precision_du_constat is 'Précision du constat : qui l''a établi, sur quel fondement.';
comment on column inaptitude_de_l_usager.consignee_par is 'Compte du personnel qui a consigné l''inaptitude.';
comment on column inaptitude_de_l_usager.consignee_le is 'Instant de la consignation (UTC).';
comment on column inaptitude_de_l_usager.consignee_jour is 'Jour de l''établissement de la consignation.';
comment on column inaptitude_de_l_usager.levee_par is 'Compte du personnel qui a levé l''inaptitude; nul tant qu''elle est en vigueur.';
comment on column inaptitude_de_l_usager.levee_le is 'Instant de la levée (UTC); nul tant qu''elle est en vigueur.';
comment on column inaptitude_de_l_usager.levee_jour is 'Jour de l''établissement de la levée; nul tant qu''elle est en vigueur.';
comment on column consentement.representation is 'Vrai si le consentement est de représentation (US-646) : le bénéficiaire agit pour l''usager inapte ou mineur; il exige les trois autres portées.';
comment on column invitation_au_portail_usager.representation is 'Portée du consentement promis au proche : représentation de l''usager (US-646); nulle pour l''usager, faux pour un proche aidant ordinaire.';
comment on column suspension_de_compte.motif is 'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager), FIN_DU_SUIVI (dernier épisode clos depuis le délai de l''établissement, US-645), DECES (décès signalé par le système source, US-645) ou INAPTITUDE (inaptitude consignée à la fiche, US-646).';
comment on column suspension_de_compte.cause is 'Ce qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant), l''épisode clos (episode_suivi.id), le changement de situation (changement_de_situation.identifiant) ou l''inaptitude consignée (inaptitude_de_l_usager.identifiant).';
--rollback alter table suspension_de_compte drop constraint ck_suspension_de_compte_motif;
--rollback alter table suspension_de_compte add constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES'));
--rollback alter table invitation_au_portail_usager drop column representation;
--rollback alter table consentement drop column representation;
--rollback drop table inaptitude_de_l_usager;
--rollback drop table representation_de_l_usager;
