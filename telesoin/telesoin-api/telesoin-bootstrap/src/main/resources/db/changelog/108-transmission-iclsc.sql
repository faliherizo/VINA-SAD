--liquibase formatted sql

--changeset telesoin:108-transmission-iclsc
--comment Critère 2.6 du Devis (ADR-0064) : faits transmis à I-CLSC, chacun réservé à un lot une seule fois; statut « en attente de remise » d'un message sortant au journal d'interface.

create table fait_de_lot_iclsc (
    etablissement  varchar(32)  not null references etablissement (code),
    cle            varchar(80)  not null,
    lot            varchar(64)  not null,
    message_id     uuid         not null references message_d_interface (identifiant),
    primary key (etablissement, cle)
);
create index ix_fait_de_lot_iclsc_message on fait_de_lot_iclsc (message_id);

comment on table fait_de_lot_iclsc is 'Faits transmis à I-CLSC (critère 2.6, ADR-0064) : chaque fait — événement de demande, version d''un service rendu — appartient à un seul lot; la clé primaire le garantit. En ajout seul.';
comment on column fait_de_lot_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column fait_de_lot_iclsc.cle is 'Clé du fait : DEM-EVT:<demande_evenement.identifiant> ou SRV-VER:<service_rendu_version.identifiant>.';
comment on column fait_de_lot_iclsc.lot is 'Numéro du lot qui porte le fait (nom du fichier déposé).';
comment on column fait_de_lot_iclsc.message_id is 'Lot au journal d''interface (message_d_interface.identifiant, direction SORTANT).';

alter table traitement_de_message drop constraint ck_traitement_de_message_statut;
alter table traitement_de_message add constraint ck_traitement_de_message_statut
    check (statut in ('TRAITE', 'EN_ERREUR', 'REJETE', 'DOUBLON', 'EN_ATTENTE'));
comment on column traitement_de_message.statut is 'TRAITE, EN_ERREUR, REJETE, DOUBLON (réception de plus, sans retraitement) ou EN_ATTENTE (message sortant constitué, pas encore remis).';

--changeset telesoin:108-transmission-iclsc-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 2.6 : une réservation ne se réécrit pas; seule la destruction de fin de contrat l'efface.
create trigger fait_de_lot_iclsc_ajout_seul before update or delete on fait_de_lot_iclsc
    for each row execute function interfaces_en_ajout_seul();
