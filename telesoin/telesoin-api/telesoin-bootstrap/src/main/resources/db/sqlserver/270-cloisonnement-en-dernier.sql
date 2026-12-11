--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 270 (suite) — Cloisonnement de toute table qui porte une colonne etablissement (ADR-0223, US-609-b)
--
-- TOUJOURS INCLUS EN DERNIER dans db.changelog-sqlserver.yaml, et joué à chaque mise à jour (runAlways) : chaque module
-- porté vers SQL Server crée ses tables plus haut dans le journal, et elles sont cloisonnées ici sans que leur fichier
-- portable ait à le demander — l'oubli d'un appel, comme celui de telesoin_cloisonner sur PostgreSQL, n'ouvre rien.
-- Sans effet sur les tables déjà cloisonnées. CloisonnementSurSqlServerTest échoue sur toute table qui y échapperait.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:270-cloisonner-toute-table dbms:mssql runAlways:true splitStatements:false
--comment ADR-0223 : toute table à colonne etablissement entre dans la politique cloisonnement_par_etablissement.
exec telesoin_cloisonnement.cloisonner_tout;
