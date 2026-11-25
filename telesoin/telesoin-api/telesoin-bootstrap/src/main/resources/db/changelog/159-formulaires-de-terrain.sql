--liquibase formatted sql

--changeset telesoin:159-formulaires-de-terrain
--comment Critère 6.8 du Devis (ADR-0118) : un formulaire rempli hors ligne est une saisie de terrain de plus.
alter table operation_de_terrain drop constraint ck_operation_de_terrain_nature;
alter table operation_de_terrain add constraint ck_operation_de_terrain_nature check (nature in
    ('CONFIRMATION_DE_SERVICE', 'NOTE_D_INTERVENTION', 'FORMULAIRE'));
comment on column operation_de_terrain.nature is 'CONFIRMATION_DE_SERVICE, NOTE_D_INTERVENTION ou FORMULAIRE : ce que la saisie demande au serveur.';
