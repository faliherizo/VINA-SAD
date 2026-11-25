--liquibase formatted sql

--changeset telesoin:150-annulation-des-situations
--comment Critère 5.4 du Devis (ADR-0063, US-465) : annulation par la source d'un changement de situation (ADT^A11, A13) et prise en acte par l'équipe; rien n'est rétabli d'office.
alter table changement_de_situation add column sejour varchar(199) default '' not null;

create table annulation_de_changement (
    changement_id  uuid          primary key references changement_de_situation (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    message_id     uuid          not null,
    source         varchar(199)  not null,
    le             timestamp     not null
);
create index ix_annulation_de_changement_usager on annulation_de_changement (etablissement, usager_id);

create table prise_en_acte_d_annulation (
    changement_id  uuid          primary key references annulation_de_changement (changement_id),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    motif          varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null
);
create index ix_prise_en_acte_d_annulation_usager on prise_en_acte_d_annulation (etablissement, usager_id);

comment on column changement_de_situation.sejour is 'Numéro de séjour de la source (PV1-19), vide s''il n''est pas dit; il désigne ce qu''une annulation annule.';
comment on table annulation_de_changement is 'Annulation par la source d''un changement de situation (ADT^A11, A13; critère 5.4, US-465), une seule. La décision déjà prise demeure et aucun service n''est rétabli d''office. En ajout seul.';
comment on column annulation_de_changement.changement_id is 'Changement annulé (changement_de_situation.identifiant).';
comment on column annulation_de_changement.etablissement is 'Établissement propriétaire de la donnée.';
comment on column annulation_de_changement.usager_id is 'Usager du changement.';
comment on column annulation_de_changement.message_id is 'Message qui l''a dite (message_d_interface.identifiant).';
comment on column annulation_de_changement.source is 'Application émettrice du message (MSH-3).';
comment on column annulation_de_changement.le is 'Instant de réception du message (UTC).';
comment on table prise_en_acte_d_annulation is 'Prise en acte par l''équipe de l''annulation d''un changement de situation, une seule, motivée (critère 5.4, US-465). En ajout seul.';
comment on column prise_en_acte_d_annulation.changement_id is 'Changement annulé (annulation_de_changement.changement_id).';
comment on column prise_en_acte_d_annulation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column prise_en_acte_d_annulation.usager_id is 'Usager du changement.';
comment on column prise_en_acte_d_annulation.motif is 'Ce que l''équipe conclut de l''annulation (exigé).';
comment on column prise_en_acte_d_annulation.par is 'Compte qui a pris acte.';
comment on column prise_en_acte_d_annulation.le is 'Instant de la prise en acte (UTC).';

--changeset telesoin:150-annulation-des-situations-postgres dbms:postgresql splitStatements:false
--comment Critère 5.4 : ajout seul, effacement avec l'usager ou l'établissement seulement, cloisonnement (ADR-0090).
-- Différée : le message se consigne dans la même transaction que l'annulation qu'il produit, après elle.
alter table annulation_de_changement add constraint fk_annulation_de_changement_message foreign key (message_id)
    references message_d_interface (identifiant) deferrable initially deferred;

create or replace function interfaces_en_ajout_seul() returns trigger language plpgsql as $$
begin
    -- Conditions imbriquées : old.usager_id n'existe que dans les tables qui nomment un usager.
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
        if tg_table_name in ('changement_de_situation', 'decision_sur_changement', 'annulation_de_changement',
                'prise_en_acte_d_annulation') then
            if destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
                return old;
            end if;
        end if;
    end if;
    raise exception 'Le journal d''interface et les changements de situation sont en ajout seul (% refusé sur %).',
        tg_op, tg_table_name;
end;
$$;

create trigger annulation_de_changement_ajout_seul before update or delete on annulation_de_changement
    for each row execute function interfaces_en_ajout_seul();
create trigger prise_en_acte_d_annulation_ajout_seul before update or delete on prise_en_acte_d_annulation
    for each row execute function interfaces_en_ajout_seul();
select telesoin_cloisonner('annulation_de_changement');
select telesoin_cloisonner('prise_en_acte_d_annulation');
