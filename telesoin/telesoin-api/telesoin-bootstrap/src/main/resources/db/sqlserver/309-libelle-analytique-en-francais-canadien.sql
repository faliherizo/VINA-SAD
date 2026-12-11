--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 309 — analytique.libelle lit la langue fr-CA (US-609-g, ADR-0229) : pendant de la 272 de PostgreSQL. La 306 lisait
--       « fr », comme la 120, et aucun libellé de référentiel ne porte cette langue : les vues rendaient des libellés
--       vides. Même signature; alter garde les droits et la chaîne de propriété des vues.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:309-libelle-analytique-en-francais-canadien dbms:mssql splitStatements:false
--comment Critère 11.3 : libellé français (fr-CA) d'une valeur de référentiel, pour les vues (PostgreSQL : 272).
alter function analytique.libelle(@valeur uniqueidentifier)
returns nvarchar(120)
as
begin
    return (select libelle from dbo.libelle_referentiel where valeur_id = @valeur and langue = N'fr-CA');
end;
