--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 304 — Inaltérabilité du schéma métier sur SQL Server (FONC-S02, FONC-S07, Devis 16.10, 16.19; ADR-0013, ADR-0227,
--       ADR-0228; US-609-g)
--
-- Suite de la 290, maintenant que les tables existent (300). Équivalent des fonctions plpgsql « …_en_ajout_seul » de
-- l'historique PostgreSQL et de leurs déclencheurs before update or delete / before truncate :
--   * les fonctions qui disent si une suppression est admise : destruction de fin de contrat en cours pour
--     l'établissement de la ligne (FONC-S07, 051), destruction du dossier d'un usager (149), destruction de pièces
--     jointes (219). Elles lisent l'instruction annoncée par l'effaceur dans SESSION_CONTEXT
--     (telesoin.destruction_en_cours), comme current_setting sur PostgreSQL, et la confrontent aux tables de la
--     destruction : une annonce sans instruction en cours, ou close par son journal d'effacement, n'admet rien;
--   * mettre_en_ajout_seul (290) réécrite : le mode fin-de-contrat, refusé en attendant ce lot (51292), est porté. La
--     ligne supprimée doit relever d'une destruction en cours, pour son établissement, et selon la table pour son
--     usager (une ou deux colonnes) ou sa pièce; quand la ligne ne porte pas l'établissement, il est lu chez un ou deux
--     parents (cycle de vie, historique clinique, registre de sécurité), comme le faisaient les fonctions PostgreSQL.
--     Le texte du déclencheur ne contient que des identifiants pris au catalogue et passés par quotename;
--   * interdire_la_troncature : la garde de troncature de la 290, sortie en procédure pour servir aussi les
--     déclencheurs écrits à la main (305).
-- Chaque table reçoit ici son appel, avec le libellé de son registre; les gardes à condition (se clôt une seule fois,
-- figée une fois publiée, épuration du journal, tentatives de plus de treize mois) et l'historisation des
-- rattachements sont écrites table par table dans la 305.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:304-destruction-annoncee dbms:mssql splitStatements:false
--comment FONC-S07 : l'instruction de destruction annoncée par l'effaceur pour cette session, ou nul.
-- Même filtre que PostgreSQL (^[0-9a-f-]{36}$) : une annonce mal formée n'admet rien plutôt que d'échouer. Le tiret vient
-- en tête de la classe : en fin, « f-] » se lirait comme un intervalle et refuserait la lettre f.
create function telesoin_inalterabilite.destruction_annoncee()
returns uniqueidentifier
as
begin
    declare @annoncee nvarchar(64) = cast(session_context(N'telesoin.destruction_en_cours') as nvarchar(64));
    if @annoncee is null or len(@annoncee) <> 36
       or patindex(N'%[^-0123456789abcdef]%', @annoncee collate Latin1_General_100_BIN2) > 0
        return null;
    return try_cast(@annoncee as uniqueidentifier);
end;

--changeset telesoin:304-fin-de-contrat-en-cours dbms:mssql splitStatements:false
--comment FONC-S07 (051) : vrai si la destruction de fin de contrat de cet établissement, clôturé, est en cours dans cette session.
create function telesoin_inalterabilite.fin_de_contrat_en_cours(@etablissement varchar(32))
returns bit
as
begin
    declare @annoncee uniqueidentifier = telesoin_inalterabilite.destruction_annoncee();
    if @etablissement is null or @annoncee is null
        return 0;
    if exists (select 1 from dbo.instruction_destruction i
                 join dbo.etablissement e on e.code = i.etablissement
                where i.identifiant = @annoncee
                  and i.portee = 'ETABLISSEMENT'
                  and i.etablissement = @etablissement
                  and e.etat = 'CLOTURE'
                  and not exists (select 1 from dbo.journal_effacement j where j.instruction = i.identifiant))
        return 1;
    return 0;
end;

--changeset telesoin:304-usager-en-destruction dbms:mssql splitStatements:false
--comment FONC-S07 (149) : vrai si la destruction du dossier de cet usager est en cours dans cette session.
create function telesoin_inalterabilite.usager_en_destruction(@etablissement varchar(32), @usager uniqueidentifier)
returns bit
as
begin
    declare @annoncee uniqueidentifier = telesoin_inalterabilite.destruction_annoncee();
    if @etablissement is null or @usager is null or @annoncee is null
        return 0;
    if exists (select 1 from dbo.instruction_destruction i
                where i.identifiant = @annoncee
                  and i.portee = 'USAGER'
                  and i.etablissement = @etablissement
                  and i.usager = @usager
                  and not exists (select 1 from dbo.journal_effacement j where j.instruction = i.identifiant))
        return 1;
    return 0;
end;

--changeset telesoin:304-pieces-en-destruction dbms:mssql splitStatements:false
--comment FONC-S07 (219) : vrai si la destruction de cette pièce jointe de l'usager est en cours dans cette session.
create function telesoin_inalterabilite.pieces_en_destruction(@etablissement varchar(32), @usager uniqueidentifier,
                                                              @piece uniqueidentifier)
