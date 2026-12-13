--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 393 — Le remplacement unique des heures autorisées ignore l'absence de remplacement (ADR-0229; US-609-h-4)
--
-- Sur PostgreSQL, un index unique admet autant de valeurs nulles qu'on veut : la 214 y pose « une autorisation d'heures
-- ne se remplace qu'une fois » (ux_heures_autorisees_remplace) sur une colonne nulle pour toute autorisation qui ne
-- remplace rien. SQL Server, lui, tient la valeur nulle pour une valeur comme une autre : la 303 refusait donc, dans
-- toute la base, la deuxième autorisation sans remplacement. L'index est refait filtré sur la présence du
-- remplacement, ce qui rend la règle identique sur les deux SGBD (contrat ContratDuDepotDesHeuresAutorisees, comme la
-- 311 pour la médication). La 303, déjà appliquée, n'est pas retouchée.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:393-remplacement-unique-des-heures-autorisees dbms:mssql
drop index ux_heures_autorisees_remplace on heures_autorisees;
create unique index ux_heures_autorisees_remplace on heures_autorisees (remplace_id)
    where remplace_id is not null;
--rollback drop index ux_heures_autorisees_remplace on heures_autorisees;
--rollback create unique index ux_heures_autorisees_remplace on heures_autorisees (remplace_id);
