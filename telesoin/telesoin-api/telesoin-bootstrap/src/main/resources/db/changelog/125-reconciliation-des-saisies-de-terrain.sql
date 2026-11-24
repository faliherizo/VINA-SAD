--liquibase formatted sql

--changeset telesoin:125-reconciliation-des-saisies-de-terrain
--comment Critère 6.9 du Devis (ADR-0084) : la saisie d'un conflit gardée sous une forme rejouable, et la décision de l'équipe — appliquée sous la version lue du service, ou écartée motivée —, une fois par saisie, en ajout seul.
--
-- La forme rejouable s'ajoute au contenu en clair, qui reste ce que l'on lit : elle garde chaque champ de la
-- saisie, nommé, pour que la réconciliation la rejoue sans rien deviner. Un conflit reçu avant cette migration
-- n'en a pas et ne peut qu'être écarté. La colonne est ajoutée vide : aucune saisie n'est réécrite.
--
-- La décision nomme l'usager, comme la saisie : la destruction ciblée et celle de fin de contrat l'effacent.
alter table operation_de_terrain add column saisie_rejouable text;
alter table operation_de_terrain add constraint ck_operation_de_terrain_rejouable
    check (issue = 'EN_CONFLIT' or saisie_rejouable is null);
comment on column operation_de_terrain.saisie_rejouable is 'Saisie d''un conflit sous la forme que la réconciliation rejoue (champs nommés, encodés comme un formulaire); NULL hors conflit ou pour un conflit reçu avant ADR-0084.';

create table reconciliation_de_terrain (
    operation_id       uuid          primary key references operation_de_terrain (identifiant),
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid          not null,
    sens               varchar(16)   not null,
    version_du_service integer,
    motif              varchar(1000),
    decide_par         varchar(128)  not null,
    decide_le          timestamp     not null,
    constraint ck_reconciliation_de_terrain_sens check (sens in ('APPLIQUEE', 'ECARTEE')),
    constraint ck_reconciliation_de_terrain_motif check ((sens = 'ECARTEE') = (motif is not null)),
    constraint ck_reconciliation_de_terrain_version check ((sens = 'APPLIQUEE') = (version_du_service is not null))
);
create index ix_reconciliation_de_terrain_usager on reconciliation_de_terrain (etablissement, usager_id);

comment on table reconciliation_de_terrain is 'Décision de l''équipe sur une saisie de terrain en conflit : appliquée sous la version lue du service, ou écartée avec un motif; une par saisie, en ajout seul (critère 6.9, ADR-0084).';
comment on column reconciliation_de_terrain.operation_id is 'Saisie en conflit tranchée (operation_de_terrain.identifiant).';
comment on column reconciliation_de_terrain.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reconciliation_de_terrain.usager_id is 'Usager de la saisie : la décision part avec lui à sa destruction.';
comment on column reconciliation_de_terrain.sens is 'APPLIQUEE ou ECARTEE.';
comment on column reconciliation_de_terrain.version_du_service is 'Version du service rendu sous laquelle la saisie a été appliquée; NULL pour un écart.';
comment on column reconciliation_de_terrain.motif is 'Motif de l''écart; NULL pour une application.';
comment on column reconciliation_de_terrain.decide_par is 'Compte de l''équipe qui a décidé (compte_utilisateur.identifiant).';
comment on column reconciliation_de_terrain.decide_le is 'Instant de la décision (UTC).';

--changeset telesoin:125-reconciliation-en-ajout-seul-postgres dbms:postgresql
--comment Critère 6.9 : la décision est en ajout seul, comme la saisie qu'elle tranche; seules les destructions consignées (FONC-S06, FONC-S07) l'effacent.
create trigger reconciliation_de_terrain_ajout_seul before update or delete on reconciliation_de_terrain
    for each row execute function operations_de_terrain_en_ajout_seul();
create trigger reconciliation_de_terrain_sans_troncature before truncate on reconciliation_de_terrain
    for each statement execute function operations_de_terrain_en_ajout_seul();
