--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 389 — Isolation par instantané permise sur la base, pour la photographie de l'export de réversibilité (ADR-0258)
--
-- L'export d'un établissement lit toutes ses tables dans une même transaction : une photographie cohérente. Sur
-- PostgreSQL, la lecture répétable est un instantané multiversion, sans verrou. Sur SQL Server, elle garde un verrou
-- partagé sur chaque ligne lue jusqu'à la fin de la transaction (escaladé en verrou de table au-delà de quelques
-- milliers) : l'export y faisait attendre les écritures de tous les établissements, jusqu'au scellement au journal de
-- ses propres dossiers FHIR, et s'y bloquait sans fin. L'isolation SNAPSHOT lit les versions des lignes au début de la
-- transaction, sans verrou; elle n'est permise que si la base l'autorise. Seules les transactions qui la demandent
-- l'emploient (DialecteSqlServer.isolationDeLaPhotographie) : la lecture validée par défaut ne change pas.
--
-- Hors transaction : ALTER DATABASE n'y est pas admis. Déjà permise sur Azure SQL Database, l'instruction y est sans
-- effet. Aucun pendant PostgreSQL.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:389-isolation-par-instantane dbms:mssql runInTransaction:false
alter database current set allow_snapshot_isolation on;
--rollback alter database current set allow_snapshot_isolation off;
