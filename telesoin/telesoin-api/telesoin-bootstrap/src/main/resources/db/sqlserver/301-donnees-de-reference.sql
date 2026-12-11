--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 301 — Données de référence du schéma métier sur SQL Server (US-609-g, ADR-0228) : ce que l'historique
--   PostgreSQL insère hors du contexte demo (référentiels, libellés, catalogue des modules, jours
--   fériés…), relevé sur une base migrée sans ce contexte. Le sel de pseudonymisation n'en est pas :
--   il est tiré à la migration (292).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:301-empreinte_d_environnement dbms:mssql splitStatements:false
insert into empreinte_d_environnement (seule, nature, identifiant, estampillee_le, origine) values
    (1, null, null, null, null);

--changeset telesoin:301-jour_ferie dbms:mssql splitStatements:false
insert into jour_ferie (jour, libelle, libelle_en, inscrit_par, inscrit_a) values
    ('2026-01-01', N'Jour de l''An', N'New Year''s Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-04-03', N'Vendredi saint', N'Good Friday', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-05-18', N'Journée nationale des patriotes', N'National Patriots'' Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-06-24', N'Fête nationale du Québec', N'Quebec National Holiday', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-07-01', N'Fête du Canada', N'Canada Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-09-07', N'Fête du Travail', N'Labour Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-10-12', N'Action de grâce', N'Thanksgiving', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2026-12-25', N'Noël', N'Christmas Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-01-01', N'Jour de l''An', N'New Year''s Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-03-26', N'Vendredi saint', N'Good Friday', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-05-24', N'Journée nationale des patriotes', N'National Patriots'' Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-06-24', N'Fête nationale du Québec', N'Quebec National Holiday', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-07-01', N'Fête du Canada', N'Canada Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-09-06', N'Fête du Travail', N'Labour Day', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-10-11', N'Action de grâce', N'Thanksgiving', N'liquibase', '2026-12-05T00:00:00.000000'),
    ('2027-12-25', N'Noël', N'Christmas Day', N'liquibase', '2026-12-05T00:00:00.000000');

