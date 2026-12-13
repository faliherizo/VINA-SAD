--liquibase formatted sql

--changeset telesoin:380-compte-et-fusion-de-dossiers
--comment US-647 (ADR-0244) : comptes d'usager et consentements à la fusion de dossiers — suspension typée, avis au compte, report des consentements.
--
-- Les trois tables s'écrivent en ajout ou par clôture (levée, lecture, rétablissement), jamais par effacement : la
-- fusion et son annulation doivent pouvoir se relire. « cause » est le doublon dont la décision a produit la ligne.
-- Pas de clé étrangère vers compte_utilisateur, usager ni consentement, comme invitation_au_portail_usager (372) : la
-- destruction ciblée efface par compte ou par usager sans ordre imposé.
create table suspension_de_compte (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    compte        varchar(128)  not null,
    motif         varchar(32)   not null,
    cause         uuid          not null,
    suspendue_le  timestamp     not null,
    levee_le      timestamp,
    constraint ck_suspension_de_compte_motif check (motif in ('FUSION_DE_DOSSIERS')),
    constraint ck_suspension_de_compte_levee check (levee_le is null or levee_le >= suspendue_le)
);
create index ix_suspension_de_compte_cause on suspension_de_compte (etablissement, cause);

create table avis_au_compte (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    compte        varchar(128)  not null,
    nature        varchar(32)   not null,
    cause         uuid          not null,
    emis_le       timestamp     not null,
    lu_le         timestamp,
    constraint ck_avis_au_compte_nature check (nature in ('DOSSIER_REGROUPE', 'AUTRE_COMPTE_SUSPENDU', 'FUSION_ANNULEE')),
    constraint ck_avis_au_compte_lu check (lu_le is null or lu_le >= emis_le)
);
create index ix_avis_au_compte_compte on avis_au_compte (etablissement, compte);
create index ix_avis_au_compte_cause on avis_au_compte (etablissement, cause);

create table report_de_consentement (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    cause         uuid          not null,
    conserve_id   uuid          not null,
    origine       uuid          not null,
    reporte       uuid,
    reporte_le    timestamp     not null,
    retabli_le    timestamp,
    retabli       uuid,
    constraint ck_report_de_consentement_retabli check (retabli is null or retabli_le is not null)
);
create index ix_report_de_consentement_cause on report_de_consentement (etablissement, cause);

comment on table suspension_de_compte is 'Suspension d''un compte pour un motif typé, et sa levée (US-647, ADR-0244).';
comment on column suspension_de_compte.identifiant is 'Identifiant de la suspension.';
comment on column suspension_de_compte.etablissement is 'Établissement du compte (etablissement.code).';
comment on column suspension_de_compte.compte is 'Identifiant de connexion du compte suspendu (compte_utilisateur.identifiant).';
comment on column suspension_de_compte.motif is 'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager).';
comment on column suspension_de_compte.cause is 'Décision qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant).';
comment on column suspension_de_compte.suspendue_le is 'Instant de la suspension (UTC).';
comment on column suspension_de_compte.levee_le is 'Instant de la levée (UTC), à l''annulation de la fusion; nul tant qu''elle dure.';
comment on table avis_au_compte is 'Avis montré au titulaire d''un compte à sa connexion, jusqu''à ce qu''il en prenne connaissance (US-647).';
comment on column avis_au_compte.identifiant is 'Identifiant de l''avis.';
comment on column avis_au_compte.etablissement is 'Établissement du compte (etablissement.code).';
comment on column avis_au_compte.compte is 'Identifiant de connexion du compte avisé (compte_utilisateur.identifiant).';
comment on column avis_au_compte.nature is 'DOSSIER_REGROUPE, AUTRE_COMPTE_SUSPENDU ou FUSION_ANNULEE; aucun renseignement clinique.';
comment on column avis_au_compte.cause is 'Décision qui a fait naître l''avis : le doublon (doublon_d_usagers.identifiant).';
comment on column avis_au_compte.emis_le is 'Instant d''émission (UTC).';
comment on column avis_au_compte.lu_le is 'Instant où le titulaire en a pris connaissance (UTC); nul tant qu''il ne l''a pas fait.';
comment on table report_de_consentement is 'Report d''un consentement à un tiers du dossier versé au dossier conservé, à la fusion, et son rétablissement à l''annulation (US-647, ADR-0028).';
comment on column report_de_consentement.identifiant is 'Identifiant du report.';
comment on column report_de_consentement.etablissement is 'Établissement des dossiers (etablissement.code).';
comment on column report_de_consentement.cause is 'Doublon fusionné (doublon_d_usagers.identifiant).';
comment on column report_de_consentement.conserve_id is 'Dossier conservé (usager.identifiant) où le consentement est reporté.';
comment on column report_de_consentement.origine is 'Consentement du dossier versé (consentement.identifiant), révoqué au report.';
comment on column report_de_consentement.reporte is 'Consentement accordé au dossier conservé; nul si le conservé en portait déjà un actif pour ce bénéficiaire.';
comment on column report_de_consentement.reporte_le is 'Instant du report (UTC).';
comment on column report_de_consentement.retabli_le is 'Instant du rétablissement à l''annulation de la fusion (UTC); nul tant qu''elle n''est pas annulée.';
comment on column report_de_consentement.retabli is 'Consentement accordé de nouveau au dossier versé à l''annulation; nul si l''usager avait révoqué ce bénéficiaire entre-temps.';
--rollback drop table report_de_consentement;
--rollback drop table avis_au_compte;
--rollback drop table suspension_de_compte;

--changeset telesoin:380-compte-et-fusion-de-dossiers-postgres dbms:postgresql
--comment US-647 : cloisonnées par établissement (ADR-0090).
select telesoin_cloisonner('suspension_de_compte');
select telesoin_cloisonner('avis_au_compte');
select telesoin_cloisonner('report_de_consentement');
