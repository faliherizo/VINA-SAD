--liquibase formatted sql

--changeset telesoin:266-extraction-pseudonymisee-sad-elargie dbms:postgresql splitStatements:false
--comment Critères 11.1 et 11.3 du Devis (US-619, ADR-0222) : l'extraction pseudonymisée SAD s'élargit, par simple ajout de vues documentées au schéma analytique, aux plans (PII, PSI…), aux évaluations du RSIPA, aux notes d'intervention, aux orientations, aux mandats des partenaires et aux heures autorisées CES/AAD.
--
-- Le schéma analytique est le registre : le catalogue du constructeur de rapports, les tableaux de bord, le flux OData,
-- les comptes de lecture (Power BI, Metabase) et le dictionnaire lisent ses vues documentées sans une ligne de Java.
-- Chaque vue reprend les garanties des trois premières (ADR-0079, ADR-0098) :
--   * barrière de sécurité filtrée par etablissement_lu() : l'établissement de la session de l'application, ou celui
--     du compte de lecture, jamais un réglage de session;
--   * usager, et toute clé d'un objet clinique (plan, évaluation, orientation, mandat, demande, partenaire,
--     autorisation), sous le même pseudonyme salé analytique.pseudonyme : jamais un identifiant brut. Les équipes,
--     unités de l'organisation déjà montrées en clair par occurrences et services_rendus, le restent pour le recoupement;
--   * aucun texte libre : ni titre, problématique, objectif ou moyens d'un plan, ni résumé, addenda ou motif d'une note,
--     ni motif d'orientation ou de fin de mandat, ni besoins ou numéro de décision des heures autorisées, ni numéro
--     ou sommaire OEMC d'une évaluation, ni nom de partenaire, ni compte d'un auteur. Seuls des champs structurés
--     (référentiels, états, dates, durées, comptes) en sortent.

-- La vue des notes demande si une note a été rectifiée : sans cet index, chaque ligne parcourrait toute la table.
create index if not exists ix_note_intervention_rectifiee on note_intervention (note_rectifiee)
    where note_rectifiee is not null;

create view analytique.plans with (security_barrier = true) as
select v.etablissement, analytique.pseudonyme(v.usager_id, v.etablissement) as usager,
       analytique.pseudonyme(p.identifiant, p.etablissement) as plan,
       analytique.libelle(p.type_valeur_id) as type_de_plan, v.numero as version, v.en_vigueur_le, v.enregistree_a,
       not exists (select 1 from public.plan_intervention_version s
                   where s.plan_id = v.plan_id and s.numero > v.numero) as derniere_version,
       o.objectifs, o.objectifs_actifs, o.objectifs_atteints, o.objectifs_cesses,
       (select count(*) from public.plan_intervention_responsable r
        where r.version_id = v.identifiant and r.nature = 'PARTENAIRE') as responsabilites_partenaires,
       analytique.pseudonyme(p.demande_service_id, p.etablissement) as demande,
       v.gabarit_code as gabarit, v.gabarit_version
from public.plan_intervention_version v
join public.plan_intervention p on p.identifiant = v.plan_id
left join lateral (
    select count(*) as objectifs, count(*) filter (where e.etat = 'ACTIF') as objectifs_actifs,
           count(*) filter (where e.etat = 'ATTEINT') as objectifs_atteints,
           count(*) filter (where e.etat = 'CESSE') as objectifs_cesses
    from public.plan_intervention_element e where e.version_id = v.identifiant) o on true
where v.etablissement = analytique.etablissement_lu();

create view analytique.evaluations with (security_barrier = true) as
select e.etablissement, analytique.pseudonyme(e.usager_id, e.etablissement) as usager,
       analytique.pseudonyme(e.identifiant, e.etablissement) as evaluation, e.evaluee_le, e.profil_iso_smaf,
       e.score_smaf, e.type_evaluation, e.version_du_format, e.importee_le,
       not exists (select 1 from public.evaluation_rsipa s where s.etablissement = e.etablissement
                   and s.usager_id = e.usager_id and s.evaluee_le > e.evaluee_le) as derniere_evaluation
from public.evaluation_rsipa e
where e.etablissement = analytique.etablissement_lu();

create view analytique.notes with (security_barrier = true) as
select n.etablissement, analytique.pseudonyme(n.usager_id, n.etablissement) as usager,
       analytique.libelle(n.type_valeur_id) as type_de_note, analytique.libelle(n.service_valeur_id) as service,
       n.duree_minutes, n.realisee_a, n.consignee_a,
       round(extract(epoch from (n.consignee_a - n.realisee_a)) / 3600.0, 1) as heures_avant_consignation,
       n.note_rectifiee is not null as rectification,
       exists (select 1 from public.note_intervention r where r.note_rectifiee = n.identifiant) as rectifiee,
       n.alerte_liee is not null as liee_a_une_alerte,
       (select count(*) from public.note_intervention_addenda a
        where a.etablissement = n.etablissement and a.note_id = n.identifiant) as addenda