returns bit
as
begin
    declare @annoncee uniqueidentifier = telesoin_inalterabilite.destruction_annoncee();
    if @etablissement is null or @usager is null or @piece is null or @annoncee is null
        return 0;
    if exists (select 1 from dbo.instruction_destruction i
                 join dbo.piece_visee_par_destruction p on p.instruction = i.identifiant
                where i.identifiant = @annoncee
                  and i.portee = 'PIECES_JOINTES'
                  and i.etablissement = @etablissement
                  and i.usager = @usager
                  and p.piece_id = @piece
                  and p.etablissement = @etablissement
                  and p.usager = @usager
                  and not exists (select 1 from dbo.journal_effacement j where j.instruction = i.identifiant))
        return 1;
    return 0;
end;

--changeset telesoin:304-proprietaire-de-piste dbms:mssql splitStatements:false
--comment Historique clinique : l'établissement et l'usager d'une piste de synthèse, lus par la garde de ses éléments (deux degrés).
create view telesoin_inalterabilite.proprietaire_de_piste
as
select p.identifiant, s.etablissement, s.usager_id
  from dbo.synthese_piste p
  join dbo.synthese_clinique s on s.identifiant = p.synthese_id;

--changeset telesoin:304-interdire-la-troncature dbms:mssql splitStatements:false
--comment ADR-0227 : garde de troncature de la 290 — une table de garde vide référence la clé primaire; sans effet si déjà posée.
create procedure telesoin_inalterabilite.interdire_la_troncature @schema sysname, @table sysname
as
begin
    set nocount on;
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
    declare @garde nvarchar(300) = N'[telesoin_inalterabilite].' + quotename(left(@schema + N'__' + @table, 128));
    if object_id(@garde, N'U') is not null
        return;
    declare @instruction nvarchar(max) = N'select top 0 ' + @cle + N' into ' + @garde + N' from ' + @cible + N';
alter table ' + @garde + N' add constraint ' + quotename(left(N'fk_sans_troncature__' + @schema + N'__' + @table, 128))
        + N' foreign key (' + @cle + N') references ' + @cible + N' (' + @cle + N');';
    exec sys.sp_executesql @instruction;
end;

--changeset telesoin:304-colonne-de-la-ligne dbms:mssql splitStatements:false
--comment ADR-0228 : expression d'une colonne pour le déclencheur — celle de la ligne (d), sinon celle d'un parent (p, q); nul si aucune ne la porte.
create function telesoin_inalterabilite.colonne_de_la_ligne(@ligne int, @parent int, @second_parent int,
                                                            @colonne sysname)
returns nvarchar(300)
as
begin
    if @colonne is null
        return null;
    if col_length(object_schema_name(@ligne) + N'.' + object_name(@ligne), @colonne) is not null
        return N'd.' + quotename(@colonne);
    if @parent is not null and col_length(object_schema_name(@parent) + N'.' + object_name(@parent), @colonne) is not null
        return N'p.' + quotename(@colonne);
    if @second_parent is not null
       and col_length(object_schema_name(@second_parent) + N'.' + object_name(@second_parent), @colonne) is not null
        return N'q.' + quotename(@colonne);
    return null;
end;

--changeset telesoin:304-mettre-en-ajout-seul dbms:mssql splitStatements:false
--comment ADR-0227, ADR-0228 : mode fin-de-contrat porté — suppression admise pour une destruction en cours (établissement, usager, pièce), établissement lu chez un parent au besoin.
-- Paramètres, tous des noms vérifiés au catalogue :
--   @usager, @autre_usager   colonne(s) de l'usager de la ligne (ou du parent) : la destruction de son dossier admet
--                            la suppression (149);
--   @piece                   colonne de la pièce jointe (ou du parent) : la destruction de cette pièce l'admet (219);
--   @parent, @vers_parent, @cle_du_parent (et le second)
--                            table ou vue où lire l'établissement (et l'usager, la pièce) d'une ligne qui ne les porte
--                            pas : jointure p.@cle_du_parent = d.@vers_parent. Cherchée dans @schema, puis dans
--                            telesoin_inalterabilite (vue des propriétaires de pistes).
create or alter procedure telesoin_inalterabilite.mettre_en_ajout_seul
    @schema sysname, @table sysname, @registre nvarchar(200), @suppression varchar(32) = 'jamais',
    @usager sysname = null, @autre_usager sysname = null, @piece sysname = null,
    @parent sysname = null, @vers_parent sysname = null, @cle_du_parent sysname = null,
    @second_parent sysname = null, @vers_second_parent sysname = null, @cle_du_second_parent sysname = null
