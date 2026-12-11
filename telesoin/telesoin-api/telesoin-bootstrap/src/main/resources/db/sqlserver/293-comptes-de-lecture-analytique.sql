--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 293 — Comptes de lecture analytique sur SQL Server (critère 11.3; ADR-0079, ADR-0098, ADR-0227; US-609-f)
--
-- Équivalent SQL Server des comptes de lecture des 120 et 139 :
--   * un compte de lecture est un utilisateur contenu de la base (Azure SQL, SQL Server à confinement partiel), membre
--     du rôle telesoin_analytique, qui ne lit que le schéma analytique et refuse tout le reste;
--   * analytique.ouvrir_compte et analytique.revoquer_compte, exécutées sous le propriétaire (execute as owner,
--     l'équivalent du security definer), créent et désactivent l'utilisateur : l'application ne crée aucun
--     utilisateur elle-même;
--   * analytique.etablissement_du_compte et analytique.etablissement_lu, comme sur PostgreSQL.
--
-- Différence avec PostgreSQL : la Security Policy vise tout le monde, propriétaire compris, là où la RLS de PostgreSQL
-- laisse passer le propriétaire des vues (130). Un compte de lecture, qui n'a pas de contexte de session posé par
-- l'application, ne lirait rien au travers des vues. Le prédicat de lecture admet donc, pour un compte de lecture et
-- pour lui seul, les lignes de son établissement, et rien d'autre : ni les lignes communes, ni le contexte de session
-- — qu'un compte de lecture peut poser lui-même par sp_set_session_context et qui ne compte pas pour lui. Le
-- rattachement d'un compte à son établissement vit dans telesoin_cloisonnement.compte_de_lecture, hors de portée du
-- rôle applicatif comme des comptes de lecture. Le prédicat etablissement_lisible (270) est remplacé par
-- ligne_lisible sur toutes les tables de la politique, et la procédure cloisonner pose désormais celui-ci.
--
-- Le mot de passe : sur PostgreSQL, l'application envoie un vérificateur SCRAM, jamais le mot de passe. SQL Server ne
-- sait pas créer un utilisateur contenu à partir d'une empreinte (CREATE USER … WITH PASSWORD n'accepte qu'un
-- littéral, et pas d'option HASHED). Le mot de passe arrive donc à la procédure; il n'est accepté que s'il est fait
-- des 32 caractères de l'alphabet du générateur (lettres et chiffres, ADR-0098), ce qui exclut tout guillemet, puis
-- passe par quotename. SQL Server masque le texte des instructions qui portent un mot de passe dans ses traces.
--
-- Prérequis d'exploitation (comme la création du rôle telesoin_analytique sur PostgreSQL) : authentification des
-- bases contenues activée et base à confinement partiel (Azure SQL : natif). Sans eux, ouvrir_compte échoue au
-- CREATE USER et rien n'est inscrit.
--
-- acces_analytique n'a pas encore sa clé étrangère vers etablissement (code) : la table etablissement arrive au lot
-- US-609-g, qui l'ajoute (ADR-0227; MigrationsProceduralesParSgbdArchitectureTest l'exige dès que la table existe).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:293-acces-analytique dbms:mssql
--comment Critère 11.3 (ADR-0079, ADR-0098) : comptes de lecture analytique, chacun rattaché à un seul établissement; révocables, datés, sans quitter le registre.
create table acces_analytique (
    role_bd        varchar(63)    not null,
    etablissement  varchar(32)    not null,
    accorde_par    nvarchar(128)  not null,
    accorde_le     datetime2(6)   not null,
    revoque_par    nvarchar(128)  null,
    revoque_le     datetime2(6)   null,
    constraint pk_acces_analytique primary key (role_bd)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de base de données de lecture analytique (outil de BI) et l''établissement dont il lit les vues (critère 11.3, ADR-0079).', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de l''utilisateur contenu de connexion (user_name()), créé par analytique.ouvrir_compte.', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'role_bd';
exec sys.sp_addextendedproperty N'MS_Description', N'Seul établissement dont ce compte lit les vues (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a accordé l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'accorde_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''accord (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'accorde_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a révoqué l''accès; vide tant qu''il est actif.', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'revoque_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la révocation (UTC); l''utilisateur ne se connecte plus et ne lit plus aucune vue.', N'SCHEMA', N'dbo', N'TABLE', N'acces_analytique', N'COLUMN', N'revoque_le';
--rollback drop table acces_analytique;

--changeset telesoin:293-rattachement-des-comptes-de-lecture dbms:mssql splitStatements:false
--comment ADR-0227 : rattachement d'un compte de lecture à son établissement, lu par le prédicat de lecture; hors de portée de l'application et des comptes.
create table telesoin_cloisonnement.compte_de_lecture (
    principal         sysname      not null,
    etablissement_lu  varchar(32)  not null,
    actif             bit          not null,
    constraint pk_compte_de_lecture primary key (principal)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement que lit chaque compte de lecture analytique (ADR-0227) : le prédicat ligne_lisible ne lui admet que les lignes de celui-ci, tant qu''il est actif.', N'SCHEMA', N'telesoin_cloisonnement', N'TABLE', N'compte_de_lecture';

--changeset telesoin:293-ligne-lisible dbms:mssql splitStatements:false
--comment ADR-0223, ADR-0227 : prédicat de lecture — celui de la 270 pour l'application; pour un compte de lecture, les lignes de son établissement seules, tant qu'il est actif.
create function telesoin_cloisonnement.ligne_lisible(@etablissement varchar(32))
returns table with schemabinding as
return select 1 as admis
 where (not exists (select 1 from telesoin_cloisonnement.compte_de_lecture c where c.principal = user_name() collate database_default)
        and (@etablissement is null
             or @etablissement = cast(session_context(N'telesoin.etablissement') as varchar(64))
             or cast(session_context(N'telesoin.contournement') as varchar(64))
                in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
                    'appareil-inconnu', 'verification-d-unicite', 'fournisseur-de-signature')))
    or exists (select 1 from telesoin_cloisonnement.compte_de_lecture c
                where c.principal = user_name() collate database_default and c.actif = 1 and c.etablissement_lu = @etablissement);

--changeset telesoin:293-ligne-lisible-dans-la-politique dbms:mssql splitStatements:false
--comment ADR-0227 : ligne_lisible remplace etablissement_lisible sur chaque table déjà cloisonnée, et pour les suivantes.
declare @instruction nvarchar(max) = (
    select N'alter security policy telesoin_cloisonnement.cloisonnement_par_etablissement '
         + string_agg(cast(N'alter filter predicate telesoin_cloisonnement.ligne_lisible(etablissement) on '
                           + quotename(object_schema_name(p.target_object_id)) + N'.'
                           + quotename(object_name(p.target_object_id)) as nvarchar(max)), N', ')
      from sys.security_predicates p
     where p.object_id = object_id(N'telesoin_cloisonnement.cloisonnement_par_etablissement', N'SP')
       and p.predicate_type = 0);
if @instruction is not null
    exec sys.sp_executesql @instruction;

--changeset telesoin:293-cloisonner-par-ligne-lisible dbms:mssql splitStatements:false
--comment ADR-0223, ADR-0227 : la procédure cloisonner pose ligne_lisible en filtre; le reste de la 270 est inchangé.
create or alter procedure telesoin_cloisonnement.cloisonner @schema sysname, @table sysname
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
          N' add filter predicate telesoin_cloisonnement.ligne_lisible(etablissement) on ' + @cible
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

--changeset telesoin:293-retrait-de-etablissement-lisible dbms:mssql splitStatements:false
--comment ADR-0227 : le prédicat de la 270, remplacé partout, est retiré.
drop function telesoin_cloisonnement.etablissement_lisible;

--changeset telesoin:293-etablissement-du-compte dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098) : l'établissement du compte de lecture connecté, s'il est actif.
create function analytique.etablissement_du_compte()
returns varchar(32)
as
begin
    return (select etablissement from dbo.acces_analytique where role_bd = user_name() collate database_default and revoque_le is null);
end;

--changeset telesoin:293-etablissement-lu dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098) : l'établissement dont la session lit les vues — celui de l'application sous telesoin_application, sinon celui du compte de lecture.
create function analytique.etablissement_lu()
returns varchar(32)
as
begin
    return case when is_member(N'telesoin_application') = 1
                then cast(session_context(N'telesoin.etablissement') as varchar(32))
                else analytique.etablissement_du_compte() end;
