--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 270 — Cloisonnement par établissement sur SQL Server : Security Policy à prédicats sur SESSION_CONTEXT
--       (critère 13.9 du Devis; ADR-0090 pour PostgreSQL, ADR-0223 pour SQL Server; US-609-b)
--
-- Équivalent SQL Server de la 130 (RLS PostgreSQL) et de ses reprises (133, 167). Les prédicats lisent deux clés de
-- SESSION_CONTEXT, posées par l'application à chaque emprunt de connexion (ContexteSessionSqlServer) :
--   telesoin.etablissement   code de l'établissement courant, ou nul;
--   telesoin.contournement   motif nommé d'un traitement hors cloisonnement (MotifDeContournement), ou nul.
-- Sans l'une ni l'autre, une table cloisonnée ne rend aucune ligne d'établissement et refuse toute écriture. Les lignes
-- sans établissement (valeurs communes à la plateforme) restent lisibles par tous; seul un contournement les écrit,
-- les modifie ou les supprime.
--
-- Une Security Policy s'applique à tout utilisateur, propriétaire du schéma compris : pas de rôle à endosser comme le
-- set role de PostgreSQL. Les migrations passent sous le contournement « migration ». Le rôle applicatif ne reçoit ni
-- ALTER ANY SECURITY POLICY ni droit sur le schéma telesoin_cloisonnement : il ne peut ni retirer ni lire autrement les
-- prédicats.
--
-- Fichier procédural propre à SQL Server (ADR-0213, Q2) : inclus dans le seul journal SQL Server, changements filtrés
-- par dbms:mssql. Toute table qui porte une colonne etablissement est cloisonnée par la 270-cloisonner-toute-table,
-- jouée à chaque mise à jour, en dernier dans le journal.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:270-schema-du-cloisonnement dbms:mssql splitStatements:false
--comment ADR-0223 : schéma des prédicats et de la politique, hors de portée du rôle applicatif.
create schema telesoin_cloisonnement;

--changeset telesoin:270-etablissement-lisible dbms:mssql splitStatements:false
--comment ADR-0223 : prédicat de lecture — ligne de l'établissement courant, ligne commune, ou contournement admis.
-- La liste des contournements est celle de MotifDeContournement; le contrat d'isolation en essaie chacun, et une valeur
-- hors liste. Une valeur de contexte trop longue ne peut égaler un code d'établissement (varchar(32)).
create function telesoin_cloisonnement.etablissement_lisible(@etablissement varchar(32))
returns table with schemabinding as
return select 1 as admis
 where @etablissement is null
    or @etablissement = cast(session_context(N'telesoin.etablissement') as varchar(64))
    or cast(session_context(N'telesoin.contournement') as varchar(64))
       in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
           'appareil-inconnu', 'verification-d-unicite', 'fournisseur-de-signature');

--changeset telesoin:270-etablissement-inscriptible dbms:mssql splitStatements:false
--comment ADR-0223 : prédicat d'écriture — ligne de l'établissement courant, ou contournement admis.
create function telesoin_cloisonnement.etablissement_inscriptible(@etablissement varchar(32))
returns table with schemabinding as
return select 1 as admis
 where @etablissement = cast(session_context(N'telesoin.etablissement') as varchar(64))
    or cast(session_context(N'telesoin.contournement') as varchar(64))
       in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
           'appareil-inconnu', 'verification-d-unicite', 'fournisseur-de-signature');

