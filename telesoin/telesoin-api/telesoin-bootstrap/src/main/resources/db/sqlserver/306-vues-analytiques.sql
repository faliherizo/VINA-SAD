--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 306 — Vues analytiques pseudonymisées sur SQL Server (critères 11.1, 11.3; ADR-0079, ADR-0098, ADR-0222, ADR-0227,
--       ADR-0228; US-609-g)
--
-- Équivalent des neuf vues du schéma analytique de PostgreSQL (120, 139, 266) et de analytique.libelle, maintenant que
-- leurs tables sources existent (300). Mêmes colonnes, mêmes noms, même filtre : chaque vue ne rend que les lignes de
-- analytique.etablissement_lu() (293), l'établissement de l'application ou celui du compte de lecture. Traduction :
--   extract(epoch from (b - a)) / 3600      datediff_big(microsecond, a, b) / 3 600 000 000 (même arrondi);
--   prédicat rendu en colonne                cast(case when … then 1 else 0 end as bit);
--   distinct on (…) … order by …            row_number() over (partition by … order by …) = 1;
--   left join lateral … count(*) filter     outer apply … count(case when … then 1 end);
--   limit 1                                  top 1;  current_date : cast(sysutcdatetime() as date).
-- Les vues et les fonctions appartiennent à dbo, propriétaire des tables : la chaîne de propriété laisse un compte de
-- lecture, à qui le schéma dbo est refusé (293), lire les vues et rien d'autre. Descriptions : 307.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:306-libelle dbms:mssql splitStatements:false
--comment Critère 11.3 : libellé français d'une valeur de référentiel, pour les vues (PostgreSQL : analytique.libelle).
create function analytique.libelle(@valeur uniqueidentifier)
returns nvarchar(120)
as
begin
    return (select libelle from dbo.libelle_referentiel where valeur_id = @valeur and langue = N'fr');
end;

--changeset telesoin:306-demandes dbms:mssql splitStatements:false
--comment Critère 11.3 (120) : demandes de service pseudonymisées.
create view analytique.demandes
as
select d.etablissement,
       analytique.pseudonyme(d.usager_id, d.etablissement) as usager,
       analytique.libelle(d.service_valeur_id) as service,
       analytique.libelle(d.programme_valeur_id) as programme,
       d.code_territoire as territoire,
       analytique.libelle(d.provenance_valeur_id) as provenance,
       analytique.libelle(d.priorite_valeur_id) as priorite,
       d.etat,
       d.nature,
       d.recue_a,
       d.echeance,
       d.premiere_intervention_a,
       round(datediff_big(microsecond, d.recue_a, d.premiere_intervention_a) / 3600000000.0, 1)
           as heures_avant_premiere_intervention
  from dbo.demande_service d
 where d.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-occurrences dbms:mssql splitStatements:false
--comment Critère 11.3 (120) : occurrences d'interventions pseudonymisées.
create view analytique.occurrences
as
select o.etablissement,
       o.equipe_id as equipe,
       analytique.pseudonyme(o.usager_id, o.etablissement) as usager,
       o.jour,
       o.debut,
       o.fin,
       analytique.libelle(i.service_valeur_id) as service,
       analytique.libelle(i.mode_valeur_id) as mode,
       cast(case when o.annulee_a is not null then 1 else 0 end as bit) as annulee,
       o.deplacee,
       cast(case when o.suspension_id is not null then 1 else 0 end as bit) as suspendue
  from dbo.occurrence_intervention o
  join dbo.intervention_planifiee i on i.identifiant = o.intervention_id
 where o.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-services-rendus dbms:mssql splitStatements:false
--comment Critère 11.3 (139) : services rendus, dernière version approuvée de chacun, pseudonymisés.
create view analytique.services_rendus
as
select r.etablissement, r.equipe, r.usager, r.occurrence, r.statut, r.nature, r.service, r.debut, r.fin,
       r.duree_minutes, r.mecanisme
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
               row_number() over (partition by v.service_rendu_id order by v.numero desc) as rang
          from dbo.service_rendu_version v
          join dbo.service_rendu s on s.identifiant = v.service_rendu_id
          left join dbo.decision_correction_service d on d.version_id = v.identifiant
         where v.etablissement = analytique.etablissement_lu()
           and (v.numero = 1 or d.approuvee = 1)) r
 where r.rang = 1;

--changeset telesoin:306-plans dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : versions des plans d'intervention pseudonymisées.
create view analytique.plans
as
select v.etablissement,
       analytique.pseudonyme(v.usager_id, v.etablissement) as usager,
       analytique.pseudonyme(p.identifiant, p.etablissement) as [plan],
       analytique.libelle(p.type_valeur_id) as type_de_plan,
       v.numero as version,
       v.en_vigueur_le,
       v.enregistree_a,
       cast(case when exists (select 1 from dbo.plan_intervention_version s
                               where s.plan_id = v.plan_id and s.numero > v.numero) then 0 else 1 end as bit)
           as derniere_version,
       o.objectifs,
       o.objectifs_actifs,
       o.objectifs_atteints,
       o.objectifs_cesses,
       (select count(*) from dbo.plan_intervention_responsable r
         where r.version_id = v.identifiant and r.nature = 'PARTENAIRE') as responsabilites_partenaires,
       analytique.pseudonyme(p.demande_service_id, p.etablissement) as demande,
       v.gabarit_code as gabarit,
       v.gabarit_version
  from dbo.plan_intervention_version v
  join dbo.plan_intervention p on p.identifiant = v.plan_id
 outer apply (select count(*) as objectifs,
                     count(case when e.etat = 'ACTIF' then 1 end) as objectifs_actifs,
                     count(case when e.etat = 'ATTEINT' then 1 end) as objectifs_atteints,
                     count(case when e.etat = 'CESSE' then 1 end) as objectifs_cesses
                from dbo.plan_intervention_element e
               where e.version_id = v.identifiant) o
 where v.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-evaluations dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : évaluations RSIPA pseudonymisées.
