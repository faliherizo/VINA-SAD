--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 292 — Schéma analytique et pseudonyme salé sur SQL Server (critère 11.3; ADR-0098, ADR-0227; US-609-f)
--
-- Équivalent SQL Server de la part « socle » des 120 et 139 : le schéma analytique, le sel secret, tiré une fois à la
-- migration, et la fonction analytique.pseudonyme. Le pseudonyme a la même forme sur les deux SGBD, et la même valeur
-- pour un même sel : SHA-256, en hexadécimal minuscule (64 caractères), des octets UTF-8 de
--     sel || '|' || identifiant de l'usager en minuscules || '|' || code de l'établissement
-- — convert_to(…, 'UTF8') et encode(sha256(…), 'hex') sur PostgreSQL; ici HASHBYTES('SHA2_256') sur un varchar d'un
-- classement _UTF8, et CONVERT(…, 2), passé en minuscules. Un uniqueidentifier se convertit en majuscules : il est
-- ramené en minuscules, comme uuid::text. PseudonymeIdentiqueSurLesDeuxSgbdTest le vérifie, sel commun posé.
--
-- Pas de security definer : la fonction et la table du sel appartiennent toutes deux à dbo, si bien que la chaîne de
-- propriété laisse la fonction lire le sel sans que l'appelant en ait le droit. Le rôle applicatif reçoit le droit
-- d'appeler la fonction, et un refus explicite sur la table du sel, qui l'emporte sur son droit sur le schéma dbo.
-- Les vues analytiques elles-mêmes (120, 139, 266) lisent des tables métier qui arrivent au lot US-609-g : elles y
-- seront écrites, avec la traduction que donne l'ADR-0227 et que garde VuesAnalytiquesParSgbdArchitectureTest.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:292-schema-analytique dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0079, ADR-0098) : schéma des vues de lecture pseudonymisées.
create schema analytique;

--changeset telesoin:292-secret-de-pseudonymisation dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098) : un sel secret de pseudonymisation, tiré une fois, jamais lisible par l'application ni par un compte de lecture.
create table secret_de_pseudonymisation (
    unique_ligne  bit           not null constraint df_secret_de_pseudonymisation default 1,
    sel           varchar(200)  collate Latin1_General_100_BIN2_UTF8 not null,
    constraint pk_secret_de_pseudonymisation primary key (unique_ligne),
    constraint ck_secret_de_pseudonymisation_unique check (unique_ligne = 1)
);
-- Deux UUID aléatoires en minuscules, comme gen_random_uuid()::text || gen_random_uuid()::text sur PostgreSQL.
insert into secret_de_pseudonymisation (sel)
values (lower(convert(varchar(36), newid())) + lower(convert(varchar(36), newid())));
exec sys.sp_addextendedproperty N'MS_Description', N'Sel secret des pseudonymes des vues analytiques (ADR-0098) : tiré une fois à la migration, jamais lisible par l''application ni par un compte de lecture.', N'SCHEMA', N'dbo', N'TABLE', N'secret_de_pseudonymisation';
exec sys.sp_addextendedproperty N'MS_Description', N'Garantit une seule ligne.', N'SCHEMA', N'dbo', N'TABLE', N'secret_de_pseudonymisation', N'COLUMN', N'unique_ligne';
exec sys.sp_addextendedproperty N'MS_Description', N'Sel aléatoire; le changer changerait tous les pseudonymes.', N'SCHEMA', N'dbo', N'TABLE', N'secret_de_pseudonymisation', N'COLUMN', N'sel';
deny select, insert, update, delete on secret_de_pseudonymisation to telesoin_application;
--rollback drop table secret_de_pseudonymisation;

--changeset telesoin:292-pseudonyme dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098, ADR-0227) : pseudonyme salé et stable d'un usager, de même forme et de même valeur que sur PostgreSQL.
create function analytique.pseudonyme(@usager uniqueidentifier, @etablissement varchar(32))
returns char(64)
as
begin
    if @usager is null
        return null;
    -- Sans variable intermédiaire : une variable prendrait le classement de la base, peut-être sans UTF-8.
    return lower(convert(char(64), hashbytes('SHA2_256', convert(varchar(400),
        concat(cast((select sel from dbo.secret_de_pseudonymisation) as nvarchar(200)), N'|',
               lower(convert(nchar(36), @usager)), N'|', cast(@etablissement as nvarchar(32)))
        collate Latin1_General_100_BIN2_UTF8)), 2));
end;

--changeset telesoin:292-droits-du-pseudonyme dbms:mssql splitStatements:false
--comment ADR-0098 : l'application calcule les pseudonymes des vues; elle ne lit jamais le sel.
grant execute on analytique.pseudonyme to telesoin_application;
