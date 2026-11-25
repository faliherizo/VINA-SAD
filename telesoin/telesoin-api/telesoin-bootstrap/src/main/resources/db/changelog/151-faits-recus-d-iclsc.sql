--liquibase formatted sql

--changeset telesoin:151-faits-recus-d-iclsc
--comment Critères 19.8 et 3.1 du Devis (ADR-0112, US-467) : faits reçus d'I-CLSC (demandes, épisodes, assignations, statuts, identifiants), proposés à l'équipe, et ses décisions.
create table fait_recu_d_iclsc (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid          not null,
    cle                varchar(199)  not null,
    nature             varchar(16)   not null,
    identifiant_iclsc  varchar(199)  not null,
    objet              varchar(199)  not null,
    survenu            timestamp     not null,
    code_de_service    varchar(64)   not null,
    detail             varchar(500)  not null,
    lot_id             uuid          not null,
    recu_le            timestamp     not null,
    constraint uq_fait_recu_d_iclsc_cle unique (etablissement, cle),
    constraint ck_fait_recu_d_iclsc_nature check (nature in ('DEMANDE', 'EPISODE', 'ASSIGNATION', 'STATUT',
        'IDENTIFIANT'))
);
create index ix_fait_recu_d_iclsc_usager on fait_recu_d_iclsc (etablissement, usager_id);
create index ix_fait_recu_d_iclsc_recu on fait_recu_d_iclsc (etablissement, recu_le);

create table decision_sur_fait_iclsc (
    fait_id        uuid          primary key references fait_recu_d_iclsc (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    issue          varchar(16)   not null,
    motif          varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    constraint ck_decision_sur_fait_iclsc_issue check (issue in ('ACCEPTE', 'ECARTE'))
);
create index ix_decision_sur_fait_iclsc_usager on decision_sur_fait_iclsc (etablissement, usager_id);

comment on table fait_recu_d_iclsc is 'Fait reçu d''I-CLSC dans un lot TSI1 (critère 19.8, ADR-0112) : demande, épisode, assignation, statut ou identifiant I-CLSC d''un usager, rapproché de lui et proposé à l''équipe. I-CLSC reste le système source; rien n''est appliqué d''office. En ajout seul; une clé, un fait.';
comment on column fait_recu_d_iclsc.identifiant is 'Identifiant du fait proposé.';
comment on column fait_recu_d_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column fait_recu_d_iclsc.usager_id is 'Usager rapproché par son identifiant I-CLSC, ou par le NAM pour un identifiant reçu (usager.identifiant).';
comment on column fait_recu_d_iclsc.cle is 'Clé du fait chez I-CLSC : un fait reçu deux fois n''est proposé qu''une fois.';
comment on column fait_recu_d_iclsc.nature is 'DEMANDE, EPISODE, ASSIGNATION, STATUT ou IDENTIFIANT.';
comment on column fait_recu_d_iclsc.identifiant_iclsc is 'Identifiant de l''usager dans I-CLSC.';
comment on column fait_recu_d_iclsc.objet is 'Numéro de la demande, de l''épisode ou de l''assignation chez I-CLSC.';
comment on column fait_recu_d_iclsc.survenu is 'Quand c''est survenu chez I-CLSC (UTC).';
comment on column fait_recu_d_iclsc.code_de_service is 'Code du service dans la nomenclature I-CLSC.';
comment on column fait_recu_d_iclsc.detail is 'État, intervenant assigné, ou NAM de la personne pour un identifiant reçu.';
comment on column fait_recu_d_iclsc.lot_id is 'Lot qui l''a apporté (message_d_interface.identifiant, flux iclsc-entrant).';
comment on column fait_recu_d_iclsc.recu_le is 'Instant de réception du lot (UTC).';
comment on table decision_sur_fait_iclsc is 'Décision de l''équipe sur un fait reçu d''I-CLSC, une seule (critère 19.8) : accepté (pris en compte; un identifiant est porté à la fiche) ou écarté avec un motif. En ajout seul.';
comment on column decision_sur_fait_iclsc.fait_id is 'Fait décidé (fait_recu_d_iclsc.identifiant).';
comment on column decision_sur_fait_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_fait_iclsc.usager_id is 'Usager du fait.';
comment on column decision_sur_fait_iclsc.issue is 'ACCEPTE ou ECARTE.';
comment on column decision_sur_fait_iclsc.motif is 'Motif (exigé pour écarter).';
comment on column decision_sur_fait_iclsc.par is 'Compte qui a décidé.';
comment on column decision_sur_fait_iclsc.le is 'Instant de la décision (UTC).';

--changeset telesoin:151-faits-recus-d-iclsc-postgres dbms:postgresql splitStatements:false
--comment Critère 19.8 : ajout seul, effacement avec l'usager ou l'établissement seulement, cloisonnement (ADR-0090).
-- Différée : le lot se consigne dans la même transaction que les faits qu'il apporte, après eux.
alter table fait_recu_d_iclsc add constraint fk_fait_recu_d_iclsc_lot foreign key (lot_id)
    references message_d_interface (identifiant) deferrable initially deferred;

create or replace function interfaces_en_ajout_seul() returns trigger language plpgsql as $$
begin
    -- Conditions imbriquées : old.usager_id n'existe que dans les tables qui nomment un usager.
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
        if tg_table_name in ('changement_de_situation', 'decision_sur_changement', 'annulation_de_changement',
                'prise_en_acte_d_annulation', 'fait_recu_d_iclsc', 'decision_sur_fait_iclsc') then
            if destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
                return old;
            end if;
        end if;
    end if;
    raise exception 'Le journal d''interface et les changements de situation sont en ajout seul (% refusé sur %).',
        tg_op, tg_table_name;
end;
$$;

create trigger fait_recu_d_iclsc_ajout_seul before update or delete on fait_recu_d_iclsc
    for each row execute function interfaces_en_ajout_seul();
create trigger decision_sur_fait_iclsc_ajout_seul before update or delete on decision_sur_fait_iclsc
    for each row execute function interfaces_en_ajout_seul();
select telesoin_cloisonner('fait_recu_d_iclsc');
select telesoin_cloisonner('decision_sur_fait_iclsc');
