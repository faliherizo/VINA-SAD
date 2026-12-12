--liquibase formatted sql

--changeset telesoin:340-mode-de-realisation
--comment US-623 (addenda 3, Q19; critères 2.6 et 11.x du Devis; ADR-0233) : le mode de réalisation de chaque service rendu — en présence à domicile, par téléphone, en visioconférence… —, valeur du référentiel « mode-de-realisation » dont le code externe est le code du cadre normatif I-CLSC. Une colonne facultative, rien d'existant réécrit.
--
-- Les versions sont en ajout seul (089) : aucune ligne existante n'est remplie après coup. Une version sans mode — toute
-- version d'avant l'addenda, une saisie qui ne le dit pas, un service qui n'a pas eu lieu — est « non précisée » : la
-- statistique I-CLSC porte NON_PRECISE, la vue analytique un mode vide. Aucune valeur n'est inventée pour le passé.
alter table service_rendu_version add column mode_realisation_valeur_id uuid references valeur_referentiel (id);

comment on column service_rendu_version.mode_realisation_valeur_id is 'Mode de réalisation du service rendu (valeur_referentiel.id, type mode-de-realisation; addenda 3, Q19); NULL si non précisé ou si le service n''a pas eu lieu.';

--changeset telesoin:340-mode-de-realisation-analytique dbms:postgresql splitStatements:false
--comment Critères 11.1 et 11.3 (ADR-0233) : la vue analytique des services rendus dit le mode de réalisation, pour les extractions, les tableaux de bord et le flux OData qui la lisent. Colonne ajoutée en dernier : create or replace garde les droits.
create or replace view analytique.services_rendus with (security_barrier = true) as
select distinct on (v.service_rendu_id) v.etablissement, s.equipe_id as equipe,
       analytique.pseudonyme(v.usager_id, v.etablissement) as usager, s.occurrence_id as occurrence,
       analytique.libelle(v.statut_valeur_id) as statut, v.nature, analytique.libelle(v.service_valeur_id) as service,
       v.debut, v.fin, v.duree_minutes, v.mecanisme,
       analytique.libelle(v.mode_realisation_valeur_id) as mode_de_realisation
from public.service_rendu_version v
join public.service_rendu s on s.identifiant = v.service_rendu_id
left join public.decision_correction_service d on d.version_id = v.identifiant
where v.etablissement = analytique.etablissement_lu() and (v.numero = 1 or d.approuvee)
order by v.service_rendu_id, v.numero desc;

comment on column analytique.services_rendus.mode_de_realisation is 'Mode de réalisation (libellé du référentiel : en présence, par téléphone, en visioconférence…); vide si non précisé (addenda 3, Q19).';
