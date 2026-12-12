--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 340 — Mode de réalisation du service rendu (US-623; addenda 3, Q19; ADR-0233) : pendant exact de la 340 de
--       PostgreSQL. Une colonne facultative sur les versions (en ajout seul : rien d'existant n'est rempli après coup,
--       une version sans mode est « non précisée »), et la vue analytique des services rendus qui la dit.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:340-mode-de-realisation dbms:mssql splitStatements:false
--comment Addenda 3, Q19 (PostgreSQL : 340) : le mode de réalisation, valeur du référentiel mode-de-realisation.
alter table service_rendu_version add mode_realisation_valeur_id uniqueidentifier null;
alter table service_rendu_version add constraint service_rendu_version_mode_realisation_valeur_id_fkey
    foreign key (mode_realisation_valeur_id) references valeur_referentiel (id);
exec sys.sp_addextendedproperty N'MS_Description', N'Mode de réalisation du service rendu (valeur_referentiel.id, type mode-de-realisation; addenda 3, Q19); NULL si non précisé ou si le service n''a pas eu lieu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'mode_realisation_valeur_id';

--changeset telesoin:340-mode-de-realisation-analytique dbms:mssql splitStatements:false
--comment Critères 11.1 et 11.3 (PostgreSQL : 340) : la vue analytique des services rendus dit le mode de réalisation.
create or alter view analytique.services_rendus
as
select r.etablissement, r.equipe, r.usager, r.occurrence, r.statut, r.nature, r.service, r.debut, r.fin,
       r.duree_minutes, r.mecanisme, r.mode_de_realisation
  from (select v.etablissement,
               s.equipe_id as equipe,
               analytique.pseudonyme(v.usager_id, v.etablissement) as usager,
               s.occurrence_id as occurrence,
               analytique.libelle(v.statut_valeur_id) as statut,
               v.nature,
               analytique.libelle(v.service_valeur_id) as service,
               v.debut,
               v.fin,
               v.duree_minutes,
               v.mecanisme,
               analytique.libelle(v.mode_realisation_valeur_id) as mode_de_realisation,
               row_number() over (partition by v.service_rendu_id order by v.numero desc) as rang
          from dbo.service_rendu_version v
          join dbo.service_rendu s on s.identifiant = v.service_rendu_id
          left join dbo.decision_correction_service d on d.version_id = v.identifiant
         where v.etablissement = analytique.etablissement_lu()
           and (v.numero = 1 or d.approuvee = 1)) r
 where r.rang = 1;

--changeset telesoin:340-mode-de-realisation-analytique-description dbms:mssql splitStatements:false
--comment « create or alter view » doit être seul dans son lot : la description de la colonne suit à part.
exec sys.sp_addextendedproperty N'MS_Description', N'Mode de réalisation (libellé du référentiel : en présence, par téléphone, en visioconférence…); vide si non précisé (addenda 3, Q19).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'mode_de_realisation';