as
begin
    -- Tout ou rien : un refus ne laisse ni déclencheur ni inscription au registre sans la garde de troncature.
    set nocount, xact_abort on;
    if @suppression is null or @suppression not in ('jamais', 'fin-de-contrat')
        throw 51291, N'Mode de suppression inconnu : jamais ou fin-de-contrat (ADR-0227).', 1;
    if @registre is null or len(@registre) = 0
        throw 51293, N'Libellé du registre obligatoire : il nomme le refus (ADR-0227).', 1;
    declare @objet int = (select t.object_id from sys.tables t
                           where t.name = @table and schema_name(t.schema_id) = @schema and t.is_ms_shipped = 0);
    if @objet is null
        throw 51294, N'Table inconnue : rien à mettre en ajout seul (ADR-0227).', 1;
    if not exists (select 1 from sys.indexes where object_id = @objet and is_primary_key = 1)
        throw 51295, N'Table sans clé primaire : la garde de troncature la référence (ADR-0227).', 1;
    if @suppression = 'jamais' and coalesce(@usager, @autre_usager, @piece, @parent, @second_parent) is not null
        throw 51292, N'Une table qui ne supprime jamais ne nomme ni usager, ni pièce, ni parent (ADR-0228).', 1;

    declare @objet_parent int = coalesce(object_id(quotename(@schema) + N'.' + quotename(@parent)),
                                         object_id(N'telesoin_inalterabilite.' + quotename(@parent)));
    declare @objet_second int = coalesce(object_id(quotename(@schema) + N'.' + quotename(@second_parent)),
                                         object_id(N'telesoin_inalterabilite.' + quotename(@second_parent)));
    if (@parent is not null and (@objet_parent is null or col_length(object_schema_name(@objet_parent) + N'.'
            + @parent, @cle_du_parent) is null or col_length(quotename(@schema) + N'.' + quotename(@table), @vers_parent) is null))
       or (@second_parent is not null and (@objet_second is null or col_length(object_schema_name(@objet_second)
            + N'.' + @second_parent, @cle_du_second_parent) is null
            or col_length(quotename(@schema) + N'.' + quotename(@table), @vers_second_parent) is null))
        throw 51296, N'Parent inconnu, ou colonnes de jointure absentes (ADR-0228).', 1;

    declare @etablissement nvarchar(max) = (
        select case when count(*) = 1 then max(e)
                    else N'coalesce(' + string_agg(cast(e as nvarchar(max)), N', ') + N')' end
          from (values (case when col_length(quotename(@schema) + N'.' + quotename(@table), N'etablissement') is not null
                             then N'd.[etablissement]' end),
                       (case when @objet_parent is not null then N'p.[etablissement]' end),
                       (case when @objet_second is not null then N'q.[etablissement]' end)) v(e)
         where e is not null);
    declare @colonne_usager nvarchar(300) =
        telesoin_inalterabilite.colonne_de_la_ligne(@objet, @objet_parent, @objet_second, @usager);
    declare @colonne_autre_usager nvarchar(300) =
        telesoin_inalterabilite.colonne_de_la_ligne(@objet, @objet_parent, @objet_second, @autre_usager);
    declare @colonne_piece nvarchar(300) =
        telesoin_inalterabilite.colonne_de_la_ligne(@objet, @objet_parent, @objet_second, @piece);
    if (@suppression = 'fin-de-contrat' and @etablissement is null)
       or (@usager is not null and @colonne_usager is null)
       or (@autre_usager is not null and @colonne_autre_usager is null)
       or (@piece is not null and (@colonne_piece is null or @colonne_usager is null))
        throw 51297, N'Colonne inconnue : établissement, usager ou pièce introuvable sur la ligne et ses parents (ADR-0228).', 1;

    declare @admise nvarchar(max) = case when @suppression = 'jamais' then N'1 = 0' else
          N'telesoin_inalterabilite.fin_de_contrat_en_cours(' + @etablissement + N') = 1'
        + coalesce(N' or telesoin_inalterabilite.usager_en_destruction(' + @etablissement + N', ' + @colonne_usager
                   + N') = 1', N'')
        + coalesce(N' or telesoin_inalterabilite.usager_en_destruction(' + @etablissement + N', '
                   + @colonne_autre_usager + N') = 1', N'')
        + coalesce(N' or telesoin_inalterabilite.pieces_en_destruction(' + @etablissement + N', ' + @colonne_usager
                   + N', ' + @colonne_piece + N') = 1', N'') end;
    declare @jointures nvarchar(max) =
          coalesce(N' left join ' + quotename(object_schema_name(@objet_parent)) + N'.' + quotename(@parent)
                   + N' p on p.' + quotename(@cle_du_parent) + N' = d.' + quotename(@vers_parent), N'')
        + coalesce(N' left join ' + quotename(object_schema_name(@objet_second)) + N'.' + quotename(@second_parent)
                   + N' q on q.' + quotename(@cle_du_second_parent) + N' = d.' + quotename(@vers_second_parent), N'');

    declare @cible nvarchar(300) = quotename(@schema) + N'.' + quotename(@table);
    declare @nom_du_declencheur sysname = left(@table, 116) + N'_ajout_seul';
    declare @declencheur nvarchar(300) = quotename(@schema) + N'.' + quotename(@nom_du_declencheur);
    declare @instruction nvarchar(max) = N'create or alter trigger ' + @declencheur + N' on ' + @cible
        + N' after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if exists (select 1 from inserted)
       or exists (select 1 from deleted d' + @jointures + N' where not (' + @admise + N'))
    begin
        declare @refus nvarchar(2048) = (select concat(registre, N'' est en ajout seul : '',
                case when exists (select 1 from inserted) then N''UPDATE'' else N''DELETE'' end,
                N'' refusé sur '', nom_table, N''.'')
            from telesoin_inalterabilite.table_en_ajout_seul where declencheur = @@procid);
        throw 51290, @refus, 1;
    end;
