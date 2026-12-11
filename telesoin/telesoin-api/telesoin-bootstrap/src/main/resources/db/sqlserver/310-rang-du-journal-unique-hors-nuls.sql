--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 310 — Rang du journal d'utilisation unique hors nuls (US-609-g, ADR-0230) : pendant exact de la 041 de PostgreSQL.
--       Sur PostgreSQL, un index unique admet plusieurs nuls; sur SQL Server, il n'en admet qu'un. La 303 avait posé
--       uq_journal_rang sans filtre : la deuxième entrée non encore scellée (rang nul) d'un établissement était refusée.
--       Même règle que les autres unicités sur colonne facultative (ADR-0228) : index unique filtré.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:310-rang-du-journal-unique-hors-nuls dbms:mssql splitStatements:false
--comment Critère 13.3 : un rang par établissement, plusieurs entrées encore sans rang (PostgreSQL : 041).
drop index uq_journal_rang on journal_utilisation;
create unique index uq_journal_rang on journal_utilisation (etablissement, rang) where rang is not null;
