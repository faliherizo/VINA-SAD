--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 305 — Gardes à condition et historisation des rattachements sur SQL Server (FONC-S02, FONC-S07; ADR-0013, ADR-0227,
--       ADR-0228; US-609-g)
--
-- Les fonctions plpgsql qui n'interdisent pas toute modification, écrites table par table comme sur PostgreSQL :
--   * « se clôt une seule fois » (annulation d'une absence ou d'une exception d'horaire, retrait d'une consigne de
--     sécurité, retrait d'un compte partenaire, fin d'un mandat, prise en charge d'un signalement) : une seule mise à
--     jour, qui renseigne la clôture sans toucher au reste de la ligne. PostgreSQL compare la ligne entière moins les
--     colonnes de clôture (to_jsonb(new) - clôture = to_jsonb(old) - clôture); la procédure mettre_en_cloture_unique
--     fait de même, colonnes prises au catalogue quand le déclencheur est posé;
--   * « figé une fois clos » (brouillon de note, saisie de formulaire), « répondue une fois » (orientation), « annulée
--     une fois » (fenêtre de travaux), « figée une fois publiée » (note de version et ses éléments) : déclencheurs écrits
--     ici, colonnes nommées comme dans la fonction PostgreSQL;
--   * le journal d'utilisation : suppression admise pour une destruction de fin de contrat, ou pour l'épuration
--     approuvée annoncée dans la même transaction que son ancre (current_transaction_id(), txid_current() sur
--     PostgreSQL);
--   * le registre des tentatives sur compte inconnu : suppression admise passé treize mois;
--   * l'historisation des rattachements (usager → territoire, intervenant → point de service), déclencheurs after
--     insert, update, delete qui écrivent l'historique en ajout seul.
-- Une erreur de garde porte le numéro 51290, comme celles de mettre_en_ajout_seul.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:305-mettre-en-cloture-unique dbms:mssql splitStatements:false
--comment ADR-0228 : une ligne se clôt une seule fois — une mise à jour qui renseigne le témoin de clôture, sans rien changer d'autre; suppression pour une destruction en cours.
create procedure telesoin_inalterabilite.mettre_en_cloture_unique
    @schema sysname, @table sysname, @registre nvarchar(200), @temoin sysname, @cloture nvarchar(400),
    @usager sysname = null
as
begin
    set nocount, xact_abort on;
    declare @objet int = (select t.object_id from sys.tables t
                           where t.name = @table and schema_name(t.schema_id) = @schema and t.is_ms_shipped = 0);
    if @objet is null
        throw 51294, N'Table inconnue : rien à clore (ADR-0228).', 1;
    if @registre is null or len(@registre) = 0
        throw 51293, N'Libellé du registre obligatoire : il nomme le refus (ADR-0228).', 1;
    declare @colonnes_de_cloture table (nom sysname collate catalog_default primary key);
    insert into @colonnes_de_cloture select distinct trim(value) from string_split(@cloture, N',');
    if exists (select 1 from @colonnes_de_cloture k where col_length(quotename(@schema) + N'.' + quotename(@table), k.nom) is null)
       or not exists (select 1 from @colonnes_de_cloture where nom = @temoin)
       or col_length(quotename(@schema) + N'.' + quotename(@table), N'etablissement') is null
       or (@usager is not null and col_length(quotename(@schema) + N'.' + quotename(@table), @usager) is null)
        throw 51297, N'Colonne inconnue : témoin, clôture, établissement ou usager absent de la table (ADR-0228).', 1;
    declare @cle nvarchar(max) = (
        select string_agg(cast(N'i.' + quotename(c.name) + N' = d.' + quotename(c.name) as nvarchar(max)), N' and ')
          from sys.indexes x
          join sys.index_columns ic on ic.object_id = x.object_id and ic.index_id = x.index_id
          join sys.columns c on c.object_id = ic.object_id and c.column_id = ic.column_id
         where x.object_id = @objet and x.is_primary_key = 1);
    if @cle is null
        throw 51295, N'Table sans clé primaire : la mise à jour se compare ligne à ligne (ADR-0228).', 1;
    declare @inchangees_i nvarchar(max), @inchangees_d nvarchar(max);
    select @inchangees_i = string_agg(cast(N'i.' + quotename(c.name) as nvarchar(max)), N', ') within group (order by c.column_id),
           @inchangees_d = string_agg(cast(N'd.' + quotename(c.name) as nvarchar(max)), N', ') within group (order by c.column_id)
      from sys.columns c
     where c.object_id = @objet and c.name not in (select nom from @colonnes_de_cloture);
    declare @admise nvarchar(max) = N'telesoin_inalterabilite.fin_de_contrat_en_cours(d.[etablissement]) = 1'
        + coalesce(N' or telesoin_inalterabilite.usager_en_destruction(d.[etablissement], d.' + quotename(@usager)
                   + N') = 1', N'');
    declare @cible nvarchar(300) = quotename(@schema) + N'.' + quotename(@table);
    declare @declencheur nvarchar(300) = quotename(@schema) + N'.' + quotename(left(@table, 112) + N'_cloture_unique');
    declare @instruction nvarchar(max) = N'create or alter trigger ' + @declencheur + N' on ' + @cible
        + N' after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if (not exists (select 1 from inserted) and exists (select 1 from deleted d where not (' + @admise + N')))
       or (exists (select 1 from inserted)
           and (exists (select 1 from deleted d where not exists (select 1 from inserted i where ' + @cle + N'))
                or exists (select 1 from inserted i join deleted d on ' + @cle + N'
                            where d.' + quotename(@temoin) + N' is not null or i.' + quotename(@temoin) + N' is null
                               or exists (select ' + @inchangees_i + N' except select ' + @inchangees_d + N'))))
    begin
        declare @refus nvarchar(2048) = (select concat(registre, N'' se clôt une seule fois, sans être réécrit ni supprimé : '',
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
    when matched then update set registre = @registre, suppression = 'fin-de-contrat'
    when not matched then insert (declencheur, nom_schema, nom_table, registre, suppression)
        values (source.declencheur, @schema, @table, @registre, 'fin-de-contrat');
    exec telesoin_inalterabilite.interdire_la_troncature @schema, @table;
    commit;
end;

--changeset telesoin:305-absence-intervenant-annulation-unique dbms:mssql splitStatements:false
--comment Une absence reçoit une seule annulation (PostgreSQL : annulation_inscrite_une_fois()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'absence_intervenant', N'Une absence',
    N'annulee_a', N'annulee_par, annulee_a, motif_annulation';

--changeset telesoin:305-horaire-exception-annulation-unique dbms:mssql splitStatements:false
--comment Une exception d'horaire reçoit une seule annulation (PostgreSQL : annulation_inscrite_une_fois()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'horaire_exception', N'Une exception d''horaire',
    N'annulee_a', N'annulee_par, annulee_a, motif_annulation';

--changeset telesoin:305-consigne-securite-retrait-seul dbms:mssql splitStatements:false
--comment Une consigne de sécurité se retire une fois (PostgreSQL : consigne_retiree_sans_reecriture()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'consigne_securite', N'Une consigne de sécurité',
    N'retiree_a', N'retiree_par, retiree_a, motif_retrait', @usager = N'usager_id';

--changeset telesoin:305-partenaire-compte-clos-une-fois dbms:mssql splitStatements:false
--comment Un rattachement de compte partenaire se retire une fois (PostgreSQL : partenaires_clos_une_fois()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'partenaire_compte',
    N'Un rattachement de compte partenaire', N'retire_par', N'retire_par, retire_le, motif_retrait';

--changeset telesoin:305-mandat-partenaire-clos-une-fois dbms:mssql splitStatements:false
--comment Un mandat de partenaire se termine une fois (PostgreSQL : partenaires_clos_une_fois()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'mandat_partenaire', N'Un mandat de partenaire',
    N'termine_par', N'termine_par, termine_le, motif_fin', @usager = N'usager_id';

--changeset telesoin:305-mandat-signalement-clos-une-fois dbms:mssql splitStatements:false
--comment Un signalement de mandat est pris en charge une fois (PostgreSQL : partenaires_clos_une_fois()).
exec telesoin_inalterabilite.mettre_en_cloture_unique N'dbo', N'mandat_signalement', N'Un signalement de mandat',
    N'pris_en_charge_par', N'pris_en_charge_par, pris_en_charge_le, suite', @usager = N'usager_id';

--changeset telesoin:305-note-brouillon-clos-fige dbms:mssql splitStatements:false
--comment Un brouillon de note ne se supprime pas, et ne se modifie plus une fois clos (PostgreSQL : brouillon_de_note_clos_fige()).
create trigger dbo.note_brouillon_clos_fige on dbo.note_brouillon after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if (not exists (select 1 from inserted)
        and exists (select 1 from deleted d
                     where telesoin_inalterabilite.fin_de_contrat_en_cours(d.etablissement) = 0
                       and telesoin_inalterabilite.usager_en_destruction(d.etablissement, d.usager_id) = 0))
       or (exists (select 1 from inserted)
           and (exists (select 1 from deleted d where not exists (select 1 from inserted i where i.identifiant = d.identifiant))
                or exists (select 1 from inserted i join deleted d on i.identifiant = d.identifiant
                            where d.statut <> 'EN_COURS'
                               or exists (select i.identifiant, i.etablissement, i.usager_id, i.auteur, i.gabarit,
                                                 i.gabarit_version, i.ouvert_a
                                          except
                                          select d.identifiant, d.etablissement, d.usager_id, d.auteur, d.gabarit,
                                                 d.gabarit_version, d.ouvert_a))))
        throw 51290, N'Un brouillon de note ne se supprime pas, et ne se modifie plus une fois clos.', 1;
end;

--changeset telesoin:305-note-brouillon-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur note_brouillon, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'note_brouillon';

--changeset telesoin:305-formulaire-saisie-close-figee dbms:mssql splitStatements:false
--comment Une saisie de formulaire ne se supprime pas, et ne se modifie plus une fois close (PostgreSQL : saisie_close_sans_reecriture()).
create trigger dbo.formulaire_saisie_close_figee on dbo.formulaire_saisie after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if (not exists (select 1 from inserted)
        and exists (select 1 from deleted d
                     where telesoin_inalterabilite.fin_de_contrat_en_cours(d.etablissement) = 0
                       and telesoin_inalterabilite.usager_en_destruction(d.etablissement, d.usager_id) = 0))
       or (exists (select 1 from inserted)
           and (exists (select 1 from deleted d where not exists (select 1 from inserted i where i.identifiant = d.identifiant))
                or exists (select 1 from inserted i join deleted d on i.identifiant = d.identifiant
                            where d.statut <> 'EN_COURS'
                               or exists (select i.identifiant, i.etablissement, i.usager_id, i.code_formulaire,
                                                 i.numero_version, i.auteur, i.contexte_intervention, i.ouverte_a
                                          except
                                          select d.identifiant, d.etablissement, d.usager_id, d.code_formulaire,
                                                 d.numero_version, d.auteur, d.contexte_intervention, d.ouverte_a))))
        throw 51290, N'Une saisie de formulaire ne se supprime pas, et ne se modifie plus une fois close.', 1;
end;

--changeset telesoin:305-formulaire-saisie-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur formulaire_saisie, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'formulaire_saisie';

--changeset telesoin:305-demande-orientation-reponse-unique dbms:mssql splitStatements:false
--comment Une orientation reçoit une seule réponse, sans être réécrite ni supprimée (PostgreSQL : orientation_repondue_une_fois()).
create trigger dbo.demande_orientation_reponse_unique on dbo.demande_orientation after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if (not exists (select 1 from inserted)
        and exists (select 1 from deleted d
                     where telesoin_inalterabilite.fin_de_contrat_en_cours(d.etablissement) = 0
                       and telesoin_inalterabilite.usager_en_destruction(d.etablissement, d.usager_id) = 0))
       or (exists (select 1 from inserted)
           and (exists (select 1 from deleted d where not exists (select 1 from inserted i where i.identifiant = d.identifiant))
                or exists (select 1 from inserted i join deleted d on i.identifiant = d.identifiant
                            where d.statut <> 'PROPOSEE' or i.statut = 'PROPOSEE'
                               or exists (select i.identifiant, i.demande_id, i.etablissement, i.usager_id,
                                                 i.equipe_emettrice, i.destinataire_type, i.destinataire_equipe,
                                                 i.destinataire_partenaire, i.motif, i.proposee_par, i.proposee_a
                                          except
                                          select d.identifiant, d.demande_id, d.etablissement, d.usager_id,
                                                 d.equipe_emettrice, d.destinataire_type, d.destinataire_equipe,
                                                 d.destinataire_partenaire, d.motif, d.proposee_par, d.proposee_a))))
        throw 51290, N'Une orientation reçoit une seule réponse, sans être réécrite ni supprimée.', 1;
end;

--changeset telesoin:305-demande-orientation-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur demande_orientation, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'demande_orientation';

--changeset telesoin:305-fenetre-de-travaux-figee dbms:mssql splitStatements:false
--comment Une fenêtre de travaux ne change que par son annulation, une seule fois, et ne se retire pas (PostgreSQL : fenetre_de_travaux_figee()).
create trigger dbo.fenetre_de_travaux_figee on dbo.fenetre_de_travaux after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if not exists (select 1 from inserted)
        throw 51290, N'Une fenêtre de travaux ne se retire pas : DELETE refusé.', 1;
    if exists (select 1 from deleted d where not exists (select 1 from inserted i where i.identifiant = d.identifiant))
       or exists (select 1 from inserted i join deleted d on i.identifiant = d.identifiant
                   where d.annulee_a is not null
                      or exists (select i.identifiant, i.environnement, i.debut, i.fin, i.toute_la_plateforme,
                                        i.motif, i.motif_en, i.urgente, i.exclue_du_calcul, i.annoncee_par,
                                        i.annoncee_a
                                 except
                                 select d.identifiant, d.environnement, d.debut, d.fin, d.toute_la_plateforme,
                                        d.motif, d.motif_en, d.urgente, d.exclue_du_calcul, d.annoncee_par,
                                        d.annoncee_a))
        throw 51290, N'Une fenêtre de travaux ne change que par son annulation, une seule fois.', 1;
end;

--changeset telesoin:305-fenetre-de-travaux-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur fenetre_de_travaux, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'fenetre_de_travaux';

--changeset telesoin:305-note-de-version-figee dbms:mssql splitStatements:false
--comment Une note de version publiée ne se modifie ni ne se supprime (PostgreSQL : note_de_version_figee()).
create trigger dbo.note_de_version_figee on dbo.note_de_version after update, delete as
begin
    set nocount on;
    if exists (select 1 from deleted where etat = 'PUBLIEE')
        throw 51290, N'Une note de version publiée ne se modifie ni ne se supprime.', 1;
end;

--changeset telesoin:305-note-de-version-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur note_de_version, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'note_de_version';

--changeset telesoin:305-note-de-version-element-figee dbms:mssql splitStatements:false
--comment Les éléments d'une note de version publiée sont figés (PostgreSQL : note_de_version_figee()).
create trigger dbo.note_de_version_element_figee on dbo.note_de_version_element after insert, update, delete as
begin
    set nocount on;
    if exists (select 1 from deleted d join dbo.note_de_version n on n.identifiant = d.note where n.etat = 'PUBLIEE')
       or exists (select 1 from inserted i join dbo.note_de_version n on n.identifiant = i.note where n.etat = 'PUBLIEE')
        throw 51290, N'Les éléments d''une note de version publiée sont figés.', 1;
end;

--changeset telesoin:305-note-de-version-element-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur note_de_version_element, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'note_de_version_element';

--changeset telesoin:305-epuration-du-journal-en-cours dbms:mssql splitStatements:false
--comment Devis 16.19 (ADR-0227) : vrai si l'épuration approuvée, annoncée dans cette transaction par son ancre, couvre cette entrée du journal.
create function telesoin_inalterabilite.epuration_du_journal_en_cours(@etablissement varchar(32), @rang bigint,
                                                                      @survenu datetime2(6))
returns bit
as
begin
    declare @annoncee nvarchar(64) = cast(session_context(N'telesoin.epuration_du_journal_en_cours') as nvarchar(64));
    if @etablissement is null or @survenu is null or @annoncee is null or len(@annoncee) <> 36
       or patindex(N'%[^-0123456789abcdef]%', @annoncee collate Latin1_General_100_BIN2) > 0
        return 0;
    if exists (select 1 from dbo.ancre_du_journal a
                 join dbo.decision_d_epuration d on d.proposition = a.epuration and d.approuvee = 1
                where a.identifiant = try_cast(@annoncee as uniqueidentifier)
                  and a.etablissement = @etablissement
                  and a.transaction_de_pose = current_transaction_id()
                  and @survenu < a.jusqu_au
                  and (@rang is null or @rang <= a.rang)
                  and not exists (select 1 from dbo.rapport_d_epuration r where r.proposition = a.epuration))
        return 1;
    return 0;
end;

--changeset telesoin:305-journal-sans-modification dbms:mssql splitStatements:false
--comment Le journal d'utilisation est en ajout seul : suppression pour la fin de contrat ou l'épuration approuvée (PostgreSQL : journal_en_ajout_seul()).
create trigger dbo.journal_sans_modification on dbo.journal_utilisation after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if exists (select 1 from inserted)
        throw 51290, N'Le journal d''utilisation est en ajout seul : UPDATE refusé.', 1;
    if exists (select 1 from deleted d
                where telesoin_inalterabilite.fin_de_contrat_en_cours(d.etablissement) = 0
                  and telesoin_inalterabilite.epuration_du_journal_en_cours(d.etablissement, d.rang, d.survenu_a) = 0)
        throw 51290, N'Le journal d''utilisation est en ajout seul : DELETE refusé.', 1;
end;

--changeset telesoin:305-journal-utilisation-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur journal_utilisation, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'journal_utilisation';

--changeset telesoin:305-tentatives-sur-compte-inconnu dbms:mssql splitStatements:false
--comment Le registre des tentatives sur compte inconnu est en ajout seul; ses lignes de plus de treize mois se suppriment (PostgreSQL : tentatives_en_ajout_seul()).
create trigger dbo.tentative_sur_compte_inconnu_ajout_seul on dbo.tentative_sur_compte_inconnu after update, delete as
begin
    set nocount on;
    if not exists (select 1 from deleted) return;
    if exists (select 1 from inserted)
       or exists (select 1 from deleted d where d.survenue_a >= dateadd(month, -13, sysutcdatetime()))
        throw 51290, N'Le registre des tentatives sur compte inconnu est en ajout seul.', 1;
end;

--changeset telesoin:305-tentative-sur-compte-inconnu-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur tentative_sur_compte_inconnu, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'tentative_sur_compte_inconnu';

--changeset telesoin:305-cle-des-tentatives-immuable dbms:mssql splitStatements:false
--comment La clé des empreintes des tentatives est immuable (PostgreSQL : tentatives_en_ajout_seul(), sans colonne survenue_a, qui refuse tout).
create trigger dbo.cle_des_tentatives_immuable on dbo.cle_des_tentatives after update, delete as
begin
    set nocount on;
    if exists (select 1 from deleted)
        throw 51290, N'Le registre des tentatives sur compte inconnu est en ajout seul.', 1;
end;

--changeset telesoin:305-cle-des-tentatives-sans-troncature dbms:mssql splitStatements:false
--comment TRUNCATE refusé sur cle_des_tentatives, propriétaire compris (ADR-0227).
exec telesoin_inalterabilite.interdire_la_troncature N'dbo', N'cle_des_tentatives';

--changeset telesoin:305-rattachement-usager-historise dbms:mssql splitStatements:false
--comment Chaque changement du territoire de rattachement d'un usager est historisé (PostgreSQL : historiser_rattachement_usager()).
create trigger dbo.rattachement_usager_historise on dbo.rattachement_usager after insert, update, delete as
begin
    set nocount on;
    declare @operation nvarchar(8) = case
        when exists (select 1 from inserted) and exists (select 1 from deleted) then N'UPDATE'
        when exists (select 1 from inserted) then N'INSERT' else N'DELETE' end;
    insert into dbo.historique_rattachement_usager (etablissement, usager_id, operation, territoire_avant,
                                                    territoire_apres, le)
    select coalesce(i.etablissement, d.etablissement), coalesce(i.usager_id, d.usager_id), @operation,
           d.code_territoire, i.code_territoire, sysutcdatetime()
      from inserted i full join deleted d on d.usager_id = i.usager_id
     where telesoin_inalterabilite.fin_de_contrat_en_cours(coalesce(i.etablissement, d.etablissement)) = 0
       and telesoin_inalterabilite.usager_en_destruction(coalesce(i.etablissement, d.etablissement),
                                                         coalesce(i.usager_id, d.usager_id)) = 0
       and not (@operation = N'UPDATE' and exists (select i.code_territoire intersect select d.code_territoire));
end;

--changeset telesoin:305-port-d-attache-historise dbms:mssql splitStatements:false
--comment Chaque changement du point de service d'attache d'un intervenant est historisé (PostgreSQL : historiser_port_d_attache()).
create trigger dbo.port_d_attache_historise on dbo.port_d_attache after insert, update, delete as
begin
    set nocount on;
    declare @operation nvarchar(8) = case
        when exists (select 1 from inserted) and exists (select 1 from deleted) then N'UPDATE'
        when exists (select 1 from inserted) then N'INSERT' else N'DELETE' end;
    insert into dbo.historique_port_d_attache (etablissement, intervenant, operation, unite_avant, unite_apres, le)
    select coalesce(i.etablissement, d.etablissement), coalesce(i.intervenant, d.intervenant), @operation,
           d.code_point_de_service, i.code_point_de_service, sysutcdatetime()
      from inserted i full join deleted d on d.etablissement = i.etablissement and d.intervenant = i.intervenant
     where telesoin_inalterabilite.fin_de_contrat_en_cours(coalesce(i.etablissement, d.etablissement)) = 0
       and not (@operation = N'UPDATE'
                and exists (select i.code_point_de_service intersect select d.code_point_de_service));
end;
