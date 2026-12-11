--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 290 — Tables « en ajout seul » sur SQL Server (FONC-S02, Devis 16.10, 16.19; ADR-0013, ADR-0227; US-609-f)
--
-- Équivalent SQL Server des 56 fonctions plpgsql « …_en_ajout_seul » de l'historique PostgreSQL (041 à 258) et de
-- leurs déclencheurs before update or delete / before truncate. Une procédure fait ici ce que chaque migration
-- PostgreSQL réécrivait à la main : mettre_en_ajout_seul pose sur une table
--   * un déclencheur after update, delete qui lève une erreur (51290) : l'instruction et sa transaction sont annulées,
--     la ligne reste telle qu'elle était. Il s'applique à tout utilisateur, propriétaire compris, comme le déclencheur
--     PostgreSQL; seul qui peut désactiver un déclencheur le contourne, et c'est alors la chaîne d'empreintes qui le
--     trahit (ADR-0013);
--   * une table de garde vide, qui référence la clé primaire de la table par une clé étrangère : TRUNCATE ne
--     déclenche aucun déclencheur sur SQL Server, mais il est refusé sur une table référencée par une clé étrangère —
--     l'équivalent du déclencheur before truncate, propriétaire compris.
-- Le texte du déclencheur ne contient que des identifiants pris au catalogue et passés par quotename : le libellé du
-- registre, une valeur, est rangé dans table_en_ajout_seul et lu par le déclencheur à l'exécution.
--
-- Modes de suppression (liste fermée) :
--   jamais          aucune suppression (registre des clés, registre des incidents…);
--   fin-de-contrat  suppression admise des lignes d'un établissement dont la destruction de fin de contrat est en cours
--                   (FONC-S07). Elle suppose la fonction destruction_de_fin_de_contrat_en_cours, qui lit les tables
--                   de la destruction (051) : elle arrive avec elles au lot US-609-g; d'ici là, ce mode est refusé
--                   avec un message qui le dit, plutôt que d'admettre ou de refuser en silence.
-- Les gardes à condition (« se clôt une seule fois », « immuable une fois publiée », épuration du journal) restent
-- écrites table par table, avec leurs tables, au lot US-609-g; elles réutilisent le refus et la garde de troncature
-- d'ici (ADR-0227, tableau des 56 fonctions).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:290-schema-de-l-inalterabilite dbms:mssql splitStatements:false
--comment ADR-0227 : schéma du mécanisme d'inaltérabilité, hors de portée du rôle applicatif.
create schema telesoin_inalterabilite;

--changeset telesoin:290-tables-en-ajout-seul dbms:mssql splitStatements:false
--comment ADR-0227 : registre des tables en ajout seul, lu par leurs déclencheurs pour nommer le refus.
create table telesoin_inalterabilite.table_en_ajout_seul (
    declencheur  int            not null primary key,
    nom_schema   sysname        not null,
    nom_table    sysname        not null,
    registre     nvarchar(200)  not null,
    suppression  varchar(32)    not null,
    constraint uq_table_en_ajout_seul unique (nom_schema, nom_table),
    constraint ck_table_en_ajout_seul_suppression check (suppression in ('jamais', 'fin-de-contrat'))
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tables en ajout seul et leur déclencheur de refus (ADR-0227) : le libellé du registre nommé dans le message d''erreur, et le mode de suppression admis.', N'SCHEMA', N'telesoin_inalterabilite', N'TABLE', N'table_en_ajout_seul';

--changeset telesoin:290-mettre-en-ajout-seul dbms:mssql splitStatements:false
--comment ADR-0227 : pose le déclencheur de refus et la garde de troncature d'une table; sans effet si déjà posés.
create procedure telesoin_inalterabilite.mettre_en_ajout_seul
    @schema sysname, @table sysname, @registre nvarchar(200), @suppression varchar(32) = 'jamais'
as
begin
    set nocount on;
    if @suppression is null or @suppression not in ('jamais', 'fin-de-contrat')
        throw 51291, N'Mode de suppression inconnu : jamais ou fin-de-contrat (ADR-0227).', 1;
    if @suppression = 'fin-de-contrat'
        throw 51292, N'Suppression de fin de contrat pas encore portée sur SQL Server : elle arrive avec les tables de la destruction (US-609-g, ADR-0227).', 1;
    if @registre is null or len(@registre) = 0
        throw 51293, N'Libellé du registre obligatoire : il nomme le refus (ADR-0227).', 1;
    declare @objet int = (select t.object_id from sys.tables t
                           where t.name = @table and schema_name(t.schema_id) = @schema and t.is_ms_shipped = 0);
    if @objet is null
        throw 51294, N'Table inconnue : rien à mettre en ajout seul (ADR-0227).', 1;
    declare @cle nvarchar(max) = (
        select string_agg(cast(quotename(c.name) as nvarchar(max)), N', ') within group (order by ic.key_ordinal)
          from sys.indexes i
          join sys.index_columns ic on ic.object_id = i.object_id and ic.index_id = i.index_id
          join sys.columns c on c.object_id = ic.object_id and c.column_id = ic.column_id
         where i.object_id = @objet and i.is_primary_key = 1);
    if @cle is null
        throw 51295, N'Table sans clé primaire : la garde de troncature la référence (ADR-0227).', 1;

    declare @cible nvarchar(300) = quotename(@schema) + N'.' + quotename(@table);
    declare @nom_du_declencheur sysname = left(@table, 116) + N'_ajout_seul';
    declare @declencheur nvarchar(300) = quotename(@schema) + N'.' + quotename(@nom_du_declencheur);
    declare @instruction nvarchar(max) = N'create or alter trigger ' + @declencheur + N' on ' + @cible
        + N' after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    declare @refus nvarchar(2048) = (select concat(registre, N'' est en ajout seul : '',
            case when exists (select 1 from inserted) then N''UPDATE'' else N''DELETE'' end,
            N'' refusé sur '', nom_table, N''.'')
        from telesoin_inalterabilite.table_en_ajout_seul where declencheur = @@procid);
    throw 51290, @refus, 1;
end;';
    exec sys.sp_executesql @instruction;

    merge telesoin_inalterabilite.table_en_ajout_seul with (holdlock) as cible
    using (select object_id(@declencheur) as declencheur) as source on cible.declencheur = source.declencheur
    when matched then update set registre = @registre, suppression = @suppression
    when not matched then insert (declencheur, nom_schema, nom_table, registre, suppression)
        values (source.declencheur, @schema, @table, @registre, @suppression);

    declare @garde nvarchar(300) = N'[telesoin_inalterabilite].' + quotename(left(@schema + N'__' + @table, 128));
    if object_id(@garde, N'U') is null
    begin
        set @instruction = N'select top 0 ' + @cle + N' into ' + @garde + N' from ' + @cible + N';
alter table ' + @garde + N' add constraint ' + quotename(left(N'fk_sans_troncature__' + @schema + N'__' + @table, 128))
            + N' foreign key (' + @cle + N') references ' + @cible + N' (' + @cle + N');';
        exec sys.sp_executesql @instruction;
    end;
end;

--changeset telesoin:290-droits-de-l-inalterabilite dbms:mssql splitStatements:false
--comment ADR-0227 : le rôle applicatif ne lit ni ne modifie le mécanisme; il ne peut ni désactiver un déclencheur, ni tronquer (aucun droit ALTER).
deny select, insert, update, delete, execute, alter, control on schema::telesoin_inalterabilite to telesoin_application;
