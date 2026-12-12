--liquibase formatted sql

--changeset telesoin:370-consultation-des-taches
--comment US-632 (critères 5.x et 10.x, demande du 2026-12-11) : la pastille « Tâches » compte les tâches ouvertes qu'une personne n'a pas encore ouvertes; elle tombe dès l'ouverture, sur le poste comme sur le téléphone.
--
-- Une ligne par tâche et par personne, à la première ouverture seulement : la tâche est vue une fois pour toutes. La
-- personne est un compte du personnel, jamais l'usager. La ligne suit sa tâche : elle s'efface avec elle, et avec
-- l'établissement à la destruction de fin de contrat.
create table consultation_de_tache (
    tache         uuid          not null references tache (identifiant) on delete cascade,
    personne      varchar(128)  not null,
    etablissement varchar(32)   not null references etablissement (code),
    consultee_a   timestamp     not null,
    constraint pk_consultation_de_tache primary key (tache, personne)
);
create index ix_consultation_de_tache_personne on consultation_de_tache (etablissement, personne);

comment on table consultation_de_tache is 'Première ouverture d''une tâche par une personne (US-632) : la pastille « Tâches » compte les tâches ouvertes sans ligne à son nom.';
comment on column consultation_de_tache.tache is 'Tâche ouverte (tache.identifiant).';
comment on column consultation_de_tache.personne is 'Compte du personnel qui a ouvert la tâche (compte_utilisateur.identifiant).';
comment on column consultation_de_tache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consultation_de_tache.consultee_a is 'Instant de la première ouverture (UTC).';

--changeset telesoin:370-consultation-des-taches-postgres dbms:postgresql
--comment US-632 : cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('consultation_de_tache');