from public.note_intervention n
where n.etablissement = analytique.etablissement_lu();

create view analytique.orientations with (security_barrier = true) as
select o.etablissement, analytique.pseudonyme(o.usager_id, o.etablissement) as usager,
       analytique.pseudonyme(o.identifiant, o.etablissement) as orientation,
       analytique.pseudonyme(o.demande_id, o.etablissement) as demande, o.destinataire_type,
       o.equipe_emettrice, o.destinataire_equipe as equipe_destinataire,
       analytique.pseudonyme(o.destinataire_partenaire, o.etablissement) as partenaire, o.statut, o.proposee_a,
       o.repondue_a, round(extract(epoch from (o.repondue_a - o.proposee_a)) / 3600.0, 1) as heures_avant_reponse,
       (select count(*) from public.demande_orientation_commentaire c
        where c.orientation_id = o.identifiant) as nombre_de_commentaires
from public.demande_orientation o
where o.etablissement = analytique.etablissement_lu();

create view analytique.mandats with (security_barrier = true) as
select m.etablissement, analytique.pseudonyme(m.usager_id, m.etablissement) as usager,
       analytique.pseudonyme(m.identifiant, m.etablissement) as mandat,
       analytique.pseudonyme(m.orientation_id, m.etablissement) as orientation,
       analytique.pseudonyme(m.demande_id, m.etablissement) as demande,
       analytique.pseudonyme(m.partenaire_id, m.etablissement) as partenaire,
       (select analytique.libelle(pv.type_valeur_id) from public.partenaire_version pv
        where pv.partenaire_id = m.partenaire_id order by pv.numero desc limit 1) as type_de_partenaire,
       m.equipe_id as equipe, analytique.libelle(m.service_valeur_id) as service, m.confie_le, m.termine_le,
       m.termine_le is null as en_cours,
       round(extract(epoch from (m.termine_le - m.confie_le)) / 86400.0, 1) as jours_de_mandat
from public.mandat_partenaire m
where m.etablissement = analytique.etablissement_lu();

create view analytique.heures_autorisees with (security_barrier = true) as
select h.etablissement, analytique.pseudonyme(h.usager_id, h.etablissement) as usager,
       analytique.pseudonyme(h.identifiant, h.etablissement) as autorisation,
       analytique.pseudonyme(h.remplace_id, h.etablissement) as remplace,
       analytique.libelle(h.service_valeur_id) as service, h.heures, h.periodicite,
       case h.periodicite when 'SEMAINE' then h.heures else round(h.heures * 12 / 52, 2) end as heures_par_semaine,
       h.valide_du, h.valide_au, h.decidee_le, h.inscrite_le, r.identifiant is not null as remplacee,
       r.identifiant is null and h.valide_du <= current_date
           and (h.valide_au is null or h.valide_au >= current_date) as en_vigueur
from public.heures_autorisees h
left join public.heures_autorisees r on r.remplace_id = h.identifiant
where h.etablissement = analytique.etablissement_lu();

comment on view analytique.plans is 'Versions des plans d''intervention de l''établissement (PII, PSI, PTI…) : type, rang, mise en vigueur, objectifs par état; usager et plan pseudonymisés; ni titre ni texte d''objectif (US-619, ADR-0222).';
comment on column analytique.plans.etablissement is 'Code de l''établissement.';
comment on column analytique.plans.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable) : le même que dans les autres vues.';
comment on column analytique.plans.plan is 'Pseudonyme du plan (même fonction salée) : relie les versions d''un même plan sans le désigner.';
comment on column analytique.plans.type_de_plan is 'Type de plan : PII, PSI, PTI, plan de soins… (libellé du référentiel).';
comment on column analytique.plans.version is 'Rang de la version du plan, à partir de 1.';
comment on column analytique.plans.en_vigueur_le is 'Jour de mise en vigueur de la version.';
comment on column analytique.plans.enregistree_a is 'Instant de l''enregistrement de la version (UTC).';
comment on column analytique.plans.derniere_version is 'Vrai si aucune version plus récente du plan n''existe.';
comment on column analytique.plans.objectifs is 'Nombre d''objectifs (éléments) de la version.';
comment on column analytique.plans.objectifs_actifs is 'Nombre d''objectifs actifs.';
comment on column analytique.plans.objectifs_atteints is 'Nombre d''objectifs atteints.';
comment on column analytique.plans.objectifs_cesses is 'Nombre d''objectifs cessés.';
comment on column analytique.plans.responsabilites_partenaires is 'Nombre de responsabilités confiées à un partenaire dans la version.';
comment on column analytique.plans.demande is 'Pseudonyme de la demande de services d''où découle le plan (recoupe orientations et mandats); vide si aucune.';
comment on column analytique.plans.gabarit is 'Code du gabarit de plan suivi, s''il y en a un.';
comment on column analytique.plans.gabarit_version is 'Version du gabarit de plan suivi, s''il y en a un.';