end;

--changeset telesoin:293-ouvrir-compte dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098, ADR-0227) : crée un compte de lecture pour un établissement — utilisateur contenu, membre de telesoin_analytique.
create procedure analytique.ouvrir_compte
    @nom sysname, @etablissement varchar(32), @mot_de_passe nvarchar(128), @auteur nvarchar(128),
    @instant datetime2(6)
with execute as owner
as
begin
    set nocount on;
    set xact_abort on;
    if @nom is null or len(@nom) not between 6 and 43 or @nom not like N'bi[_]%'
       or patindex(N'%[^a-z0-9_]%', @nom collate Latin1_General_100_BIN2) > 0
        throw 51296, N'Nom de compte de lecture invalide.', 1;
    if @mot_de_passe is null or len(@mot_de_passe) <> 32
       or patindex(N'%[^A-Za-z0-9]%', @mot_de_passe collate Latin1_General_100_BIN2) > 0
        throw 51297, N'Seul un mot de passe du générateur de comptes de lecture est accepté.', 1;
    if database_principal_id(@nom) is not null
        throw 51298, N'Un utilisateur de ce nom existe déjà.', 1;
    insert into dbo.acces_analytique (role_bd, etablissement, accorde_par, accorde_le)
    values (@nom, @etablissement, @auteur, @instant);
    insert into telesoin_cloisonnement.compte_de_lecture (principal, etablissement_lu, actif)
    values (@nom, @etablissement, 1);
    declare @instruction nvarchar(max) = N'create user ' + quotename(@nom) + N' with password = '
        + quotename(@mot_de_passe, N'''') + N', default_schema = analytique;
alter role telesoin_analytique add member ' + quotename(@nom) + N';';
    exec sys.sp_executesql @instruction;
    select cast(1 as bit) as ouvert;
end;

--changeset telesoin:293-revoquer-compte dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0098, ADR-0227) : révoque un compte de lecture — plus de connexion, plus de rôle, plus aucune ligne lisible.
create procedure analytique.revoquer_compte @nom sysname, @auteur nvarchar(128), @instant datetime2(6)
with execute as owner
as
begin
    set nocount on;
    set xact_abort on;
    update dbo.acces_analytique set revoque_par = @auteur, revoque_le = @instant
     where role_bd = @nom and revoque_le is null;
    if @@rowcount = 0
    begin
        select cast(0 as bit) as revoque;
        return;
    end;
    update telesoin_cloisonnement.compte_de_lecture set actif = 0 where principal = @nom;
    if database_principal_id(@nom) is not null
    begin
        -- Sans droit sur le serveur, les sessions ouvertes ne sont pas interrompues : elles ne lisent déjà plus
        -- aucune ligne (compte inactif pour le prédicat, établissement du compte nul pour les vues).
        declare @instruction nvarchar(max) = N'alter role telesoin_analytique drop member ' + quotename(@nom)
            + N'; deny connect to ' + quotename(@nom) + N';';
        exec sys.sp_executesql @instruction;
    end;
    select cast(1 as bit) as revoque;
end;

--changeset telesoin:293-roles-et-droits-analytiques dbms:mssql splitStatements:false
--comment Critère 11.3 (ADR-0079, ADR-0098) : rôle de lecture sans accès aux tables; l'application lit les vues sous son établissement et ouvre ou révoque les comptes.
if database_principal_id(N'telesoin_analytique') is null
    create role telesoin_analytique;
grant select on schema::analytique to telesoin_analytique;
deny insert, update, delete, alter on schema::analytique to telesoin_analytique;
grant execute on analytique.etablissement_du_compte to telesoin_analytique;
grant execute on analytique.etablissement_lu to telesoin_analytique;
deny select, insert, update, delete, execute, alter, control on schema::dbo to telesoin_analytique;
deny select, insert, update, delete, execute, alter, control on schema::telesoin_cloisonnement to telesoin_analytique;
deny select, insert, update, delete, execute, alter, control on schema::telesoin_inalterabilite to telesoin_analytique;
grant select on schema::analytique to telesoin_application;
grant execute on analytique.etablissement_du_compte to telesoin_application;
grant execute on analytique.etablissement_lu to telesoin_application;
grant execute on analytique.ouvrir_compte to telesoin_application;
grant execute on analytique.revoquer_compte to telesoin_application;
