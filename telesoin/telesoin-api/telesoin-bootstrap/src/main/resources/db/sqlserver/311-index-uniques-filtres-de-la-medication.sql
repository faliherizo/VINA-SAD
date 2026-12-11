--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 311 — Les liens uniques du suivi de la médication ignorent l'absence de lien (ADR-0229; US-609-h-1)
--
-- Sur PostgreSQL, un index unique admet autant de valeurs nulles qu'on veut : la 218 y pose donc « une prise n'est
-- documentée qu'une fois, une administration ou un suivi n'est corrigé qu'une fois » sur des colonnes nulles pour
-- toute écriture qui n'est ni une prise documentée ni un correctif. SQL Server, lui, tient la valeur nulle pour une
-- valeur comme une autre : la 303 refusait donc la deuxième administration sans correctif. Les index sont refaits
-- filtrés sur la présence du lien, ce qui rend la règle identique sur les deux SGBD (contrat
-- ContratDuDepotDuSuiviDeLaMedication). La 303, déjà appliquée, n'est pas retouchée.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:311-index-uniques-filtres-de-la-medication dbms:mssql
drop index ux_administration_de_medicament_corrige on administration_de_medicament;
create unique index ux_administration_de_medicament_corrige on administration_de_medicament (corrige_id)
    where corrige_id is not null;
drop index ux_administration_de_medicament_realise on administration_de_medicament;
create unique index ux_administration_de_medicament_realise on administration_de_medicament (realise_id)
    where realise_id is not null;
drop index ux_observation_de_la_medication_corrige on observation_de_la_medication;
create unique index ux_observation_de_la_medication_corrige on observation_de_la_medication (corrige_id)
    where corrige_id is not null;