comment on view analytique.evaluations is 'Évaluations du RSIPA versées au dossier (profil ISO-SMAF, score SMAF) dans l''établissement; usager et évaluation pseudonymisés; ni numéro ni sommaire OEMC (US-619, ADR-0222).';
comment on column analytique.evaluations.etablissement is 'Code de l''établissement.';
comment on column analytique.evaluations.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable).';
comment on column analytique.evaluations.evaluation is 'Pseudonyme de l''évaluation versée (même fonction salée).';
comment on column analytique.evaluations.evaluee_le is 'Jour de l''évaluation OEMC.';
comment on column analytique.evaluations.profil_iso_smaf is 'Profil ISO-SMAF calculé par le RSIPA (1 à 14).';
comment on column analytique.evaluations.score_smaf is 'Score SMAF (0 à -87), s''il a été lu.';
comment on column analytique.evaluations.type_evaluation is 'Nature de l''évaluation selon le RSIPA (valeur catégorielle du fichier), si elle a été lue.';
comment on column analytique.evaluations.version_du_format is 'Version du format d''import qui a lu le fichier (0 : gabarit livré).';
comment on column analytique.evaluations.importee_le is 'Instant du versement au dossier (UTC).';
comment on column analytique.evaluations.derniere_evaluation is 'Vrai si l''usager n''a aucune évaluation plus récente.';

comment on view analytique.notes is 'Notes d''intervention de l''établissement : type, service, durée, délai de consignation, rectifications; usager pseudonymisé; seuls des champs structurés, jamais le résumé, l''addenda, le motif ni l''auteur (US-619, ADR-0222).';
comment on column analytique.notes.etablissement is 'Code de l''établissement.';
comment on column analytique.notes.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable).';
comment on column analytique.notes.type_de_note is 'Type de note (libellé du référentiel).';
comment on column analytique.notes.service is 'Service de la note (libellé du référentiel), s''il est consigné.';
comment on column analytique.notes.duree_minutes is 'Durée de l''intervention notée, en minutes.';
comment on column analytique.notes.realisee_a is 'Instant de l''intervention (UTC).';
comment on column analytique.notes.consignee_a is 'Instant de la consignation (UTC).';
comment on column analytique.notes.heures_avant_consignation is 'Délai entre l''intervention et sa consignation, en heures, à une décimale.';
comment on column analytique.notes.rectification is 'Vrai si la note en rectifie une autre.';
comment on column analytique.notes.rectifiee is 'Vrai si une note plus récente rectifie celle-ci.';
comment on column analytique.notes.liee_a_une_alerte is 'Vrai si la note répond à une alerte.';
comment on column analytique.notes.addenda is 'Nombre d''addenda joints à la note.';

comment on view analytique.orientations is 'Orientations des demandes vers une équipe ou un partenaire, et leur réponse; usager, orientation, demande et partenaire pseudonymisés; ni motif ni commentaire (US-619, ADR-0222).';
comment on column analytique.orientations.etablissement is 'Code de l''établissement.';
comment on column analytique.orientations.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable).';
comment on column analytique.orientations.orientation is 'Pseudonyme de l''orientation (même fonction salée) : recoupe la vue des mandats.';
comment on column analytique.orientations.demande is 'Pseudonyme de la demande orientée (recoupe plans et mandats).';
comment on column analytique.orientations.destinataire_type is 'Destinataire : EQUIPE ou PARTENAIRE.';
comment on column analytique.orientations.equipe_emettrice is 'Identifiant de l''équipe qui oriente (unité de l''organisation, comme dans occurrences).';
comment on column analytique.orientations.equipe_destinataire is 'Identifiant de l''équipe destinataire, si l''orientation vise une équipe.';
comment on column analytique.orientations.partenaire is 'Pseudonyme du partenaire destinataire, si l''orientation vise un partenaire.';
comment on column analytique.orientations.statut is 'Statut : PROPOSEE, ACCEPTEE, REFUSEE ou RETIREE.';
comment on column analytique.orientations.proposee_a is 'Instant de la proposition (UTC).';
comment on column analytique.orientations.repondue_a is 'Instant de la réponse (UTC), s''il y en a une.';
comment on column analytique.orientations.heures_avant_reponse is 'Délai entre la proposition et la réponse, en heures, à une décimale.';
comment on column analytique.orientations.nombre_de_commentaires is 'Nombre de commentaires échangés sur l''orientation.';

