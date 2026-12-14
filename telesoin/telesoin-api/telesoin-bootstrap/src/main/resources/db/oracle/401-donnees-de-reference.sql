--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 401 — Données de référence du schéma métier sur Oracle (US-609-i-1, ADR-0260) : ce que l'historique
--   PostgreSQL insère hors du contexte demo (référentiels, libellés, catalogue des modules, jours
--   fériés…), relevé sur une base migrée sans ce contexte. Le sel de pseudonymisation n'en est pas :
--   il est propre à chaque base (sous-lot i-3).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:401-empreinte_d_environnement dbms:oracle
insert into empreinte_d_environnement (seule, nature, identifiant, estampillee_le, origine) values
    (true, null, null, null, null);

--changeset telesoin:401-jour_ferie dbms:oracle
insert into jour_ferie (jour, libelle, libelle_en, inscrit_par, inscrit_a) values
    (date '2026-01-01', 'Jour de l''An', 'New Year''s Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-04-03', 'Vendredi saint', 'Good Friday', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-05-18', 'Journée nationale des patriotes', 'National Patriots'' Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-06-24', 'Fête nationale du Québec', 'Quebec National Holiday', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-07-01', 'Fête du Canada', 'Canada Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-09-07', 'Fête du Travail', 'Labour Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-10-12', 'Action de grâce', 'Thanksgiving', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2026-12-25', 'Noël', 'Christmas Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-01-01', 'Jour de l''An', 'New Year''s Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-03-26', 'Vendredi saint', 'Good Friday', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-05-24', 'Journée nationale des patriotes', 'National Patriots'' Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-06-24', 'Fête nationale du Québec', 'Quebec National Holiday', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-07-01', 'Fête du Canada', 'Canada Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-09-06', 'Fête du Travail', 'Labour Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-10-11', 'Action de grâce', 'Thanksgiving', 'liquibase', timestamp '2026-12-05 00:00:00.000000'),
    (date '2027-12-25', 'Noël', 'Christmas Day', 'liquibase', timestamp '2026-12-05 00:00:00.000000');

