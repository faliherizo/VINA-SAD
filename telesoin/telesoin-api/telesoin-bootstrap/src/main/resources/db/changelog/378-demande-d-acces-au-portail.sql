--liquibase formatted sql

--changeset telesoin:378-demande-d-acces-au-portail
--comment US-650 (ADR-0244) : file des demandes d'accès au portail faites par l'usager lui-même, par établissement.
--
-- Ne porte que ce que l'usager a saisi (prénom, nom, date de naissance, courriel, langue) : rien du dossier. La
-- demande n'ouvre aucun compte; elle attend une concordance unique ou une intervenante, puis s'épure à l'échéance
-- (paramètre DYN-05 delaiDesDemandesDAccesEnJours). Pas de clé étrangère vers usager, comme invitation_au_portail_usager
-- (372) : la destruction ciblée efface par usager_id.
create table demande_d_acces_au_portail (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    prenom            varchar(100)  not null,
    nom               varchar(100)  not null,
    date_de_naissance date          not null,
    courriel          varchar(254)  not null,
    langue            varchar(8)    not null,
    recue_a           timestamp     not null,
    echeance          timestamp     not null,
    etat              varchar(16)   not null,
    examinee_a        timestamp,
    traitee_a         timestamp,
    traitee_par       varchar(128),
    usager_id         uuid,
    motif_de_rejet    varchar(500),
    constraint ck_demande_d_acces_au_portail_etat check (etat in ('EN_ATTENTE', 'ACCEPTEE', 'REJETEE')),
    constraint ck_demande_d_acces_au_portail_langue check (langue in ('FRANCAIS', 'ANGLAIS')),
    constraint ck_demande_d_acces_au_portail_echeance check (echeance > recue_a),
    constraint ck_demande_d_acces_au_portail_traitement check (etat = 'EN_ATTENTE'
        or (traitee_a is not null and traitee_par is not null
            and (etat <> 'ACCEPTEE' or usager_id is not null)
            and (etat <> 'REJETEE' or motif_de_rejet is not null)))
);
create index ix_demande_d_acces_au_portail on demande_d_acces_au_portail (etablissement, etat, recue_a);

comment on table demande_d_acces_au_portail is 'Demande d''accès au portail faite par l''usager (US-650, ADR-0244) : ce qu''il a saisi, en attente d''une concordance ou d''une intervenante; épurée à l''échéance.';
comment on column demande_d_acces_au_portail.identifiant is 'Identifiant de la demande.';
comment on column demande_d_acces_au_portail.etablissement is 'Établissement choisi par l''usager (etablissement.code), dont la file reçoit la demande.';
comment on column demande_d_acces_au_portail.prenom is 'Prénom saisi par l''usager.';
comment on column demande_d_acces_au_portail.nom is 'Nom saisi par l''usager.';
comment on column demande_d_acces_au_portail.date_de_naissance is 'Date de naissance saisie par l''usager.';
comment on column demande_d_acces_au_portail.courriel is 'Courriel saisi par l''usager, comparé à celui de la fiche; l''invitation ne part jamais à celui-ci.';
comment on column demande_d_acces_au_portail.langue is 'Langue de la demande (FRANCAIS, ANGLAIS), celle du courriel d''invitation.';
comment on column demande_d_acces_au_portail.recue_a is 'Instant de réception (UTC).';
comment on column demande_d_acces_au_portail.echeance is 'Instant d''échéance (UTC) : la demande ne se traite plus et s''épure.';
comment on column demande_d_acces_au_portail.etat is 'EN_ATTENTE, ACCEPTEE (accord consigné, invitation envoyée) ou REJETEE (motif).';
comment on column demande_d_acces_au_portail.examinee_a is 'Instant de l''examen par la concordance automatique; nul tant qu''elle ne l''a pas examinée.';
comment on column demande_d_acces_au_portail.traitee_a is 'Instant de l''acceptation ou du rejet (UTC).';
comment on column demande_d_acces_au_portail.traitee_par is 'Compte qui l''a acceptée ou rejetée (« systeme » pour la concordance automatique).';
comment on column demande_d_acces_au_portail.usager_id is 'Fiche rapprochée (usager.identifiant) d''une demande acceptée.';
comment on column demande_d_acces_au_portail.motif_de_rejet is 'Motif d''une demande rejetée.';

--changeset telesoin:378-demande-d-acces-au-portail-postgres dbms:postgresql
--comment US-650 : cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('demande_d_acces_au_portail');

--changeset telesoin:378-moyen-demande-d-acces-postgres dbms:postgresql
--comment US-650 : moyen de recueil « par la demande d'accès de l'usager », ajouté aux établissements dont le référentiel des moyens est déjà semé (les autres le reçoivent à la semence).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), v.etablissement, v.type_cle, 'DEMANDE_D_ACCES_AU_PORTAIL', null, max(v.ordre) + 1, true
from valeur_referentiel v
where v.type_cle = 'moyen-de-recueil-du-consentement'
  and not exists (select 1 from valeur_referentiel d where d.etablissement = v.etablissement
                  and d.type_cle = v.type_cle and d.code = 'DEMANDE_D_ACCES_AU_PORTAIL')
group by v.etablissement, v.type_cle;
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
cross join (values ('fr-CA', 'Par l''usager, dans sa demande d''accès au portail'),
                   ('en-CA', 'By the patient, in their portal access request')) as s (langue, libelle)
where v.type_cle = 'moyen-de-recueil-du-consentement' and v.code = 'DEMANDE_D_ACCES_AU_PORTAIL'
  and not exists (select 1 from libelle_referentiel l where l.valeur_id = v.id and l.langue = s.langue);
