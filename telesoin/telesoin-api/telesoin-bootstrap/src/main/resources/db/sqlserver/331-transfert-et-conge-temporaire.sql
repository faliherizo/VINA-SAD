--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 331 — Pendant SQL Server de la 330 (PostgreSQL) : le départ en congé temporaire (ADT^A21) et le retour de congé
-- (ADT^A22) deviennent des changements de situation (critère 19.9 réécrit par l'addenda no 3, ADR-0232, US-621).
-- La 300, déjà appliquée, n'est pas retouchée.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:331-transfert-et-conge-temporaire dbms:mssql
alter table changement_de_situation drop constraint ck_changement_de_situation_nature;
alter table changement_de_situation add constraint ck_changement_de_situation_nature check (nature in (
    'HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE', 'CONGE_TEMPORAIRE', 'RETOUR_DE_CONGE'));
--rollback alter table changement_de_situation drop constraint ck_changement_de_situation_nature;
--rollback alter table changement_de_situation add constraint ck_changement_de_situation_nature check (nature in ('HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE'));
