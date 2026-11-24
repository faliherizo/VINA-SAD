--liquibase formatted sql

--changeset telesoin:126-empreinte-d-environnement
--comment Critère 16.12 du Devis (ADR-0086) : chaque base porte l'empreinte de son environnement — production, test, formation ou développement — et un identifiant unique. Une instance refuse de démarrer sur une base marquée production si elle ne l'est pas, et inversement.
--
-- Une seule ligne, posée ici en attente de sa nature (colonnes vides), y compris dans une base déjà déployée : le
-- premier démarrage l'estampille à la nature que l'instance déclare (TELESOIN_ENVIRONNEMENT), ce qui n'interdit
-- rien. Une base sans plus aucune ligne a perdu son empreinte par une intervention manuelle : elle est refusée.
-- Seule la procédure d'anonymisation (05_gouvernance/19) ré-estampille une copie de production.
create table empreinte_d_environnement (
    seule           boolean       default true primary key,
    nature          varchar(16),
    identifiant     uuid,
    estampillee_le  timestamp,
    origine         varchar(500),
    constraint ck_empreinte_d_environnement_seule check (seule),
    constraint ck_empreinte_d_environnement_nature
        check (nature in ('PRODUCTION', 'TEST', 'FORMATION', 'DEVELOPPEMENT')),
    constraint ck_empreinte_d_environnement_complete check (
        (nature is null and identifiant is null and estampillee_le is null and origine is null)
        or (nature is not null and identifiant is not null and estampillee_le is not null and origine is not null))
);
insert into empreinte_d_environnement (seule) values (true);
comment on table empreinte_d_environnement is 'Empreinte d''environnement de la base (Devis 16.12, ADR-0086) : une seule ligne; colonnes vides tant que le premier démarrage ne l''a pas estampillée.';
comment on column empreinte_d_environnement.nature is 'PRODUCTION, TEST, FORMATION ou DEVELOPPEMENT; NULL : en attente du premier démarrage.';
comment on column empreinte_d_environnement.identifiant is 'Identifiant unique de la base, renouvelé à chaque ré-estampillage.';
comment on column empreinte_d_environnement.estampillee_le is 'Instant de l''estampillage (UTC).';
comment on column empreinte_d_environnement.origine is 'Premier démarrage, ou procédure d''anonymisation et personne qui l''a menée.';