--changeset telesoin:270-cloisonner dbms:mssql splitStatements:false
--comment ADR-0223 : équivalent de telesoin_cloisonner (130) — ajoute une table à la politique cloisonnement_par_etablissement.
-- Prédicats posés, comme la politique PostgreSQL (using / with check) :
--   filtre                         lecture, et cible des modifications et suppressions;
--   blocage après insertion        la ligne insérée doit être inscriptible;
--   blocage avant et après mise à jour, avant suppression
--                                  la ligne touchée, et la ligne obtenue, doivent être inscriptibles.
-- Les noms viennent du catalogue (sys.tables, sys.columns) et passent par quotename : jamais une valeur dans le SQL.
-- Sans effet sur une table déjà cloisonnée; refuse une table inconnue ou sans colonne etablissement.
create procedure telesoin_cloisonnement.cloisonner @schema sysname, @table sysname
as
begin
    set nocount on;
    declare @objet int = (select t.object_id from sys.tables t
                           where t.name = @table and schema_name(t.schema_id) = @schema
                             and exists (select 1 from sys.columns c
                                          where c.object_id = t.object_id and c.name = N'etablissement'));
    if @objet is null
        throw 51270, N'Table inconnue, ou sans colonne etablissement : rien à cloisonner (ADR-0223).', 1;
    declare @politique int = object_id(N'telesoin_cloisonnement.cloisonnement_par_etablissement', N'SP');
    if exists (select 1 from sys.security_predicates where object_id = @politique and target_object_id = @objet)
        return;
    declare @cible nvarchar(300) = quotename(@schema) + N'.' + quotename(@table);
    declare @predicats nvarchar(max) =
          N' add filter predicate telesoin_cloisonnement.etablissement_lisible(etablissement) on ' + @cible
        + N', add block predicate telesoin_cloisonnement.etablissement_inscriptible(etablissement) on ' + @cible
        + N' after insert'
        + N', add block predicate telesoin_cloisonnement.etablissement_inscriptible(etablissement) on ' + @cible
        + N' before update'
        + N', add block predicate telesoin_cloisonnement.etablissement_inscriptible(etablissement) on ' + @cible
        + N' after update'
        + N', add block predicate telesoin_cloisonnement.etablissement_inscriptible(etablissement) on ' + @cible
        + N' before delete';
    declare @instruction nvarchar(max) = case when @politique is null
        then N'create security policy telesoin_cloisonnement.cloisonnement_par_etablissement' + @predicats
             + N' with (state = on, schemabinding = on)'
        else N'alter security policy telesoin_cloisonnement.cloisonnement_par_etablissement' + @predicats
    end;
    exec sys.sp_executesql @instruction;
end;

--changeset telesoin:270-cloisonner-tout dbms:mssql splitStatements:false
--comment ADR-0223 : équivalent du balayage de la 130 — cloisonne toute table qui porte une colonne etablissement.
create procedure telesoin_cloisonnement.cloisonner_tout
as
begin
    set nocount on;
    declare @schema sysname, @table sysname;
    declare tables_a_cloisonner cursor local fast_forward for
        select schema_name(t.schema_id), t.name
          from sys.tables t
          join sys.columns c on c.object_id = t.object_id and c.name = N'etablissement'
         where t.is_ms_shipped = 0
         order by schema_name(t.schema_id), t.name;
    open tables_a_cloisonner;
    fetch next from tables_a_cloisonner into @schema, @table;
    while @@fetch_status = 0
    begin
        exec telesoin_cloisonnement.cloisonner @schema, @table;
        fetch next from tables_a_cloisonner into @schema, @table;
    end;
    close tables_a_cloisonner;
    deallocate tables_a_cloisonner;
end;

--changeset telesoin:270-role-applicatif dbms:mssql splitStatements:false
--comment ADR-0223 : rôle de base de données de l'application, l'équivalent de telesoin_application (130); l'exploitation y ajoute l'utilisateur contenu de l'application.
if database_principal_id(N'telesoin_application') is null
    create role telesoin_application;
grant select, insert, update, delete on schema::dbo to telesoin_application;
deny insert, update, delete on dbo.DATABASECHANGELOG to telesoin_application;
deny insert, update, delete on dbo.DATABASECHANGELOGLOCK to telesoin_application;
deny select, execute, alter, control on schema::telesoin_cloisonnement to telesoin_application;
