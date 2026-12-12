--liquibase formatted sql

--changeset telesoin:272-libelle-analytique-en-francais-canadien dbms:postgresql splitStatements:false
--comment Critère 11.3 (ADR-0079, ADR-0230) : analytique.libelle lit la langue fr-CA, celle de tous les libellés de référentiel; la 120 lisait « fr », qu'aucun libellé ne porte, et les vues rendaient des libellés vides.
-- Même signature, mêmes droits (create or replace les garde), même propriétaire hors RLS. Pendant SQL Server : 309.
create or replace function analytique.libelle(valeur uuid) returns varchar language sql stable
    security definer set search_path = public, pg_temp as $$
    select libelle from public.libelle_referentiel where valeur_id = valeur and langue = 'fr-CA'
$$;
