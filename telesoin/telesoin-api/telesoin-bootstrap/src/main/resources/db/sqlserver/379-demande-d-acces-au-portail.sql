--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 379 — Pendant SQL Server de la 378 (PostgreSQL) : file des demandes d'accès au portail (US-650, ADR-0244). La
-- Security Policy la cloisonne d'elle-même (270-cloisonnement-en-dernier, runAlways) : elle a une colonne etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:379-demande-d-acces-au-portail dbms:mssql splitStatements:false
create table demande_d_acces_au_portail (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    prenom nvarchar(100) not null,
    nom nvarchar(100) not null,
    date_de_naissance date not null,
    courriel nvarchar(254) not null,
    langue nvarchar(8) not null,
    recue_a datetime2(6) not null,
    echeance datetime2(6) not null,
    etat nvarchar(16) not null,
    examinee_a datetime2(6) null,
    traitee_a datetime2(6) null,
    traitee_par nvarchar(128) null,
    usager_id uniqueidentifier null,
    motif_de_rejet nvarchar(500) null,
    constraint demande_d_acces_au_portail_pkey primary key (identifiant),
    constraint ck_demande_d_acces_au_portail_etat check (etat in ('EN_ATTENTE', 'ACCEPTEE', 'REJETEE')),
    constraint ck_demande_d_acces_au_portail_langue check (langue in ('FRANCAIS', 'ANGLAIS')),
    constraint ck_demande_d_acces_au_portail_echeance check (echeance > recue_a),
    constraint ck_demande_d_acces_au_portail_traitement check (etat = 'EN_ATTENTE'
        or (traitee_a is not null and traitee_par is not null
            and (etat <> 'ACCEPTEE' or usager_id is not null)
            and (etat <> 'REJETEE' or motif_de_rejet is not null))),
    constraint demande_d_acces_au_portail_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_demande_d_acces_au_portail on demande_d_acces_au_portail (etablissement, etat, recue_a);
exec sys.sp_addextendedproperty N'MS_Description', N'Demande d''accès au portail faite par l''usager (US-650, ADR-0244) : ce qu''il a saisi, en attente d''une concordance ou d''une intervenante; épurée à l''échéance.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement choisi par l''usager (etablissement.code), dont la file reçoit la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Prénom saisi par l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'prenom';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom saisi par l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de naissance saisie par l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'date_de_naissance';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel saisi par l''usager, comparé à celui de la fiche; l''invitation ne part jamais à celui-ci.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'courriel';
exec sys.sp_addextendedproperty N'MS_Description', N'Langue de la demande (FRANCAIS, ANGLAIS), celle du courriel d''invitation.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'langue';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''échéance (UTC) : la demande ne se traite plus et s''épure.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'EN_ATTENTE, ACCEPTEE (accord consigné, invitation envoyée) ou REJETEE (motif).', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''examen par la concordance automatique; nul tant qu''elle ne l''a pas examinée.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'examinee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''acceptation ou du rejet (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'traitee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui l''a acceptée ou rejetée (« systeme » pour la concordance automatique).', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'traitee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche rapprochée (usager.identifiant) d''une demande acceptée.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''une demande rejetée.', N'SCHEMA', N'dbo', N'TABLE', N'demande_d_acces_au_portail', N'COLUMN', N'motif_de_rejet';
--rollback drop table demande_d_acces_au_portail;

--changeset telesoin:379-moyen-demande-d-acces dbms:mssql splitStatements:false
--comment US-650 : moyen de recueil « par la demande d'accès de l'usager », pendant de la 378.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select newid(), v.etablissement, v.type_cle, N'DEMANDE_D_ACCES_AU_PORTAIL', null, max(v.ordre) + 1, 1
from valeur_referentiel v
where v.type_cle = N'moyen-de-recueil-du-consentement'
  and not exists (select 1 from valeur_referentiel d where d.etablissement = v.etablissement
                  and d.type_cle = v.type_cle and d.code = N'DEMANDE_D_ACCES_AU_PORTAIL')
group by v.etablissement, v.type_cle;
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
cross join (values (N'fr-CA', N'Par l''usager, dans sa demande d''accès au portail'),
                   (N'en-CA', N'By the patient, in their portal access request')) as s (langue, libelle)
where v.type_cle = N'moyen-de-recueil-du-consentement' and v.code = N'DEMANDE_D_ACCES_AU_PORTAIL'
  and not exists (select 1 from libelle_referentiel l where l.valeur_id = v.id and l.langue = s.langue);