end;';
    begin transaction;
    exec sys.sp_executesql @instruction;

    merge telesoin_inalterabilite.table_en_ajout_seul with (holdlock) as cible
    using (select object_id(@declencheur) as declencheur) as source on cible.declencheur = source.declencheur
    when matched then update set registre = @registre, suppression = @suppression
    when not matched then insert (declencheur, nom_schema, nom_table, registre, suppression)
        values (source.declencheur, @schema, @table, @registre, @suppression);

    exec telesoin_inalterabilite.interdire_la_troncature @schema, @table;
    commit;
end;

--changeset telesoin:304-evenement-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'evenement_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat';

--changeset telesoin:304-signalement-evenement-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'signalement_evenement_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat',
    @parent = N'evenement_securite',
    @vers_parent = N'evenement',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-inscription-evenement-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'inscription_evenement_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat',
    @parent = N'evenement_securite',
    @vers_parent = N'evenement',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-rapport-evenement-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'rapport_evenement_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat',
    @parent = N'evenement_securite',
    @vers_parent = N'evenement',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-detection-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'detection_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat';

--changeset telesoin:304-qualification-detection-securite-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des événements de sécurité est en ajout seul (PostgreSQL : registre_securite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'qualification_detection_securite',
    N'Le registre des événements de sécurité',
    'fin-de-contrat',
    @parent = N'evenement_securite',
    @vers_parent = N'evenement',
    @cle_du_parent = N'identifiant',
    @second_parent = N'detection_securite',
    @vers_second_parent = N'detection',
    @cle_du_second_parent = N'identifiant';

--changeset telesoin:304-cycle-de-vie-version-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des cycles de vie publiés est en ajout seul (PostgreSQL : cycle_de_vie_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'cycle_de_vie_version',
    N'Le registre des cycles de vie publiés',
    'fin-de-contrat';

--changeset telesoin:304-cycle-de-vie-etat-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des cycles de vie publiés est en ajout seul (PostgreSQL : cycle_de_vie_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'cycle_de_vie_etat',
    N'Le registre des cycles de vie publiés',
    'fin-de-contrat',
    @parent = N'cycle_de_vie_version',
    @vers_parent = N'version_id',
    @cle_du_parent = N'id';

--changeset telesoin:304-cycle-de-vie-transition-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des cycles de vie publiés est en ajout seul (PostgreSQL : cycle_de_vie_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'cycle_de_vie_transition',
    N'Le registre des cycles de vie publiés',
    'fin-de-contrat',
    @parent = N'cycle_de_vie_version',
    @vers_parent = N'version_id',
    @cle_du_parent = N'id';

--changeset telesoin:304-instruction-destruction-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des destructions est en ajout seul (PostgreSQL : destruction_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'instruction_destruction',
    N'Le registre des destructions',
    'jamais';

--changeset telesoin:304-journal-effacement-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des destructions est en ajout seul (PostgreSQL : destruction_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'journal_effacement',
    N'Le registre des destructions',
    'jamais';

--changeset telesoin:304-journal-effacement-table-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des destructions est en ajout seul (PostgreSQL : destruction_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'journal_effacement_table',
    N'Le registre des destructions',
    'jamais';

--changeset telesoin:304-piece-visee-par-destruction-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des destructions est en ajout seul (PostgreSQL : destruction_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'piece_visee_par_destruction',
    N'Le registre des destructions',
    'jamais';

--changeset telesoin:304-role-version-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'role_version',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-attribution-role-mouvement-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'attribution_role_mouvement',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-reglage-module-version-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'reglage_module_version',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-gabarit-de-note-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'gabarit_de_note',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-surcharge-de-libelle-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'surcharge_de_libelle',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-client-externe-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'client_externe',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-revocation-client-externe-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'revocation_client_externe',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-format-de-facture-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'format_de_facture',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-essai-de-format-de-facture-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'essai_de_format_de_facture',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-mise-en-vigueur-de-format-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'mise_en_vigueur_de_format',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-grille-tarifaire-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'grille_tarifaire',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-tarif-de-grille-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'tarif_de_grille',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-gabarit-de-plan-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'gabarit_de_plan',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-gabarit-de-plan-activation-en-ajout-seul dbms:mssql splitStatements:false
--comment La configuration versionnée est en ajout seul (PostgreSQL : configuration_versionnee_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'gabarit_de_plan_activation',
    N'La configuration versionnée',
    'fin-de-contrat';

--changeset telesoin:304-episode-suivi-transition-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'episode_suivi_transition',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'episode_suivi',
    @vers_parent = N'episode_id',
    @cle_du_parent = N'id';

--changeset telesoin:304-alerte-transition-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'alerte_transition',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'alerte',
    @vers_parent = N'alerte_id',
    @cle_du_parent = N'id';

--changeset telesoin:304-synthese-observation-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'synthese_observation',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'synthese_clinique',
    @vers_parent = N'synthese_id',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-synthese-piste-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'synthese_piste',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'synthese_clinique',
    @vers_parent = N'synthese_id',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-synthese-piste-element-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'synthese_piste_element',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'proprietaire_de_piste',
    @vers_parent = N'piste_id',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-synthese-recommandation-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique clinique est en ajout seul (PostgreSQL : historique_clinique_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'synthese_recommandation',
    N'L''historique clinique',
    'fin-de-contrat',
    @usager = N'usager_id',
    @parent = N'synthese_clinique',
    @vers_parent = N'synthese_id',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-tache-transition-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des tâches est en ajout seul (PostgreSQL : historique_des_taches_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'tache_transition',
    N'L''historique des tâches',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fiche-usager-version-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fiche_usager_version',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fiche-usager-changement-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fiche_usager_changement',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-milieu-de-vie-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'milieu_de_vie',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-heures-autorisees-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'heures_autorisees',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-administration-de-medicament-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'administration_de_medicament',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-observation-de-la-medication-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'observation_de_la_medication',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-evaluation-rsipa-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique de la fiche est en ajout seul (PostgreSQL : historique_de_la_fiche_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'evaluation_rsipa',
    N'L''historique de la fiche',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-consentement-finalite-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des consentements par finalité est en ajout seul (PostgreSQL : consentements_par_finalite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'consentement_finalite',
    N'L''historique des consentements par finalité',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-demande-evenement-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des demandes est en ajout seul (PostgreSQL : historique_des_demandes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'demande_evenement',
    N'L''historique des demandes',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-demande-orientation-commentaire-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des demandes est en ajout seul (PostgreSQL : historique_des_demandes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'demande_orientation_commentaire',
    N'L''historique des demandes',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-liste-attente-priorite-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des demandes est en ajout seul (PostgreSQL : historique_des_demandes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'liste_attente_priorite',
    N'L''historique des demandes',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-plan-intervention-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans d'intervention est en ajout seul (PostgreSQL : plans_d_intervention_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'plan_intervention',
    N'Le registre des plans d''intervention',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-plan-intervention-version-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans d'intervention est en ajout seul (PostgreSQL : plans_d_intervention_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'plan_intervention_version',
    N'Le registre des plans d''intervention',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-plan-intervention-element-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans d'intervention est en ajout seul (PostgreSQL : plans_d_intervention_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'plan_intervention_element',
    N'Le registre des plans d''intervention',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-plan-intervention-responsable-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans d'intervention est en ajout seul (PostgreSQL : plans_d_intervention_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'plan_intervention_responsable',
    N'Le registre des plans d''intervention',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-plan-intervention-inscription-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans d'intervention est en ajout seul (PostgreSQL : plans_d_intervention_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'plan_intervention_inscription',
    N'Le registre des plans d''intervention',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-questionnaire-retrait-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des retraits de versions est en ajout seul (PostgreSQL : retraits_de_versions_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'questionnaire_retrait',
    N'Le registre des retraits de versions',
    'fin-de-contrat';

--changeset telesoin:304-gabarit-de-note-retrait-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des retraits de versions est en ajout seul (PostgreSQL : retraits_de_versions_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'gabarit_de_note_retrait',
    N'Le registre des retraits de versions',
    'fin-de-contrat';

--changeset telesoin:304-horaire-type-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des horaires est en ajout seul (PostgreSQL : horaire_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'horaire_type',
    N'Le registre des horaires',
    'fin-de-contrat';

--changeset telesoin:304-horaire-type-quart-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des horaires est en ajout seul (PostgreSQL : horaire_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'horaire_type_quart',
    N'Le registre des horaires',
    'fin-de-contrat';

--changeset telesoin:304-horaire-type-pause-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des horaires est en ajout seul (PostgreSQL : horaire_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'horaire_type_pause',
    N'Le registre des horaires',
    'fin-de-contrat';

--changeset telesoin:304-horaire-type-secteur-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des horaires est en ajout seul (PostgreSQL : horaire_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'horaire_type_secteur',
    N'Le registre des horaires',
    'fin-de-contrat';

--changeset telesoin:304-horaire-exception-plage-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des horaires est en ajout seul (PostgreSQL : horaire_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'horaire_exception_plage',
    N'Le registre des horaires',
    'fin-de-contrat';

--changeset telesoin:304-regle-de-conservation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'regle_de_conservation',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-gel-de-conservation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'gel_de_conservation',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-levee-de-gel-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'levee_de_gel',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-proposition-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'proposition_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-element-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'element_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-decision-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-rapport-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'rapport_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-resultat-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'resultat_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-ancre-du-journal-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'ancre_du_journal',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-element-efface-d-epuration-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la conservation est en ajout seul (PostgreSQL : conservation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'element_efface_d_epuration',
    N'Le registre de la conservation',
    'fin-de-contrat';

--changeset telesoin:304-acces-de-soutien-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de l'accès de soutien est en ajout seul (PostgreSQL : soutien_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'acces_de_soutien',
    N'Le registre de l''accès de soutien',
    'fin-de-contrat';

--changeset telesoin:304-acces-de-soutien-portee-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de l'accès de soutien est en ajout seul (PostgreSQL : soutien_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'acces_de_soutien_portee',
    N'Le registre de l''accès de soutien',
    'fin-de-contrat';

--changeset telesoin:304-decision-sur-acces-de-soutien-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de l'accès de soutien est en ajout seul (PostgreSQL : soutien_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_sur_acces_de_soutien',
    N'Le registre de l''accès de soutien',
    'fin-de-contrat';

--changeset telesoin:304-acte-sous-acces-de-soutien-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de l'accès de soutien est en ajout seul (PostgreSQL : soutien_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'acte_sous_acces_de_soutien',
    N'Le registre de l''accès de soutien',
    'fin-de-contrat';

--changeset telesoin:304-regle-de-consignation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des règles de consignation est en ajout seul (PostgreSQL : consignation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'regle_de_consignation',
    N'Le registre des règles de consignation',
    'fin-de-contrat';

--changeset telesoin:304-regle-de-consignation-champ-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des règles de consignation est en ajout seul (PostgreSQL : consignation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'regle_de_consignation_champ',
    N'Le registre des règles de consignation',
    'fin-de-contrat';

--changeset telesoin:304-champ-d-exercice-mouvement-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des règles de consignation est en ajout seul (PostgreSQL : consignation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'champ_d_exercice_mouvement',
    N'Le registre des règles de consignation',
    'fin-de-contrat';

--changeset telesoin:304-note-intervention-addenda-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des addenda et corrections de fiches est en ajout seul (PostgreSQL : complements_cliniques_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'note_intervention_addenda',
    N'Le registre des addenda et corrections de fiches',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fiche-correction-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des addenda et corrections de fiches est en ajout seul (PostgreSQL : complements_cliniques_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fiche_correction',
    N'Le registre des addenda et corrections de fiches',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-intervention-planifiee-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la planification est en ajout seul (PostgreSQL : planification_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'intervention_planifiee',
    N'Le registre de la planification',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-intervention-competence-requise-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la planification est en ajout seul (PostgreSQL : planification_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'intervention_competence_requise',
    N'Le registre de la planification',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-participant-occurrence-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la planification est en ajout seul (PostgreSQL : planification_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'participant_occurrence',
    N'Le registre de la planification',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-avertissement-accepte-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la planification est en ajout seul (PostgreSQL : planification_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'avertissement_accepte',
    N'Le registre de la planification',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-regle-de-signature-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'regle_de_signature',
    N'Le registre des signatures',
    'fin-de-contrat';

--changeset telesoin:304-document-signe-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'document_signe',
    N'Le registre des signatures',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-acte-de-signature-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'acte_de_signature',
    N'Le registre des signatures',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-sceau-de-signature-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'sceau_de_signature',
    N'Le registre des signatures',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-preuve-de-signature-personnelle-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'preuve_de_signature_personnelle',
    N'Le registre des signatures',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-etape-de-regle-de-signature-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'etape_de_regle_de_signature',
    N'Le registre des signatures',
    'fin-de-contrat';

--changeset telesoin:304-etape-de-document-signe-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des signatures est en ajout seul (PostgreSQL : signatures_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'etape_de_document_signe',
    N'Le registre des signatures',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-service-rendu-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des services rendus est en ajout seul (PostgreSQL : services_rendus_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'service_rendu',
    N'Le registre des services rendus',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-service-rendu-version-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des services rendus est en ajout seul (PostgreSQL : services_rendus_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'service_rendu_version',
    N'Le registre des services rendus',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-service-rendu-tache-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des services rendus est en ajout seul (PostgreSQL : services_rendus_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'service_rendu_tache',
    N'Le registre des services rendus',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-decision-correction-service-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des services rendus est en ajout seul (PostgreSQL : services_rendus_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_correction_service',
    N'Le registre des services rendus',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-preuve-de-confirmation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des services rendus est en ajout seul (PostgreSQL : services_rendus_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'preuve_de_confirmation',
    N'Le registre des services rendus',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-suspension-de-services-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'suspension_de_services',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-reprise-de-services-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'reprise_de_services',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-occurrence-suspendue-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'occurrence_suspendue',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-retrait-participant-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'retrait_participant',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-transfert-de-charge-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'transfert_de_charge',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-element-transfere-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la continuité des services est en ajout seul (PostgreSQL : continuite_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'element_transfere',
    N'Le registre de la continuité des services',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-attribution-de-cas-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des attributions de cas est en ajout seul (PostgreSQL : charges_de_cas_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'attribution_de_cas',
    N'Le registre des attributions de cas',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fin-attribution-de-cas-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des attributions de cas est en ajout seul (PostgreSQL : charges_de_cas_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fin_attribution_de_cas',
    N'Le registre des attributions de cas',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-partenaire-version-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire_version',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-partenaire-version-territoire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire_version_territoire',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-partenaire-version-service-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire_version_service',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-partenaire-version-responsable-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire_version_responsable',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-entente-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'entente_partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-entente-partenaire-service-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'entente_partenaire_service',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-mandat-message-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'mandat_message',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-service-declare-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'service_declare_partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-decision-service-declare-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_service_declare',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-piece-deposee-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'piece_deposee_partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-decision-piece-deposee-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_piece_deposee',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-service-declare-rattache-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'service_declare_rattache',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-regles-type-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'regles_type_partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat';

--changeset telesoin:304-partenaire-au-plan-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partenaire_au_plan',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-retrait-partenaire-au-plan-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'retrait_partenaire_au_plan',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-acces-partenaire-au-plan-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'acces_partenaire_au_plan',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-retrait-acces-partenaire-au-plan-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'retrait_acces_partenaire_au_plan',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-consultation-plan-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le répertoire des partenaires est en ajout seul (PostgreSQL : partenaires_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'consultation_plan_partenaire',
    N'Le répertoire des partenaires',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-operation-de-terrain-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal des saisies de terrain est en ajout seul (PostgreSQL : operations_de_terrain_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'operation_de_terrain',
    N'Le journal des saisies de terrain',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-reconciliation-de-terrain-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal des saisies de terrain est en ajout seul (PostgreSQL : operations_de_terrain_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'reconciliation_de_terrain',
    N'Le journal des saisies de terrain',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-signature-de-note-hors-ligne-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal des saisies de terrain est en ajout seul (PostgreSQL : operations_de_terrain_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'signature_de_note_hors_ligne',
    N'Le journal des saisies de terrain',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-type-de-plan-ciblage-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des ciblages des types de plan est en ajout seul (PostgreSQL : ciblages_des_types_de_plan_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'type_de_plan_ciblage',
    N'Le registre des ciblages des types de plan',
    'fin-de-contrat';

--changeset telesoin:304-type-de-plan-ciblage-code-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des ciblages des types de plan est en ajout seul (PostgreSQL : ciblages_des_types_de_plan_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'type_de_plan_ciblage_code',
    N'Le registre des ciblages des types de plan',
    'fin-de-contrat';

--changeset telesoin:304-invitation-au-portail-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des invitations au portail partenaire est en ajout seul (PostgreSQL : invitations_au_portail_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'invitation_au_portail',
    N'Le registre des invitations au portail partenaire',
    'fin-de-contrat';

--changeset telesoin:304-invitation-au-portail-avis-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des invitations au portail partenaire est en ajout seul (PostgreSQL : invitations_au_portail_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'invitation_au_portail_avis',
    N'Le registre des invitations au portail partenaire',
    'fin-de-contrat';

--changeset telesoin:304-piece-jointe-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des pièces jointes est en ajout seul (PostgreSQL : pieces_jointes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'piece_jointe',
    N'Le registre des pièces jointes',
    'fin-de-contrat',
    @usager = N'usager_id',
    @piece = N'identifiant';

--changeset telesoin:304-piece-jointe-retrait-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des pièces jointes est en ajout seul (PostgreSQL : pieces_jointes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'piece_jointe_retrait',
    N'Le registre des pièces jointes',
    'fin-de-contrat',
    @usager = N'usager_id',
    @piece = N'piece_id';

--changeset telesoin:304-version-de-plan-de-routes-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'version_de_plan_de_routes',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-etape-de-route-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'etape_de_route',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-retour-de-route-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'retour_de_route',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-intervention-non-affectee-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'intervention_non_affectee',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-verrou-de-route-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'verrou_de_route',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-avis-d-affectation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'avis_d_affectation',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-prise-de-connaissance-d-avis-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'prise_de_connaissance_d_avis',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-justification-d-ecart-de-route-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'justification_d_ecart_de_route',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-lien-appel-occurrence-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'lien_appel_occurrence',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-lien-consultation-occurrence-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'lien_consultation_occurrence',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-disponibilite-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'disponibilite_partenaire',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-trace-reconstituee-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'trace_reconstituee',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-reprise-des-traces-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des plans de routes est en ajout seul (PostgreSQL : routes_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'reprise_des_traces',
    N'Le registre des plans de routes',
    'fin-de-contrat';

--changeset telesoin:304-message-d-interface-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'message_d_interface',
    N'Le journal d''interface',
    'fin-de-contrat';

--changeset telesoin:304-traitement-de-message-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'traitement_de_message',
    N'Le journal d''interface',
    'fin-de-contrat';

--changeset telesoin:304-changement-de-situation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'changement_de_situation',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-decision-sur-changement-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_sur_changement',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fait-de-lot-iclsc-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fait_de_lot_iclsc',
    N'Le journal d''interface',
    'fin-de-contrat';

--changeset telesoin:304-note-versee-au-dci-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'note_versee_au_dci',
    N'Le journal d''interface',
    'fin-de-contrat';

--changeset telesoin:304-annulation-de-changement-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'annulation_de_changement',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-prise-en-acte-d-annulation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'prise_en_acte_d_annulation',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-fait-recu-d-iclsc-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fait_recu_d_iclsc',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-decision-sur-fait-iclsc-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal d'interface est en ajout seul (PostgreSQL : interfaces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_sur_fait_iclsc',
    N'Le journal d''interface',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-doublon-d-usagers-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des doublons d'usagers est en ajout seul (PostgreSQL : doublons_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'doublon_d_usagers',
    N'Le registre des doublons d''usagers',
    'fin-de-contrat',
    @usager = N'conserve_id',
    @autre_usager = N'verse_id';

--changeset telesoin:304-decision-sur-doublon-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des doublons d'usagers est en ajout seul (PostgreSQL : doublons_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_sur_doublon',
    N'Le registre des doublons d''usagers',
    'fin-de-contrat',
    @usager = N'conserve_id',
    @autre_usager = N'verse_id';

--changeset telesoin:304-tarif-d-entente-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la facturation des prestataires est en ajout seul (PostgreSQL : facturation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'tarif_d_entente',
    N'Le registre de la facturation des prestataires',
    'fin-de-contrat';

--changeset telesoin:304-facture-de-prestataire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la facturation des prestataires est en ajout seul (PostgreSQL : facturation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'facture_de_prestataire',
    N'Le registre de la facturation des prestataires',
    'fin-de-contrat';

--changeset telesoin:304-ligne-de-facture-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la facturation des prestataires est en ajout seul (PostgreSQL : facturation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'ligne_de_facture',
    N'Le registre de la facturation des prestataires',
    'fin-de-contrat';

--changeset telesoin:304-decision-sur-facture-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre de la facturation des prestataires est en ajout seul (PostgreSQL : facturation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'decision_sur_facture',
    N'Le registre de la facturation des prestataires',
    'fin-de-contrat';

--changeset telesoin:304-historique-rattachement-usager-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des rattachements est en ajout seul (PostgreSQL : historique_rattachement_usager_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'historique_rattachement_usager',
    N'L''historique des rattachements',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-historique-port-d-attache-en-ajout-seul dbms:mssql splitStatements:false
--comment L'historique des ports d'attache est en ajout seul (PostgreSQL : historique_port_d_attache_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'historique_port_d_attache',
    N'L''historique des ports d''attache',
    'fin-de-contrat';

--changeset telesoin:304-partage-piece-partenaire-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des partages de pièces est en ajout seul (PostgreSQL : partages_de_pieces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'partage_piece_partenaire',
    N'Le registre des partages de pièces',
    'fin-de-contrat',
    @usager = N'usager_id',
    @piece = N'piece_id';

--changeset telesoin:304-retrait-partage-piece-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des partages de pièces est en ajout seul (PostgreSQL : partages_de_pieces_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'retrait_partage_piece',
    N'Le registre des partages de pièces',
    'fin-de-contrat',
    @usager = N'usager_id',
    @piece = N'piece_id',
    @parent = N'partage_piece_partenaire',
    @vers_parent = N'partage_id',
    @cle_du_parent = N'identifiant';

--changeset telesoin:304-element-archive-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des dossiers archivés est en ajout seul (PostgreSQL : archives_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'element_archive',
    N'Le registre des dossiers archivés',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-livraison-de-notification-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal des livraisons est en ajout seul (PostgreSQL : livraisons_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'livraison_de_notification',
    N'Le journal des livraisons',
    'fin-de-contrat';

--changeset telesoin:304-sel-de-pseudonymisation-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des sels de pseudonymisation est en ajout seul (PostgreSQL : sels_de_pseudonymisation_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'sel_de_pseudonymisation',
    N'Le registre des sels de pseudonymisation',
    'fin-de-contrat';

--changeset telesoin:304-billet-de-soutien-en-ajout-seul dbms:mssql splitStatements:false
--comment La billetterie du soutien est en ajout seul (PostgreSQL : billetterie_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'billet_de_soutien',
    N'La billetterie du soutien',
    'fin-de-contrat';

--changeset telesoin:304-evenement-de-billet-en-ajout-seul dbms:mssql splitStatements:false
--comment La billetterie du soutien est en ajout seul (PostgreSQL : billetterie_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'evenement_de_billet',
    N'La billetterie du soutien',
    'fin-de-contrat';

--changeset telesoin:304-evenement-de-signature-recu-en-ajout-seul dbms:mssql splitStatements:false
--comment Le journal des événements de signature est en ajout seul (PostgreSQL : evenements_de_signature_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'evenement_de_signature_recu',
    N'Le journal des événements de signature',
    'fin-de-contrat';

--changeset telesoin:304-cible-indicateur-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des cibles d'indicateurs est en ajout seul (PostgreSQL : cible_indicateur_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'cible_indicateur',
    N'Le registre des cibles d''indicateurs',
    'fin-de-contrat';

--changeset telesoin:304-format-import-rsipa-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des formats d'import du RSIPA est en ajout seul (PostgreSQL : format_import_rsipa_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'format_import_rsipa',
    N'Le registre des formats d''import du RSIPA',
    'fin-de-contrat';

--changeset telesoin:304-fil-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fil_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-participation-a-un-fil-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'participation_a_un_fil',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-fin-de-participation-a-un-fil-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'fin_de_participation_a_un_fil',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-archivage-de-fil-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'archivage_de_fil_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-message-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'message_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-version-de-message-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'version_de_message_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-suppression-de-message-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'suppression_de_message_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-piece-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'piece_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-accuse-de-message-d-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'accuse_de_message_d_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-reaction-a-un-echange-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des échanges entre intervenants est en ajout seul (PostgreSQL : echanges_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'reaction_a_un_echange',
    N'Le registre des échanges entre intervenants',
    'fin-de-contrat';

--changeset telesoin:304-deplacement-occurrence-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des déplacements d'occurrences est en ajout seul (PostgreSQL : deplacement_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'deplacement_occurrence',
    N'Le registre des déplacements d''occurrences',
    'fin-de-contrat',
    @usager = N'usager_id';

--changeset telesoin:304-conflit-accepte-au-deplacement-en-ajout-seul dbms:mssql splitStatements:false
--comment Le registre des déplacements d'occurrences est en ajout seul (PostgreSQL : deplacement_en_ajout_seul()).
exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo',
    N'conflit_accepte_au_deplacement',
    N'Le registre des déplacements d''occurrences',
    'fin-de-contrat',
    @usager = N'usager_id';