comment on view analytique.mandats is 'Mandats confiés aux partenaires : service, équipe, période, durée; usager, mandat, orientation, demande et partenaire pseudonymisés; ni motif de fin ni compte (US-619, ADR-0222).';
comment on column analytique.mandats.etablissement is 'Code de l''établissement.';
comment on column analytique.mandats.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable).';
comment on column analytique.mandats.mandat is 'Pseudonyme du mandat (même fonction salée).';
comment on column analytique.mandats.orientation is 'Pseudonyme de l''orientation acceptée d''où naît le mandat (recoupe la vue des orientations).';
comment on column analytique.mandats.demande is 'Pseudonyme de la demande d''origine (recoupe plans et orientations).';
comment on column analytique.mandats.partenaire is 'Pseudonyme du partenaire mandaté (même valeur que dans les orientations).';
comment on column analytique.mandats.type_de_partenaire is 'Type du partenaire à sa version la plus récente (libellé du référentiel).';
comment on column analytique.mandats.equipe is 'Identifiant de l''équipe responsable du mandat.';
comment on column analytique.mandats.service is 'Service confié (libellé du référentiel).';
comment on column analytique.mandats.confie_le is 'Instant où le mandat a été confié (UTC).';
comment on column analytique.mandats.termine_le is 'Instant de la fin du mandat (UTC), s''il est terminé.';
comment on column analytique.mandats.en_cours is 'Vrai tant que le mandat n''est pas terminé.';
comment on column analytique.mandats.jours_de_mandat is 'Durée du mandat terminé, en jours, à une décimale; vide s''il est en cours.';

comment on view analytique.heures_autorisees is 'Heures autorisées en allocation directe (CES/AAD) : service, heures par période et équivalent hebdomadaire, validité, remplacement; usager et autorisation pseudonymisés; ni besoins ni numéro de décision (US-619, ADR-0222).';
comment on column analytique.heures_autorisees.etablissement is 'Code de l''établissement.';
comment on column analytique.heures_autorisees.usager is 'Pseudonyme de l''usager (SHA-256 salé, stable).';
comment on column analytique.heures_autorisees.autorisation is 'Pseudonyme de l''autorisation (même fonction salée).';
comment on column analytique.heures_autorisees.remplace is 'Pseudonyme de l''autorisation que celle-ci remplace; vide sinon.';
comment on column analytique.heures_autorisees.service is 'Service visé (libellé du référentiel).';
comment on column analytique.heures_autorisees.heures is 'Heures autorisées par période, au centième.';
comment on column analytique.heures_autorisees.periodicite is 'Période des heures : SEMAINE ou MOIS.';
comment on column analytique.heures_autorisees.heures_par_semaine is 'Équivalent hebdomadaire, au centième (heures mensuelles × 12 / 52).';
comment on column analytique.heures_autorisees.valide_du is 'Premier jour de validité.';
comment on column analytique.heures_autorisees.valide_au is 'Dernier jour de validité; vide si l''autorisation est ouverte.';
comment on column analytique.heures_autorisees.decidee_le is 'Jour de la décision.';
comment on column analytique.heures_autorisees.inscrite_le is 'Instant de l''inscription (UTC).';
comment on column analytique.heures_autorisees.remplacee is 'Vrai si une autorisation plus récente remplace celle-ci.';
comment on column analytique.heures_autorisees.en_vigueur is 'Vrai si l''autorisation n''est pas remplacée et que le jour courant tombe dans sa validité.';

do $$
begin
    grant select on analytique.plans, analytique.evaluations, analytique.notes, analytique.orientations,
        analytique.mandats, analytique.heures_autorisees to telesoin_application;
exception when undefined_object then
    raise notice 'Rôle telesoin_application absent : droits analytiques non accordés (ADR-0222).';
end
$$;

do $$
begin
    grant select on analytique.plans, analytique.evaluations, analytique.notes, analytique.orientations,
        analytique.mandats, analytique.heures_autorisees to telesoin_analytique;
exception when undefined_object then
    raise notice 'Rôle telesoin_analytique absent : l''exploitation le crée (ADR-0079).';
end
$$;
--rollback drop view analytique.heures_autorisees; drop view analytique.mandats; drop view analytique.orientations; drop view analytique.notes; drop view analytique.evaluations; drop view analytique.plans; drop index ix_note_intervention_rectifiee;
