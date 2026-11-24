--liquibase formatted sql

--changeset telesoin:122-services-declares-par-les-partenaires
--comment Critère 8.5 du Devis (ADR-0081) : services rendus hors plan déclarés par le partenaire sur son mandat, reconnus ou contestés une fois par l'établissement; en ajout seul.
create table service_declare_partenaire (
    identifiant      uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    mandat_id        uuid          not null references mandat_partenaire (identifiant),
    partenaire_id    uuid          not null references partenaire (identifiant),
    usager_id        uuid          not null,
    rendu            date          not null,
    duree_minutes    integer       not null,
    description      varchar(2000) not null,
    declare_par      varchar(128)  not null,
    declare_le       timestamp     not null,
    constraint ck_service_declare_duree check (duree_minutes between 1 and 720)
);
create index ix_service_declare_partenaire on service_declare_partenaire (etablissement, mandat_id);

create table decision_service_declare (
    service_id     uuid          primary key references service_declare_partenaire (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    reconnu        boolean       not null,
    motif          varchar(2000),
    decide_par     varchar(128)  not null,
    decide_le      timestamp     not null,
    constraint ck_decision_service_declare_motif check (reconnu or motif is not null)
);

comment on table service_declare_partenaire is 'Service qu''un partenaire déclare avoir rendu hors plan sur son mandat (critère 8.5, ADR-0081). En ajout seul.';
comment on column service_declare_partenaire.identifiant is 'Identifiant du service déclaré.';
comment on column service_declare_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_declare_partenaire.mandat_id is 'Mandat sur lequel le service est déclaré (mandat_partenaire.identifiant).';
comment on column service_declare_partenaire.partenaire_id is 'Partenaire qui déclare (partenaire.identifiant).';
comment on column service_declare_partenaire.usager_id is 'Usager servi.';
comment on column service_declare_partenaire.rendu is 'Jour où le service a été rendu, au calendrier de l''établissement.';
comment on column service_declare_partenaire.duree_minutes is 'Durée du service, en minutes (1 à 720).';
comment on column service_declare_partenaire.description is 'Ce qui a été fait, en clair.';
comment on column service_declare_partenaire.declare_par is 'Compte partenaire qui a déclaré.';
comment on column service_declare_partenaire.declare_le is 'Instant de la déclaration (UTC).';
comment on table decision_service_declare is 'Décision de l''établissement sur un service déclaré : reconnu, ou contesté avec un motif; une seule fois (ADR-0081).';
comment on column decision_service_declare.service_id is 'Service déclaré (service_declare_partenaire.identifiant).';
comment on column decision_service_declare.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_service_declare.usager_id is 'Usager servi : la décision part avec lui à sa destruction.';
comment on column decision_service_declare.reconnu is 'Vrai si le service est reconnu; faux s''il est contesté.';
comment on column decision_service_declare.motif is 'Motif, exigé pour une contestation; NULL sinon.';
comment on column decision_service_declare.decide_par is 'Compte de l''équipe qui a décidé.';
comment on column decision_service_declare.decide_le is 'Instant de la décision (UTC).';

--changeset telesoin:122-services-declares-en-ajout-seul-postgres dbms:postgresql
--comment Critère 8.5 : déclarations et décisions en ajout seul; seules les destructions consignées (FONC-S06, FONC-S07) les effacent.
create trigger service_declare_partenaire_ajout_seul before update or delete on service_declare_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger service_declare_partenaire_sans_troncature before truncate on service_declare_partenaire
    for each statement execute function partenaires_en_ajout_seul();
create trigger decision_service_declare_ajout_seul before update or delete on decision_service_declare
    for each row execute function partenaires_en_ajout_seul();
create trigger decision_service_declare_sans_troncature before truncate on decision_service_declare
    for each statement execute function partenaires_en_ajout_seul();