create view analytique.evaluations
as
select e.etablissement,
       analytique.pseudonyme(e.usager_id, e.etablissement) as usager,
       analytique.pseudonyme(e.identifiant, e.etablissement) as evaluation,
       e.evaluee_le,
       e.profil_iso_smaf,
       e.score_smaf,
       e.type_evaluation,
       e.version_du_format,
       e.importee_le,
       cast(case when exists (select 1 from dbo.evaluation_rsipa s
                               where s.etablissement = e.etablissement and s.usager_id = e.usager_id
                                 and s.evaluee_le > e.evaluee_le) then 0 else 1 end as bit) as derniere_evaluation
  from dbo.evaluation_rsipa e
 where e.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-notes dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : notes d'intervention pseudonymisées, sans texte libre.
create view analytique.notes
as
select n.etablissement,
       analytique.pseudonyme(n.usager_id, n.etablissement) as usager,
       analytique.libelle(n.type_valeur_id) as type_de_note,
       analytique.libelle(n.service_valeur_id) as service,
       n.duree_minutes,
       n.realisee_a,
       n.consignee_a,
       round(datediff_big(microsecond, n.realisee_a, n.consignee_a) / 3600000000.0, 1) as heures_avant_consignation,
       cast(case when n.note_rectifiee is not null then 1 else 0 end as bit) as rectification,
       cast(case when exists (select 1 from dbo.note_intervention r where r.note_rectifiee = n.identifiant)
                 then 1 else 0 end as bit) as rectifiee,
       cast(case when n.alerte_liee is not null then 1 else 0 end as bit) as liee_a_une_alerte,
       (select count(*) from dbo.note_intervention_addenda a
         where a.etablissement = n.etablissement and a.note_id = n.identifiant) as addenda
  from dbo.note_intervention n
 where n.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-orientations dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : orientations pseudonymisées.
create view analytique.orientations
as
select o.etablissement,
       analytique.pseudonyme(o.usager_id, o.etablissement) as usager,
       analytique.pseudonyme(o.identifiant, o.etablissement) as orientation,
       analytique.pseudonyme(o.demande_id, o.etablissement) as demande,
       o.destinataire_type,
       o.equipe_emettrice,
       o.destinataire_equipe as equipe_destinataire,
       analytique.pseudonyme(o.destinataire_partenaire, o.etablissement) as partenaire,
       o.statut,
       o.proposee_a,
       o.repondue_a,
       round(datediff_big(microsecond, o.proposee_a, o.repondue_a) / 3600000000.0, 1) as heures_avant_reponse,
       (select count(*) from dbo.demande_orientation_commentaire c where c.orientation_id = o.identifiant)
           as nombre_de_commentaires
  from dbo.demande_orientation o
 where o.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-mandats dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : mandats confiés aux partenaires, pseudonymisés.
create view analytique.mandats
as
select m.etablissement,
       analytique.pseudonyme(m.usager_id, m.etablissement) as usager,
       analytique.pseudonyme(m.identifiant, m.etablissement) as mandat,
       analytique.pseudonyme(m.orientation_id, m.etablissement) as orientation,
       analytique.pseudonyme(m.demande_id, m.etablissement) as demande,
       analytique.pseudonyme(m.partenaire_id, m.etablissement) as partenaire,
       (select top 1 analytique.libelle(pv.type_valeur_id) from dbo.partenaire_version pv
         where pv.partenaire_id = m.partenaire_id order by pv.numero desc) as type_de_partenaire,
       m.equipe_id as equipe,
       analytique.libelle(m.service_valeur_id) as service,
       m.confie_le,
       m.termine_le,
       cast(case when m.termine_le is null then 1 else 0 end as bit) as en_cours,
       round(datediff_big(microsecond, m.confie_le, m.termine_le) / 86400000000.0, 1) as jours_de_mandat
  from dbo.mandat_partenaire m
 where m.etablissement = analytique.etablissement_lu();

--changeset telesoin:306-heures-autorisees dbms:mssql splitStatements:false
--comment Critère 11.1 (266) : heures de service autorisées, pseudonymisées.
create view analytique.heures_autorisees
as
select h.etablissement,
       analytique.pseudonyme(h.usager_id, h.etablissement) as usager,
       analytique.pseudonyme(h.identifiant, h.etablissement) as autorisation,
       analytique.pseudonyme(h.remplace_id, h.etablissement) as remplace,
       analytique.libelle(h.service_valeur_id) as service,
       h.heures,
       h.periodicite,
       case h.periodicite when 'SEMAINE' then h.heures else round(h.heures * 12 / 52, 2) end as heures_par_semaine,
       h.valide_du,
       h.valide_au,
       h.decidee_le,
       h.inscrite_le,
       cast(case when r.identifiant is not null then 1 else 0 end as bit) as remplacee,
       cast(case when r.identifiant is null and h.valide_du <= cast(sysutcdatetime() as date)
                      and (h.valide_au is null or h.valide_au >= cast(sysutcdatetime() as date))
                 then 1 else 0 end as bit) as en_vigueur
  from dbo.heures_autorisees h
  left join dbo.heures_autorisees r on r.remplace_id = h.identifiant
 where h.etablissement = analytique.etablissement_lu();
